package com.polishboard.ime.ime

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import com.polishboard.ime.data.PolishStyle

class AiPolishPanelView(
    context: Context,
    private val onStyleSelected: (PolishStyle) -> Unit,
    private val onSuggestionPicked: (String) -> Unit,
    private val onCancel: () -> Unit,
    private val onClose: () -> Unit
) : LinearLayout(context) {

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260))
    }

    fun showLoading(colors: KeyboardThemeColors, originalText: String, activeStyle: PolishStyle) {
        removeAllViews()
        setBackgroundColor(colors.background)
        addHeader(colors, activeStyle)

        val body = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(20), dp(16), dp(20))
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        body.addView(ProgressBar(context))
        body.addView(TextView(context).apply {
            text = "Polishing offline (${activeStyle.label})..."
            setTextColor(colors.keyText)
            setPadding(0, dp(10), 0, dp(4))
        })
        body.addView(TextView(context).apply {
            text = "\"${originalText.take(80)}${if (originalText.length > 80) "..." else ""}\""
            setTextColor(colors.subText)
            textSize = 12f
        })
        body.addView(TextView(context).apply {
            text = "Cancel"
            setTextColor(colors.keyAccentBg)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setOnClickListener { onCancel() }
        })
        addView(body)
    }

    fun showError(colors: KeyboardThemeColors, message: String, activeStyle: PolishStyle) {
        removeAllViews()
        setBackgroundColor(colors.background)
        addHeader(colors, activeStyle)

        val body = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(20), dp(16), dp(20))
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        body.addView(TextView(context).apply {
            text = message
            setTextColor(colors.keyText)
            gravity = Gravity.CENTER
        })
        addView(body)
    }

    fun showSuggestions(
        colors: KeyboardThemeColors,
        originalText: String,
        activeStyle: PolishStyle,
        suggestions: List<String>
    ) {
        removeAllViews()
        setBackgroundColor(colors.background)
        addHeader(colors, activeStyle)

        val container = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(10))
        }

        container.addView(TextView(context).apply {
            text = "Original: $originalText"
            textSize = 12f
            setTextColor(colors.subText)
            setPadding(dp(4), 0, dp(4), dp(6))
        })

        suggestions.forEach { candidate ->
            val card = LinearLayout(context).apply {
                orientation = VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(colors.keyBg)
                }
                layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, dp(4), 0, dp(4))
                }
                setOnClickListener { onSuggestionPicked(candidate) }
            }
            card.addView(TextView(context).apply {
                text = candidate
                textSize = 14f
                setTextColor(colors.keyText)
            })
            card.addView(TextView(context).apply {
                text = "Tap to replace"
                textSize = 11f
                setTextColor(colors.keyAccentBg)
                setPadding(0, dp(4), 0, 0)
            })
            container.addView(card)
        }

        addView(ScrollView(context).apply {
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(container)
        })
    }

    private fun addHeader(colors: KeyboardThemeColors, activeStyle: PolishStyle) {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(colors.stripBg)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        PolishStyle.entries.forEach { style ->
            val selected = style == activeStyle
            val chip = TextView(context).apply {
                text = style.label
                textSize = 13f
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (selected) colors.keyAccentText else colors.keyText)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (selected) colors.keyAccentBg else colors.keyBg)
                }
                layoutParams = LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(dp(3), 0, dp(3), 0)
                }
                setOnClickListener { onStyleSelected(style) }
            }
            row.addView(chip)
        }

        val spacer = LinearLayout(context).apply {
            layoutParams = LayoutParams(0, 1, 1f)
        }
        row.addView(spacer)

        row.addView(TextView(context).apply {
            text = "✕"
            textSize = 16f
            setTextColor(colors.subText)
            setPadding(dp(10), dp(4), dp(8), dp(4))
            setOnClickListener { onClose() }
        })

        addView(row)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
