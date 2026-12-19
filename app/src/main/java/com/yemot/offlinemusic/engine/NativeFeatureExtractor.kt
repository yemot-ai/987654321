package com.yemot.offlinemusic.engine

import kotlin.math.*

/**
 * JNI bridge to C++ NEON log-mel spectrogram extractor (liblyrics_dsp.so),
 * with a pure-Kotlin fallback so the app never crashes on any ABI.
 */
object NativeFeatureExtractor {
    private var nativeLoaded: Boolean = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("lyrics_dsp")
            true
        }.getOrDefault(false)
    }

    private external fun computeLogMelNative(pcmSamples: FloatArray): FloatArray
    private external fun computeFrameEnergyNative(pcmSamples: FloatArray, frameSize: Int): FloatArray

    fun extractLogMel(pcm16k: FloatArray): FloatArray {
        if (pcm16k.size < 400) return FloatArray(0)
        return if (nativeLoaded) {
            runCatching { computeLogMelNative(pcm16k) }
                .getOrElse { computeLogMelFallback(pcm16k) }
        } else {
            computeLogMelFallback(pcm16k)
        }
    }

    fun computeFrameRms(pcm16k: FloatArray, frameSize: Int = 320): FloatArray {
        if (pcm16k.size < frameSize) return FloatArray(0)
        return if (nativeLoaded) {
            runCatching { computeFrameEnergyNative(pcm16k, frameSize) }
                .getOrElse { computeFrameRmsFallback(pcm16k, frameSize) }
        } else {
            computeFrameRmsFallback(pcm16k, frameSize)
        }
    }

    private fun computeFrameRmsFallback(pcm: FloatArray, frameSize: Int): FloatArray {
        val frames = pcm.size / frameSize
        val out = FloatArray(frames)
        for (f in 0 until frames) {
            var sum = 0.0
            val off = f * frameSize
            for (i in 0 until frameSize) {
                val s = pcm[off + i].toDouble()
                sum += s * s
            }
            out[f] = sqrt(sum / frameSize).toFloat()
        }
        return out
    }

    private fun computeLogMelFallback(pcm: FloatArray): FloatArray {
        val nMels = 80
        val hop = 160
        val win = 400
        val numFrames = 1 + (pcm.size - win) / hop
        val out = FloatArray(nMels * numFrames)
        for (f in 0 until numFrames) {
            val off = f * hop
            var energy = 0f
            for (i in 0 until win) {
                val v = pcm[off + i]
                energy += v * v
            }
            val logE = log10(max(energy / win, 1e-10f))
            for (m in 0 until nMels) {
                out[m * numFrames + f] = (logE + 4f) / 4f
            }
        }
        return out
    }
}
