package com.jhkj.localmusic.data

import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

enum class SortOrder { TITLE, ARTIST, ALBUM }

class MusicRepository(private val context: Context) {

    /**
     * 全量扫描曲库（IO 线程），默认按标题（拼音）排序。
     * 过滤：时长过短、噪音文件夹（录音/微信语音等）、用户手动隐藏的歌曲与文件夹。
     */
    suspend fun load(
        hiddenSongs: Set<Long> = emptySet(),
        hiddenFolders: Set<String> = emptySet(),
    ): List<Song> = withContext(Dispatchers.IO) {
        val filtered = query(FULL_SCAN_SELECTION, arrayOf(MIN_DURATION_MS.toString())).filter { song ->
            val parent = song.path.substringBeforeLast('/')
            song.id !in hiddenSongs &&
                parent !in hiddenFolders &&
                !isNoiseFolder(parent)
        }
        sort(filtered, SortOrder.TITLE)
    }

    /** 按主键查单首歌（供服务端补齐元数据；主键查询走索引，开销可忽略）。 */
    fun songById(id: Long): Song? = query(
        "${MediaStore.Audio.Media._ID} = ?",
        arrayOf(id.toString()),
    ).firstOrNull()

    /** 按主键批量查（隐藏管理展示标题用）。 */
    fun songsByIds(ids: Set<Long>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        return query(
            "${MediaStore.Audio.Media._ID} IN (${ids.joinToString(",") { "?" }})",
            ids.map { it.toString() }.toTypedArray(),
        )
    }

    /** 中文按拼音排序。 */
    fun sort(songs: List<Song>, order: SortOrder): List<Song> {
        val collator = Collator.getInstance(Locale.CHINA)
        fun cmp(key: (Song) -> String): Comparator<Song> =
            Comparator { a, b -> collator.compare(key(a), key(b)) }
        return when (order) {
            SortOrder.TITLE -> songs.sortedWith(cmp { it.title })
            SortOrder.ARTIST -> songs.sortedWith(
                cmp { it.artist }.then(cmp { it.album }).then(cmp { it.title })
            )
            SortOrder.ALBUM -> songs.sortedWith(cmp { it.album }.then(cmp { it.title }))
        }
    }

    /** 按歌名 / 歌手 / 专辑过滤。 */
    fun filter(songs: List<Song>, query: String): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return songs
        return songs.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }

    private fun query(selection: String, args: Array<String>): List<Song> {
        val songs = mutableListOf<Song>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
        )
        runCatching {
            context.contentResolver.query(collection, projection, selection, args, null)?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                while (c.moveToNext()) {
                    songs.add(
                        Song(
                            id = c.getLong(idIdx),
                            title = c.getString(titleIdx).orEmpty(),
                            artist = c.getString(artistIdx).orEmpty(),
                            album = c.getString(albumIdx).orEmpty(),
                            albumId = c.getLong(albumIdIdx),
                            durationMs = c.getLong(durationIdx),
                            path = c.getString(dataIdx).orEmpty(),
                        )
                    )
                }
            }
        }
        return songs
    }

    companion object {
        /** 过滤短于该时长的录音、提示音。 */
        const val MIN_DURATION_MS = 30_000L

        private const val FULL_SCAN_SELECTION =
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"

        /**
         * 噪音文件夹关键词：匹配“直接父文件夹名”（非完整路径），避免误伤正常音乐目录。
         * 覆盖常见录音机、通话录音、微信/QQ 语音目录。
         */
        private val NOISE_FOLDER_KEYWORDS =
            listOf("record", "录音", "voicemail", "micromsg", "wechat", "voice_note")

        private fun isNoiseFolder(parentPath: String): Boolean {
            val name = parentPath.substringAfterLast('/').lowercase()
            return NOISE_FOLDER_KEYWORDS.any(name::contains)
        }
    }
}
