package com.yemot.offlinemusic.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.yemot.offlinemusic.data.db.InstalledModelEntity
import com.yemot.offlinemusic.data.db.ModelDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

interface ModelProvider {
    fun observeModels(): Flow<List<InstalledModelEntity>>
    suspend fun findBestModel(languageHint: String): InstalledModelEntity?
    suspend fun importModelFromUri(
        uri: Uri,
        languageCode: String,
        licenseName: String
    ): Result<InstalledModelEntity>
    suspend fun deleteModel(model: InstalledModelEntity)
    suspend fun scanBundledAssetModels()
}

class LocalModelProvider(
    private val context: Context,
    private val modelDao: ModelDao
) : ModelProvider {

    private val modelsDir: File
        get() = File(context.filesDir, "onnx_models").apply { mkdirs() }

    override fun observeModels(): Flow<List<InstalledModelEntity>> = modelDao.observeInstalledModels()

    override suspend fun findBestModel(languageHint: String): InstalledModelEntity? {
        val all = modelDao.getInstalledModels().filter { File(it.filePath).exists() }
        if (all.isEmpty()) return null
        if (languageHint != "auto") {
            all.firstOrNull { it.languageCode.equals(languageHint, ignoreCase = true) }?.let { return it }
        }
        return all.firstOrNull { it.languageCode == "he" }
            ?: all.firstOrNull { it.languageCode == "multi" }
            ?: all.first()
    }

    override suspend fun importModelFromUri(
        uri: Uri,
        languageCode: String,
        licenseName: String
    ): Result<InstalledModelEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = queryFileName(uri) ?: "model_${System.currentTimeMillis()}.onnx"
            if (!fileName.endsWith(".onnx", ignoreCase = true)) {
                throw IllegalArgumentException("יש לבחור קובץ מודל תקין בסיומת .onnx")
            }

            val destFile = File(modelsDir, "${UUID.randomUUID()}_$fileName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("לא ניתן לפתוח את הקובץ שנבחר")

            if (destFile.length() < 1024L) {
                destFile.delete()
                throw IllegalArgumentException("קובץ המודל קטן מדי או פגום")
            }

            val entity = InstalledModelEntity(
                id = UUID.randomUUID().toString(),
                displayName = fileName.removeSuffix(".onnx"),
                languageCode = languageCode,
                modelType = if (fileName.contains("ctc", ignoreCase = true)) "ctc_onnx" else "whisper_onnx",
                filePath = destFile.absolutePath,
                sizeBytes = destFile.length(),
                licenseName = licenseName
            )
            modelDao.insertModel(entity)
            entity
        }
    }

    override suspend fun deleteModel(model: InstalledModelEntity) = withContext(Dispatchers.IO) {
        runCatching { File(model.filePath).delete() }
        modelDao.deleteModel(model.id)
    }

    override suspend fun scanBundledAssetModels() = withContext(Dispatchers.IO) {
        val assetFiles = runCatching { context.assets.list("models") ?: emptyArray() }.getOrDefault(emptyArray())
        val existing = modelDao.getInstalledModels().map { it.displayName }.toSet()
        for (name in assetFiles) {
            if (name.endsWith(".onnx") && !existing.contains(name.removeSuffix(".onnx"))) {
                val dest = File(modelsDir, name)
                if (!dest.exists()) {
                    context.assets.open("models/$name").use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                modelDao.insertModel(
                    InstalledModelEntity(
                        id = "bundled_$name",
                        displayName = name.removeSuffix(".onnx"),
                        languageCode = if (name.contains("he", true) || name.contains("ivrit", true)) "he" else "multi",
                        modelType = "whisper_onnx",
                        filePath = dest.absolutePath,
                        sizeBytes = dest.length(),
                        licenseName = "Open Source (Bundled)"
                    )
                )
            }
        }
    }

    private fun queryFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }
}
