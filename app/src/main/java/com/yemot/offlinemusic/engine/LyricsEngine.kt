package com.yemot.offlinemusic.engine

import com.yemot.offlinemusic.data.db.LyricLineEntity
import com.yemot.offlinemusic.data.db.SongEntity
import com.yemot.offlinemusic.data.prefs.TranscriptionSpeedMode
import kotlinx.coroutines.flow.StateFlow

data class WordTimestamp(
    val word: String,
    val startMs: Long,
    val endMs: Long,
    val confidence: Float
)

data class TranscriptionRequest(
    val song: SongEntity,
    val languageHint: String = "auto",
    val speedMode: TranscriptionSpeedMode = TranscriptionSpeedMode.BALANCED,
    val forceRetranscribe: Boolean = false,
    val useVocalSeparation: Boolean = false
)

data class EngineProgress(
    val activeSongId: Long? = null,
    val stageName: String = "",
    val percent: Int = 0,
    val estimatedSecondsRemaining: Int = 0,
    val isRunning: Boolean = false,
    val errorMessage: String? = null
)

sealed class TranscriptionOutcome {
    data class Success(
        val lines: List<LyricLineEntity>,
        val detectedLanguage: String,
        val modelUsed: String,
        val avgConfidence: Float,
        val source: String // "sidecar_lrc", "cache", "onnx_engine"
    ) : TranscriptionOutcome()

    data class MissingModel(val message: String) : TranscriptionOutcome()
    data class Failure(val reason: String) : TranscriptionOutcome()
    data object Cancelled : TranscriptionOutcome()
}

interface LyricsEngine {
    val progress: StateFlow<EngineProgress>
    suspend fun transcribe(request: TranscriptionRequest): TranscriptionOutcome
    fun cancelCurrent()
    fun releaseResources()
}
