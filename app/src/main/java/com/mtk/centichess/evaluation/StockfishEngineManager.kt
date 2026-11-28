package com.mtk.centichess.evaluation

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.mtk.centichess.classification.EvaluatedLine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.max

enum class EngineType(val id: String, val displayName: String) {
    STOCKFISH_17_LITE("stockfish-17-lite", "Stockfish 17 Lite"),
    STOCKFISH_16_NNUE("stockfish-16-nnue", "Stockfish 16 NNUE"),
    STOCKFISH_16_LITE("stockfish-16-lite", "Stockfish 16 Lite"),
    STOCKFISH_11("stockfish-11", "Stockfish 11");

    companion object {
        fun fromId(id: String?): EngineType =
            entries.firstOrNull { it.id == id } ?: STOCKFISH_17_LITE
    }
}

data class EngineProgress(
    val depth: Int,
    val targetDepth: Int,
    val percent: Int
)

data class EngineEvalResult(
    val lines: List<EvaluatedLine>,
    val engineName: String
)

class StockfishEngineManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private val hostReady = CompletableDeferred<Unit>()
    private val attachMutex = Mutex()
    private val isInitialized = AtomicBoolean(false)

    private class ActiveSearch(
        val slotId: String,
        val fen: String,
        val targetDepth: Int,
        val engineType: EngineType,
        val onProgress: ((EngineProgress) -> Unit)?,
        val messages: MutableList<String> = mutableListOf(),
        var maxDepthSeen: Int = 0,
        var completed: Boolean = false,
        var onComplete: ((List<EvaluatedLine>?, Boolean) -> Unit)
    )

    private val activeSearches = ConcurrentHashMap<String, ActiveSearch>()
    private val slotEngines = ConcurrentHashMap<String, EngineType>()

    @SuppressLint("SetJavaScriptEnabled")
    fun attachWebView(wv: WebView) {
        if (webView === wv && isInitialized.get()) return
        runCatching {
            webView = wv
            wv.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            wv.addJavascriptInterface(JsBridge(), "AndroidEngineBridge")
            wv.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val url = request?.url ?: return super.shouldInterceptRequest(view, request)
                    if (url.host == "appassets.androidplatform.net") {
                        val rawPath = url.path?.removePrefix("/") ?: return null
                        val assetPath = if (rawPath.startsWith("assets/")) rawPath.removePrefix("assets/") else rawPath
                        return openAssetResponse(assetPath)
                    }
                    return super.shouldInterceptRequest(view, request)
                }
            }
            isInitialized.set(true)
            wv.loadUrl("https://appassets.androidplatform.net/assets/engine_host.html")
        }
    }

    private fun openAssetResponse(assetPath: String): WebResourceResponse {
        return try {
            val stream = context.assets.open(assetPath)
            val mimeType = when {
                assetPath.endsWith(".html") -> "text/html"
                assetPath.endsWith(".js") -> "application/javascript"
                assetPath.endsWith(".wasm") -> "application/wasm"
                assetPath.endsWith(".json") -> "application/json"
                else -> "application/octet-stream"
            }
            val headers = mapOf(
                "Cross-Origin-Opener-Policy" to "same-origin",
                "Cross-Origin-Embedder-Policy" to "require-corp",
                "Cross-Origin-Resource-Policy" to "same-origin",
                "Access-Control-Allow-Origin" to "*"
            )
            WebResourceResponse(mimeType, "UTF-8", 200, "OK", headers, stream)
        } catch (_: Exception) {
            WebResourceResponse(
                "text/plain",
                "UTF-8",
                404,
                "Not Found",
                emptyMap(),
                ByteArrayInputStream(ByteArray(0))
            )
        }
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onEngineMessage(rawJson: String) {
            try {
                val json = JSONObject(rawJson)
                val type = json.optString("type")
                val slotId = json.optString("slotId")
                val payload = json.optString("payload")

                when (type) {
                    "hostReady" -> {
                        if (!hostReady.isCompleted) {
                            hostReady.complete(Unit)
                        }
                    }
                    "uci" -> {
                        handleUciLine(slotId, payload)
                    }
                    "error" -> {
                        val search = activeSearches.remove(slotId)
                        if (search != null && !search.completed) {
                            search.completed = true
                            search.onComplete(null, true)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun handleUciLine(slotId: String, line: String) {
        val search = activeSearches[slotId] ?: return
        if (search.completed) return

        synchronized(search.messages) {
            search.messages.add(0, line)
        }

        val depthMatch = DEPTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        if (depthMatch > 0) {
            search.maxDepthSeen = max(depthMatch, search.maxDepthSeen)
            val pct = ((search.maxDepthSeen.toDouble() / search.targetDepth.coerceAtLeast(1)) * 100.0)
                .toInt().coerceIn(0, 100)
            search.onProgress?.invoke(EngineProgress(search.maxDepthSeen, search.targetDepth, pct))
        }

        if (line.startsWith("bestmove") || line.contains("depth 0")) {
            search.completed = true
            activeSearches.remove(slotId)
            val snapshot: List<String> = synchronized(search.messages) { search.messages.toList() }
            val parsed = interpret(snapshot, search.fen, search.targetDepth)
            search.onProgress?.invoke(EngineProgress(search.targetDepth, search.targetDepth, 100))
            search.onComplete(parsed, false)
        }
    }

    private suspend fun ensureHostReady(): Boolean {
        return withTimeoutOrNull(10_000L) {
            hostReady.await()
            true
        } ?: false
    }

    private suspend fun evalJs(script: String) {
        withContext(Dispatchers.Main) {
            webView?.evaluateJavascript(script, null)
        }
    }

    suspend fun evaluate(
        slotId: String,
        fen: String,
        targetDepth: Int,
        preferredEngine: EngineType,
        onProgress: ((EngineProgress) -> Unit)? = null
    ): EngineEvalResult {
        if (!ensureHostReady()) {
            return EngineEvalResult(emptyList(), "Engine Unavailable")
        }

        val fallbackChain = when (preferredEngine) {
            EngineType.STOCKFISH_17_LITE -> listOf(
                EngineType.STOCKFISH_17_LITE,
                EngineType.STOCKFISH_16_LITE,
                EngineType.STOCKFISH_11
            )
            EngineType.STOCKFISH_16_NNUE -> listOf(
                EngineType.STOCKFISH_16_NNUE,
                EngineType.STOCKFISH_16_LITE,
                EngineType.STOCKFISH_11
            )
            EngineType.STOCKFISH_16_LITE -> listOf(
                EngineType.STOCKFISH_16_LITE,
                EngineType.STOCKFISH_11
            )
            EngineType.STOCKFISH_11 -> listOf(EngineType.STOCKFISH_11)
        }

        for (engineCandidate in fallbackChain) {
            val result = evaluateSingleAttempt(slotId, fen, targetDepth, engineCandidate, onProgress)
            if (result != null) {
                return EngineEvalResult(result, engineCandidate.displayName)
            }
        }
        return EngineEvalResult(emptyList(), "Failed Evaluation")
    }

    private suspend fun evaluateSingleAttempt(
        slotId: String,
        fen: String,
        targetDepth: Int,
        engineType: EngineType,
        onProgress: ((EngineProgress) -> Unit)?
    ): List<EvaluatedLine>? {
        val needsNewWorker = attachMutex.withLock {
            val current = slotEngines[slotId]
            if (current != engineType) {
                slotEngines[slotId] = engineType
                true
            } else {
                false
            }
        }

        if (needsNewWorker) {
            evalJs("window.createEngineWorker(${JSONObject.quote(slotId)}, ${JSONObject.quote(engineType.id)});")
        }

        val timeoutMs = (targetDepth.coerceAtLeast(1) * 12_000L).coerceAtMost(90_000L)

        val outcome = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Pair<List<EvaluatedLine>?, Boolean>> { cont ->
                val search = ActiveSearch(
                    slotId = slotId,
                    fen = fen,
                    targetDepth = targetDepth,
                    engineType = engineType,
                    onProgress = onProgress,
                    onComplete = { lines, hadError ->
                        if (cont.isActive) {
                            cont.resume(lines to hadError)
                        }
                    }
                )
                activeSearches[slotId] = search

                cont.invokeOnCancellation {
                    activeSearches.remove(slotId)
                    mainHandler.post {
                        webView?.evaluateJavascript(
                            "window.postUciCommand(${JSONObject.quote(slotId)}, 'stop');",
                            null
                        )
                    }
                }

                mainHandler.post {
                    val wv = webView
                    if (wv == null) {
                        if (cont.isActive) {
                            activeSearches.remove(slotId)
                            cont.resume(null to true)
                        }
                    } else {
                        val posCmd = JSONObject.quote("position fen $fen")
                        val goCmd = JSONObject.quote("go depth $targetDepth")
                        val slotQuoted = JSONObject.quote(slotId)
                        wv.evaluateJavascript(
                            "window.postUciCommand($slotQuoted, $posCmd); window.postUciCommand($slotQuoted, $goCmd);",
                            null
                        )
                    }
                }
            }
        }

        if (outcome == null) {
            activeSearches.remove(slotId)
            slotEngines.remove(slotId)
            evalJs("window.terminateEngineWorker(${JSONObject.quote(slotId)});")
            return null
        }

        val (lines, hadError) = outcome
        if (hadError || lines == null) {
            slotEngines.remove(slotId)
            evalJs("window.terminateEngineWorker(${JSONObject.quote(slotId)});")
            return null
        }
        return lines
    }

    fun abortSlot(slotId: String) {
        val search = activeSearches.remove(slotId)
        if (search != null && !search.completed) {
            search.completed = true
            search.onComplete(emptyList(), false)
        }
        mainHandler.post {
            webView?.evaluateJavascript(
                "window.postUciCommand(${JSONObject.quote(slotId)}, 'stop');",
                null
            )
        }
    }

    fun terminateSlot(slotId: String) {
        abortSlot(slotId)
        slotEngines.remove(slotId)
        mainHandler.post {
            webView?.evaluateJavascript(
                "window.terminateEngineWorker(${JSONObject.quote(slotId)});",
                null
            )
        }
    }

    fun terminateAll() {
        val keys = slotEngines.keys.toList()
        keys.forEach { terminateSlot(it) }
    }

    companion object {
        private val MULTIPV_REGEX = Regex("(?:multipv )(\\d+)")
        private val DEPTH_REGEX = Regex("(?:depth )(\\d+)")
        private val PV_FIRST_REGEX = Regex("(?: pv )(.+?)(?= |$)")
        private val SCORE_REGEX = Regex("(?:(?:cp )|(?:mate ))([\\d-]+)")
        private val PV_ALL_REGEX = Regex(".*\\bpv\\s+(.*)$")

        fun interpret(uciOutputLines: List<String>, fen: String, targetDepth: Int): List<EvaluatedLine> {
            val lines = mutableListOf<EvaluatedLine>()
            val isBlackTurn = fen.contains(" b ")

            // Pass 1: exact targetDepth (matching Engine.js); Pass 2: highest depth seen if search exited early
            val infoLines = uciOutputLines.filter { it.startsWith("info depth") }
            val desiredDepth = infoLines.firstOrNull { line ->
                val d = DEPTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
                d == targetDepth && line.contains(" pv ")
            }?.let { targetDepth } ?: infoLines.mapNotNull { line ->
                if (!line.contains(" pv ")) null
                else DEPTH_REGEX.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }.maxOrNull() ?: return emptyList()

            for (output in infoLines) {
                if (output.contains("upperbound") || output.contains("lowerbound")) continue
                val id = MULTIPV_REGEX.find(output)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
                val depth = DEPTH_REGEX.find(output)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
                val firstMove = PV_FIRST_REGEX.find(output)?.groupValues?.getOrNull(1) ?: continue

                if (depth != desiredDepth || lines.any { it.id == id }) continue

                val negamaxScore = SCORE_REGEX.find(output)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val score = if (isBlackTurn) -negamaxScore else negamaxScore
                val type = if (output.contains(" cp ")) "cp" else "mate"
                val pvRaw = PV_ALL_REGEX.find(output)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val pv = if (pvRaw.isEmpty()) listOf(firstMove) else pvRaw.split(" ").filter { it.isNotBlank() }

                lines.add(
                    EvaluatedLine(
                        id = id,
                        uciMove = firstMove,
                        depth = depth,
                        score = score,
                        type = type,
                        pv = pv
                    )
                )
            }
            return lines.sortedBy { it.id }
        }
    }
}
