package com.polishboard.ime.ai

import android.content.Context
import com.polishboard.ime.data.AiModelSpec
import com.polishboard.ime.data.ModelCatalog
import com.polishboard.ime.data.PolishStyle
import com.polishboard.ime.data.PromptFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed class PolishResult {
    data class Success(val suggestions: List<String>) : PolishResult()
    data class Failure(val reason: String) : PolishResult()
}

object OfflinePolishEngine {
    private val mutex = Mutex()
    private var loadedModelId: String? = null

    suspend fun polishText(
        context: Context,
        text: String,
        style: PolishStyle,
        modelSpec: AiModelSpec
    ): PolishResult = withContext(Dispatchers.IO) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return@withContext PolishResult.Failure("Type or select some text first.")
        }

        val modelFile = ModelCatalog.getModelFile(context, modelSpec)
        if (!ModelCatalog.isModelDownloaded(context, modelSpec)) {
            return@withContext PolishResult.Failure("Offline AI model not downloaded. Open PolishBoard AI app to download it once.")
        }

        mutex.withLock {
            if (!NativeLlamaBridge.nativeIsModelLoaded() || loadedModelId != modelSpec.id) {
                val ok = NativeLlamaBridge.nativeLoadModel(modelFile.absolutePath, nThreads = 4, nCtx = 1024)
                if (!ok) {
                    return@withContext PolishResult.Failure("Failed to load offline AI model into memory.")
                }
                loadedModelId = modelSpec.id
            }

            val prompt = buildPrompt(cleaned, style, modelSpec.promptFormat)
            val raw = NativeLlamaBridge.nativeGenerate(prompt, maxTokens = 220, temperature = 0.35f)
            if (raw.startsWith("ERROR:")) {
                return@withContext PolishResult.Failure(raw)
            }

            val parsed = parseSuggestions(raw, cleaned)
            if (parsed.isEmpty()) {
                PolishResult.Failure("Could not generate a rewrite. Try again.")
            } else {
                PolishResult.Success(parsed)
            }
        }
    }

    fun cancel() {
        NativeLlamaBridge.nativeCancelGeneration()
    }

    fun unloadToSaveMemory() {
        if (NativeLlamaBridge.nativeIsModelLoaded()) {
            NativeLlamaBridge.nativeUnloadModel()
            loadedModelId = null
        }
    }

    private fun buildPrompt(text: String, style: PolishStyle, format: PromptFormat): String {
        val instruction = when (style) {
            PolishStyle.BASIC ->
                "Fix all English grammar, spelling, and punctuation errors while keeping the original words and meaning as close as possible. Provide 3 alternative versions."
            PolishStyle.NATURAL ->
                "Rewrite the following text into fluent, natural, everyday English while preserving the exact meaning. Provide 3 alternative versions."
            PolishStyle.PROFESSIONAL ->
                "Rewrite the following text into clear, polite, professional workplace English suitable for emails, recruiters, and colleagues, preserving the exact meaning. Provide 3 alternative versions."
        }

        val userBlock = """
$instruction
Output ONLY 3 numbered lines (1., 2., 3.) with no extra commentary or quotes.

Input: $text
""".trimIndent()

        return when (format) {
            PromptFormat.CHATML ->
                "<|im_start|>system\nYou are an expert English writing assistant. Output only the 3 rewritten options.<|im_end|>\n<|im_start|>user\n$userBlock<|im_end|>\n<|im_start|>assistant\n1."
            PromptFormat.GEMMA ->
                "<bos><start_of_turn>user\n$userBlock<end_of_turn>\n<start_of_turn>model\n1."
        }
    }

    private fun parseSuggestions(raw: String, original: String): List<String> {
        val full = "1.$raw"
            .replace("<|im_end|>", "")
            .replace("<end_of_turn>", "")
            .trim()

        val lines = full.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val match = Regex("^([1-3])[.)\\]]\\s*(.+)$").find(line)
                match?.groupValues?.get(2)?.trim()?.trim('"')
            }
            .filter { it.isNotBlank() && !it.equals(original, ignoreCase = false) }
            .distinct()

        return if (lines.isNotEmpty()) lines.take(3) else listOf(full.removePrefix("1.").trim())
    }
}
