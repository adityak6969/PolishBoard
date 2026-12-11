package com.polishboard.ime.data

import android.content.Context
import java.io.File

enum class PromptFormat { CHATML, GEMMA }

data class AiModelSpec(
    val id: String,
    val displayName: String,
    val fileName: String,
    val downloadUrl: String,
    val approximateSizeMb: Int,
    val promptFormat: PromptFormat,
    val description: String
)

object ModelCatalog {
    val models = listOf(
        AiModelSpec(
            id = "qwen2.5-1.5b-q4",
            displayName = "Qwen 2.5 1.5B Instruct (Q4_K_M)",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            approximateSizeMb = 1120,
            promptFormat = PromptFormat.CHATML,
            description = "Fastest & lightest (~1.12 GB). Recommended for 8 GB RAM devices."
        ),
        AiModelSpec(
            id = "gemma-2-2b-q4",
            displayName = "Gemma 2 2B Instruct (Q4_K_M)",
            fileName = "gemma-2-2b-it-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            approximateSizeMb = 1710,
            promptFormat = PromptFormat.GEMMA,
            description = "Google Gemma 2 2B (~1.71 GB). Richer phrasing, slightly higher RAM use."
        )
    )

    fun getById(id: String): AiModelSpec =
        models.firstOrNull { it.id == id } ?: models.first()

    fun getModelDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "models")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getModelFile(context: Context, spec: AiModelSpec): File =
        File(getModelDir(context), spec.fileName)

    fun isModelDownloaded(context: Context, spec: AiModelSpec): Boolean {
        val file = getModelFile(context, spec)
        return file.exists() && file.length() > 100_000_000L
    }
}
