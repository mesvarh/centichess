package com.mtk.centichess.classification

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

class OpeningBook(private val context: Context) {
    private val loadMutex = Mutex()
    @Volatile
    private var rootTree: JSONObject? = null

    suspend fun ensureLoaded() {
        if (rootTree != null) return
        loadMutex.withLock {
            if (rootTree != null) return@withLock
            withContext(Dispatchers.IO) {
                runCatching {
                    val jsonString = context.assets.open("openings.json")
                        .bufferedReader()
                        .use { it.readText() }
                    rootTree = JSONObject(jsonString)
                }
            }
        }
    }

    fun isInOpeningTheory(moves: List<String>): Boolean {
        if (moves.isEmpty()) return false
        var currentNode = rootTree ?: return false
        for (move in moves) {
            val next = currentNode.optJSONObject(move) ?: return false
            currentNode = next
        }
        return true
    }

    fun findOpeningName(moves: List<String>): String? {
        if (moves.isEmpty()) return null
        var currentNode = rootTree ?: return null
        var lastOpening: String? = null
        for (move in moves) {
            val next = currentNode.optJSONObject(move) ?: break
            currentNode = next
            val meta = currentNode.optJSONObject("_metadata")
            if (meta != null) {
                val eco = meta.optString("eco", "")
                val name = meta.optString("name", "")
                if (name.isNotBlank()) {
                    lastOpening = if (eco.isNotBlank()) "$eco: $name" else name
                }
            }
        }
        return lastOpening
    }
}
