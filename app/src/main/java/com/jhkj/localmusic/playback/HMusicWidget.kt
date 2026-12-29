package com.jhkj.localmusic.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.media3.session.MediaButtonReceiver
import com.jhkj.localmusic.MainActivity
import com.jhkj.localmusic.R

/** 桌面小组件：封面 + 歌名/歌手 + 播放暂停 + 下一首，点整体回到应用。 */
class HMusicWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // 真实状态由 PlaybackService 在播放事件时推送；这里先按默认占位渲染。
        HMusicWidget.update(context, "", "", null, false)
    }
}

object HMusicWidget {

    fun update(context: Context, title: String, artist: String, artwork: ByteArray?, playing: Boolean) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val views = RemoteViews(context.packageName, R.layout.widget_hmusic)

        views.setTextViewText(
            R.id.widget_title,
            title.ifBlank { context.getString(R.string.unknown_title) },
        )
        views.setTextViewText(
            R.id.widget_artist,
            artist.ifBlank { context.getString(R.string.unknown_artist) },
        )

        val bitmap = artwork?.let { data ->
            runCatching { BitmapFactory.decodeByteArray(data, 0, data.size) }.getOrNull()
        }
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.widget_cover, bitmap)
        } else {
            views.setImageViewResource(R.id.widget_cover, R.mipmap.ic_launcher)
        }
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (playing) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
        )

        views.setOnClickPendingIntent(R.id.widget_root, mainActivityPendingIntent(context))
        views.setOnClickPendingIntent(
            R.id.widget_play_pause,
            mediaButtonPendingIntent(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
        )
        views.setOnClickPendingIntent(
            R.id.widget_next,
            mediaButtonPendingIntent(context, KeyEvent.KEYCODE_MEDIA_NEXT),
        )

        manager.updateAppWidget(ComponentName(context, HMusicWidgetProvider::class.java), views)
    }

    /** 线控键码广播 → media3 MediaButtonReceiver → 转发给 PlaybackService 的会话。 */
    private fun mediaButtonPendingIntent(context: Context, keyCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            keyCode,
            Intent(Intent.ACTION_MEDIA_BUTTON)
                .setClass(context, MediaButtonReceiver::class.java)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun mainActivityPendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
