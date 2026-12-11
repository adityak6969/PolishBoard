package com.polishboard.ime.dict

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.min

class WordDictionary(context: Context) {
    private data class WordEntry(val word: String, val freq: Int)

    private val wordFreq = HashMap<String, Int>(4096)
    private val allWords = ArrayList<WordEntry>(4096)

    init {
        try {
            context.assets.open("en_common_words.txt").use { stream ->
                BufferedReader(InputStreamReader(stream)).useLines { lines ->
                    var rank = 5000
                    lines.forEach { raw ->
                        val w = raw.trim().lowercase()
                        if (w.isNotEmpty() && !w.startsWith("#")) {
                            wordFreq[w] = rank
                            allWords.add(WordEntry(w, rank))
                            if (rank > 1) rank--
                        }
                    }
                }
            }
        } catch (_: Exception) {
            listOf("the", "and", "you", "that", "have", "for", "not", "with", "this", "but")
                .forEachIndexed { i, w ->
                    wordFreq[w] = 100 - i
                    allWords.add(WordEntry(w, 100 - i))
                }
        }
    }

    fun isKnownWord(word: String): Boolean = wordFreq.containsKey(word.lowercase())

    fun getSuggestions(prefix: String, limit: Int = 3): List<String> {
        val q = prefix.lowercase().trim()
        if (q.isEmpty()) return emptyList()

        val prefixMatches = allWords
            .asSequence()
            .filter { it.word.startsWith(q) }
            .sortedByDescending { it.freq }
            .take(limit)
            .map { it.word }
            .toMutableList()

        if (prefixMatches.size < limit && q.length >= 2) {
            val fuzzy = allWords
                .asSequence()
                .filter { kotlin.math.abs(it.word.length - q.length) <= 2 && it.word !in prefixMatches }
                .map { it to editDistance(q, it.word) }
                .filter { it.second <= 2 }
                .sortedWith(compareBy<Pair<WordEntry, Int>> { it.second }.thenByDescending { it.first.freq })
                .take(limit - prefixMatches.size)
                .map { it.first.word }
                .toList()
            prefixMatches.addAll(fuzzy)
        }

        return prefixMatches.distinct().take(limit)
    }

    fun bestAutocorrect(word: String): String? {
        val q = word.lowercase()
        if (q.length < 2 || wordFreq.containsKey(q)) return null
        return allWords
            .asSequence()
            .filter { kotlin.math.abs(it.word.length - q.length) <= 1 }
            .map { it to editDistance(q, it.word) }
            .filter { it.second == 1 }
            .maxByOrNull { it.first.freq }
            ?.first?.word
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = min(min(dp[j] + 1, dp[j - 1] + 1), prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}
