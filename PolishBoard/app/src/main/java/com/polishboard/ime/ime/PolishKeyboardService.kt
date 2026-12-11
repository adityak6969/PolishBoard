package com.polishboard.ime.ime

import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.polishboard.ime.ai.OfflinePolishEngine
import com.polishboard.ime.ai.PolishResult
import com.polishboard.ime.clipboard.ClipboardHistoryManager
import com.polishboard.ime.data.KeyboardPreferences
import com.polishboard.ime.data.ModelCatalog
import com.polishboard.ime.data.PolishStyle
import com.polishboard.ime.dict.WordDictionary
import com.polishboard.ime.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PolishKeyboardService : InputMethodService() {

    private enum class PanelMode { KEYBOARD, EMOJI, CLIPBOARD, AI_POLISH }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var prefs: KeyboardPreferences
    private lateinit var dictionary: WordDictionary
    private lateinit var clipboardManager: ClipboardHistoryManager

    private lateinit var rootContainer: LinearLayout
    private lateinit var topStrip: LinearLayout
    private lateinit var contentFrame: LinearLayout
    private lateinit var keyboardView: KeyboardLayoutView
    private lateinit var emojiView: EmojiPanelView
    private lateinit var clipboardView: ClipboardPanelView
    private lateinit var aiPolishView: AiPolishPanelView

    private var activePanel = PanelMode.KEYBOARD
    private var polishJob: Job? = null
    private var currentPolishOriginal = ""
    private var currentPolishWasSelection = false
    private var polishReplaceBeforeCursorLength = 0
    private var polishReplaceAfterCursorLength = 0
    private var currentPolishStyle = PolishStyle.NATURAL
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPreferences(this)
        dictionary = WordDictionary(this)
        clipboardManager = ClipboardHistoryManager(this)
        clipboardManager.startListening()
        currentPolishStyle = prefs.defaultPolishStyle
    }

    override fun onCreateInputView(): View {
        rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        topStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            )
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }

        contentFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        keyboardView = KeyboardLayoutView(this, ::handleKeyAction)
        emojiView = EmojiPanelView(
            this,
            prefs,
            onEmojiSelected = { emoji ->
                performHaptic()
                currentInputConnection?.commitText(emoji, 1)
            },
            onClose = { switchPanel(PanelMode.KEYBOARD) }
        )
        clipboardView = ClipboardPanelView(
            this,
            clipboardManager,
            onPaste = { text ->
                performHaptic()
                currentInputConnection?.commitText(text, 1)
                switchPanel(PanelMode.KEYBOARD)
            },
            onClose = { switchPanel(PanelMode.KEYBOARD) }
        )
        aiPolishView = AiPolishPanelView(
            this,
            onStyleSelected = { style ->
                currentPolishStyle = style
                runPolish(currentPolishOriginal, style)
            },
            onSuggestionPicked = { polished ->
                applyPolishedText(polished)
                switchPanel(PanelMode.KEYBOARD)
            },
            onCancel = {
                OfflinePolishEngine.cancel()
                polishJob?.cancel()
                switchPanel(PanelMode.KEYBOARD)
            },
            onClose = {
                OfflinePolishEngine.cancel()
                polishJob?.cancel()
                switchPanel(PanelMode.KEYBOARD)
            }
        )

        rootContainer.addView(topStrip)
        rootContainer.addView(contentFrame)
        refreshThemeAndStrip()
        switchPanel(PanelMode.KEYBOARD)
        return rootContainer
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        currentPolishStyle = prefs.defaultPolishStyle
        keyboardView.resetToQwerty()
        updateAutoShiftState()
        refreshThemeAndStrip()
        switchPanel(PanelMode.KEYBOARD)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int,
        newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (activePanel == PanelMode.KEYBOARD) {
            updateAutoShiftState()
            refreshSuggestionsStrip()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            OfflinePolishEngine.unloadToSaveMemory()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        clipboardManager.stopListening()
        speechRecognizer?.destroy()
        OfflinePolishEngine.unloadToSaveMemory()
        serviceScope.cancel()
    }

    private fun switchPanel(panel: PanelMode) {
        activePanel = panel
        contentFrame.removeAllViews()
        val colors = KeyboardThemeColors.resolve(this, prefs.themeMode)
        when (panel) {
            PanelMode.KEYBOARD -> {
                keyboardView.applyConfig(colors, prefs.keyHeightDp, resolveEnterLabel())
                contentFrame.addView(keyboardView)
                refreshSuggestionsStrip()
            }
            PanelMode.EMOJI -> {
                emojiView.render(colors)
                contentFrame.addView(emojiView)
            }
            PanelMode.CLIPBOARD -> {
                clipboardView.render(colors)
                contentFrame.addView(clipboardView)
            }
            PanelMode.AI_POLISH -> {
                contentFrame.addView(aiPolishView)
            }
        }
    }

    private fun handleKeyAction(action: KeyboardLayoutView.KeyAction) {
        performHaptic()
        val ic = currentInputConnection ?: return

        when (action) {
            is KeyboardLayoutView.KeyAction.Char -> {
                val ch = action.value
                if ((ch == " " || ch == "." || ch == "," || ch == "!" || ch == "?") && prefs.autocorrectEnabled) {
                    applyAutocorrectIfNeeded()
                }
                ic.commitText(ch, 1)
                if (keyboardView.getShiftState() == KeyboardLayoutView.ShiftState.ON) {
                    keyboardView.setShiftState(KeyboardLayoutView.ShiftState.OFF)
                }
                updateAutoShiftState()
                refreshSuggestionsStrip()
            }
            KeyboardLayoutView.KeyAction.Space -> {
                if (prefs.autocorrectEnabled) {
                    applyAutocorrectIfNeeded()
                }
                ic.commitText(" ", 1)
                updateAutoShiftState()
                refreshSuggestionsStrip()
            }
            KeyboardLayoutView.KeyAction.Backspace -> {
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) {
                    ic.commitText("", 1)
                } else {
                    ic.deleteSurroundingText(1, 0)
                }
                updateAutoShiftState()
                refreshSuggestionsStrip()
            }
            KeyboardLayoutView.KeyAction.Enter -> {
                val info = currentInputEditorInfo
                val actionId = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
                val multiLine = (info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
                if (!multiLine && actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.performEditorAction(actionId)
                } else {
                    ic.commitText("\n", 1)
                }
                updateAutoShiftState()
            }
            KeyboardLayoutView.KeyAction.Shift -> Unit
            KeyboardLayoutView.KeyAction.ToggleSymbols -> Unit
            KeyboardLayoutView.KeyAction.ToggleSymbolsMore -> Unit
            KeyboardLayoutView.KeyAction.OpenEmoji -> switchPanel(PanelMode.EMOJI)
            KeyboardLayoutView.KeyAction.SwitchLanguage -> Unit
        }
    }

    private fun currentWordBeforeCursor(): String {
        val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: return ""
        val idx = before.lastIndexOfAny(charArrayOf(' ', '\n', '\t', '.', ',', '!', '?'))
        return if (idx == -1) before else before.substring(idx + 1)
    }

    private fun applyAutocorrectIfNeeded() {
        val word = currentWordBeforeCursor()
        if (word.length < 2) return
        val correction = dictionary.bestAutocorrect(word) ?: return
        val ic = currentInputConnection ?: return
        ic.deleteSurroundingText(word.length, 0)
        val cased = if (word.first().isUpperCase()) {
            correction.replaceFirstChar { it.uppercase() }
        } else {
            correction
        }
        ic.commitText(cased, 1)
    }

    private fun replaceCurrentWordWithSuggestion(suggestion: String) {
        val word = currentWordBeforeCursor()
        val ic = currentInputConnection ?: return
        if (word.isNotEmpty()) {
            ic.deleteSurroundingText(word.length, 0)
        }
        val cased = if (word.isNotEmpty() && word.first().isUpperCase()) {
            suggestion.replaceFirstChar { it.uppercase() }
        } else {
            suggestion
        }
        ic.commitText("$cased ", 1)
        refreshSuggestionsStrip()
    }

    private fun refreshThemeAndStrip() {
        val colors = KeyboardThemeColors.resolve(this, prefs.themeMode)
        rootContainer.setBackgroundColor(colors.background)
        topStrip.setBackgroundColor(colors.stripBg)
        refreshSuggestionsStrip()
    }

    private fun refreshSuggestionsStrip() {
        val colors = KeyboardThemeColors.resolve(this, prefs.themeMode)
        topStrip.removeAllViews()

        val aiBtn = TextView(this).apply {
            text = "✨ AI Polish"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(colors.keyAccentText)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(colors.keyAccentBg)
            }
            setOnClickListener { triggerAiPolish() }
        }
        topStrip.addView(aiBtn)

        val currentWord = currentWordBeforeCursor()
        val suggestions = if (currentWord.isNotEmpty()) {
            dictionary.getSuggestions(currentWord, 3)
        } else {
            emptyList()
        }

        if (suggestions.isNotEmpty()) {
            suggestions.forEach { word ->
                val chip = TextView(this).apply {
                    text = word
                    textSize = 14f
                    gravity = Gravity.CENTER
                    setTextColor(colors.keyText)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                    setOnClickListener { replaceCurrentWordWithSuggestion(word) }
                }
                topStrip.addView(chip)
            }
        } else {
            val spacer = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            }
            topStrip.addView(spacer)

            topStrip.addView(makeToolbarIcon("📋", colors) {
                if (isPasswordField()) {
                    Toast.makeText(this, "Clipboard disabled in password fields", Toast.LENGTH_SHORT).show()
                } else {
                    switchPanel(if (activePanel == PanelMode.CLIPBOARD) PanelMode.KEYBOARD else PanelMode.CLIPBOARD)
                }
            })
            topStrip.addView(makeToolbarIcon(if (isListening) "🔴" else "🎤", colors) {
                toggleVoiceTyping()
            })
            topStrip.addView(makeToolbarIcon("⚙️", colors) {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            })
        }
    }

    private fun makeToolbarIcon(label: String, colors: KeyboardThemeColors, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(colors.keyText)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { onClick() }
        }
    }

    private fun triggerAiPolish() {
        if (isPasswordField()) {
            Toast.makeText(this, "AI Polish is disabled in password fields.", Toast.LENGTH_SHORT).show()
            return
        }

        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)?.toString()?.trim()
        if (!selected.isNullOrEmpty()) {
            currentPolishOriginal = selected
            currentPolishWasSelection = true
            polishReplaceBeforeCursorLength = 0
            polishReplaceAfterCursorLength = 0
        } else {
            val sentence = currentSentenceForPolishing() ?: run {
                Toast.makeText(this, "Type a sentence first to polish.", Toast.LENGTH_SHORT).show()
                return
            }
            currentPolishOriginal = sentence.text
            currentPolishWasSelection = false
            polishReplaceBeforeCursorLength = sentence.beforeCursorLength
            polishReplaceAfterCursorLength = sentence.afterCursorLength
        }
        switchPanel(PanelMode.AI_POLISH)
        runPolish(currentPolishOriginal, currentPolishStyle)
    }

    private fun currentSentenceForPolishing(): PolishSentenceRange? {
        val ic = currentInputConnection ?: return null
        val before = ic.getTextBeforeCursor(512, 0)?.toString() ?: return null
        val after = ic.getTextAfterCursor(512, 0)?.toString() ?: return null
        return findPolishSentenceRange(before, after)
    }

    private fun runPolish(text: String, style: PolishStyle) {
        polishJob?.cancel()
        val colors = KeyboardThemeColors.resolve(this, prefs.themeMode)
        aiPolishView.showLoading(colors, text, style)

        val modelSpec = ModelCatalog.getById(prefs.activeModelId)
        polishJob = serviceScope.launch {
            when (val result = OfflinePolishEngine.polishText(this@PolishKeyboardService, text, style, modelSpec)) {
                is PolishResult.Success -> aiPolishView.showSuggestions(colors, text, style, result.suggestions)
                is PolishResult.Failure -> aiPolishView.showError(colors, result.reason, style)
            }
        }
    }

    private fun applyPolishedText(polished: String) {
        val ic = currentInputConnection ?: return
        if (currentPolishWasSelection) {
            ic.commitText(polished, 1)
        } else {
            ic.deleteSurroundingText(polishReplaceBeforeCursorLength, polishReplaceAfterCursorLength)
            ic.commitText(polished, 1)
        }
    }

    private fun toggleVoiceTyping() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Offline speech recognition not available on this device.", Toast.LENGTH_SHORT).show()
            return
        }
        if (isListening) {
            speechRecognizer?.stopListening()
            isListening = false
            refreshSuggestionsStrip()
            return
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        isListening = false
                        refreshSuggestionsStrip()
                    }
                    override fun onError(error: Int) {
                        isListening = false
                        refreshSuggestionsStrip()
                        Toast.makeText(this@PolishKeyboardService, "Voice input unavailable (check mic permission or offline language pack).", Toast.LENGTH_SHORT).show()
                    }
                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            currentInputConnection?.commitText("$text ", 1)
                        }
                        refreshSuggestionsStrip()
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        isListening = true
        refreshSuggestionsStrip()
        speechRecognizer?.startListening(intent)
    }

    private fun updateAutoShiftState() {
        if (!prefs.autoCapsEnabled || keyboardView.getShiftState() == KeyboardLayoutView.ShiftState.CAPS_LOCK) return
        val ic = currentInputConnection ?: return
        val capsMode = ic.getCursorCapsMode(currentInputEditorInfo?.inputType ?: 0)
        keyboardView.setShiftState(
            if (capsMode != 0) KeyboardLayoutView.ShiftState.ON else KeyboardLayoutView.ShiftState.OFF
        )
    }

    private fun resolveEnterLabel(): String {
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
        return when (action) {
            EditorInfo.IME_ACTION_SEND -> "Send"
            EditorInfo.IME_ACTION_SEARCH -> "Search"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            EditorInfo.IME_ACTION_GO -> "Go"
            else -> "↵"
        }
    }

    private fun isPasswordField(): Boolean {
        val variation = (currentInputEditorInfo?.inputType ?: 0) and InputType.TYPE_MASK_VARIATION
        return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
    }

    private fun performHaptic() {
        if (!prefs.vibrateOnKey) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(14, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(14, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
