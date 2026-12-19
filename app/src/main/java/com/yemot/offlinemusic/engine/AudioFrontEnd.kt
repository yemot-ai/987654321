package com.yemot.offlinemusic.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class AudioChunk(
    val startMs: Long,
    val samples16kMono: FloatArray
)

/**
 * Layer 1: Audio Front-End.
 * Decodes MP3, AAC, M4A, FLAC, OGG, WAV, OPUS via MediaExtractor + MediaCodec in chunks,
 * converts to 16kHz Mono Float PCM, and normalizes loudness without loading the full song into RAM.
 */
class AudioFrontEnd(private val context: Context) {

    companion object {
        const val TARGET_SAMPLE_RATE = 16000
        const val CHUNK_SECONDS = 30
        const val CHUNK_SAMPLES = TARGET_SAMPLE_RATE * CHUNK_SECONDS
    }

    fun decodeInChunks(
        uri: Uri,
        isCancelled: () -> Boolean,
        onChunk: (AudioChunk, Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                throw IllegalStateException("לא נמצא ערוץ אודיו תקין בקובץ")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION)
            } else 1L

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            val accumulator = FloatArray(CHUNK_SAMPLES)
            var accPos = 0
            var totalOutSamples = 0L

            while (!outputDone && !isCancelled()) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                if (outIndex >= 0) {
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val rawCount = shortBuf.remaining()
                        val rawShorts = ShortArray(rawCount)
                        shortBuf.get(rawShorts)

                        val mono = downmixAndResampleTo16k(rawShorts, srcChannels, srcSampleRate)
                        var idx = 0
                        while (idx < mono.size) {
                            val toCopy = minOf(mono.size - idx, CHUNK_SAMPLES - accPos)
                            System.arraycopy(mono, idx, accumulator, accPos, toCopy)
                            accPos += toCopy
                            idx += toCopy
                            if (accPos == CHUNK_SAMPLES) {
                                val startMs = (totalOutSamples * 1000L) / TARGET_SAMPLE_RATE
                                val normalized = normalizeRms(accumulator.copyOf())
                                val progress = (bufferInfo.presentationTimeUs.toFloat() / max(durationUs, 1L)).coerceIn(0f, 1f)
                                onChunk(AudioChunk(startMs, normalized), progress)
                                totalOutSamples += CHUNK_SAMPLES
                                accPos = 0
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            if (accPos > TARGET_SAMPLE_RATE / 2 && !isCancelled()) {
                val startMs = (totalOutSamples * 1000L) / TARGET_SAMPLE_RATE
                val tail = normalizeRms(accumulator.copyOf(accPos))
                onChunk(AudioChunk(startMs, tail), 1.0f)
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun downmixAndResampleTo16k(
        pcm16: ShortArray,
        channels: Int,
        srcRate: Int
    ): FloatArray {
        val frames = pcm16.size / max(channels, 1)
        val mono = FloatArray(frames)
        for (f in 0 until frames) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += pcm16[f * channels + c] / 32768f
            }
            mono[f] = sum / channels
        }
        if (srcRate == TARGET_SAMPLE_RATE) return mono

        val ratio = srcRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
        val outLen = max(1, (frames / ratio).toInt())
        val resampled = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val i0 = srcPos.toInt().coerceIn(0, frames - 1)
            val i1 = (i0 + 1).coerceIn(0, frames - 1)
            val frac = (srcPos - i0).toFloat()
            resampled[i] = mono[i0] * (1f - frac) + mono[i1] * frac
        }
        return resampled
    }

    private fun normalizeRms(samples: FloatArray, targetRms: Float = 0.12f): FloatArray {
        var sumSq = 0.0
        for (s in samples) sumSq += s * s
        val rms = sqrt(sumSq / max(samples.size, 1)).toFloat()
        if (rms < 1e-5f) return samples
        val gain = (targetRms / rms).coerceIn(0.2f, 5.0f)
        for (i in samples.indices) {
            samples[i] = (samples[i] * gain).coerceIn(-1f, 1f)
        }
        return samples
    }
}
