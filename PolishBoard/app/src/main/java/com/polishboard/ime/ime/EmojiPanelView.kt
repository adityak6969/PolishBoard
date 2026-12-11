package com.polishboard.ime.ime

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.polishboard.ime.data.KeyboardPreferences

class EmojiPanelView(
    context: Context,
    private val prefs: KeyboardPreferences,
    private val onEmojiSelected: (String) -> Unit,
    private val onClose: () -> Unit
) : LinearLayout(context) {

    private val categories = linkedMapOf(
        "Recent" to emptyList(),
        "Smileys" to listOf("😀","😃","😄","😁","😆","😅","🤣","😂","🙂","😉","😊","😇","🥰","😍","🤩","😘","😋","😛","😜","🤪","🤨","🧐","🤓","😎","🥳","😏","😒","😞","😔","😟","😕","🙁","☹️","😣","😖","😫","😩","🥺","😢","😭","😤","😠","😡","🤯","😳","🥵","🥶","😱","😨","🤗","🤔","🤭","🤫","🤥","😶","😐","😑","😬","🙄","😴","😷","🤒","🤕"),
        "Gestures" to listOf("👍","👎","👌","🤌","🤏","✌️","🤞","🤟","🤘","🤙","👈","👉","👆","👇","☝️","👋","🤚","🖐️","✋","🖖","👏","🙌","👐","🤲","🤝","🙏","✍️","💪","🫶"),
        "Symbols" to listOf("❤️","🧡","💛","💚","💙","💜","🖤","🤍","💔","❣️","💕","💞","💓","💗","💖","💘","💝","🔥","✨","⭐","🌟","💯","✅","❌","⚡","🎉","🎊","🚀","💡","📌","🏆")
    )

    private var activeCategory = "Smileys"
    private val grid = GridLayout(context).apply { columnCount = 7 }

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240))
    }

    fun render(colors: KeyboardThemeColors) {
        removeAllViews()
        setBackgroundColor(colors.background)

        val tabsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40))
        }
        val tabRow = LinearLayout(context).apply { orientation = HORIZONTAL }

        val backBtn = TextView(context).apply {
            text = "ABC"
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(6), dp(14), dp(6))
            setTextColor(colors.keyAccentBg)
            setOnClickListener { onClose() }
        }
        tabRow.addView(backBtn)

        categories.keys.forEach { cat ->
            val tab = TextView(context).apply {
                text = cat
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setTextColor(if (cat == activeCategory) colors.keyAccentBg else colors.subText)
                setOnClickListener {
                    activeCategory = cat
                    render(colors)
                }
            }
            tabRow.addView(tab)
        }
        tabsScroll.addView(tabRow)
        addView(tabsScroll)

        grid.removeAllViews()
        val list = if (activeCategory == "Recent") {
            prefs.recentEmojis.ifEmpty { categories["Smileys"]!! }
        } else {
            categories[activeCategory] ?: emptyList()
        }

        val cellWidth = (resources.displayMetrics.widthPixels - dp(16)) / 7
        list.forEach { emoji ->
            val tv = TextView(context).apply {
                text = emoji
                textSize = 24f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellWidth
                    height = dp(44)
                }
                setOnClickListener {
                    prefs.addRecentEmoji(emoji)
                    onEmojiSelected(emoji)
                }
            }
            grid.addView(tv)
        }

        val scroll = ScrollView(context).apply {
            layoutParams = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(dp(8), dp(4), dp(8), dp(8))
            addView(grid)
        }
        addView(scroll)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
