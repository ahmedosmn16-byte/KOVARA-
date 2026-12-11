package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.PlayerError
import com.example.audio.PlayerState
import com.example.localization.AppLanguage
import com.example.localization.LocalKovaraStrings
import com.example.localization.stringsFor
import com.example.model.DownloadState
import com.example.model.Playlist
import com.example.model.Track
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.TrackRow
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.KovaraTheme
import com.example.ui.viewmodel.KovaraViewModel
import com.example.ui.viewmodel.UiEvent

private enum class KovaraTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home),
    SEARCH(Icons.Filled.Search, Icons.Outlined.Search),
    LIBRARY(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    SETTINGS(Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun KovaraApp(
    viewModel: KovaraViewModel = viewModel()
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val tracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.allPlaylists.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()

    val appLanguage = remember(preferences.languageCode) {
        AppLanguage.fromCode(preferences.languageCode)
    }
    val strings = remember(appLanguage) { stringsFor(appLanguage) }
    val layoutDirection = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var currentTab by remember { mutableStateOf(KovaraTab.HOME) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var openedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                UiEvent.ImportSuccess -> snackbarHostState.showSnackbar(strings.importSuccess)
                UiEvent.ImportFailed -> snackbarHostState.showSnackbar(strings.importFailed)
                UiEvent.DownloadsCleared -> snackbarHostState.showSnackbar(strings.clearDownloadsSuccess)
            }
        }
    }

    LaunchedEffect(playerState.error) {
        when (val err = playerState.error) {
            is PlayerError.OfflineUnavailable -> {
                snackbarHostState.showSnackbar("${strings.offlineUnavailableError}: ${err.trackTitle}")
                viewModel.clearPlayerError()
            }
            is PlayerError.PlaybackFailed -> {
                snackbarHostState.showSnackbar(err.reason)
                viewModel.clearPlayerError()
            }
            null -> Unit
        }
    }

    CompositionLocalProvider(
        LocalKovaraStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        KovaraTheme(
            themeMode = preferences.themeMode,
            accentTheme = preferences.accentTheme
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 720.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail && !showNowPlaying) {
                            Column {
                                MiniPlayerBar(
                                    playerState = playerState,
                                    onOpenNowPlaying = { showNowPlaying = true },
                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                    onSkipNext = { viewModel.skipNext() }
                                )
                                NavigationBar {
                                    KovaraTab.entries.forEach { tab ->
                                        val label = when (tab) {
                                            KovaraTab.HOME -> strings.navHome
                                            KovaraTab.SEARCH -> strings.navSearch
                                            KovaraTab.LIBRARY -> strings.navLibrary
                                            KovaraTab.SETTINGS -> strings.navSettings
                                        }
                                        val selected = currentTab == tab && openedPlaylist == null
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                openedPlaylist = null
                                                currentTab = tab
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = label
                                                )
                                            },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail && !showNowPlaying) {
                            NavigationRail {
                                Spacer(modifier = Modifier.height(12.dp))
                                KovaraTab.entries.forEach { tab ->
                                    val label = when (tab) {
                                        KovaraTab.HOME -> strings.navHome
                                        KovaraTab.SEARCH -> strings.navSearch
                                        KovaraTab.LIBRARY -> strings.navLibrary
                                        KovaraTab.SETTINGS -> strings.navSettings
                                    }
                                    val selected = currentTab == tab && openedPlaylist == null
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            openedPlaylist = null
                                            currentTab = tab
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            val activePlaylist = openedPlaylist
                            if (activePlaylist != null) {
                                PlaylistDetailView(
                                    playlist = playlists.firstOrNull { it.id == activePlaylist.id } ?: activePlaylist,
                                    allTracks = tracks,
                                    playerState = playerState,
                                    downloadStates = downloadStates,
                                    favoriteIds = favoriteIds,
                                    onBack = { openedPlaylist = null },
                                    onPlayAll = { viewModel.playPlaylist(activePlaylist) },
                                    onPlayTrack = { track, q -> viewModel.playTrack(track, q) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onDownloadTrack = { viewModel.downloadTrack(it) },
                                    onDeleteDownload = { viewModel.deleteDownload(it) },
                                    onAddToPlaylist = { trackForPlaylistDialog = it }
                                )
                            } else {
                                when (currentTab) {
                                    KovaraTab.HOME -> HomeScreen(
                                        tracks = tracks,
                                        playlists = playlists,
                                        preferences = preferences,
                                        playerState = playerState,
                                        downloadStates = downloadStates,
                                        favoriteIds = favoriteIds,
                                        onPlayTrack = { track, q -> viewModel.playTrack(track, q) },
                                        onOpenPlaylist = { openedPlaylist = it },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onDownloadTrack = { viewModel.downloadTrack(it) },
                                        onDeleteDownload = { viewModel.deleteDownload(it) },
                                        onDownloadAll = { viewModel.downloadAllCatalog() },
                                        onEnableAdShield = { viewModel.setAdBlockerEnabled(true) },
                                        onAddToPlaylist = { trackForPlaylistDialog = it }
                                    )

                                    KovaraTab.SEARCH -> SearchScreen(
                                        tracks = tracks,
                                        playerState = playerState,
                                        downloadStates = downloadStates,
                                        favoriteIds = favoriteIds,
                                        onPlayTrack = { track, q -> viewModel.playTrack(track, q) },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onDownloadTrack = { viewModel.downloadTrack(it) },
                                        onDeleteDownload = { viewModel.deleteDownload(it) },
                                        onAddToPlaylist = { trackForPlaylistDialog = it }
                                    )

                                    KovaraTab.LIBRARY -> LibraryScreen(
                                        tracks = tracks,
                                        playlists = playlists,
                                        playerState = playerState,
                                        downloadStates = downloadStates,
                                        favoriteIds = favoriteIds,
                                        storageBytes = storageBytes,
                                        onPlayTrack = { track, q -> viewModel.playTrack(track, q) },
                                        onOpenPlaylist = { openedPlaylist = it },
                                        onCreatePlaylist = { viewModel.createCustomPlaylist(it) },
                                        onDeletePlaylist = { viewModel.deleteCustomPlaylist(it) },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onDownloadTrack = { viewModel.downloadTrack(it) },
                                        onDeleteDownload = { viewModel.deleteDownload(it) },
                                        onClearAllDownloads = { viewModel.clearAllDownloads() },
                                        onImportAudioUri = { viewModel.importLocalAudio(it) },
                                        onRemoveImportedTrack = { viewModel.removeImportedTrack(it) },
                                        onAddToPlaylist = { trackForPlaylistDialog = it }
                                    )

                                    KovaraTab.SETTINGS -> SettingsScreen(
                                        preferences = preferences,
                                        storageBytes = storageBytes,
                                        onSelectLanguage = { viewModel.setLanguage(it) },
                                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                                        onSelectAccentTheme = { viewModel.setAccentTheme(it) },
                                        onToggleAdBlocker = { viewModel.setAdBlockerEnabled(it) },
                                        onToggleOfflineMode = { viewModel.setOfflineModeEnabled(it) },
                                        onSelectAudioQuality = { viewModel.setAudioQuality(it) },
                                        onToggleGapless = { viewModel.setGaplessPlayback(it) },
                                        onClearDownloads = { viewModel.clearAllDownloads() }
                                    )
                                }
                            }

                            if (useNavigationRail && !showNowPlaying) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                ) {
                                    MiniPlayerBar(
                                        playerState = playerState,
                                        onOpenNowPlaying = { showNowPlaying = true },
                                        onTogglePlayPause = { viewModel.togglePlayPause() },
                                        onSkipNext = { viewModel.skipNext() }
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showNowPlaying && playerState.currentTrack != null,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                ) {
                    val current = playerState.currentTrack
                    if (current != null) {
                        NowPlayingScreen(
                            playerState = playerState,
                            downloadState = downloadStates[current.id] ?: DownloadState.NotDownloaded,
                            isFavorite = current.id in favoriteIds,
                            adBlockerEnabled = preferences.adBlockerEnabled,
                            onDismiss = { showNowPlaying = false },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onSeekTo = { viewModel.seekTo(it) },
                            onSkipNext = { viewModel.skipNext() },
                            onSkipPrevious = { viewModel.skipPrevious() },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onCycleRepeat = { viewModel.cycleRepeatMode() },
                            onToggleFavorite = { viewModel.toggleFavorite(current.id) },
                            onDownloadClick = { viewModel.downloadTrack(current) },
                            onSelectQueueTrack = { viewModel.playTrack(it, playerState.queue) }
                        )
                    }
                }

                val pendingTrack = trackForPlaylistDialog
                if (pendingTrack != null) {
                    AddToPlaylistDialog(
                        track = pendingTrack,
                        customPlaylists = playlists.filter { it.isCustom },
                        onSelectPlaylist = { pl ->
                            viewModel.addTrackToPlaylist(pl.id, pendingTrack.id)
                        },
                        onDismiss = { trackForPlaylistDialog = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistDetailView(
    playlist: Playlist,
    allTracks: List<Track>,
    playerState: PlayerState,
    downloadStates: Map<String, DownloadState>,
    favoriteIds: Set<String>,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalKovaraStrings.current
    val playlistTracks = remember(playlist, allTracks) {
        val map = allTracks.associateBy { it.id }
        playlist.trackIds.mapNotNull { map[it] }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("playlist_detail_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.cancel
                )
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = playlist.coverResId),
                        contentDescription = playlist.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(playlist.title, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = playlist.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onPlayAll,
                            enabled = playlistTracks.isNotEmpty(),
                            modifier = Modifier.testTag("playlist_play_all_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = strings.playAll)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.playAll)
                        }
                    }
                }
            }
        }
        items(playlistTracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                isCurrentTrack = playerState.currentTrack?.id == track.id,
                isPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying,
                isFavorite = track.id in favoriteIds,
                downloadState = downloadStates[track.id] ?: DownloadState.NotDownloaded,
                onPlayClick = { onPlayTrack(track, playlistTracks) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onDownloadClick = { onDownloadTrack(track) },
                onDeleteDownloadClick = { onDeleteDownload(track.id) },
                onAddToPlaylistClick = { onAddToPlaylist(track) }
            )
        }
    }
}
