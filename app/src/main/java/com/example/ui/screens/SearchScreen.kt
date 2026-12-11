package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.PlayerState
import com.example.localization.LocalKovaraStrings
import com.example.model.DownloadState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.ui.components.TrackRow

@Composable
fun SearchScreen(
    tracks: List<Track>,
    playerState: PlayerState,
    downloadStates: Map<String, DownloadState>,
    favoriteIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalKovaraStrings.current
    var query by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<String?>(null) }
    var offlineOnly by remember { mutableStateOf(false) }

    val genres by remember(tracks) {
        derivedStateOf { tracks.map { it.genre }.distinct().sorted() }
    }

    val filteredTracks by remember(tracks, query, selectedGenre, offlineOnly, downloadStates) {
        derivedStateOf {
            tracks.filter { track ->
                val matchesQuery = query.isBlank() ||
                    track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.genre.contains(query, ignoreCase = true)
                val matchesGenre = selectedGenre == null || track.genre == selectedGenre
                val isOfflineReady = track.source == TrackSource.LOCAL_IMPORTED ||
                    downloadStates[track.id] is DownloadState.Downloaded
                val matchesOffline = !offlineOnly || isOfflineReady
                matchesQuery && matchesGenre && matchesOffline
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchPlaceholder) },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = strings.navSearch)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancel)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = offlineOnly,
                    onClick = { offlineOnly = !offlineOnly },
                    label = { Text(strings.filterOfflineOnly) },
                    modifier = Modifier.testTag("filter_offline_chip")
                )
            }
            item {
                FilterChip(
                    selected = selectedGenre == null,
                    onClick = { selectedGenre = null },
                    label = { Text(strings.filterAll) },
                    modifier = Modifier.testTag("filter_all_chip")
                )
            }
            items(genres) { genre ->
                FilterChip(
                    selected = selectedGenre == genre,
                    onClick = { selectedGenre = if (selectedGenre == genre) null else genre },
                    label = { Text(genre) },
                    modifier = Modifier.testTag("filter_genre_$genre")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredTracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicOff,
                    contentDescription = strings.noTracksFound,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                Text(
                    text = strings.noTracksFound,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredTracks, key = { it.id }) { track ->
                    val dlState = downloadStates[track.id] ?: DownloadState.NotDownloaded
                    TrackRow(
                        track = track,
                        isCurrentTrack = playerState.currentTrack?.id == track.id,
                        isPlaying = playerState.currentTrack?.id == track.id && playerState.isPlaying,
                        isFavorite = track.id in favoriteIds,
                        downloadState = dlState,
                        onPlayClick = { onPlayTrack(track, filteredTracks) },
                        onToggleFavorite = { onToggleFavorite(track.id) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onDeleteDownloadClick = { onDeleteDownload(track.id) },
                        onAddToPlaylistClick = { onAddToPlaylist(track) }
                    )
                }
            }
        }
    }
}
