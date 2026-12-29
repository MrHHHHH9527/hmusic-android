package com.jhkj.localmusic.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.jhkj.localmusic.MainActivity
import com.jhkj.localmusic.R
import com.jhkj.localmusic.data.MusicRepository
import com.jhkj.localmusic.data.PlayerStateStore
import com.jhkj.localmusic.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 唯一持有 ExoPlayer 与 MediaSession 的组件。队列、当前曲目、循环/随机、播放状态都以这里的
 * player 为准；UI 通过 MediaController 读写，不另存状态。
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val stateStore by lazy { PlayerStateStore(this) }
    private val repository by lazy { MusicRepository(this) }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var saveJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var stopAfterCurrentTrack = false

    // 定时关闭走应用内广播（不占用 Media3 会话命令权限，避免影响正常连接）。
    private val sleepTimerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == SleepTimerCommands.ACTION) {
                handleSleepTimer(intent.extras ?: Bundle.EMPTY)
            }
        }
    }

    private val persistListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (stopAfterCurrentTrack) {
                mediaSession?.player?.pause()
                stopAfterCurrentTrack = false
            }
            scheduleSave()
            updateWidget()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            scheduleSave()
            updateWidget()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            scheduleSave()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            scheduleSave()
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            updateWidget()
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Android 13+ 动态注册必须声明导出性，否则抛 SecurityException 且会连带应用崩溃
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            sleepTimerReceiver,
            IntentFilter(SleepTimerCommands.ACTION),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(persistListener)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_notification)
        setMediaNotificationProvider(notificationProvider)

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(SessionCallback())
            .build()
        updateWidget()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        // 仍在播放时保持前台服务，不随任务移除而停止。
    }

    override fun onDestroy() {
        unregisterReceiver(sleepTimerReceiver)
        saveJob?.cancel()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = serviceScope.launch {
            delay(SAVE_DEBOUNCE_MS)
            val player = mediaSession?.player ?: return@launch
            val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId.toLongOrNull() }
                .filterNotNull()
            stateStore.save(
                PlayerStateStore.Saved(
                    mediaIds = ids,
                    currentMediaId = player.currentMediaItem?.mediaId?.toLongOrNull(),
                    positionMs = player.currentPosition,
                    repeatMode = player.repeatMode,
                    shuffleEnabled = player.shuffleModeEnabled,
                )
            )
        }
    }

    private fun updateWidget() {
        val session = mediaSession ?: return
        val player = session.player
        val item = player.currentMediaItem
        HMusicWidget.update(
            context = this,
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
            artwork = item?.mediaMetadata?.artworkData,
            playing = player.isPlaying,
        )
    }

    private fun handleSleepTimer(args: Bundle) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        stopAfterCurrentTrack = false
        when {
            args.getBoolean(SleepTimerCommands.KEY_CANCEL, false) -> Unit

            args.getBoolean(SleepTimerCommands.KEY_END_OF_TRACK, false) ->
                stopAfterCurrentTrack = true

            else -> {
                val minutes = args.getLong(SleepTimerCommands.KEY_MINUTES, 0L)
                if (minutes > 0) {
                    sleepTimerJob = serviceScope.launch {
                        delay(minutes * 60_000)
                        mediaSession?.player?.pause()
                    }
                }
            }
        }
    }

    private inner class SessionCallback : MediaSession.Callback {

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            val future = SettableFuture.create<List<MediaItem>>()
            serviceScope.launch(Dispatchers.IO) {
                runCatching { resolve(mediaItems) }
                    .onSuccess(future::set)
                    .onFailure(future::setException)
            }
            return future
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            index: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch(Dispatchers.IO) {
                runCatching {
                    MediaSession.MediaItemsWithStartPosition(resolve(mediaItems), index, startPositionMs)
                }.onSuccess(future::set).onFailure(future::setException)
            }
            return future
        }

        /** 进程被杀后凭 DataStore 中的状态恢复（耳机播放键等系统触发）。 */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            requestedBySystemController: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch(Dispatchers.IO) {
                val saved = stateStore.load()
                val items = saved?.mediaIds?.map(Song::mediaItemFor).orEmpty()
                if (saved == null || items.isEmpty()) {
                    future.setException(IllegalStateException("No saved queue to resume"))
                } else {
                    val index = saved.currentMediaId
                        ?.let { current -> items.indexOfFirst { it.mediaId == current.toString() } }
                        ?.takeIf { it >= 0 }
                        ?: 0
                    future.set(MediaSession.MediaItemsWithStartPosition(items, index, saved.positionMs))
                }
            }
            return future
        }

        /**
         * Media3 跨进程传递 MediaItem 时会剥掉 URI（LocalConfiguration），这里按 mediaId
         * 重新查 MediaStore 构造带 URI 与元数据的 MediaItem；元数据查不到时兜底用 id 直接拼
         * URI，保证点击后一定能播。必须在 IO 线程调用。
         */
        private fun resolve(mediaItems: List<MediaItem>): List<MediaItem> =
            mediaItems.mapNotNull { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    val id = item.mediaId.toLongOrNull()
                        ?: return@mapNotNull null
                    repository.songById(id)?.toMediaItem() ?: Song.mediaItemFor(id)
                }
            }
    }

    companion object {
        const val CHANNEL_ID = "playback"
        const val SAVE_DEBOUNCE_MS = 1_000L
    }
}
