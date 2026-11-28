package com.mtk.centichess.classification

import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import kotlin.math.abs

object MoveAnnotator {

    private val winCommentsYou = listOf(
        "Congratulations on the win!",
        "Great job securing the victory!",
        "Impressive play—well earned win!",
        "You outplayed your opponent. Nicely done!",
        "Victory is yours! Your strategy paid off.",
        "Excellent tactics led to a solid win!",
        "You kept your cool and it paid off—congrats!",
        "Smart moves and steady play. Well deserved!"
    )

    private val winCommentsOpponent = listOf(
        "That's a tough loss.",
        "You gave it a good fight—keep at it!",
        "Every game is a learning opportunity.",
        "Don't let this discourage you—you played well!",
        "A setback, but you're improving every time.",
        "Tough game, but there's always the next one!",
        "Even in defeat, there's something to gain.",
        "Keep pushing—resilience leads to mastery."
    )

    private val forcedYouWinning = listOf(
        "No worries here, you're still winning.",
        "You're still winning, so no worries.",
        "The situation is fine here. You're winning.",
        "You're in control—even with this response.",
        "Even though it's forced, you're ahead.",
        "You had to play this, but the position favors you.",
        "It's a forced move, but your advantage remains intact."
    )

    private val forcedYouLosing = listOf(
        "This was your only option.",
        "It's not good to let your opponent play forcing moves.",
        "You were backed into a corner here.",
        "Only one move kept you in the game — not ideal.",
        "Your opponent dictated the pace here.",
        "This forced response shows how much pressure you're under.",
        "That was the only move to avoid immediate disaster.",
        "You're surviving, but only just—forced and passive.",
        "Your hand was forced—there was no better alternative.",
        "Being limited to one response shows how strong their position is."
    )

    private val forcedOpponentWinning = listOf(
        "Your opponent is forced to play this move, nice job!",
        "Your opponent's options are limited to playing this move—great control!",
        "That's a strong sequence—your opponent had no choice but to play this.",
        "Your opponent's only move shows how dominant your position is.",
        "Their only move here shows your strong initiative. Nice!"
    )

    private val forcedOpponentLosing = listOf(
        "Your opponent might be forced to play this, but you're losing.",
        "Even though you're dictating here, the overall position is bad.",
        "This move was forced, but it doesn't help you — you're still losing."
    )

    private val gotMatedYouStandard = listOf(
        "This move allows you to be mated in %s moves.",
        "Be careful—this leads to mate in %s moves.",
        "Unfortunately, that blunder gives your opponent a forced mate in %s.",
        "This slip creates a mating sequence in %s moves.",
        "Oops! That move walks right into mate in %s."
    )
    private val gotMatedYouMissed = listOf(
        "but your opponent missed it.",
        "luckily, your opponent didn't see it.",
        "but they overlooked the mating sequence.",
        "fortunately, they didn't capitalize on it.",
        "but the chance to finish it was missed."
    )
    private val gotMatedYouHard = listOf(
        "no worries, it's tricky to spot.",
        "that's a tough pattern—don't sweat it.",
        "even strong players miss that one.",
        "this kind of tactic is easy to overlook.",
        "it's a complex sequence—easy to miss."
    )

    private val gotMatedOpponentStandard = listOf(
        "Your opponent blunders mate in %s moves.",
        "They just walked into a mate in %s.",
        "A critical mistake—mate in %s is possible now.",
        "Your opponent left themselves open to mate in %s moves.",
        "That move allows a forced mate in %s."
    )
    private val gotMatedOpponentMissed = listOf(
        "but you missed it.",
        "and the opportunity slipped by.",
        "but you didn't spot the finish.",
        "unfortunately, you overlooked the tactic.",
        "but the mate was missed this time."
    )
    private val gotMatedOpponentHard = listOf(
        "and you spotted the winning combination!",
        "nicely done finding the mate!",
        "you saw the sequence—excellent work!",
        "great vision to capitalize on the blunder!",
        "you found the tactic—well played!"
    )

    private fun wasMatePlayed(moveIndex: Int, moves: List<EvaluatedMove>): Boolean {
        val currentMove = moves.getOrNull(moveIndex) ?: return false
        val opponentMove = moves.getOrNull(moveIndex + 1) ?: return true
        val matingLines = currentMove.lines.filter { it.type == "mate" }
        if (matingLines.isEmpty()) return false
        val topMatingMoves = matingLines.mapNotNull { it.pv.firstOrNull() }
        val opponentPlayedMatingMove = opponentMove.uciMove in topMatingMoves
        val opponentBestLine = opponentMove.lines.firstOrNull { it.id == 1 }
        val keepsMate = opponentBestLine?.type == "mate"
        return opponentPlayedMatingMove && keepsMate
    }

    private fun gotMated(move: EvaluatedMove, moves: List<EvaluatedMove>, userPerspective: Boolean): String {
        val mateIn = abs(move.commentData.mateIn ?: 1)
        val moveIndex = moves.indexOfFirst { it.uciMove == move.uciMove && it.fen == move.fen }
        val matePlayed = wasMatePlayed(moveIndex, moves)
        val standardList = if (userPerspective) gotMatedYouStandard else gotMatedOpponentStandard
        val missedList = if (userPerspective) gotMatedYouMissed else gotMatedOpponentMissed
        val hardList = if (userPerspective) gotMatedYouHard else gotMatedOpponentHard

        val standard = standardList.random().replace("%s", mateIn.toString())
        if (!matePlayed) {
            return standard.replace(".", ", ${missedList.random()}")
        }
        if (mateIn <= 5) return standard
        return standard.replace(".", ", ${hardList.random()}")
    }

    private fun forced(move: EvaluatedMove, userPerspective: Boolean): String {
        val isWinning = (move.win > 57.0) == userPerspective
        return when {
            userPerspective && isWinning -> forcedYouWinning.random()
            userPerspective && !isWinning -> forcedYouLosing.random()
            !userPerspective && isWinning -> forcedOpponentWinning.random()
            else -> forcedOpponentLosing.random()
        }
    }

    private fun brilliant(move: EvaluatedMove, userPerspective: Boolean): String {
        val sacrificed = move.commentData.piecesViablyCapturable
        if (sacrificed.isEmpty()) return "Brilliant move!"
        val piece = sacrificed.first()
        val pieceName = when (piece.type) {
            PieceType.PAWN -> "pawn"
            PieceType.ROOK -> "rook"
            PieceType.KNIGHT -> "knight"
            PieceType.BISHOP -> "bishop"
            PieceType.QUEEN -> "queen"
            PieceType.KING -> "king"
        }
        val isActive = move.uciMove.length >= 4 && move.uciMove.substring(2, 4) == piece.square
        return if (userPerspective) {
            if (isActive) "The sacrifice of your $pieceName on ${piece.square} is a devastating tactic!"
            else "This move abandons your $pieceName on ${piece.square}, a brilliant sacrifice!"
        } else {
            if (isActive) "Your opponent finds the brilliant sacrifice $pieceName on ${piece.square}!"
            else "This move permits you to capture the $pieceName on ${piece.square}, a brilliant sacrifice!"
        }
    }

    fun annotateMove(move: EvaluatedMove, moves: List<EvaluatedMove>, userPerspective: Boolean): String {
        return when {
            move.commentType == CommentType.WON -> (if (userPerspective) winCommentsYou else winCommentsOpponent).random()
            move.commentType == CommentType.GOT_MATED -> gotMated(move, moves, userPerspective)
            move.commentType == CommentType.FORCED -> forced(move, userPerspective)
            move.classification == Classification.BRILLIANT -> brilliant(move, userPerspective)
            move.classification == Classification.GREAT -> "This is the only move that works here, nice find!"
            else -> "${move.moveSan} ${move.classification.comment}"
        }
    }

    fun annotateMoves(moves: List<EvaluatedMove>, perspective: PieceColor = PieceColor.WHITE) {
        val isWhite = perspective == PieceColor.WHITE
        for (i in moves.indices) {
            var userPerspective = i % 2 != 0
            if (isWhite) userPerspective = !userPerspective
            moves[i].comment = annotateMove(moves[i], moves, userPerspective)
        }
    }
}
