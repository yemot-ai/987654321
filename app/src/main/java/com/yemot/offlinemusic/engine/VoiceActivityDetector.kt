package com.yemot.offlinemusic.engine

data class VocalRegion(
    val startSample: Int,
    val endSample: Int,
    val startOffsetMs: Long,
    val endOffsetMs: Long
)

/**
 * Layer 3: Voice Activity Detection (VAD).
 * Skips pure silence and low-vocal instrumental sections to prevent ASR hallucinations.
 */
object VoiceActivityDetector {
    private const val FRAME_MS = 20
    private const val FRAME_SAMPLES = 320 // 20ms @ 16kHz

    fun detectVocalRegions(
        pcm16k: FloatArray,
        chunkStartMs: Long,
        energyThreshold: Float = 0.025f,
        minRegionMs: Long = 400L,
        mergeGapMs: Long = 500L
    ): List<VocalRegion> {
        val energies = NativeFeatureExtractor.computeFrameRms(pcm16k, FRAME_SAMPLES)
        if (energies.isEmpty()) return emptyList()

        val rawRegions = mutableListOf<Pair<Int, Int>>()
        var inSpeech = false
        var startFrame = 0

        for (i in energies.indices) {
            val active = energies[i] >= energyThreshold
            if (active && !inSpeech) {
                inSpeech = true
                startFrame = i
            } else if (!active && inSpeech) {
                inSpeech = false
                rawRegions.add(startFrame to i)
            }
        }
        if (inSpeech) {
            rawRegions.add(startFrame to energies.size)
        }

        val merged = mutableListOf<Pair<Int, Int>>()
        val maxGapFrames = (mergeGapMs / FRAME_MS).toInt()
        for (reg in rawRegions) {
            if (merged.isEmpty()) {
                merged.add(reg)
            } else {
                val last = merged.last()
                if (reg.first - last.second <= maxGapFrames) {
                    merged[merged.lastIndex] = last.first to reg.second
                } else {
                    merged.add(reg)
                }
            }
        }

        val minFrames = (minRegionMs / FRAME_MS).toInt()
        return merged.filter { (s, e) -> (e - s) >= minFrames }.map { (s, e) ->
            val startSample = (s * FRAME_SAMPLES).coerceIn(0, pcm16k.size)
            val endSample = (e * FRAME_SAMPLES).coerceIn(startSample, pcm16k.size)
            VocalRegion(
                startSample = startSample,
                endSample = endSample,
                startOffsetMs = chunkStartMs + s.toLong() * FRAME_MS,
                endOffsetMs = chunkStartMs + e.toLong() * FRAME_MS
            )
        }
    }
}
