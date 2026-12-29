package com.jhkj.localmusic.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.SubcomposeAsyncImage
import coil3.compose.SubcomposeAsyncImageContent
import com.jhkj.localmusic.R
import com.jhkj.localmusic.data.Song
import com.jhkj.localmusic.data.SortOrder
import com.jhkj.localmusic.ui.artwork.albumArtModel

internal fun formatDuration(ms: Long): String {
    if (ms < 0) return "--:--" // TIME_UNSET 等无效值
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListScreen(
    library: Library?,
    displayed: List<Song>,
    sortOrder: SortOrder,
    searchQuery: String,
    playingSongId: Long?,
    isPlayingNow: Boolean,
    hiddenSongIds: Set<Long>,
    hiddenFolders: Set<String>,
    hiddenSongTitles: Map<Long, String>,
    likedIds: Set<Long>,
    onlyLiked: Boolean,
    onToggleOnlyLiked: () -> Unit,
    onToggleLike: (Song) -> Unit,
    onSongClick: (Int) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onHideSong: (Song) -> Unit,
    onHideFolder: (Song) -> Unit,
    onUnhideSong: (Long) -> Unit,
    onUnhideFolder: (String) -> Unit,
) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var audioGranted by remember {
        mutableStateOf(
            context.checkSelfPermissionCompat(permission) == PackageManager.PERMISSION_GRANTED
        )
    }
    var requestedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> audioGranted = granted }

    LaunchedEffect(Unit) {
        if (!audioGranted && !requestedOnce) {
            requestedOnce = true
            permissionLauncher.launch(permission)
        }
    }

    if (!audioGranted) {
        PermissionScreen(
            onRequest = { permissionLauncher.launch(permission) },
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
        )
        return
    }

    val listState = rememberLazyListState()
    var menuSongId by remember { mutableStateOf<Long?>(null) }
    var manageOpen by remember { mutableStateOf(false) }

    // 首次加载后自动定位到正在播放的歌（仅一次，之后尊重用户滚动位置）。
    var didAutoScroll by remember { mutableStateOf(false) }
    LaunchedEffect(library, playingSongId) {
        if (!didAutoScroll && library != null && playingSongId != null) {
            val index = displayed.indexOfFirst { it.id == playingSongId }
            if (index > 0) listState.scrollToItem(index)
            didAutoScroll = true
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.list_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleOnlyLiked) {
                Icon(
                    if (onlyLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (onlyLiked) R.string.all_songs else R.string.only_liked
                    ),
                    tint = if (onlyLiked) {
                        Color(0xFFE5484D)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (hiddenSongIds.isNotEmpty() || hiddenFolders.isNotEmpty()) {
                IconButton(onClick = { manageOpen = true }) {
                    Icon(
                        Icons.Filled.VisibilityOff,
                        contentDescription = stringResource(R.string.hidden_manage),
                    )
                }
            }
            var aboutOpen by remember { mutableStateOf(false) }
            IconButton(onClick = { aboutOpen = true }) {
                Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.about))
            }
            if (aboutOpen) {
                val version = remember {
                    runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: "?"
                }
                AlertDialog(
                    onDismissRequest = { aboutOpen = false },
                    title = { Text("HMusic") },
                    text = {
                        Column {
                            Text(
                                stringResource(R.string.version_label, version),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(
                                    R.string.author_label,
                                    stringResource(R.string.author_name),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.app_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { aboutOpen = false }) {
                            Text(stringResource(R.string.done))
                        }
                    },
                )
            }
            var sortMenuOpen by remember { mutableStateOf(false) }
            IconButton(onClick = { sortMenuOpen = true }) {
                Icon(
                    Icons.AutoMirrored.Filled.Sort,
                    contentDescription = stringResource(R.string.sort),
                )
            }
            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                SortOrder.entries.forEach { order ->
                    DropdownMenuItem(
                        text = { Text(stringResource(sortLabelRes(order))) },
                        onClick = {
                            onSortChange(order)
                            sortMenuOpen = false
                        },
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
            }
        }

        TextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    stringResource(R.string.search_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )

        when {
            library == null -> {
                Column(
                    Modifier
                        .fillMaxSize()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodyMedium)
                }
            }

            displayed.isEmpty() && searchQuery.isNotBlank() -> {
                NoSearchResults(
                    query = searchQuery,
                    onClearSearch = { onSearchChange("") },
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                )
            }

            displayed.isEmpty() && onlyLiked -> {
                EmptyFavorites(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                )
            }

            displayed.isEmpty() -> {
                EmptyLibrary(
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                )
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 120.dp),
                ) {
                    itemsIndexed(displayed, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            isPlaying = song.id == playingSongId,
                            isPlayingNow = isPlayingNow,
                            liked = song.id in likedIds,
                            menuOpen = menuSongId == song.id,
                            onMenuChange = { open -> menuSongId = if (open) song.id else null },
                            onClick = { onSongClick(index) },
                            onHideSong = onHideSong,
                            onHideFolder = onHideFolder,
                            onToggleLike = onToggleLike,
                        )
                    }
                    item {
                        Text(
                            stringResource(R.string.song_count, displayed.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
    }

    if (manageOpen) {
        AlertDialog(
            onDismissRequest = { manageOpen = false },
            title = { Text(stringResource(R.string.hidden_manage)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (hiddenSongIds.isEmpty() && hiddenFolders.isEmpty()) {
                        Text(
                            stringResource(R.string.hidden_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (hiddenSongIds.isNotEmpty()) {
                        Text(
                            stringResource(R.string.hidden_section_songs),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        hiddenSongIds.forEach { id ->
                            HiddenRow(
                                label = hiddenSongTitles[id] ?: "#$id",
                                onUnhide = { onUnhideSong(id) },
                            )
                        }
                    }
                    if (hiddenFolders.isNotEmpty()) {
                        Text(
                            stringResource(R.string.hidden_section_folders),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        hiddenFolders.forEach { folder ->
                            HiddenRow(
                                label = folder.substringAfterLast('/'),
                                onUnhide = { onUnhideFolder(folder) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { manageOpen = false }) {
                    Text(stringResource(R.string.done))
                }
            },
        )
    }
}

@Composable
private fun HiddenRow(label: String, onUnhide: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onUnhide) {
            Text(stringResource(R.string.unhide))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRow(
    song: Song,
    isPlaying: Boolean,
    isPlayingNow: Boolean,
    liked: Boolean,
    menuOpen: Boolean,
    onMenuChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onHideSong: (Song) -> Unit,
    onHideFolder: (Song) -> Unit,
    onToggleLike: (Song) -> Unit,
) {
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { onMenuChange(true) },
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SubcomposeAsyncImage(
                model = albumArtModel(song.albumId, song.id),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp)),
            ) {
                when (painter.state.value) {
                    is AsyncImagePainter.State.Success -> SubcomposeAsyncImageContent()
                    else -> ArtworkPlaceholder(
                        Modifier.matchParentSize(),
                        label = song.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "H",
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title.ifBlank { stringResource(R.string.unknown_title) },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isPlaying) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = song.artist.ifBlank { stringResource(R.string.unknown_artist) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (isPlaying) {
                PlayingIndicator(color = MaterialTheme.colorScheme.primary, animating = isPlayingNow)
                Spacer(Modifier.width(6.dp))
            }
            LikeButton(liked = liked, onToggle = { onToggleLike(song) })
            Spacer(Modifier.width(4.dp))
            Text(
                formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { onMenuChange(false) },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.hide_menu_song)) },
                leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                onClick = {
                    onMenuChange(false)
                    onHideSong(song)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.hide_menu_folder)) },
                leadingIcon = { Icon(Icons.Filled.FolderOff, contentDescription = null) },
                onClick = {
                    onMenuChange(false)
                    onHideFolder(song)
                },
            )
        }
    }
}

/** 列表行小心形：单击收藏/取消，收藏瞬间回弹一下。 */
@Composable
private fun LikeButton(liked: Boolean, onToggle: () -> Unit) {
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(liked) {
        if (liked) {
            pop.snapTo(1.5f)
            pop.animateTo(1f, androidx.compose.animation.core.tween(240))
        }
    }
    IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
        Icon(
            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = stringResource(if (liked) R.string.unlike else R.string.like),
            tint = if (liked) Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                },
        )
    }
}

/** 只看收藏且收藏为空时的空态。 */
@Composable
private fun EmptyFavorites(modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.FavoriteBorder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.favorites_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.favorites_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** 正在播放行的三根小竖条：播放时跳动，暂停时静止。 */
@Composable
private fun PlayingIndicator(color: Color, animating: Boolean) {
    if (animating) {
        val infinite = rememberInfiniteTransition(label = "eq")
        val bars = (0..2).map { i ->
            infinite.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(420, delayMillis = i * 140, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "eq$i",
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            bars.forEach { bar ->
                Box(
                    Modifier
                        .padding(horizontal = 1.dp)
                        .width(3.dp)
                        .height(4.dp + 8.dp * bar.value)
                        .background(color, RoundedCornerShape(1.dp)),
                )
            }
        }
    } else {
        Row(verticalAlignment = Alignment.Bottom) {
            repeat(3) {
                Box(
                    Modifier
                        .padding(horizontal = 1.dp)
                        .width(3.dp)
                        .height(8.dp)
                        .background(color.copy(alpha = 0.5f), RoundedCornerShape(1.dp)),
                )
            }
        }
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.permission_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.permission_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest) {
            Text(stringResource(R.string.permission_grant))
        }
        TextButton(onClick = onOpenSettings) {
            Text(stringResource(R.string.permission_open_settings))
        }
    }
}

@Composable
private fun EmptyLibrary(onRefresh: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.empty_library_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.empty_library_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.refresh_list))
        }
    }
}

@Composable
private fun NoSearchResults(query: String, onClearSearch: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.search_no_result, query),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onClearSearch) {
            Text(stringResource(R.string.clear_search))
        }
    }
}

private fun sortLabelRes(order: SortOrder): Int = when (order) {
    SortOrder.TITLE -> R.string.sort_title
    SortOrder.ARTIST -> R.string.sort_artist
    SortOrder.ALBUM -> R.string.sort_album
}

private fun android.content.Context.checkSelfPermissionCompat(permission: String): Int =
    androidx.core.content.ContextCompat.checkSelfPermission(this, permission)
