package com.example

import com.example.audio.WavAudioSynthesizer
import com.example.localization.AppLanguage
import com.example.localization.stringsFor
import com.example.model.AudioQuality
import com.example.model.CatalogSeed
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KovaraEngineTest {

    @Test
    fun catalogTracks_areAllFullLength() {
        assertTrue(CatalogSeed.tracks.size >= 12)
        for (track in CatalogSeed.tracks) {
            assertTrue(
                "Track ${track.title} should be full-length (>= 120s), was ${track.durationMs}ms",
                track.durationMs >= 120_000L
            )
            assertTrue(track.isFullLength)
        }
    }

    @Test
    fun localization_allSixteenLanguagesHaveCompleteStrings() {
        assertEquals(16, AppLanguage.entries.size)
        for (lang in AppLanguage.entries) {
            val strings = stringsFor(lang)
            assertEquals("Kovara", strings.appName)
            assertTrue(strings.navHome.isNotBlank())
            assertTrue(strings.navSettings.isNotBlank())
            assertTrue(strings.adShieldActive.isNotBlank())
            assertTrue(strings.offlineModeTitle.isNotBlank())
        }
    }

    @Test
    fun wavSynthesizer_producesValidFullLengthWavWithChecksum() = runTest {
        val track = CatalogSeed.tracks.first()
        val tempFile = File.createTempFile("kovara_test_", ".wav")
        try {
            val result = WavAudioSynthesizer.synthesizeFullTrackToWav(
                track = track,
                quality = AudioQuality.STANDARD,
                outputFile = tempFile,
                onProgress = {}
            )

            val expectedSamples = (AudioQuality.STANDARD.sampleRate * (track.durationMs / 1000.0)).toLong()
            val expectedSize = 44L + expectedSamples * 2L
            assertEquals(expectedSize, result.fileSizeBytes)
            assertEquals(64, result.sha256Checksum.length)

            val headerBytes = tempFile.inputStream().use { input ->
                ByteArray(12).also { input.read(it) }
            }
            assertEquals("RIFF", String(headerBytes, 0, 4))
            assertEquals("WAVE", String(headerBytes, 8, 4))
        } finally {
            tempFile.delete()
        }
    }
}
