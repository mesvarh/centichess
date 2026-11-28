package com.mtk.centichess.classification

import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.ChessMove
import com.mtk.centichess.chess.Piece
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object EvaluationMath {
    fun scoreToPercentage(scoreCp: Int): Double {
        val clamped = scoreCp.coerceIn(-3000, 3000).toDouble()
        val sigmoid = 1.0 / (1.0 + exp(-clamped / 300.0))
        val percentage = 50.0 + 45.0 * (2.0 * sigmoid - 1.0)
        return percentage.coerceIn(5.0, 95.0)
    }
}

object MoveClassifier {

    private val centipawnClassifications = listOf(
        Classification.PERFECT,
        Classification.EXCELLENT,
        Classification.GOOD,
        Classification.INACCURACY,
        Classification.MISTAKE,
        Classification.BLUNDER
    )

    private fun evalLossThreshold(classification: Classification, prevEval: Double): Double {
        val absPrev = abs(prevEval)
        return when (classification) {
            Classification.PERFECT -> max(0.0001 * absPrev.pow(2) + 0.0236 * absPrev - 3.7143, 0.0)
            Classification.EXCELLENT -> max(0.0002 * absPrev.pow(2) + 0.1231 * absPrev + 27.5455, 0.0)
            Classification.GOOD -> max(0.0002 * absPrev.pow(2) + 0.2643 * absPrev + 60.5455, 0.0)
            Classification.INACCURACY -> max(0.0002 * absPrev.pow(2) + 0.3624 * absPrev + 108.0909, 0.0)
            Classification.MISTAKE -> max(0.0003 * absPrev.pow(2) + 0.4027 * absPrev + 225.8182, 0.0)
            Classification.BLUNDER -> Double.POSITIVE_INFINITY
            else -> Double.POSITIVE_INFINITY
        }
    }

    private fun getAttackers(chess: ChessBoard, square: String, color: PieceColor): List<ChessMove> {
        // Legal moves in `chess` only exist for chess.turn(); ensure turn matches `color`
        val copy = ChessBoard(chess.fen())
        copy.setTurn(color)
        return copy.legalMoves().filter { it.to == square && it.color == color }
    }

    private fun getDefenders(chess: ChessBoard, square: String, targetColor: PieceColor): List<ChessMove> {
        val chessDef = ChessBoard(chess.fen())
        val originalPiece = chessDef.get(square) ?: return emptyList()
        chessDef.remove(square)
        chessDef.put(Piece(originalPiece.type, targetColor.opposite()), square)
        chessDef.setTurn(targetColor)
        return chessDef.legalMoves().filter { it.to == square && it.color == targetColor }
    }

    private fun isKingAdjacent(kingSquare: String?, targetSquare: String): Boolean {
        if (kingSquare == null || kingSquare.length != 2 || targetSquare.length != 2) return false
        val fileDiff = abs(kingSquare[0] - targetSquare[0])
        val rankDiff = abs(kingSquare[1] - targetSquare[1])
        return fileDiff <= 1 && rankDiff <= 1 && (fileDiff > 0 || rankDiff > 0)
    }

    private fun calculateMaterialExchange(
        targetValue: Int,
        attackerValues: List<Int>,
        defenderValues: List<Int>
    ): Int {
        var netMaterial = -targetValue
        var attackerIndex = 0
        var defenderIndex = 0
        var isEnemyTurn = true

        while (attackerIndex < attackerValues.size || defenderIndex < defenderValues.size) {
            if (isEnemyTurn) {
                if (attackerIndex >= attackerValues.size) break
                netMaterial -= attackerValues[attackerIndex++]
            } else {
                if (defenderIndex >= defenderValues.size) break
                netMaterial += defenderValues[defenderIndex++]
            }
            isEnemyTurn = !isEnemyTurn
        }
        return netMaterial
    }

    fun isPieceHanging(fen: String, square: String): Boolean {
        val chess = ChessBoard(fen)
        val piece = chess.get(square) ?: return false

        val targetPiece = piece.type
        val targetColor = piece.color
        val enemyColor = targetColor.opposite()

        val enemyAttackers = getAttackers(chess, square, enemyColor).map { it.piece }.toMutableList()
        if (enemyAttackers.isEmpty()) return false

        val friendlyDefenders = getDefenders(chess, square, targetColor)

        val kingSquare = chess.findKingSquare(enemyColor)
        if (isKingAdjacent(kingSquare, square)) {
            enemyAttackers.add(PieceType.KING)
        }

        if (enemyAttackers.size > friendlyDefenders.size) return true

        val targetValue = targetPiece.value
        val attackerValues = enemyAttackers.map { it.value }.sorted()
        val defenderValues = friendlyDefenders.map { it.piece.value }.sorted()

        val netMaterial = calculateMaterialExchange(targetValue, attackerValues, defenderValues)
        return netMaterial >= 0
    }

    private fun findSacrificedPieces(
        currentBoard: ChessBoard,
        isBlack: Boolean,
        lastPiece: Piece?,
        fen: String
    ): List<SacrificedPieceInfo> {
        val sacrificed = mutableListOf<SacrificedPieceInfo>()
        val sacrificedColor = if (isBlack) PieceColor.WHITE else PieceColor.BLACK

        for ((square, piece) in currentBoard.boardWithSquares()) {
            if (piece.color != sacrificedColor) continue
            if (piece.type == PieceType.KING || piece.type == PieceType.PAWN) continue
            if (lastPiece != null && lastPiece.type.value >= piece.type.value) continue

            if (isPieceHanging(fen, square)) {
                sacrificed.add(SacrificedPieceInfo(piece.type, square))
            }
        }
        return sacrificed
    }

    private fun isDamageControlMove(
        movedPiece: Piece?,
        sacrificedPieces: List<SacrificedPieceInfo>,
        uciMove: String,
        previousFen: String
    ): Boolean {
        if (movedPiece == null || sacrificedPieces.isEmpty()) return false
        val movedPieceValue = movedPiece.type.value
        val maxSacrificedValue = sacrificedPieces.maxOf { it.type.value }
        if (movedPieceValue > maxSacrificedValue && uciMove.length >= 2) {
            val fromSquare = uciMove.substring(0, 2)
            if (isPieceHanging(previousFen, fromSquare)) {
                return true
            }
        }
        return false
    }

    private fun isAnySacrificeSafeToCaptureByOpponent(
        fen: String,
        sacrificedPieces: List<SacrificedPieceInfo>
    ): List<SacrificedPieceInfo> {
        val captureTestBoard = ChessBoard(fen)
        val sacrificedColor = if (fen.contains(" b ")) PieceColor.WHITE else PieceColor.BLACK
        val result = mutableListOf<SacrificedPieceInfo>()

        for (piece in sacrificedPieces) {
            val attackers = captureTestBoard.legalMoves().filter {
                it.to == piece.square && it.color != sacrificedColor
            }
            if (canAttackerSafelyCapture(captureTestBoard, attackers, piece, sacrificedPieces)) {
                result.add(piece)
            }
        }
        return result
    }

    private fun canAttackerSafelyCapture(
        captureTestBoard: ChessBoard,
        attackers: List<ChessMove>,
        piece: SacrificedPieceInfo,
        sacrificedPieces: List<SacrificedPieceInfo>
    ): Boolean {
        val promotions = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)
        for (attacker in attackers) {
            val promoChoices = if (attacker.promotion != null) promotions else listOf<PieceType?>(null)
            for (promo in promoChoices) {
                val moved = captureTestBoard.move(attacker.from, piece.square, promo)
                if (moved != null) {
                    val attackerPinned = isAttackerPinned(captureTestBoard, sacrificedPieces)
                    val safe = if (piece.type.value >= 2) {
                        !attackerPinned
                    } else {
                        !attackerPinned && captureTestBoard.legalMoves().none { it.isCheckmate }
                    }
                    captureTestBoard.undo()
                    if (safe) return true
                }
            }
        }
        return false
    }

    private fun isAttackerPinned(
        captureTestBoard: ChessBoard,
        sacrificedPieces: List<SacrificedPieceInfo>
    ): Boolean {
        val maxSacrificeValue = sacrificedPieces.maxOfOrNull { it.type.value } ?: return false
        val turnColor = captureTestBoard.turn()
        val fen = captureTestBoard.fen()

        for ((square, enemyPiece) in captureTestBoard.boardWithSquares()) {
            if (enemyPiece.color == turnColor) continue
            if (enemyPiece.type == PieceType.KING || enemyPiece.type == PieceType.PAWN) continue
            if (enemyPiece.type.value >= maxSacrificeValue && isPieceHanging(fen, square)) {
                return true
            }
        }
        return false
    }

    fun classifyMove(
        move: EvaluatedMove,
        previous: EvaluatedMove,
        moves: List<String>,
        openingBook: OpeningBook? = null
    ): Classification {
        var classification = Classification.GOOD

        val bestLine = move.lines.firstOrNull { it.id == 1 }
        val secondLine = move.lines.firstOrNull { it.id == 2 }
        val prevBestLine = previous.lines.firstOrNull { it.id == 1 }
        val prevSecondLine = previous.lines.firstOrNull { it.id == 2 }
        val isBlack = move.fen.contains(" b ")

        move.commentData = CommentData()
        move.commentType = CommentType.NONE

        if (bestLine == null) {
            val board = ChessBoard(move.fen)
            if (board.isCheckmate()) {
                classification = Classification.PERFECT
                move.commentType = CommentType.WON
                move.graph = if (isBlack) 0.0 else 100.0
                move.win = 100.0
            } else {
                move.graph = 50.0
                move.win = 0.0
                classification = if (board.isStalemate()) {
                    move.commentType = CommentType.STALEMATE
                    Classification.MISS
                } else {
                    val prevScore = prevBestLine?.score ?: 0
                    if (board.isThreefoldRepetition() && !board.inCheck() && abs(prevScore) > 0) {
                        Classification.BLUNDER
                    } else {
                        Classification.PERFECT
                    }
                }
            }
            move.classification = classification
            return classification
        }

        val win = 100.0 - (50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * (bestLine.score * (if (isBlack) -1 else 1)))) - 1.0))
        move.win = win

        move.graph = 100.0 - EvaluationMath.scoreToPercentage(bestLine.score)

        if (previous.classification == Classification.THEORY &&
            moves.isNotEmpty() &&
            openingBook?.isInOpeningTheory(moves) == true
        ) {
            classification = Classification.THEORY
            move.classification = classification
            move.centipawnLoss = 0.0
            return classification
        }

        if (bestLine.type == "mate") {
            move.graph = if (bestLine.score > 0) 0.0 else 100.0
        }

        if (prevSecondLine == null) {
            classification = Classification.FORCED
            move.classification = classification
            move.commentType = CommentType.FORCED
            move.centipawnLoss = 0.0
            return classification
        }

        if (prevBestLine == null) {
            classification = Classification.GOOD
            move.classification = classification
            move.centipawnLoss = 0.0
            return classification
        }

        fun diff(prevScore: Int, currentScore: Int): Double =
            if (isBlack) (prevScore - currentScore).toDouble() else (currentScore - prevScore).toDouble()

        val matchingTopLine = move.lines.firstOrNull { it.uciMove == move.uciMove }
        val lastLineEvalLoss = matchingTopLine?.let { diff(prevBestLine.score, it.score) } ?: Double.POSITIVE_INFINITY
        val evalLoss = min(diff(prevBestLine.score, bestLine.score), lastLineEvalLoss)
        move.centipawnLoss = evalLoss

        val noMate = prevBestLine.type == "cp" && bestLine.type == "cp"
        val absEval = bestLine.score * (if (isBlack) 1 else -1)
        val prevAbsEval = prevBestLine.score * (if (isBlack) 1 else -1)

        if (move.uciMove == prevBestLine.uciMove) {
            classification = Classification.PERFECT
        } else {
            if (noMate) {
                classification = centipawnClassifications.firstOrNull {
                    evalLoss <= evalLossThreshold(it, 0.0)
                } ?: classification
            } else if (prevBestLine.type == "cp" && bestLine.type == "mate") {
                move.commentData = CommentData(mateIn = absEval)
                move.commentType = CommentType.GOT_MATED
                classification = when {
                    absEval > 0 -> Classification.PERFECT
                    absEval >= -2 -> Classification.BLUNDER
                    absEval >= -5 -> Classification.MISTAKE
                    else -> Classification.INACCURACY
                }
            } else if (prevBestLine.type == "mate" && bestLine.type == "cp") {
                move.commentType = CommentType.MISS
                classification = when {
                    prevAbsEval < 0 && absEval < 0 -> Classification.PERFECT
                    absEval >= 400 -> Classification.GOOD
                    absEval >= 200 -> Classification.MISTAKE
                    else -> Classification.MISS
                }
            } else if (prevBestLine.type == "mate" && bestLine.type == "mate") {
                move.commentData = CommentData(mateIn = absEval, prevMateIn = prevAbsEval)
                move.commentType = CommentType.WILL_MATE
                classification = if (prevAbsEval > 0) {
                    when {
                        absEval <= -4 -> Classification.MISTAKE
                        absEval < 0 -> Classification.BLUNDER
                        absEval < prevAbsEval -> Classification.PERFECT
                        absEval <= prevAbsEval + 2 -> Classification.EXCELLENT
                        else -> Classification.GOOD
                    }
                } else {
                    if (absEval == prevAbsEval) Classification.PERFECT else Classification.GOOD
                }
            }
        }

        if (classification == Classification.BLUNDER && move.uciMove.length >= 4) {
            val destinationSquare = move.uciMove.substring(2, 4)
            if (isPieceHanging(move.fen, destinationSquare)) {
                val board = ChessBoard(move.fen)
                val piece = board.get(destinationSquare)
                if (piece != null) {
                    move.commentData = move.commentData.copy(
                        thrownAwayPiece = SacrificedPieceInfo(piece.type, destinationSquare)
                    )
                }
            }
        }

        if (classification == Classification.PERFECT && noMate && move.uciMove.length >= 4) {
            val evalDiff = abs(prevBestLine.score - prevSecondLine.score)
            val wasPieceHanging = isPieceHanging(previous.fen, move.uciMove.substring(2, 4))
            if (evalDiff > 130 && !wasPieceHanging) {
                classification = Classification.GREAT
            }
        }

        if (secondLine == null) {
            move.classification = classification
            return classification
        }

        val secondAbsEval = secondLine.score * (if (isBlack) 1 else -1)
        if (classification == Classification.PERFECT ||
            classification == Classification.GREAT ||
            classification == Classification.EXCELLENT
        ) {
            val winningAnyways = (secondAbsEval >= 900 && bestLine.type == "cp") ||
                (bestLine.type == "mate" && secondLine.type == "mate")
            val lastBoard = ChessBoard(previous.fen)

            if (absEval >= -50 && !winningAnyways && !lastBoard.inCheck() && move.uciMove.length >= 4) {
                val currentBoard = ChessBoard(move.fen)
                val destSq = move.uciMove.substring(2, 4)
                val fromSq = move.uciMove.substring(0, 2)
                val lastPiece = lastBoard.get(destSq)
                val sacrificedPieces = findSacrificedPieces(currentBoard, isBlack, lastPiece, move.fen)

                if (sacrificedPieces.isNotEmpty()) {
                    val movedPiece = lastBoard.get(fromSq)
                    if (movedPiece != null && isDamageControlMove(movedPiece, sacrificedPieces, move.uciMove, previous.fen)) {
                        classification = Classification.PERFECT
                    } else {
                        val piecesViablyCapturable = isAnySacrificeSafeToCaptureByOpponent(move.fen, sacrificedPieces)
                        move.commentData = move.commentData.copy(piecesViablyCapturable = piecesViablyCapturable)
                        classification = if (piecesViablyCapturable.isEmpty()) {
                            Classification.PERFECT
                        } else {
                            Classification.BRILLIANT
                        }
                    }
                }
            }
        }

        val prevWin = 100.0 - (50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * (prevBestLine.score * (if (!isBlack) -1 else 1)))) - 1.0))
        val prevOppositeWin = 100.0 - prevWin
        if (classification == Classification.BLUNDER &&
            (prevOppositeWin > 80.0 || prevOppositeWin < 20.0) &&
            (win > 80.0 || win < 20.0)
        ) {
            classification = Classification.INACCURACY
            move.commentType = CommentType.STILL_WINNING
        }

        move.classification = classification
        return classification
    }
}
