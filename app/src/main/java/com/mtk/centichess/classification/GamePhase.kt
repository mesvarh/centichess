package com.mtk.centichess.classification

import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType

data class GamePhaseTransition(
    val phase: String, // "opening", "middlegame", "endgame"
    val startMove: Int,
    val moveNumber: Int,
    val ply: Int,
    val reason: String
)

object GamePhase {
    private data class PhaseMetrics(
        val moveCount: Int,
        val moveNumber: Int,
        val totalPieces: Int,
        val whiteDeveloped: Int,
        val blackDeveloped: Int,
        val whiteMaterial: Int,
        val blackMaterial: Int,
        val whiteHasQueen: Boolean,
        val blackHasQueen: Boolean,
        val whiteCastled: Boolean,
        val blackCastled: Boolean,
        val minorPiecesLeft: Int
    )

    fun getPhases(movesSan: List<String>): List<GamePhaseTransition> {
        if (movesSan.isEmpty()) return emptyList()
        val phases = mutableListOf<GamePhaseTransition>()
        val chess = ChessBoard()
        var currentPhase = "opening"

        for (i in movesSan.indices) {
            chess.moveSan(movesSan[i])
            val (detectedPhase, reason) = analyzePosition(chess, i + 1)
            if (detectedPhase != currentPhase) {
                phases.add(
                    GamePhaseTransition(
                        phase = detectedPhase,
                        startMove = i + 1,
                        moveNumber = (i + 2) / 2,
                        ply = i + 1,
                        reason = reason
                    )
                )
                currentPhase = detectedPhase
            }
        }

        if (phases.isEmpty()) {
            phases.add(
                GamePhaseTransition(
                    phase = "opening",
                    startMove = 1,
                    moveNumber = 1,
                    ply = 1,
                    reason = "Game start"
                )
            )
        }
        return phases
    }

    private fun analyzePosition(chess: ChessBoard, moveCount: Int): Pair<String, String> {
        val m = calculateMetrics(chess, moveCount)
        return when {
            isEndgame(m) -> "endgame" to when {
                !m.whiteHasQueen && !m.blackHasQueen -> "Queens traded off"
                m.totalPieces <= 12 -> "Few pieces remaining (${m.totalPieces})"
                m.whiteMaterial + m.blackMaterial <= 20 -> "Low material count"
                else -> "Endgame characteristics detected"
            }
            isMiddlegame(m) -> "middlegame" to when {
                m.whiteCastled || m.blackCastled -> "Castling completed, pieces developed"
                m.whiteDeveloped >= 2 || m.blackDeveloped >= 2 -> "Sufficient piece development"
                m.moveCount >= 10 -> "Opening phase complete"
                else -> "Middlegame characteristics detected"
            }
            else -> "opening" to when {
                m.moveCount <= 8 -> "Early game development"
                m.whiteDeveloped < 2 && m.blackDeveloped < 2 -> "Limited piece development"
                else -> "Opening principles still apply"
            }
        }
    }

    private fun calculateMetrics(chess: ChessBoard, moveCount: Int): PhaseMetrics {
        var totalPieces = 0
        var whiteDev = 0
        var blackDev = 0
        var whiteMat = 0
        var blackMat = 0
        var whiteQueen = false
        var blackQueen = false
        var minorCount = 0

        for ((square, piece) in chess.boardWithSquares()) {
            totalPieces++
            val value = if (piece.type == PieceType.KING) 0 else piece.type.value
            if (piece.color == PieceColor.WHITE) {
                whiteMat += value
                if (piece.type == PieceType.QUEEN) whiteQueen = true
                if (piece.type == PieceType.KNIGHT || piece.type == PieceType.BISHOP) minorCount++
                val developed = when (piece.type) {
                    PieceType.KNIGHT -> square !in setOf("b1", "g1")
                    PieceType.BISHOP -> square !in setOf("c1", "f1")
                    PieceType.QUEEN -> square != "d1"
                    else -> false
                }
                if (developed) whiteDev++
            } else {
                blackMat += value
                if (piece.type == PieceType.QUEEN) blackQueen = true
                if (piece.type == PieceType.KNIGHT || piece.type == PieceType.BISHOP) minorCount++
                val developed = when (piece.type) {
                    PieceType.KNIGHT -> square !in setOf("b8", "g8")
                    PieceType.BISHOP -> square !in setOf("c8", "f8")
                    PieceType.QUEEN -> square != "d8"
                    else -> false
                }
                if (developed) blackDev++
            }
        }

        val rights = chess.getCastlingRights()
        return PhaseMetrics(
            moveCount = moveCount,
            moveNumber = chess.moveNumber(),
            totalPieces = totalPieces,
            whiteDeveloped = whiteDev,
            blackDeveloped = blackDev,
            whiteMaterial = whiteMat,
            blackMaterial = blackMat,
            whiteHasQueen = whiteQueen,
            blackHasQueen = blackQueen,
            whiteCastled = !rights.whiteKingSide && !rights.whiteQueenSide,
            blackCastled = !rights.blackKingSide && !rights.blackQueenSide,
            minorPiecesLeft = minorCount
        )
    }

    private fun isEndgame(m: PhaseMetrics): Boolean {
        return (!m.whiteHasQueen && !m.blackHasQueen) ||
            m.totalPieces <= 12 ||
            (m.whiteMaterial + m.blackMaterial) <= 20 ||
            (!m.whiteHasQueen && !m.blackHasQueen && m.minorPiecesLeft <= 4) ||
            (m.moveNumber >= 40 && m.totalPieces <= 16)
    }

    private fun isMiddlegame(m: PhaseMetrics): Boolean {
        if (isEndgame(m)) return false
        return (m.moveCount >= 10 && (m.whiteDeveloped >= 2 || m.blackDeveloped >= 2)) ||
            m.whiteCastled || m.blackCastled ||
            ((m.whiteHasQueen || m.blackHasQueen) && m.moveCount >= 8) ||
            (m.totalPieces >= 20 && m.moveCount >= 12)
    }
}
