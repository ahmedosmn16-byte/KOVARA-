package com.example.audio

import com.example.model.AudioQuality
import com.example.model.Track
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.ensureActive

/**
 * Deterministic multi-voice PCM WAV synthesizer that renders full-length musical compositions
 * (2:45 - 4:15+) safely to disk with streaming progress and SHA-256 checksum verification.
 */
object WavAudioSynthesizer {

    private const val TABLE_SIZE = 4096
    private val sineTable = FloatArray(TABLE_SIZE) { i ->
        sin(2.0 * PI * i / TABLE_SIZE).toFloat()
    }

    private fun fastSin(phaseNormalized: Double): Float {
        val wrapped = phaseNormalized - kotlin.math.floor(phaseNormalized)
        val idx = (wrapped * TABLE_SIZE).toInt().coerceIn(0, TABLE_SIZE - 1)
        return sineTable[idx]
    }

    private fun semitoneToFreq(rootHz: Double, semitones: Int): Double {
        return rootHz * 2.0.pow(semitones / 12.0)
    }

    data class SynthesisResult(
        val fileSizeBytes: Long,
        val sha256Checksum: String
    )

    suspend fun synthesizeFullTrackToWav(
        track: Track,
        quality: AudioQuality,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): SynthesisResult {
        val sampleRate = quality.sampleRate
        val durationSec = (track.durationMs / 1000.0).coerceAtLeast(60.0)
        val totalSamples = (sampleRate * durationSec).toLong()
        val dataBytes = totalSamples * 2L // 16-bit mono

        val profile = track.synthesisProfile
        val scale = profile.scaleIntervals.ifEmpty { listOf(0, 3, 7, 10, 12) }
        val beatDurationSec = 60.0 / profile.tempoBpm.coerceIn(50, 160)
        val chordProgression = listOf(0, 3, 2, 4)

        val digest = MessageDigest.getInstance("SHA-256")

        outputFile.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(outputFile), 32 * 1024).use { out ->
            val header = buildWavHeader(sampleRate, dataBytes)
            out.write(header)
            digest.update(header)

            val chunkSamples = 4096
            val byteChunk = ByteArray(chunkSamples * 2)

            var phaseBass = 0.0
            var phasePad1 = 0.0
            var phasePad2 = 0.0
            var phasePad3 = 0.0
            var phaseLead = 0.0
            var phaseShimmer = 0.0

            val invSampleRate = 1.0 / sampleRate
            var sampleIndex = 0L
            var lastReportedPct = -1

            while (sampleIndex < totalSamples) {
                coroutineContext.ensureActive()

                val currentChunk = minOf(chunkSamples.toLong(), totalSamples - sampleIndex).toInt()
                for (i in 0 until currentChunk) {
                    val globalIdx = sampleIndex + i
                    val t = globalIdx * invSampleRate

                    // Smooth song-level fade in (2.5s) and fade out (4.0s)
                    val masterEnv = when {
                        t < 2.5 -> (t / 2.5)
                        t > durationSec - 4.0 -> ((durationSec - t) / 4.0).coerceAtLeast(0.0)
                        else -> 1.0
                    }

                    val beatPos = t / beatDurationSec
                    val beatIndex = beatPos.toInt()
                    val beatFrac = beatPos - beatIndex

                    // 4-bar chord progression (each chord lasts 4 beats)
                    val barIndex = (beatIndex / 4) % chordProgression.size
                    val sectionIndex = (beatIndex / 16) % 4
                    val chordDeg = chordProgression[barIndex]
                    val chordRootSemitone = scale[chordDeg % scale.size]
                    val thirdSemitone = scale[(chordDeg + 2) % scale.size]
                    val fifthSemitone = scale[(chordDeg + 4) % scale.size]

                    // Bass voice (octave below root)
                    val bassFreq = semitoneToFreq(profile.rootHz, chordRootSemitone - 12)
                    val pad1Freq = semitoneToFreq(profile.rootHz, chordRootSemitone)
                    val pad2Freq = semitoneToFreq(profile.rootHz, thirdSemitone)
                    val pad3Freq = semitoneToFreq(profile.rootHz, fifthSemitone)

                    // Arpeggiated melodic lead every half-beat with musical phrasing
                    val arpStep = (beatPos * 2.0).toInt()
                    val arpFrac = (beatPos * 2.0) - arpStep
                    val melodyIdx = (arpStep + sectionIndex * 2 + barIndex) % scale.size
                    val leadOctaveShift = if (sectionIndex == 2) 12 else 0
                    val leadFreq = semitoneToFreq(profile.rootHz, scale[melodyIdx] + 12 + leadOctaveShift)
                    val leadEnv = exp(-arpFrac * 3.8) * (0.55 + 0.45 * sin(t * 0.25))

                    // Advance phases
                    phaseBass += bassFreq * invSampleRate
                    phasePad1 += pad1Freq * invSampleRate
                    phasePad2 += pad2Freq * invSampleRate
                    phasePad3 += pad3Freq * invSampleRate
                    phaseLead += leadFreq * invSampleRate
                    phaseShimmer += (leadFreq * 2.0) * invSampleRate

                    val bassWave = fastSin(phaseBass) * 0.28f + fastSin(phaseBass * 2.0) * 0.06f
                    val padWave = (
                        fastSin(phasePad1) * 0.45f +
                            fastSin(phasePad2) * 0.30f +
                            fastSin(phasePad3) * 0.25f
                        ) * (0.28f * profile.warmth.toFloat())

                    val leadWave = (
                        fastSin(phaseLead) * 0.7f +
                            fastSin(phaseShimmer) * (0.3f * profile.shimmer.toFloat())
                        ) * (0.22f * leadEnv.toFloat())

                    val kickEnv = if (profile.hasPulseBeat && beatIndex % 2 == 0) {
                        exp(-beatFrac * 18.0).toFloat() * 0.22f * fastSin(beatFrac * 6.5)
                    } else {
                        0f
                    }

                    // Gentle breathing modulation across the song so it evolves over minutes
                    val evolution = (0.85 + 0.15 * fastSin(t * 0.04)).toFloat()
                    val mixed = ((bassWave + padWave + leadWave + kickEnv) * evolution * masterEnv.toFloat())
                        .coerceIn(-0.92f, 0.92f)

                    val pcm = (mixed * 32767f).toInt().toShort()
                    val offset = i * 2
                    byteChunk[offset] = (pcm.toInt() and 0xFF).toByte()
                    byteChunk[offset + 1] = ((pcm.toInt() ushr 8) and 0xFF).toByte()
                }

                val bytesToWrite = currentChunk * 2
                out.write(byteChunk, 0, bytesToWrite)
                digest.update(byteChunk, 0, bytesToWrite)

                sampleIndex += currentChunk
                val pct = ((sampleIndex * 100L) / totalSamples).toInt()
                if (pct != lastReportedPct) {
                    lastReportedPct = pct
                    onProgress((sampleIndex.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f))
                }
            }
            out.flush()
        }

        val checksum = digest.digest().joinToString("") { "%02x".format(it) }
        return SynthesisResult(
            fileSizeBytes = outputFile.length(),
            sha256Checksum = checksum
        )
    }

    private fun buildWavHeader(sampleRate: Int, dataBytes: Long): ByteArray {
        val totalDataLen = dataBytes + 36L
        val byteRate = sampleRate * 2L
        val header = ByteArray(44)
        // RIFF
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen.toInt())
        // WAVE
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        // fmt 
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16) // Subchunk1Size (PCM)
        writeShortLE(header, 20, 1) // AudioFormat (1 = PCM)
        writeShortLE(header, 22, 1) // NumChannels (1 = Mono)
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate.toInt())
        writeShortLE(header, 32, 2) // BlockAlign
        writeShortLE(header, 34, 16) // BitsPerSample
        // data
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, dataBytes.toInt())
        return header
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}
