package com.jhkj.localmusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jhkj.localmusic.R
import com.jhkj.localmusic.data.LibraryPrefs
import com.jhkj.localmusic.data.MusicRepository
import com.jhkj.localmusic.data.Song
import com.jhkj.localmusic.data.SortOrder
import kotlinx.coroutines.launch

@Composable
fun PlayerRoot(connection: PlayerConnection) {
    val context = LocalContext.current
    val repository = remember { MusicRepository(context) }
    val prefs = remember { LibraryPrefs(context) }

    var library by remember { mutableStateOf<Library?>(null) }
    var sortOrder by remember { mutableStateOf(SortOrder.TITLE) }
    var searchQuery by remember { mutableStateOf("") }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var hiddenSongIds by remember { mutableStateOf(emptySet<Long>()) }
    var hiddenFolders by remember { mutableStateOf(emptySet<String>()) }
    // 隐藏管理对话框展示标题用（隐藏的歌不在 library 里，需按 id 单独查）
    var hiddenSongTitles by remember { mutableStateOf(emptyMap<Long, String>()) }
    var likedIds by remember { mutableStateOf(emptySet<Long>()) }
    var onlyLiked by remember { mutableStateOf(false) }

    val uiState by connection.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    suspend fun reload() {
        hiddenSongIds = prefs.hiddenSongIds()
        hiddenFolders = prefs.hiddenFolders()
        likedIds = prefs.likedSongIds()
        library = Library(repository.load(hiddenSongIds, hiddenFolders))
        hiddenSongTitles = if (hiddenSongIds.isEmpty()) {
            emptyMap()
        } else {
            repository.songsByIds(hiddenSongIds).associate { it.id to it.title }
        }
    }

    LaunchedEffect(repository, prefs) {
        reload()
        sortOrder = prefs.sortOrder()
            ?.let { saved -> SortOrder.entries.getOrElse(saved) { SortOrder.TITLE } }
            ?: SortOrder.TITLE
    }

    fun refresh() {
        library = null
        scope.launch { reload() }
    }

    fun hideSong(song: Song) {
        val message = context.getString(R.string.snackbar_hidden_song, song.title)
        val action = context.getString(R.string.undo)
        scope.launch {
            prefs.hideSong(song.id)
            reload()
            val result = snackbar.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                prefs.unhideSong(song.id)
                reload()
            }
        }
    }

    fun hideFolder(song: Song) {
        val folder = song.path.substringBeforeLast('/')
        val message = context.getString(R.string.snackbar_hidden_folder, folder.substringAfterLast('/'))
        val action = context.getString(R.string.undo)
        scope.launch {
            prefs.hideFolder(folder)
            reload()
            val result = snackbar.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                prefs.unhideFolder(folder)
                reload()
            }
        }
    }

    fun unhideSong(id: Long) {
        scope.launch {
            prefs.unhideSong(id)
            reload()
        }
    }

    fun unhideFolder(path: String) {
        scope.launch {
            prefs.unhideFolder(path)
            reload()
        }
    }

    fun toggleLikeById(id: Long) {
        scope.launch {
            if (id in likedIds) prefs.unlikeSong(id) else prefs.likeSong(id)
            likedIds = prefs.likedSongIds()
        }
    }

    BackHandler(enabled = nowPlayingOpen) { nowPlayingOpen = false }

    val displayed = remember(
        library, sortOrder, searchQuery, onlyLiked, likedIds,
        uiState.playingSongId, uiState.durationMs,
    ) {
        library?.songs
            ?.filter { !onlyLiked || it.id in likedIds }
            // 正在播放的歌用播放器实测时长替换媒体库估算值，保证列表与播放页一致
            ?.map { song ->
                if (song.id == uiState.playingSongId && uiState.durationMs > 0) {
                    song.copy(durationMs = uiState.durationMs)
                } else {
                    song
                }
            }
            ?.let { repository.sort(repository.filter(it, searchQuery), sortOrder) }
            .orEmpty()
    }

    // 当前播放歌曲在曲库中的完整信息（标题/歌手/专辑 id）。播放器侧元数据可能缺失
    // （未被 MediaStore 索引的歌走 id+URI 兜底），UI 展示一律以曲库数据优先。
    val currentSong = uiState.playingSongId?.let { id -> library?.songs?.find { it.id == id } }

    Box(Modifier.fillMaxSize()) {
        SongListScreen(
            library = library,
            displayed = displayed,
            sortOrder = sortOrder,
            searchQuery = searchQuery,
            playingSongId = uiState.playingSongId,
            isPlayingNow = uiState.isPlaying,
            hiddenSongIds = hiddenSongIds,
            hiddenFolders = hiddenFolders,
            hiddenSongTitles = hiddenSongTitles,
            likedIds = likedIds,
            onlyLiked = onlyLiked,
            onToggleOnlyLiked = { onlyLiked = !onlyLiked },
            onToggleLike = { toggleLikeById(it.id) },
            onSongClick = { index ->
                val song = displayed[index]
                if (song.id == uiState.playingSongId) {
                    // 点的就是正在播放的歌：直接展开播放页，不打断播放。
                    nowPlayingOpen = true
                } else {
                    connection.playSongs(displayed, index)
                }
            },
            onSortChange = {
                sortOrder = it
                scope.launch { prefs.setSortOrder(it.ordinal) }
            },
            onSearchChange = { searchQuery = it },
            onRefresh = { refresh() },
            onHideSong = { hideSong(it) },
            onHideFolder = { hideFolder(it) },
            onUnhideSong = { unhideSong(it) },
            onUnhideFolder = { unhideFolder(it) },
        )
        AnimatedVisibility(
            visible = uiState.hasQueue && !nowPlayingOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            MiniPlayer(
                state = uiState,
                currentSong = currentSong,
                onOpen = { nowPlayingOpen = true },
                onPlayPause = connection::playPause,
                onNext = connection::next,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            )
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (uiState.hasQueue && !nowPlayingOpen) 96.dp else 24.dp),
        )
    }
    AnimatedVisibility(
        visible = nowPlayingOpen,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
    ) {
        NowPlayingScreen(
            state = uiState,
            currentSong = currentSong,
            onClose = { nowPlayingOpen = false },
            onPlayPause = connection::playPause,
            onPrevious = connection::previous,
            onNext = connection::next,
            onSeek = connection::seekTo,
            onToggleShuffle = connection::toggleShuffle,
            onCycleRepeat = connection::cycleRepeatMode,
            onSetSleepTimer = { minutes, endOfTrack -> connection.setSleepTimer(minutes, endOfTrack) },
            liked = uiState.playingSongId != null && uiState.playingSongId in likedIds,
            onToggleLike = { uiState.playingSongId?.let { id -> toggleLikeById(id) } },
        )
    }
}

/** 列表加载结果；songs 为空且无搜索条件时展示空曲库提示。 */
data class Library(val songs: List<Song>)
