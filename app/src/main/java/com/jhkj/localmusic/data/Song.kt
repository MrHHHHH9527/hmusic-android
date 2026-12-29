package com.jhkj.localmusic.data

import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val path: String = "",
) {
    val uri: Uri
        get() = ContentUrisCompat.uriOf(id)

    /** 带 URI 与元数据的 MediaItem；跨进程传递时 URI 会被 Media3 剥掉，由服务端 resolve 补回。 */
    fun toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title.ifBlank { null })
            .setArtist(artist.ifBlank { null })
            .setAlbumTitle(album.ifBlank { null })
            .setExtras(Bundle().apply { putLong(EXTRA_ALBUM_ID, albumId) })
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    companion object {
        const val EXTRA_ALBUM_ID = "album_id"

        /** 只有 id 与 URI 的骨架 MediaItem，元数据由服务端按 mediaId 补齐。 */
        fun mediaItemFor(id: Long): MediaItem =
            MediaItem.Builder()
                .setMediaId(id.toString())
                .setUri(ContentUrisCompat.uriOf(id))
                .build()
    }
}

private object ContentUrisCompat {
    fun uriOf(id: Long): Uri =
        android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
}
