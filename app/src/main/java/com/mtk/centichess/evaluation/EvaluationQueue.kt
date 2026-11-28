package com.mtk.centichess.evaluation

import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedLine
import com.mtk.centichess.classification.EvaluatedMove
import com.mtk.centichess.classification.MoveClassifier
import com.mtk.centichess.classification.OpeningBook
import com.mtk.centichess.data.MoveNode
import com.mtk.centichess.data.MoveTree
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class QueuedEvalCallbackResult(
    val nodeId: String,
    val evaluatedMove: EvaluatedMove,
    val classification: Classification,
    val lines: List<EvaluatedLine>,
    val engineName: String
)

class EvaluationQueue(
    private val engineManager: StockfishEngineManager,
    private val openingBook: OpeningBook?,
    private val scope: CoroutineScope
) {
    private data class QueueItem(
        val node: MoveNode,
        val fen: String,
        val previousFen: String,
        val priority: Int,
        val moveTree: MoveTree,
        val onComplete: (QueuedEvalCallbackResult) -> Unit
    )

    private val queue = mutableListOf<QueueItem>()
    private val processedMoves = ConcurrentHashMap<String, Pair<EvaluatedMove, EvaluatedMove>>()
    private var currentNodeId: String? = null
    private var processorJob: Job? = null

    var engineTypeProvider: () -> EngineType = { EngineType.STOCKFISH_17_LITE }
    var variationDepthProvider: () -> Int = { 14 }
    var onMiniProgressChanged: ((Int?) -> Unit)? = null

    fun clear() {
        synchronized(queue) {
            queue.clear()
        }
        currentNodeId = null
        processorJob?.cancel()
        processorJob = null
        engineManager.abortSlot(VARIATION_SLOT)
        processedMoves.clear()
        onMiniProgressChanged?.invoke(null)
    }

    fun isNodeQueued(nodeId: String): Boolean {
        synchronized(queue) {
            return currentNodeId == nodeId || queue.any { it.node.id == nodeId }
        }
    }

    fun addToQueue(
        node: MoveNode,
        fen: String,
        previousFen: String,
        moveTree: MoveTree,
        onComplete: (QueuedEvalCallbackResult) -> Unit
    ) {
        val nodeId = node.id
        if (isNodeQueued(nodeId) || processedMoves.containsKey(nodeId)) return

        val priority = if (moveTree.currentNode.id == nodeId) 0 else 1
        val item = QueueItem(node, fen, previousFen, priority, moveTree, onComplete)

        synchronized(queue) {
            val insertIdx = queue.indexOfFirst { it.priority > priority }
            if (insertIdx == -1) queue.add(item) else queue.add(insertIdx, item)
        }

        if (processorJob?.isActive != true) {
            startProcessing()
        }
    }

    private fun startProcessing() {
        processorJob = scope.launch {
            while (true) {
                val item = synchronized(queue) {
                    if (queue.isEmpty()) null else queue.removeAt(0)
                } ?: break

                currentNodeId = item.node.id
                onMiniProgressChanged?.invoke(0)

                try {
                    val engineType = engineTypeProvider()
                    val depth = variationDepthProvider()

                    val prevLines = findPreviousLines(item) ?: run {
                        engineManager.evaluate(
                            slotId = VARIATION_SLOT,
                            fen = item.previousFen,
                            targetDepth = minOf(12, depth),
                            preferredEngine = engineType,
                            onProgress = { prog -> onMiniProgressChanged?.invoke((prog.percent * 0.4f).toInt()) }
                        ).lines
                    }

                    val evalRes = engineManager.evaluate(
                        slotId = VARIATION_SLOT,
                        fen = item.fen,
                        targetDepth = depth,
                        preferredEngine = engineType,
                        onProgress = { prog -> onMiniProgressChanged?.invoke(40 + (prog.percent * 0.6f).toInt()) }
                    )

                    val uciMove = item.node.move?.let { "${it.from}${it.to}" } ?: ""
                    val evaluatedMove = EvaluatedMove(
                        moveSan = item.node.san.orEmpty(),
                        fen = item.fen,
                        uciMove = uciMove,
                        lines = evalRes.lines,
                        engine = evalRes.engineName
                    )
                    val previousEvaluatedMove = EvaluatedMove(
                        moveSan = "",
                        fen = item.previousFen,
                        uciMove = "",
                        lines = prevLines
                    )

                    processedMoves[item.node.id] = evaluatedMove to previousEvaluatedMove

                    val movesUpTo = item.moveTree.getMovesToNode(item.node.id).mapNotNull { it.san }
                    val classification = MoveClassifier.classifyMove(
                        move = evaluatedMove,
                        previous = previousEvaluatedMove,
                        moves = movesUpTo,
                        openingBook = openingBook
                    )

                    item.onComplete(
                        QueuedEvalCallbackResult(
                            nodeId = item.node.id,
                            evaluatedMove = evaluatedMove,
                            classification = classification,
                            lines = evalRes.lines,
                            engineName = evalRes.engineName
                        )
                    )
                } catch (_: Exception) {
                } finally {
                    currentNodeId = null
                    onMiniProgressChanged?.invoke(null)
                }
            }
        }
    }

    private fun findPreviousLines(item: QueueItem): List<EvaluatedLine>? {
        val node = item.node
        val parentNode = when {
            node.isMainline && node.parentIndex != null -> item.moveTree.mainline.getOrNull(node.parentIndex)
            node.parentId != null -> item.moveTree.nodeMap[node.parentId]
            else -> null
        } ?: return null

        if (parentNode.id == "root") {
            return MoveEvaluator.START_POSITION_EVALUATION.lines
        }

        processedMoves[parentNode.id]?.first?.lines?.let { if (it.isNotEmpty()) return it }
        return parentNode.evaluatedMove?.lines?.takeIf { it.isNotEmpty() }
    }

    companion object {
        private const val VARIATION_SLOT = "variation_slot"
    }
}
