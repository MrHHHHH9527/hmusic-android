package com.jhkj.localmusic.ui.artwork

import android.content.ContentUris
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.FetchResult
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import com.jhkj.localmusic.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.FileSystem

/** 封面请求模型：albumart://专辑id/歌曲id。 */
fun albumArtModel(albumId: Long, songId: Long): String = "$ARTWORK_SCHEME://$albumId/$songId"

/** MediaItem（播放器当前曲目）→ 封面请求模型。 */
fun MediaItem.artworkModel(): String? {
    val songId = mediaId.toLongOrNull() ?: return null
    val albumId = mediaMetadata.extras?.getLong(Song.EXTRA_ALBUM_ID) ?: 0L
    return albumArtModel(albumId, songId)
}

private const val ARTWORK_SCHEME = "albumart"

/**
 * 封面读取：优先文件内嵌图（MediaMetadataRetriever），读不到再回退专辑封面
 * content URI（albumart）。返回已解码的 Bitmap（按目标尺寸降采样）。
 */
class AlbumArtFetcher(
    private val model: String,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val ids = model.removePrefix("$ARTWORK_SCHEME://").split('/')
        val songId = ids.getOrNull(1)?.toLongOrNull()
            ?: throw IllegalArgumentException("Bad artwork model: $model")
        val albumId = ids.getOrNull(0)?.toLongOrNull() ?: 0L
        val bytes = readEmbeddedArtwork(songId) ?: readAlbumArtwork(albumId)
            ?: throw IllegalArgumentException("No artwork for $model")
        // 返回原始图源，解码与按目标尺寸降采样由 Coil 的解码器完成。
        val source = ImageSource(Buffer().apply { write(bytes) }, FileSystem.SYSTEM)
        SourceFetchResult(source, /* mimeType = */ null, DataSource.DISK)
    }

    private fun readEmbeddedArtwork(songId: Long): ByteArray? {
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(options.context, uri)
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readAlbumArtwork(albumId: Long): ByteArray? {
        if (albumId <= 0L) return null
        val uri = ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            albumId,
        )
        return runCatching {
            options.context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
    }

    class Factory : Fetcher.Factory<String> {
        override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? =
            if (data.startsWith("$ARTWORK_SCHEME://")) AlbumArtFetcher(data, options) else null
    }
}
