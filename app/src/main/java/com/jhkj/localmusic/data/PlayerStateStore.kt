package com.jhkj.localmusic.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

// 注意：写入只在 PlaybackService 进程内发生；主进程仅在连接时读取一次。
// DataStore 为单进程组件，跨进程并发写不支持，但这里读写频率低且写入原子，可接受。
private val Context.playerDataStore by preferencesDataStore(name = "player_state")

class PlayerStateStore(private val context: Context) {

    data class Saved(
        val mediaIds: List<Long>,
        val currentMediaId: Long?,
        val positionMs: Long,
        val repeatMode: Int,
        val shuffleEnabled: Boolean,
    )

    suspend fun save(state: Saved) {
        context.playerDataStore.edit { p ->
            p[KEY_IDS] = state.mediaIds.joinToString(",")
            val current = state.currentMediaId
            if (current != null) p[KEY_CURRENT] = current else p.remove(KEY_CURRENT)
            p[KEY_POSITION] = state.positionMs
            p[KEY_REPEAT] = state.repeatMode
            p[KEY_SHUFFLE] = state.shuffleEnabled
        }
    }

    suspend fun load(): Saved? {
        val prefs = runCatching { context.playerDataStore.data.first() }.getOrNull() ?: return null
        val ids = prefs[KEY_IDS]
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            .orEmpty()
        if (ids.isEmpty()) return null
        return Saved(
            mediaIds = ids,
            currentMediaId = prefs[KEY_CURRENT],
            positionMs = prefs[KEY_POSITION] ?: 0L,
            repeatMode = prefs[KEY_REPEAT] ?: 0,
            shuffleEnabled = prefs[KEY_SHUFFLE] ?: false,
        )
    }

    companion object {
        private val KEY_IDS = stringPreferencesKey("queue_media_ids")
        private val KEY_CURRENT = longPreferencesKey("current_media_id")
        private val KEY_POSITION = longPreferencesKey("position_ms")
        private val KEY_REPEAT = intPreferencesKey("repeat_mode")
        private val KEY_SHUFFLE = booleanPreferencesKey("shuffle_enabled")
    }
}
