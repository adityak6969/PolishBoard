package com.polishboard.ime.ime

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.polishboard.ime.clipboard.ClipboardHistoryManager

class ClipboardPanelView(
    context: Context,
    private val clipboardManager: ClipboardHistoryManager,
    private val onPaste: (String) -> Unit,
    private val onClose: () -> Unit
) : LinearLayout(context) {

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240))
    }

    fun render(colors: KeyboardThemeColors) {
        removeAllViews()
        setBackgroundColor(colors.background)

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val title = TextView(context).apply {
            text = "Clipboard (In-Memory Only)"
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(colors.keyText)
            layoutParams = LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val clearBtn = TextView(context).apply {
            text = "Clear"
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setTextColor(colors.subText)
            setOnClickListener {
                clipboardManager.clear()
                render(colors)
            }
        }
        val closeBtn = TextView(context).apply {
            text = "Done"
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(4), dp(6), dp(4))
            setTextColor(colors.keyAccentBg)
            setOnClickListener { onClose() }
        }
        header.addView(title)
        header.addView(clearBtn)
        header.addView(closeBtn)
        addView(header)

        val listContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(10), dp(4), dp(10), dp(10))
        }

        val items = clipboardManager.getHistory()
        if (items.isEmpty()) {
            listContainer.addView(TextView(context).apply {
                text = "Copied text will appear here."
                setTextColor(colors.subText)
                setPadding(dp(8), dp(16), dp(8), dp(16))
            })
        } else {
            items.forEach { clip ->
                val card = TextView(context).apply {
                    text = clip
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setTextColor(colors.keyText)
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(colors.keyBg)
                    }
                    layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        setMargins(0, dp(4), 0, dp(4))
                    }
                    setOnClickListener { onPaste(clip) }
                }
                listContainer.addView(card)
            }
        }

        addView(ScrollView(context).apply {
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(listContainer)
        })
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
