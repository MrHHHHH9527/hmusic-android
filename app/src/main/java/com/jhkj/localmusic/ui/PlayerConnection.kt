package com.jhkj.localmusic.ui

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.jhkj.localmusic.data.PlayerStateStore
import com.jhkj.localmusic.data.Song
import com.jhkj.localmusic.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * UI 与 PlaybackService 之间唯一的连接层：持有 MediaController，把播放器状态转成 StateFlow。
 * 不保存任何业务状态（队列、模式、进度都读自播放器），避免与通知栏/耳机侧的操作不一致。
 */
class PlayerConnection(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val stateStore by lazy { PlayerStateStore(context) }

    suspend fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val session = future.await()
        controllerFuture = future
        controller = session

        session.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                _state.value = snapshot(player)
            }
        })
        _state.value = snapshot(session)

        // 播放进度自然推进不触发 Player 事件，需定时拉取当前位置驱动进度条与时间显示。
        // runCatching 防止单次异常（如服务短暂断连）终止整个轮询协程。
        scope.launch {
            while (isActive) {
                delay(POSITION_POLL_MS)
                runCatching { _state.value = snapshot(session) }
            }
        }

        // 冷启动恢复上次队列：prepare 使时长/拖动立即可用，但不 play（保持暂停）。
        if (session.currentMediaItem == null && session.mediaItemCount == 0) {
            stateStore.load()?.let { saved ->
                val items = saved.mediaIds.map(Song::mediaItemFor)
                val index = saved.currentMediaId
                    ?.let { current -> items.indexOfFirst { it.mediaId == current.toString() } }
                    ?.takeIf { it >= 0 }
                    ?: 0
                session.setMediaItems(items, index, saved.positionMs)
                session.prepare()
            }
        }
    }

    fun release() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        scope.cancel()
    }

    fun playSongs(songs: List<Song>, startIndex: Int) {
        val controller = current() ?: return
        controller.setMediaItems(songs.map { it.toMediaItem() }, startIndex, 0L)
        controller.prepare()
        controller.play()
    }

    fun playPause() {
        current()?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun next() {
        current()?.seekToNextMediaItem()
    }

    fun previous() {
        current()?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        current()?.let {
            it.seekTo(positionMs)
            // seek 瞬间立即同步一次界面，不等下一次轮询（最长 1s 滞后）
            _state.value = snapshot(it)
        }
    }

    fun toggleShuffle() {
        current()?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeatMode() {
        current()?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_ALL
            }
        }
    }

    /** 定时关闭：应用内广播直达服务（minutes=null 且 endOfTrack=false 表示取消）。 */
    fun setSleepTimer(minutes: Long?, endOfTrack: Boolean) {
        val args = android.os.Bundle().apply {
            when {
                minutes == null && !endOfTrack ->
                    putBoolean(com.jhkj.localmusic.playback.SleepTimerCommands.KEY_CANCEL, true)

                endOfTrack ->
                    putBoolean(com.jhkj.localmusic.playback.SleepTimerCommands.KEY_END_OF_TRACK, true)

                else -> putLong(
                    com.jhkj.localmusic.playback.SleepTimerCommands.KEY_MINUTES,
                    minutes ?: 30L,
                )
            }
        }
        context.sendBroadcast(
            android.content.Intent(com.jhkj.localmusic.playback.SleepTimerCommands.ACTION)
                .setPackage(context.packageName)
                .putExtras(args),
        )
    }

    private fun current(): MediaController? = controller

    private fun snapshot(p: Player) = PlayerUiState(
        queue = List(p.mediaItemCount) { p.getMediaItemAt(it) },
        currentIndex = p.currentMediaItemIndex,
        isPlaying = p.isPlaying,
        positionMs = p.currentPosition,
        durationMs = p.duration,
        repeatMode = p.repeatMode,
        shuffleEnabled = p.shuffleModeEnabled,
        metadata = p.mediaMetadata,
    )

    companion object {
        const val POSITION_POLL_MS = 1_000L
    }
}

data class PlayerUiState(
    val queue: List<MediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val metadata: MediaMetadata? = null,
) {
    val hasQueue: Boolean get() = queue.isNotEmpty() && currentIndex in queue.indices
    val currentMediaItem: MediaItem? get() = queue.getOrNull(currentIndex)
    val playingSongId: Long? get() = currentMediaItem?.mediaId?.toLongOrNull()
}

/** 当前曲目的封面请求模型（albumart://albumId/songId）。 */
fun PlayerUiState.currentArtworkModel(): String? =
    currentMediaItem?.let { item ->
        val songId = item.mediaId.toLongOrNull() ?: return@let null
        val albumId = item.mediaMetadata.extras?.getLong(Song.EXTRA_ALBUM_ID) ?: 0L
        com.jhkj.localmusic.ui.artwork.albumArtModel(albumId, songId)
    }
