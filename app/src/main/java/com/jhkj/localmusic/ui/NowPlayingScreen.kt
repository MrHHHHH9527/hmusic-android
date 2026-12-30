package com.jhkj.localmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.jhkj.localmusic.R
import com.jhkj.localmusic.ui.artwork.artworkModel
import kotlinx.coroutines.launch

/** 自绘进度条：细轨道 + 外置圆点。Material3 新版 Slider 为粗轨道风格且样式不可控，故完全自绘。
 * 拖动/点按期间圆点位置由本地 dragFraction 驱动（天然冻结每秒进度回写），松手后跳转。 */
@Composable
private fun ProgressSlider(
    positionFraction: Float,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val shown = dragFraction ?: positionFraction.coerceIn(0f, 1f)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val thumbColor = Color(0xFFB6A6E7)

    BoxWithConstraints(
        modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pad = 7.dp.toPx()
                    val f = ((offset.x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    onSeek((f * durationMs).toLong())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val pad = 7.dp.toPx()
                        dragFraction = ((offset.x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 7.dp.toPx()
                        dragFraction = ((change.position.x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragFraction?.let { onSeek((it * durationMs).toLong()) }
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null },
                )
            },
    ) {
        val dot = 14.dp
        val travel = maxWidth - dot
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 7.dp)
                .fillMaxWidth()
                .height(4.dp)
                .background(inactiveColor, CircleShape)
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 7.dp)
                .fillMaxWidth(shown)
                .height(4.dp)
                .background(activeColor, CircleShape)
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = 7.dp + travel * shown)
                .size(dot)
                .background(thumbColor, CircleShape)
        )
    }
}

@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetSleepTimer: (minutes: Long?, endOfTrack: Boolean) -> Unit,
    liked: Boolean,
    onToggleLike: () -> Unit,
    currentSong: com.jhkj.localmusic.data.Song?,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var sleepDialogOpen by remember { mutableStateOf(false) }
    var sleepOption by remember { mutableIntStateOf(-1) }
    val prefs = remember { com.jhkj.localmusic.data.LibraryPrefs(context) }

    suspend fun applySleepOption(option: Int) {
        prefs.setSleepTimerOption(option)
        sleepOption = option
        when (option) {
            0 -> onSetSleepTimer(null, false)
            1 -> onSetSleepTimer(null, true)
            2 -> onSetSleepTimer(15L, false)
            3 -> onSetSleepTimer(30L, false)
            4 -> onSetSleepTimer(60L, false)
        }
    }

    LaunchedEffect(sleepDialogOpen) {
        if (sleepDialogOpen) sleepOption = prefs.sleepTimerOption() ?: 0
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.now_playing),
                    )
                }
                IconButton(onClick = { sleepDialogOpen = true }) {
                    Icon(
                        Icons.Filled.Bedtime,
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val item = state.currentMediaItem
            // 展示信息以曲库数据（列表）优先，播放器元数据兜底
            val displayTitle = currentSong?.title?.takeIf { it.isNotBlank() }
                ?: item?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
            val displayArtist = currentSong?.artist?.takeIf { it.isNotBlank() }
                ?: item?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
            val artwork = currentSong
                ?.let { com.jhkj.localmusic.ui.artwork.albumArtModel(it.albumId, it.id) }
                ?: item?.artworkModel()
            SubcomposeAsyncImage(
                model = artwork,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                when (painter.state.value) {
                    is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
                    else -> ArtworkPlaceholder(
                        Modifier.matchParentSize(),
                        big = true,
                        animated = true,
                        label = "H", // 播放页大框固定品牌字母 H（首字仅在列表小框显示）
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = displayTitle ?: stringResource(R.string.unknown_title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = displayArtist ?: stringResource(R.string.unknown_artist),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))

            val durationMs = when {
                state.durationMs > 0 -> state.durationMs
                // 播放器时长未就绪时回退曲库数据，避免分母异常
                currentSong != null && currentSong.durationMs > 0 -> currentSong.durationMs
                else -> 1L
            }
            // 位置钳制在时长以内（播放器在歌曲结尾的采样位置可能略超标称时长）
            val shownPositionMs = state.positionMs.coerceIn(0L, durationMs)
            ProgressSlider(
                positionFraction = shownPositionMs.toFloat() / durationMs,
                durationMs = durationMs,
                onSeek = onSeek,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    formatDuration(shownPositionMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    formatDuration(state.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onToggleLike) {
                    Icon(
                        if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(
                            if (liked) R.string.unlike else R.string.like
                        ),
                        tint = if (liked) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.shuffle),
                        tint = if (state.shuffleEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(
                        Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.previous),
                        modifier = Modifier.size(44.dp),
                    )
                }
                FilledIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.size(72.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.pause else R.string.play
                        ),
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.next),
                        modifier = Modifier.size(44.dp),
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    val repeatLabel = when (state.repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.string.repeat_one
                        Player.REPEAT_MODE_ALL -> R.string.repeat_all
                        else -> R.string.repeat_off
                    }
                    Icon(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = stringResource(repeatLabel),
                        tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
        }
    }

    if (sleepDialogOpen) {
        AlertDialog(
            onDismissRequest = { sleepDialogOpen = false },
            modifier = Modifier.width(280.dp),
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            title = { Text(stringResource(R.string.sleep_timer)) },
            text = {
                Column {
                    val options = listOf(
                        0 to stringResource(R.string.sleep_off),
                        1 to stringResource(R.string.sleep_end_of_track),
                        2 to stringResource(R.string.sleep_minutes_label, 15),
                        3 to stringResource(R.string.sleep_minutes_label, 30),
                        4 to stringResource(R.string.sleep_minutes_label, 60),
                    )
                    options.forEach { (option, label) ->
                        TextButton(
                            onClick = {
                                sleepDialogOpen = false
                                scope.launch { applySleepOption(option) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start,
                            ) {
                                if (sleepOption == option) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                } else {
                                    Spacer(Modifier.width(28.dp))
                                }
                                Text(label)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }
}
