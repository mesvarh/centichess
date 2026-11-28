package com.mtk.centichess.data

import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.ChessMove
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedMove

data class MoveNode(
    val id: String,
    val moveNumber: Double?,
    val san: String?,
    val move: ChessMove?,
    val fen: String,
    val children: MutableList<MoveNode> = mutableListOf(),
    val isMainline: Boolean,
    val parentIndex: Int? = null,
    val parentId: String? = null,
    var clock: String? = null,
    var classification: Classification? = null,
    var evaluatedMove: EvaluatedMove? = null,
    var evalScore: Int? = null,
    var evalType: String = "cp",
    var evaluationPending: Boolean = false
)

class MoveTree {
    val mainline = mutableListOf<MoveNode>()
    val nodeMap = linkedMapOf<String, MoveNode>()
    var currentNode: MoveNode
        private set
    var finalNode: MoveNode? = null
        private set
    private var idCounter = 0

    init {
        val root = MoveNode(
            id = "root",
            moveNumber = null,
            san = null,
            move = null,
            fen = ChessBoard.DEFAULT_FEN,
            isMainline = true
        )
        mainline.add(root)
        nodeMap["root"] = root
        currentNode = root
    }

    fun buildFromPgn(pgn: String): List<ChessMove> {
        val chess = ChessBoard()
        val clockMap = if (pgn.isNotBlank()) ChessBoard.extractClockMap(pgn) else emptyMap()
        if (pgn.isNotBlank()) {
            chess.loadPgn(pgn)
        }
        val history = chess.historyVerbose()
        val startFen = if (pgn.isNotBlank()) {
            ChessBoard.parsePgnHeaders(pgn)["fen"] ?: ChessBoard.DEFAULT_FEN
        } else {
            ChessBoard.DEFAULT_FEN
        }

        val replay = ChessBoard(startFen)
        mainline.clear()
        nodeMap.clear()
        idCounter = 0
        finalNode = null

        val root = MoveNode(
            id = "root",
            moveNumber = null,
            san = null,
            move = null,
            fen = replay.fen(),
            isMainline = true
        )
        mainline.add(root)
        nodeMap["root"] = root
        currentNode = root

        var moveNumber = replay.moveNumber()
        var isWhiteTurn = replay.turn() == PieceColor.WHITE

        for ((index, move) in history.withIndex()) {
            val cleanSan = move.san.replace("+", "check").replace("#", "mate")
            var nodeId = "move_${moveNumber}_${if (isWhiteTurn) 'w' else 'b'}_$cleanSan"
            if (nodeMap.containsKey(nodeId)) {
                idCounter++
                nodeId = "${nodeId}_$idCounter"
            }

            replay.move(move.from, move.to, move.promotion)
            val node = MoveNode(
                id = nodeId,
                moveNumber = if (isWhiteTurn) moveNumber.toDouble() else moveNumber + 0.5,
                san = move.san,
                move = move,
                fen = replay.fen(),
                isMainline = true,
                parentIndex = mainline.size - 1,
                parentId = mainline.last().id,
                clock = clockMap[index]
            )
            mainline.add(node)
            nodeMap[node.id] = node

            if (!isWhiteTurn) moveNumber++
            isWhiteTurn = !isWhiteTurn
            finalNode = node
        }

        currentNode = root
        return history
    }

    fun updateClassification(nodeId: String, evaluatedMove: EvaluatedMove) {
        val node = nodeMap[nodeId] ?: return
        node.classification = evaluatedMove.classification
        node.evaluatedMove = evaluatedMove
        node.evaluationPending = false

        val topLine = evaluatedMove.lines.firstOrNull { it.id == 1 }
        if (topLine != null) {
            node.evalScore = topLine.score
            node.evalType = topLine.type
        }
    }

    fun getNodeIndex(node: MoveNode): Int = mainline.indexOfFirst { it.id == node.id }

    fun findExistingMove(parentNode: MoveNode, move: ChessMove): MoveNode? {
        if (parentNode.isMainline) {
            val parentIdx = getNodeIndex(parentNode)
            if (parentIdx != -1 && parentIdx + 1 < mainline.size) {
                val next = mainline[parentIdx + 1]
                if (next.move?.from == move.from &&
                    next.move.to == move.to &&
                    next.move.promotion == move.promotion
                ) {
                    return next
                }
            }
        }
        return parentNode.children.firstOrNull { child ->
            child.move?.from == move.from &&
                child.move.to == move.to &&
                child.move.promotion == move.promotion
        }
    }

    fun addMove(move: ChessMove, parentId: String): MoveNode? {
        val parent = nodeMap[parentId] ?: return null
        findExistingMove(parent, move)?.let { return it }

        val chess = ChessBoard(parent.fen)
        val isWhiteTurn = chess.turn() == PieceColor.WHITE
        val moveNumber = chess.moveNumber()
        val parentIndex = getNodeIndex(parent)
        val isMainline = parent.isMainline && parentIndex == mainline.size - 1

        val playedMove = chess.move(move.from, move.to, move.promotion) ?: return null
        val afterFen = chess.fen()

        idCounter++
        val cleanSan = playedMove.san.replace("+", "check").replace("#", "mate")
        var nodeId = if (isMainline) {
            "move_${moveNumber}_${if (isWhiteTurn) 'w' else 'b'}_$cleanSan"
        } else {
            "var_${moveNumber}_${if (isWhiteTurn) 'w' else 'b'}_${cleanSan}_$idCounter"
        }
        if (nodeMap.containsKey(nodeId)) {
            nodeId = "${nodeId}_$idCounter"
        }

        val node = MoveNode(
            id = nodeId,
            moveNumber = if (isWhiteTurn) moveNumber.toDouble() else moveNumber + 0.5,
            san = playedMove.san,
            move = playedMove,
            fen = afterFen,
            isMainline = isMainline,
            parentIndex = if (isMainline) parentIndex else null,
            parentId = parentId
        )

        if (isMainline) {
            mainline.add(node)
            finalNode = node
        } else {
            parent.children.add(node)
        }
        nodeMap[node.id] = node
        return node
    }

    fun navigateTo(nodeId: String): MoveNode? {
        val node = nodeMap[nodeId] ?: return null
        currentNode = node
        return node
    }

    fun getNextMove(): MoveNode? {
        val idx = getNodeIndex(currentNode)
        if (idx != -1 && idx + 1 < mainline.size) {
            return mainline[idx + 1]
        }
        return currentNode.children.firstOrNull()
    }

    fun getPreviousMove(): MoveNode? {
        val root = mainline.firstOrNull() ?: return null
        if (currentNode.id == root.id) return null
        val idx = getNodeIndex(currentNode)
        if (idx > 0) return mainline[idx - 1]
        return currentNode.parentId?.let { nodeMap[it] }
    }

    fun getPathToNode(nodeId: String): List<MoveNode> {
        val node = nodeMap[nodeId] ?: return emptyList()
        val idx = getNodeIndex(node)
        if (idx != -1) {
            return if (idx == 0) emptyList() else mainline.subList(1, idx + 1)
        }
        val path = ArrayDeque<MoveNode>()
        var curr: MoveNode? = node
        while (curr != null && curr.id != "root") {
            path.addFirst(curr)
            curr = curr.parentId?.let { nodeMap[it] }
        }
        return path.toList()
    }

    fun getMovesToNode(nodeId: String): List<MoveNode> {
        return getPathToNode(nodeId).filter { it.move != null && it.san != null }
    }

    fun buildVariationChain(startNode: MoveNode): List<MoveNode> {
        val list = mutableListOf(startNode)
        var curr = startNode
        while (curr.children.isNotEmpty()) {
            curr = curr.children[0]
            list.add(curr)
        }
        return list
    }

    fun toPgn(whiteName: String = "White", blackName: String = "Black", result: String = "*"): String {
        val sb = StringBuilder()
        sb.append("[Event \"Centichess Analysis\"]\n")
        sb.append("[White \"$whiteName\"]\n")
        sb.append("[Black \"$blackName\"]\n")
        sb.append("[Result \"$result\"]\n\n")
        for (i in 1 until mainline.size) {
            val node = mainline[i]
            val san = node.san ?: continue
            if (node.move?.color == PieceColor.WHITE) {
                val num = node.moveNumber?.toInt() ?: ((i + 1) / 2)
                sb.append("$num. $san ")
            } else {
                sb.append("$san ")
            }
        }
        sb.append(result)
        return sb.toString().trim()
    }
}
