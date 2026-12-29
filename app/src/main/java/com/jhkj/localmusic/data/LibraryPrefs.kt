package com.jhkj.localmusic.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

// 仅主进程读写。
private val Context.libraryDataStore by preferencesDataStore(name = "library_prefs")

/** 曲库偏好：隐藏的歌曲 / 文件夹、排序记忆。 */
class LibraryPrefs(private val context: Context) {

    suspend fun hiddenSongIds(): Set<Long> =
        context.libraryDataStore.data.first()[KEY_HIDDEN_SONGS]
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

    suspend fun hiddenFolders(): Set<String> =
        context.libraryDataStore.data.first()[KEY_HIDDEN_FOLDERS].orEmpty()

    /** 已保存的排序方式（SortOrder.ordinal），未设置过返回 null。 */
    suspend fun sortOrder(): Int? = context.libraryDataStore.data.first()[KEY_SORT_ORDER]

    suspend fun hideSong(id: Long) {
        context.libraryDataStore.edit { p ->
            p[KEY_HIDDEN_SONGS] = p[KEY_HIDDEN_SONGS].orEmpty() + id.toString()
        }
    }

    suspend fun unhideSong(id: Long) {
        context.libraryDataStore.edit { p ->
            p[KEY_HIDDEN_SONGS] = p[KEY_HIDDEN_SONGS].orEmpty() - id.toString()
        }
    }

    suspend fun hideFolder(path: String) {
        context.libraryDataStore.edit { p ->
            p[KEY_HIDDEN_FOLDERS] = p[KEY_HIDDEN_FOLDERS].orEmpty() + path
        }
    }

    suspend fun unhideFolder(path: String) {
        context.libraryDataStore.edit { p ->
            p[KEY_HIDDEN_FOLDERS] = p[KEY_HIDDEN_FOLDERS].orEmpty() - path
        }
    }

    suspend fun setSortOrder(ordinal: Int) {
        context.libraryDataStore.edit { p -> p[KEY_SORT_ORDER] = ordinal }
    }

    /** 定时关闭当前选择（0=不开启 1=播完当前歌曲 2/3/4=15/30/60 分钟），未设置过返回 null。 */
    suspend fun sleepTimerOption(): Int? = context.libraryDataStore.data.first()[KEY_SLEEP_OPTION]

    suspend fun setSleepTimerOption(option: Int) {
        context.libraryDataStore.edit { p -> p[KEY_SLEEP_OPTION] = option }
    }

    /** 收藏的歌曲。 */
    suspend fun likedSongIds(): Set<Long> =
        context.libraryDataStore.data.first()[KEY_LIKED_SONGS]
            .orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

    suspend fun likeSong(id: Long) {
        context.libraryDataStore.edit { p ->
            p[KEY_LIKED_SONGS] = p[KEY_LIKED_SONGS].orEmpty() + id.toString()
        }
    }

    suspend fun unlikeSong(id: Long) {
        context.libraryDataStore.edit { p ->
            p[KEY_LIKED_SONGS] = p[KEY_LIKED_SONGS].orEmpty() - id.toString()
        }
    }

    companion object {
        private val KEY_HIDDEN_SONGS = stringSetPreferencesKey("hidden_song_ids")
        private val KEY_HIDDEN_FOLDERS = stringSetPreferencesKey("hidden_folders")
        private val KEY_SORT_ORDER = intPreferencesKey("sort_order")
        private val KEY_SLEEP_OPTION = intPreferencesKey("sleep_timer_option")
        private val KEY_LIKED_SONGS = stringSetPreferencesKey("liked_song_ids")
    }
}
