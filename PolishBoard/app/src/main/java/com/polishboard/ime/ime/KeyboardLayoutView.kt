package com.polishboard.ime.ime

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

class KeyboardLayoutView(
    context: Context,
    private val onKey: (KeyAction) -> Unit
) : LinearLayout(context) {

    sealed class KeyAction {
        data class Char(val value: String) : KeyAction()
        data object Backspace : KeyAction()
        data object Shift : KeyAction()
        data object Enter : KeyAction()
        data object Space : KeyAction()
        data object ToggleSymbols : KeyAction()
        data object ToggleSymbolsMore : KeyAction()
        data object OpenEmoji : KeyAction()
        data object SwitchLanguage : KeyAction()
    }

    enum class Layer { QWERTY, SYMBOLS, SYMBOLS_MORE }
    enum class ShiftState { OFF, ON, CAPS_LOCK }

    private var currentLayer = Layer.QWERTY
    private var shiftState = ShiftState.OFF
    private var keyHeightPx = dp(48)
    private var colors = KeyboardThemeColors.resolve(context, com.polishboard.ime.data.ThemeMode.SYSTEM)
    private var enterLabel = "↵"

    private val handler = Handler(Looper.getMainLooper())
    private var lastShiftTapTime = 0L

    init {
        orientation = VERTICAL
        setPadding(dp(4), dp(6), dp(4), dp(8))
        rebuild()
    }

    fun applyConfig(colors: KeyboardThemeColors, keyHeightDp: Int, enterLabel: String) {
        this.colors = colors
        this.keyHeightPx = dp(keyHeightDp)
        this.enterLabel = enterLabel
        setBackgroundColor(colors.background)
        rebuild()
    }

    fun setShiftState(state: ShiftState) {
        if (this.shiftState != state) {
            this.shiftState = state
            if (currentLayer == Layer.QWERTY) rebuild()
        }
    }

    fun getShiftState(): ShiftState = shiftState

    fun resetToQwerty() {
        if (currentLayer != Layer.QWERTY) {
            currentLayer = Layer.QWERTY
            rebuild()
        }
    }

    private fun rebuild() {
        removeAllViews()
        when (currentLayer) {
            Layer.QWERTY -> buildQwerty()
            Layer.SYMBOLS -> buildSymbols(false)
            Layer.SYMBOLS_MORE -> buildSymbols(true)
        }
    }

    private fun buildQwerty() {
        val upper = shiftState != ShiftState.OFF
        val r1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").map { if (upper) it.uppercase() else it }
        val r2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").map { if (upper) it.uppercase() else it }
        val r3 = listOf("z", "x", "c", "v", "b", "n", "m").map { if (upper) it.uppercase() else it }

        addRow(r1.map { KeyDef(it, 1f) { onKey(KeyAction.Char(it)) } })
        addRow(r2.map { KeyDef(it, 1f) { onKey(KeyAction.Char(it)) } }, horizontalMarginDp = 16)

        val row3 = mutableListOf<KeyDef>()
        val shiftIcon = when (shiftState) {
            ShiftState.OFF -> "⇧"
            ShiftState.ON -> "⬆"
            ShiftState.CAPS_LOCK -> "⇪"
        }
        row3.add(KeyDef(shiftIcon, 1.4f, isSpecial = true, isActive = shiftState != ShiftState.OFF) {
            val now = System.currentTimeMillis()
            shiftState = when {
                shiftState == ShiftState.CAPS_LOCK -> ShiftState.OFF
                shiftState == ShiftState.ON && (now - lastShiftTapTime) < 350 -> ShiftState.CAPS_LOCK
                shiftState == ShiftState.ON -> ShiftState.OFF
                else -> ShiftState.ON
            }
            lastShiftTapTime = now
            onKey(KeyAction.Shift)
            rebuild()
        })
        r3.forEach { ch -> row3.add(KeyDef(ch, 1f) { onKey(KeyAction.Char(ch)) }) }
        row3.add(KeyDef("⌫", 1.4f, isSpecial = true, isRepeatableBackspace = true) { onKey(KeyAction.Backspace) })
        addRow(row3)

        addBottomRow(isSymbols = false)
    }

    private fun buildSymbols(more: Boolean) {
        if (!more) {
            addRow(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { KeyDef(it, 1f) { onKey(KeyAction.Char(it)) } })
            addRow(listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map { KeyDef(it, 1f) { onKey(KeyAction.Char(it)) } })
            val r3 = mutableListOf<KeyDef>()
            r3.add(KeyDef("=/<", 1.4f, isSpecial = true) {
                currentLayer = Layer.SYMBOLS_MORE
                onKey(KeyAction.ToggleSymbolsMore)
                rebuild()
            })
            listOf("*", "\"", "'", ":", ";", "!", "?").forEach { ch ->
                r3.add(KeyDef(ch, 1f) { onKey(KeyAction.Char(ch)) })
            }
            r3.add(KeyDef("⌫", 1.4f, isSpecial = true, isRepeatableBackspace = true) { onKey(KeyAction.Backspace) })
            addRow(r3)
        } else {
            addRow(listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△").map { KeyDef(it, 1f) { onKey(KeyAction.Char(it)) } })
            addRow(listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { KeyDef(it, 1f) { onKey(KeyAction.Char(it)) } })
            val r3 = mutableListOf<KeyDef>()
            r3.add(KeyDef("?123", 1.4f, isSpecial = true) {
                currentLayer = Layer.SYMBOLS
                rebuild()
            })
            listOf("%", "©", "®", "™", "✓", "[", "]").forEach { ch ->
                r3.add(KeyDef(ch, 1f) { onKey(KeyAction.Char(ch)) })
            }
            r3.add(KeyDef("⌫", 1.4f, isSpecial = true, isRepeatableBackspace = true) { onKey(KeyAction.Backspace) })
            addRow(r3)
        }
        addBottomRow(isSymbols = true)
    }

    private fun addBottomRow(isSymbols: Boolean) {
        val bottom = listOf(
            KeyDef(if (isSymbols) "ABC" else "?123", 1.4f, isSpecial = true) {
                currentLayer = if (currentLayer == Layer.QWERTY) Layer.SYMBOLS else Layer.QWERTY
                onKey(KeyAction.ToggleSymbols)
                rebuild()
            },
            KeyDef(",", 0.9f, isSpecial = true) { onKey(KeyAction.Char(",")) },
            KeyDef("☺", 1.0f, isSpecial = true) { onKey(KeyAction.OpenEmoji) },
            KeyDef("English", 4.0f) { onKey(KeyAction.Space) },
            KeyDef(".", 0.9f, isSpecial = true) { onKey(KeyAction.Char(".")) },
            KeyDef(enterLabel, 1.5f, isAccent = true) { onKey(KeyAction.Enter) }
        )
        addRow(bottom)
    }

    private data class KeyDef(
        val label: String,
        val weight: Float,
        val isSpecial: Boolean = false,
        val isAccent: Boolean = false,
        val isActive: Boolean = false,
        val isRepeatableBackspace: Boolean = false,
        val action: () -> Unit
    )

    @SuppressLint("ClickableViewAccessibility")
    private fun addRow(keys: List<KeyDef>, horizontalMarginDp: Int = 0) {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, keyHeightPx).apply {
                setMargins(dp(horizontalMarginDp), dp(3), dp(horizontalMarginDp), dp(3))
            }
        }

        keys.forEach { def ->
            val tv = TextView(context).apply {
                text = def.label
                gravity = Gravity.CENTER
                textSize = if (def.label.length > 2) 13f else 18f
                typeface = if (def.isAccent || def.isSpecial) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (def.isAccent) colors.keyAccentText else colors.keyText)
                val bg = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(
                        when {
                            def.isAccent -> colors.keyAccentBg
                            def.isActive -> colors.keyAccentBg
                            def.isSpecial -> colors.keySpecialBg
                            else -> colors.keyBg
                        }
                    )
                }
                background = bg
                layoutParams = LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, def.weight).apply {
                    setMargins(dp(2), 0, dp(2), 0)
                }
            }

            if (def.isRepeatableBackspace) {
                var repeatRunnable: Runnable? = null
                tv.setOnTouchListener { _, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            def.action()
                            val r = object : Runnable {
                                override fun run() {
                                    def.action()
                                    handler.postDelayed(this, 65)
                                }
                            }
                            repeatRunnable = r
                            handler.postDelayed(r, 380)
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            repeatRunnable?.let { handler.removeCallbacks(it) }
                            true
                        }
                        else -> false
                    }
                }
            } else {
                tv.setOnClickListener { def.action() }
            }
            row.addView(tv)
        }
        addView(row)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
