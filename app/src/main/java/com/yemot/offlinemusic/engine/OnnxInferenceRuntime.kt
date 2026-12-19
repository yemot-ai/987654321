package com.yemot.offlinemusic.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.Closeable
import java.nio.FloatBuffer

/**
 * Layer 5: ONNX Runtime Mobile wrapper.
 * Supports XNNPACK / NNAPI hardware acceleration, adaptive threading, and strict memory release.
 */
class OnnxInferenceRuntime(
    modelPath: String,
    numThreads: Int = 2,
    useNnapi: Boolean = false
) : Closeable {

    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(numThreads.coerceIn(1, 4))
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            if (useNnapi) {
                runCatching { addNnapi() }
            }
        }
        session = env.createSession(modelPath, opts)
    }

    fun getInputNames(): Set<String> = session.inputNames

    /**
     * Runs encoder / CTC inference on [1, 80, frames] log-mel tensor.
     * Returns raw logits or hidden states for the Decoder layer.
     */
    fun runLogMelInference(logMel: FloatArray, numFrames: Int): Pair<FloatArray, LongArray> {
        val inputName = session.inputNames.firstOrNull()
            ?: throw IllegalStateException("למודל ה-ONNX אין שכבת קלט תקינה")

        val shape = longArrayOf(1L, 80L, numFrames.toLong())
        val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(logMel), shape)
        tensor.use {
            session.run(mapOf(inputName to it)).use { result ->
                val outTensor = result[0] as? OnnxTensor
                    ?: throw IllegalStateException("פלט המודל אינו טנזור מספרי")
                val outShape = outTensor.info.shape
                val fb = outTensor.floatBuffer
                val data = FloatArray(fb.remaining())
                fb.get(data)
                return data to outShape
            }
        }
    }

    override fun close() {
        runCatching { session.close() }
    }
}
