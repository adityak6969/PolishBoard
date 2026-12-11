package com.polishboard.ime.clipboard

import android.content.ClipboardManager
import android.content.Context

class ClipboardHistoryManager(context: Context) {
    private val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val items = ArrayDeque<String>()
    private val maxItems = 20

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        val clip = cm.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0).text?.toString()?.trim()
            if (!text.isNullOrEmpty() && text.length <= 2000) {
                addClip(text)
            }
        }
    }

    fun startListening() {
        cm.addPrimaryClipChangedListener(listener)
        val current = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
        if (!current.isNullOrEmpty()) addClip(current)
    }

    fun stopListening() {
        cm.removePrimaryClipChangedListener(listener)
    }

    fun addClip(text: String) {
        items.remove(text)
        items.addFirst(text)
        while (items.size > maxItems) {
            items.removeLast()
        }
    }

    fun getHistory(): List<String> = items.toList()

    fun clear() {
        items.clear()
    }
}
