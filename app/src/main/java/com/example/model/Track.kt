package com.example.model

import androidx.annotation.DrawableRes

enum class TrackSource {
    CATALOG,
    LOCAL_IMPORTED
}

enum class AudioQuality(val sampleRate: Int, val labelKey: String, val bitrateLabel: String) {
    STANDARD(11025, "Standard", "176 kbps"),
    HIGH(22050, "High", "352 kbps"),
    STUDIO(44100, "Studio", "705 kbps")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class SynthesisProfile(
    val rootHz: Double,
    val scaleIntervals: List<Int>,
    val tempoBpm: Int,
    val warmth: Double,
    val shimmer: Double,
    val hasPulseBeat: Boolean
)

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    @DrawableRes val coverResId: Int,
    val source: TrackSource = TrackSource.CATALOG,
    val localFileUri: String? = null,
    val synthesisProfile: SynthesisProfile = SynthesisProfile(
        rootHz = 220.0,
        scaleIntervals = listOf(0, 3, 5, 7, 10, 12),
        tempoBpm = 92,
        warmth = 0.7,
        shimmer = 0.4,
        hasPulseBeat = true
    )
) {
    val isFullLength: Boolean get() = durationMs >= 60_000L
}

data class Playlist(
    val id: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val coverResId: Int,
    val trackIds: List<String>,
    val isCustom: Boolean = false
)

sealed interface DownloadState {
    data object NotDownloaded : DownloadState
    data class Downloading(val progress: Float) : DownloadState
    data class Downloaded(
        val localFilePath: String,
        val fileSizeBytes: Long,
        val checksum: String,
        val quality: AudioQuality
    ) : DownloadState
    data class Failed(val message: String) : DownloadState
}
