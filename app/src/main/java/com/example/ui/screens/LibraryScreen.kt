package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audio.PlayerState
import com.example.localization.LocalKovaraStrings
import com.example.model.DownloadState
import com.example.model.Playlist
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.TrackRow
import com.example.ui.components.formatBytes

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    playlists: List<Playlist>,
    playerState: PlayerState,
    downloadStates: Map<String, DownloadState>,
    favoriteIds: Set<String>,
    storageBytes: Long,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearAllDownloads: () -> Unit,
    onImportAudioUri: (Uri) -> Unit,
    onRemoveImportedTrack: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalKovaraStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportAudioUri(uri)
        }
    }

    val downloadedTracks = remember(tracks, downloadStates) {
        tracks.filter { downloadStates[it.id] is DownloadState.Downloaded }
    }
    val favoriteTracks = remember(tracks, favoriteIds) {
        tracks.filter { it.id in favoriteIds }
    }
    val importedTracks = remember(tracks) {
        tracks.filter { it.source == TrackSource.LOCAL_IMPORTED }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.navLibrary,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            FilledTonalButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.testTag("import_audio_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.AudioFile,
                    contentDescription = strings.importAudio,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.importAudio)
            }
        }

        val tabs = listOf(
            strings.tabDownloads,
            strings.tabFavorites,
            strings.tabPlaylists,
            strings.tabImported
        )

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) },
                    modifier = Modifier.testTag("library_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${strings.storageUsed}: ${formatBytes(storageBytes)}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${downloadedTracks.size} ${strings.tracksCountSuffix}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (downloadedTracks.isNotEmpty()) {
                                    TextButton(
                                        onClick = onClearAllDownloads,
                                        modifier = Modifier.testTag("library_clear_downloads_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteSweep,
                                            contentDescription = strings.clearDownloads,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.clearDownloads)
                                    }
                                }
                            }
                        }
                    }

                    if (downloadedTracks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.DownloadDone,
                                title = strings.emptyDownloadsTitle,
                                body = strings.emptyDownloadsBody
                            )
                        }
                    } else {
                        items(downloadedTracks, key = { it.id }) { track ->
                            TrackRow(
                                track = track,
                                isCurrentTrack = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                downloadState = downloadStates[track.id] ?: DownloadState.NotDownloaded,
                                onPlayClick = { onPlayTrack(track, downloadedTracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onDeleteDownloadClick = { onDeleteDownload(track.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (favoriteTracks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.FavoriteBorder,
                                title = strings.emptyFavoritesTitle,
                                body = strings.emptyFavoritesBody
                            )
                        }
                    } else {
                        items(favoriteTracks, key = { it.id }) { track ->
                            TrackRow(
                                track = track,
                                isCurrentTrack = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying,
                                isFavorite = true,
                                downloadState = downloadStates[track.id] ?: DownloadState.NotDownloaded,
                                onPlayClick = { onPlayTrack(track, favoriteTracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onDownloadClick = { onDownloadTrack(track) },
                                onDeleteDownloadClick = { onDeleteDownload(track.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showCreatePlaylistDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_playlist_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = strings.createPlaylist)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.createPlaylist)
                        }
                    }

                    items(playlists, key = { it.id }) { playlist ->
                        Surface(
                            onClick = { onOpenPlaylist(playlist) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("library_playlist_${playlist.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QueueMusic,
                                    contentDescription = playlist.title,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.title,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${playlist.trackIds.size} ${strings.tracksCountSuffix}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (playlist.isCustom) {
                                    IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteSweep,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (importedTracks.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.AudioFile,
                                title = strings.emptyImportedTitle,
                                body = strings.emptyImportedBody
                            )
                        }
                    } else {
                        items(importedTracks, key = { it.id }) { track ->
                            TrackRow(
                                track = track,
                                isCurrentTrack = playerState.currentTrack?.id == track.id,
                                isPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying,
                                isFavorite = track.id in favoriteIds,
                                downloadState = DownloadState.NotDownloaded,
                                onPlayClick = { onPlayTrack(track, importedTracks) },
                                onToggleFavorite = { onToggleFavorite(track.id) },
                                onDownloadClick = {},
                                onDeleteDownloadClick = { onRemoveImportedTrack(track.id) },
                                onAddToPlaylistClick = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text(strings.createPlaylist) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(strings.playlistNameHint) },
                    singleLine = true,
                    modifier = Modifier.testTag("playlist_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreatePlaylist(name)
                        showCreatePlaylistDialog = false
                    },
                    enabled = name.isNotBlank()
                ) {
                    Text(strings.create)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
