package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.DownloadEngine
import com.example.audio.KovaraAudioPlayer
import com.example.audio.PlayerState
import com.example.data.local.AccentTheme
import com.example.data.local.CustomPlaylistEntity
import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.KovaraDatabase
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.model.AudioQuality
import com.example.model.CatalogSeed
import com.example.model.DownloadState
import com.example.model.Playlist
import com.example.model.Track
import com.example.model.TrackSource
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data object ImportSuccess : UiEvent
    data object ImportFailed : UiEvent
    data object DownloadsCleared : UiEvent
}

class KovaraViewModel(application: Application) : AndroidViewModel(application) {

    private val database = KovaraDatabase.getInstance(application)
    private val dao = database.kovaraDao()
    private val preferencesRepo = PreferencesRepository(application)
    private val downloadEngine = DownloadEngine(application, dao)

    private val audioPlayer = KovaraAudioPlayer(
        context = application,
        downloadEngine = downloadEngine,
        onTrackCompletedAdFree = {
            viewModelScope.launch {
                if (preferences.value.adBlockerEnabled) {
                    preferencesRepo.incrementBlockedAds(1)
                }
            }
        }
    )

    val preferences: StateFlow<UserPreferences> = preferencesRepo.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserPreferences()
        )

    val playerState: StateFlow<PlayerState> = audioPlayer.state

    val downloadStates: StateFlow<Map<String, DownloadState>> = downloadEngine.downloadStates
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap()
        )

    val favoriteIds: StateFlow<Set<String>> = dao.observeFavoriteTrackIds()
        .combine(MutableStateFlow(Unit)) { list, _ -> list.toSet() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptySet()
        )

    val allTracks: StateFlow<List<Track>> = dao.observeImportedTracks()
        .combine(MutableStateFlow(CatalogSeed.tracks)) { imported, catalog ->
            val mappedImported = imported.map { entity ->
                Track(
                    id = entity.trackId,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    genre = entity.genre,
                    durationMs = entity.durationMs,
                    coverResId = R.drawable.img_hero_kovara,
                    source = TrackSource.LOCAL_IMPORTED,
                    localFileUri = entity.localFilePath
                )
            }
            mappedImported + catalog
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CatalogSeed.tracks
        )

    val allPlaylists: StateFlow<List<Playlist>> = combine(
        dao.observeCustomPlaylists(),
        dao.observeAllPlaylistTracks()
    ) { customEntities, crossRefs ->
        val customPlaylists = customEntities.map { pl ->
            val ids = crossRefs.filter { it.playlistId == pl.id }.map { it.trackId }
            Playlist(
                id = pl.id,
                title = pl.name,
                subtitle = pl.description,
                coverResId = R.drawable.img_cover_midnight,
                trackIds = ids,
                isCustom = true
            )
        }
        customPlaylists + CatalogSeed.playlists
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CatalogSeed.playlists
    )

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            preferences.collect { prefs ->
                audioPlayer.syncPlaybackConfig(
                    quality = prefs.audioQuality,
                    offlineMode = prefs.offlineModeEnabled
                )
            }
        }
        viewModelScope.launch {
            downloadStates.collect {
                _storageBytes.value = downloadEngine.calculateDownloadedBytes()
            }
        }
    }

    fun playTrack(track: Track, queue: List<Track> = allTracks.value) {
        audioPlayer.playTrack(track, queue)
    }

    fun playPlaylist(playlist: Playlist) {
        val trackMap = allTracks.value.associateBy { it.id }
        val resolved = playlist.trackIds.mapNotNull { trackMap[it] }
        if (resolved.isNotEmpty()) {
            audioPlayer.playTrack(resolved.first(), resolved)
        }
    }

    fun togglePlayPause() = audioPlayer.togglePlayPause()

    fun seekTo(positionMs: Long) = audioPlayer.seekTo(positionMs)

    fun skipNext() = audioPlayer.skipNext(fromCompletion = false)

    fun skipPrevious() = audioPlayer.skipPrevious()

    fun toggleShuffle() = audioPlayer.toggleShuffle()

    fun cycleRepeatMode() = audioPlayer.cycleRepeatMode()

    fun clearPlayerError() = audioPlayer.clearError()

    fun downloadTrack(track: Track) {
        downloadEngine.startDownload(track, preferences.value.audioQuality)
    }

    fun downloadAllCatalog() {
        downloadEngine.startDownloadAll(CatalogSeed.tracks, preferences.value.audioQuality)
    }

    fun cancelDownload(trackId: String) {
        downloadEngine.cancelDownload(trackId)
    }

    fun deleteDownload(trackId: String) {
        viewModelScope.launch {
            downloadEngine.deleteDownload(trackId)
            _storageBytes.value = downloadEngine.calculateDownloadedBytes()
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            downloadEngine.deleteAllDownloads()
            _storageBytes.value = downloadEngine.calculateDownloadedBytes()
            _events.emit(UiEvent.DownloadsCleared)
        }
    }

    fun toggleFavorite(trackId: String) {
        viewModelScope.launch {
            if (trackId in favoriteIds.value) {
                dao.removeFavorite(trackId)
            } else {
                dao.addFavorite(FavoriteTrackEntity(trackId = trackId))
            }
        }
    }

    fun importLocalAudio(uri: Uri) {
        viewModelScope.launch {
            val result = downloadEngine.importLocalAudio(uri)
            if (result.isSuccess) {
                _events.emit(UiEvent.ImportSuccess)
            } else {
                _events.emit(UiEvent.ImportFailed)
            }
        }
    }

    fun removeImportedTrack(trackId: String) {
        viewModelScope.launch {
            downloadEngine.removeImportedTrack(trackId)
        }
    }

    fun createCustomPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            dao.insertCustomPlaylist(
                CustomPlaylistEntity(
                    id = "custom_${UUID.randomUUID().toString().take(8)}",
                    name = trimmed,
                    description = "Custom Playlist"
                )
            )
        }
    }

    fun deleteCustomPlaylist(playlistId: String) {
        viewModelScope.launch {
            dao.deleteCustomPlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            dao.addTrackToPlaylist(PlaylistTrackEntity(playlistId = playlistId, trackId = trackId))
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { preferencesRepo.setLanguageCode(code) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepo.setThemeMode(mode) }
    }

    fun setAccentTheme(accent: AccentTheme) {
        viewModelScope.launch { preferencesRepo.setAccentTheme(accent) }
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setAdBlockerEnabled(enabled)
            if (enabled) {
                preferencesRepo.incrementBlockedAds(2)
            }
        }
    }

    fun setOfflineModeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setOfflineModeEnabled(enabled) }
    }

    fun setAudioQuality(quality: AudioQuality) {
        viewModelScope.launch { preferencesRepo.setAudioQuality(quality) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setGaplessPlayback(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }
}
