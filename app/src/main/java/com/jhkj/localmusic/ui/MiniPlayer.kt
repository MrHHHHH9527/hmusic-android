package com.jhkj.localmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.jhkj.localmusic.R
import com.jhkj.localmusic.data.Song
import com.jhkj.localmusic.ui.artwork.albumArtModel
import com.jhkj.localmusic.ui.artwork.artworkModel

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    currentSong: Song?,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onOpen,
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val item = state.currentMediaItem
                // 展示信息以曲库数据（列表）优先，播放器元数据兜底
                val displayTitle = currentSong?.title?.takeIf { it.isNotBlank() }
                    ?: item?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
                val displayArtist = currentSong?.artist?.takeIf { it.isNotBlank() }
                    ?: item?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
                val artModel = currentSong
                    ?.let { albumArtModel(it.albumId, it.id) }
                    ?: item?.artworkModel()
                SubcomposeAsyncImage(
                    model = artModel,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp)),
                ) {
                    when (painter.state.value) {
                        is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
                        else -> ArtworkPlaceholder(
                            Modifier.matchParentSize(),
                            label = displayTitle?.trim()
                                ?.firstOrNull()?.uppercaseChar()?.toString() ?: "H",
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = displayTitle ?: stringResource(R.string.unknown_title),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = displayArtist ?: stringResource(R.string.unknown_artist),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPlayPause) {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.pause else R.string.play
                        ),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.next))
                }
            }
            // 底部细进度线：不打眼，但一眼能看出播到哪了
            val duration = state.durationMs.coerceAtLeast(1L)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth((state.positionMs.toFloat() / duration).coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}
