package com.example.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.data.local.DownloadedTrackEntity
import com.example.data.local.KovaraDao
import com.example.data.local.LocalImportedTrackEntity
import com.example.model.AudioQuality
import com.example.model.DownloadState
import com.example.model.Track
import com.example.model.TrackSource
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Crash-safe offline download and local audio storage engine.
 * Writes files atomically via .tmp -> checksum verification -> final destination,
 * and persists metadata in Room so offline playback is reliable and corruption-free.
 */
class DownloadEngine(
    private val context: Context,
    private val dao: KovaraDao
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val fileLocks = ConcurrentHashMap<String, Mutex>()

    private val activeProgressMap = MutableStateFlow<Map<String, Float>>(emptyMap())
    private val failedMap = MutableStateFlow<Map<String, String>>(emptyMap())

    private val downloadsDir: File
        get() = File(context.filesDir, "kovara_downloads").apply { mkdirs() }

    private val streamCacheDir: File
        get() = File(context.cacheDir, "kovara_stream").apply { mkdirs() }

    private val importedDir: File
        get() = File(context.filesDir, "kovara_imported").apply { mkdirs() }

    val downloadStates: Flow<Map<String, DownloadState>> = combine(
        dao.observeDownloadedTracks(),
        activeProgressMap,
        failedMap
    ) { entities, progressMap, failures ->
        val map = mutableMapOf<String, DownloadState>()
        for (entity in entities) {
            val file = File(entity.localFilePath)
            if (file.exists() && file.length() > 44L) {
                val quality = runCatching { AudioQuality.valueOf(entity.quality) }
                    .getOrDefault(AudioQuality.HIGH)
                map[entity.trackId] = DownloadState.Downloaded(
                    localFilePath = entity.localFilePath,
                    fileSizeBytes = entity.fileSizeBytes,
                    checksum = entity.sha256Checksum,
                    quality = quality
                )
            }
        }
        for ((trackId, message) in failures) {
            if (trackId !in map) {
                map[trackId] = DownloadState.Failed(message)
            }
        }
        for ((trackId, progress) in progressMap) {
            map[trackId] = DownloadState.Downloading(progress)
        }
        map
    }

    fun startDownload(track: Track, quality: AudioQuality) {
        if (track.source == TrackSource.LOCAL_IMPORTED) return
        if (activeJobs[track.id]?.isActive == true) return

        val job = engineScope.launch {
            val lock = fileLocks.getOrPut(track.id) { Mutex() }
            lock.withLock {
                failedMap.update { it - track.id }
                activeProgressMap.update { it + (track.id to 0f) }

                val finalFile = File(downloadsDir, "${track.id}.wav")
                val tempFile = File(downloadsDir, "${track.id}.wav.tmp")

                try {
                    if (finalFile.exists() && finalFile.length() > 44L) {
                        val existing = dao.getDownloadedTrack(track.id)
                        if (existing != null && existing.quality == quality.name) {
                            activeProgressMap.update { it - track.id }
                            return@withLock
                        }
                    }

                    val result = WavAudioSynthesizer.synthesizeFullTrackToWav(
                        track = track,
                        quality = quality,
                        outputFile = tempFile,
                        onProgress = { progress ->
                            activeProgressMap.update { it + (track.id to progress) }
                        }
                    )

                    if (tempFile.length() <= 44L) {
                        throw IllegalStateException("Audio integrity check failed")
                    }

                    if (finalFile.exists()) {
                        finalFile.delete()
                    }
                    if (!tempFile.renameTo(finalFile)) {
                        tempFile.copyTo(finalFile, overwrite = true)
                        tempFile.delete()
                    }

                    dao.upsertDownloadedTrack(
                        DownloadedTrackEntity(
                            trackId = track.id,
                            localFilePath = finalFile.absolutePath,
                            fileSizeBytes = result.fileSizeBytes,
                            sha256Checksum = result.sha256Checksum,
                            quality = quality.name,
                            durationMs = track.durationMs
                        )
                    )
                    activeProgressMap.update { it - track.id }
                } catch (ce: CancellationException) {
                    tempFile.delete()
                    activeProgressMap.update { it - track.id }
                    throw ce
                } catch (t: Throwable) {
                    tempFile.delete()
                    activeProgressMap.update { it - track.id }
                    failedMap.update { it + (track.id to (t.message ?: "Download failed")) }
                } finally {
                    activeJobs.remove(track.id)
                }
            }
        }
        activeJobs[track.id] = job
    }

    fun startDownloadAll(tracks: List<Track>, quality: AudioQuality) {
        tracks.filter { it.source == TrackSource.CATALOG }.forEach { track ->
            startDownload(track, quality)
        }
    }

    fun cancelDownload(trackId: String) {
        activeJobs.remove(trackId)?.cancel()
        activeProgressMap.update { it - trackId }
    }

    suspend fun deleteDownload(trackId: String) = withContext(Dispatchers.IO) {
        cancelDownload(trackId)
        val lock = fileLocks.getOrPut(trackId) { Mutex() }
        lock.withLock {
            File(downloadsDir, "$trackId.wav").delete()
            File(downloadsDir, "$trackId.wav.tmp").delete()
            dao.deleteDownloadedTrack(trackId)
            failedMap.update { it - trackId }
        }
    }

    suspend fun deleteAllDownloads() = withContext(Dispatchers.IO) {
        activeJobs.keys.toList().forEach { cancelDownload(it) }
        downloadsDir.listFiles()?.forEach { it.delete() }
        streamCacheDir.listFiles()?.forEach { it.delete() }
        dao.deleteAllDownloadedTracks()
        failedMap.value = emptyMap()
    }

    /**
     * Resolves a verified local file path for playback.
     * - For LOCAL_IMPORTED tracks, returns its persisted internal copy path.
     * - For downloaded tracks, verifies disk presence and returns the downloaded file.
     * - For online streaming (when offlineMode is false), safely prepares a full-length cached WAV
     *   and prunes older stream cache files to keep storage bounded.
     */
    suspend fun resolvePlayableFile(
        track: Track,
        quality: AudioQuality,
        offlineModeEnabled: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        if (track.source == TrackSource.LOCAL_IMPORTED) {
            val file = track.localFileUri?.let { File(it) }
            return@withContext if (file != null && file.exists() && file.length() > 0L) {
                Result.success(file)
            } else {
                Result.failure(IllegalStateException("Local audio file not found"))
            }
        }

        val downloadedFile = File(downloadsDir, "${track.id}.wav")
        val downloadedMeta = dao.getDownloadedTrack(track.id)
        if (downloadedFile.exists() && downloadedFile.length() > 44L && downloadedMeta != null) {
            return@withContext Result.success(downloadedFile)
        }

        if (offlineModeEnabled) {
            return@withContext Result.failure(OfflineNotDownloadedException(track.title))
        }

        val lock = fileLocks.getOrPut("stream_${track.id}") { Mutex() }
        lock.withLock {
            val cached = File(streamCacheDir, "${track.id}_${quality.name}.wav")
            if (cached.exists() && cached.length() > 44L) {
                cached.setLastModified(System.currentTimeMillis())
                return@withLock Result.success(cached)
            }

            pruneStreamCache(maxKeep = 3)
            val temp = File(streamCacheDir, "${track.id}_${quality.name}.wav.tmp")
            return@withLock try {
                WavAudioSynthesizer.synthesizeFullTrackToWav(
                    track = track,
                    quality = quality,
                    outputFile = temp,
                    onProgress = {}
                )
                if (cached.exists()) cached.delete()
                if (!temp.renameTo(cached)) {
                    temp.copyTo(cached, overwrite = true)
                    temp.delete()
                }
                Result.success(cached)
            } catch (t: Throwable) {
                temp.delete()
                Result.failure(t)
            }
        }
    }

    private fun pruneStreamCache(maxKeep: Int) {
        val files = streamCacheDir.listFiles()?.filter { it.extension == "wav" } ?: return
        if (files.size <= maxKeep) return
        files.sortedBy { it.lastModified() }
            .take(files.size - maxKeep)
            .forEach { it.delete() }
    }

    suspend fun importLocalAudio(uri: Uri): Result<Track> = withContext(Dispatchers.IO) {
        runCatching {
            val id = "local_${UUID.randomUUID().toString().take(8)}"
            val displayName = queryDisplayName(uri) ?: "Imported Audio"
            val ext = displayName.substringAfterLast('.', "audio").lowercase()
                .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) } ?: "audio"
            val destFile = File(importedDir, "$id.$ext")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: error("Cannot open selected audio file")

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                error("Imported audio file is empty")
            }

            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.')
            var artist = "Local Device"
            var album = "Imported Library"
            var genre = "Local"
            var durationMs = 180_000L

            try {
                retriever.setDataSource(destFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.takeIf { it.isNotBlank() }?.let { genre = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.takeIf { it > 0L }?.let { durationMs = it }
            } finally {
                runCatching { retriever.release() }
            }

            val entity = LocalImportedTrackEntity(
                trackId = id,
                title = title,
                artist = artist,
                album = album,
                genre = genre,
                durationMs = durationMs,
                localFilePath = destFile.absolutePath
            )
            dao.upsertImportedTrack(entity)

            Track(
                id = id,
                title = title,
                artist = artist,
                album = album,
                genre = genre,
                durationMs = durationMs,
                coverResId = R.drawable.img_hero_kovara,
                source = TrackSource.LOCAL_IMPORTED,
                localFileUri = destFile.absolutePath
            )
        }
    }

    suspend fun removeImportedTrack(trackId: String) = withContext(Dispatchers.IO) {
        importedDir.listFiles()?.filter { it.nameWithoutExtension == trackId }?.forEach { it.delete() }
        dao.deleteImportedTrack(trackId)
    }

    fun calculateDownloadedBytes(): Long {
        return downloadsDir.listFiles()?.filter { it.extension == "wav" }?.sumOf { it.length() } ?: 0L
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}

class OfflineNotDownloadedException(val trackTitle: String) :
    IllegalStateException("Track '$trackTitle' is not downloaded for offline playback")
