package com.mtk.centichess.evaluation

import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedLine
import com.mtk.centichess.classification.EvaluatedMove
import com.mtk.centichess.classification.GameAnalysisResult
import com.mtk.centichess.classification.GameClassifier
import com.mtk.centichess.classification.MoveAnnotator
import com.mtk.centichess.classification.MoveClassifier
import com.mtk.centichess.classification.OpeningBook
import com.mtk.centichess.classification.PhaseClassificationSet
import com.mtk.centichess.classification.PhaseClassifications
import com.mtk.centichess.classification.PlayerAnalysisStats
import com.mtk.centichess.data.MoveTree
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

object MoveEvaluator {

    val START_POSITION_EVALUATION = EvaluatedMove(
        moveSan = "",
        fen = ChessBoard.DEFAULT_FEN,
        uciMove = "",
        index = -1,
        lines = listOf(
            EvaluatedLine(
                id = 1,
                uciMove = "d2d4",
                depth = 99,
                score = 19,
                type = "cp",
                pv = listOf("d2d4", "g8f6", "c2c4", "e7e6", "g1f3", "d7d5", "b1c3", "f8e7", "c1f4", "e8g8")
            ),
            EvaluatedLine(
                id = 2,
                uciMove = "e2e4",
                depth = 99,
                score = 18,
                type = "cp",
                pv = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "g8f6", "e1g1", "f6e4", "f1e1", "e4d6")
            ),
            EvaluatedLine(
                id = 3,
                uciMove = "c2c4",
                depth = 99,
                score = 18,
                type = "cp",
                pv = listOf("c2c4", "g8f6", "g1f3", "e7e6", "d2d4", "d7d5", "b1c3", "f8e7", "c1f4", "e8g8")
            )
        ),
        engine = "Precomputed"
    )

    private data class QueuedPosition(
        val moveSan: String,
        val fen: String,
        val uciMove: String,
        val index: Int
    )

    suspend fun batchEvaluateMoves(
        engineManager: StockfishEngineManager,
        historySan: List<String>,
        engineType: EngineType,
        engineDepth: Int,
        isCancelled: AtomicBoolean,
        onProgress: (Int) -> Unit
    ): List<EvaluatedMove> = coroutineScope {
        if (historySan.isEmpty()) {
            onProgress(100)
            return@coroutineScope emptyList()
        }

        val board = ChessBoard()
        val positions = ArrayDeque<QueuedPosition>(historySan.size)
        for ((i, san) in historySan.withIndex()) {
            val moveObj = board.moveSan(san) ?: continue
            val fen = board.fen()
            val uciMove = moveObj.from + moveObj.to
            positions.addLast(QueuedPosition(moveSan = san, fen = fen, uciMove = uciMove, index = i))
        }

        if (positions.isEmpty()) {
            onProgress(100)
            return@coroutineScope emptyList()
        }

        val totalCount = positions.size
        val results = arrayOfNulls<EvaluatedMove>(totalCount)
        val queueMutex = Mutex()
        val completed = AtomicInteger(0)

        // Up to 3 concurrent Stockfish WebWorkers on Android for memory & CPU balance
        val workerCount = minOf(3, totalCount)
        val workerJobs = (0 until workerCount).map { workerIdx ->
            val slotId = "batch_$workerIdx"
            async {
                try {
                    while (!isCancelled.get()) {
                        val item = queueMutex.withLock {
                            if (positions.isEmpty()) null else positions.removeFirst()
                        } ?: break

                        val evalResult = engineManager.evaluate(
                            slotId = slotId,
                            fen = item.fen,
                            targetDepth = engineDepth,
                            preferredEngine = engineType
                        )

                        results[item.index] = EvaluatedMove(
                            moveSan = item.moveSan,
                            fen = item.fen,
                            uciMove = item.uciMove,
                            index = item.index,
                            lines = evalResult.lines,
                            engine = evalResult.engineName
                        )

                        val done = completed.incrementAndGet()
                        val pct = ((done.toDouble() / totalCount) * 100.0).roundToInt().coerceIn(0, 100)
                        onProgress(pct)
                    }
                } finally {
                    engineManager.terminateSlot(slotId)
                }
            }
        }
        workerJobs.awaitAll()
        onProgress(100)
        results.filterNotNull()
    }

    suspend fun analyzeGame(
        pgn: String,
        whiteEloStr: String?,
        blackEloStr: String?,
        engineManager: StockfishEngineManager,
        openingBook: OpeningBook?,
        engineType: EngineType,
        engineDepth: Int,
        isCancelled: AtomicBoolean,
        onProgress: (Int) -> Unit
    ): GameAnalysisResult {
        val board = ChessBoard()
        if (!pgn.isNullOrBlank()) {
            board.loadPgn(pgn)
        }
        val historySan = board.historySan()

        if (historySan.isEmpty()) {
            return GameAnalysisResult()
        }

        openingBook?.ensureLoaded()

        val moves = batchEvaluateMoves(
            engineManager = engineManager,
            historySan = historySan,
            engineType = engineType,
            engineDepth = engineDepth,
            isCancelled = isCancelled,
            onProgress = onProgress
        )

        if (moves.isEmpty() || isCancelled.get()) {
            return GameAnalysisResult()
        }

        moves[0].classification = Classification.THEORY
        moves[0].graph = 50.0
        moves[0].win = 50.0

        for (i in 1 until moves.size) {
            val move = moves[i]
            val previous = moves[i - 1]
            val movesUpToCurrent = moves.subList(0, i).map { it.moveSan }
            MoveClassifier.classifyMove(move, previous, movesUpToCurrent, openingBook)
        }

        MoveAnnotator.annotateMoves(moves)

        val whiteMoves = moves.filter { it.fen.contains(" b ") }
        val blackMoves = moves.filter { it.fen.contains(" w ") }

        val whiteAccuracy = if (whiteMoves.isEmpty()) 0.0 else whiteMoves.sumOf { it.classification.accuracy } / whiteMoves.size
        val blackAccuracy = if (blackMoves.isEmpty()) 0.0 else blackMoves.sumOf { it.classification.accuracy } / blackMoves.size

        val whiteCounts = whiteMoves.groupingBy { it.classification }.eachCount()
        val blackCounts = blackMoves.groupingBy { it.classification }.eachCount()

        val whiteCpl = if (whiteMoves.isEmpty()) 0.0 else whiteMoves.sumOf { it.centipawnLoss } / whiteMoves.size
        val blackCpl = if (blackMoves.isEmpty()) 0.0 else blackMoves.sumOf { it.centipawnLoss } / blackMoves.size

        val whiteRating = whiteEloStr?.toDoubleOrNull()
        val blackRating = blackEloStr?.toDoubleOrNull()

        val phases = com.mtk.centichess.classification.GamePhase.getPhases(moves.map { it.moveSan })
        val firstTransitionIdx = phases.getOrNull(0)?.startMove?.coerceIn(0, moves.size) ?: moves.size
        val secondTransition = phases.getOrNull(1)
        val secondTransitionIdx = secondTransition?.startMove?.coerceIn(firstTransitionIdx, moves.size)

        val openingMoves = moves.subList(0, firstTransitionIdx)
        val middlegameMoves = moves.subList(firstTransitionIdx, secondTransitionIdx ?: moves.size)
        val endgameMoves = if (secondTransition != null) moves.subList(secondTransitionIdx!!, moves.size) else emptyList()

        fun phaseClass(slice: List<EvaluatedMove>, isWhite: Boolean): Classification? {
            if (slice.isEmpty()) return null
            val sideMoves = slice.filter { if (isWhite) it.fen.contains(" b ") else it.fen.contains(" w ") }
            val acc = if (sideMoves.isEmpty()) 0.0 else sideMoves.sumOf { it.classification.accuracy } / sideMoves.size
            val hasBrilliant = sideMoves.any { it.classification == Classification.BRILLIANT }
            val hasGreat = sideMoves.any { it.classification == Classification.GREAT }
            return when {
                acc > 0.8 && hasBrilliant -> Classification.BRILLIANT
                acc > 0.8 && hasGreat -> Classification.GREAT
                acc > 0.8 -> Classification.PERFECT
                acc > 0.7 -> Classification.EXCELLENT
                acc > 0.65 -> Classification.GOOD
                acc > 0.6 -> Classification.MISTAKE
                else -> Classification.BLUNDER
            }
        }

        val phaseClassifications = PhaseClassifications(
            white = PhaseClassificationSet(
                opening = phaseClass(openingMoves, true),
                middlegame = phaseClass(middlegameMoves, true),
                endgame = if (secondTransition != null) phaseClass(endgameMoves, true) else null
            ),
            black = PhaseClassificationSet(
                opening = phaseClass(openingMoves, false),
                middlegame = phaseClass(middlegameMoves, false),
                endgame = if (secondTransition != null) phaseClass(endgameMoves, false) else null
            )
        )

        return GameAnalysisResult(
            white = PlayerAnalysisStats(
                accuracy = whiteAccuracy,
                counts = whiteCounts,
                elo = getEloFromRatingAndCpl(whiteCpl, whiteRating, blackRating)
            ),
            black = PlayerAnalysisStats(
                accuracy = blackAccuracy,
                counts = blackCounts,
                elo = getEloFromRatingAndCpl(blackCpl, blackRating, whiteRating)
            ),
            phaseClassifications = phaseClassifications,
            moves = moves
        )
    }

    fun applyClassificationsToMoveTree(moveTree: MoveTree, moves: List<EvaluatedMove>) {
        // Mainline index 0 is root; mainline index i+1 corresponds to moves[i]
        for (i in moves.indices) {
            val mainlineIdx = i + 1
            val node = moveTree.mainline.getOrNull(mainlineIdx) ?: continue
            moveTree.updateClassification(node.id, moves[i])
        }
    }

    private fun getEloFromAverageCpl(averageCpl: Double): Double {
        val cpl = averageCpl.coerceIn(0.0, 300.0) / 100.0
        return -958.03125 * cpl.pow(3) + 3395.605 * cpl.pow(2) - 4216.92255 * cpl + 2574.1609
    }

    private fun getAverageCplFromElo(elo: Double): Double {
        return 2.09951 * 0.998681.pow(elo.coerceIn(100.0, 2800.0))
    }

    private fun getEloFromRatingAndCpl(
        gameCpl: Double,
        rating: Double?,
        backupRating: Double?
    ): Double {
        val resolved = rating ?: backupRating ?: return getEloFromAverageCpl(gameCpl)
        val expectedCpl = getAverageCplFromElo(resolved)
        val cplDiff = gameCpl - expectedCpl
        if (cplDiff == 0.0) return getEloFromAverageCpl(gameCpl)
        return if (cplDiff > 0) {
            resolved * exp(-0.005 * cplDiff)
        } else {
            resolved / exp(-0.005 * (-cplDiff))
        }
    }

    fun formatRoundedElo(elo: Double): Int {
        return if (elo <= 0.0) 1400 else (ceil(elo / 10.0) * 10.0).toInt()
    }
}
