package com.jhkj.localmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
            SubcomposeAsyncImage(
                model = item?.artworkModel(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .pointerInput(Unit) {
                        // 下滑手势关闭播放页（仅封面区域，避免与进度条拖动冲突）
                        var accumulated = 0f
                        detectVerticalDragGestures(
                            onDragStart = { accumulated = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                accumulated += dragAmount
                                if (accumulated > 240f) onClose()
                            },
                        )
                    },
            ) {
                when (painter.state.value) {
                    is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
                    else -> ArtworkPlaceholder(Modifier.matchParentSize(), big = true, animated = true)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = item?.titleText() ?: "",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = item?.artistText() ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))

            val durationMs = state.durationMs.coerceAtLeast(1L)
            val sliderState = rememberSliderState(0f, 0, 0f..1f)
            // 拖动期间冻结每秒一次的进度回写，否则圆点会被拉回
            var dragInProgress by remember { mutableStateOf(false) }
            SideEffect {
                if (!dragInProgress && !sliderState.isDragging) {
                    sliderState.value = (state.positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                }
            }
            Slider(
                state = sliderState,
                onValueChange = { dragInProgress = true },
                onValueChangeFinished = {
                    dragInProgress = false
                    onSeek((sliderState.value * durationMs).toLong())
                },
                modifier = Modifier.fillMaxWidth(),
                thumb = {
                    // 指针：与页面同色的底盘遮住轨道（避免黑圈）+ 红色光晕环 + 淡紫圆点
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.background, CircleShape)
                        )
                        Box(
                            Modifier
                                .size(24.dp)
                                .background(
                                    Brush.radialGradient(
                                        0f to Color(0x00FF5252),
                                        0.45f to Color(0x00FF5252),
                                        0.62f to Color(0xAAFF5252),
                                        0.8f to Color(0x33FF5252),
                                        1f to Color(0x00FF5252),
                                    ),
                                    CircleShape,
                                )
                        )
                        Box(
                            Modifier
                                .size(13.dp)
                                .background(Color(0xFFB6A6E7), CircleShape)
                        )
                    }
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    formatDuration(state.positionMs),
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
