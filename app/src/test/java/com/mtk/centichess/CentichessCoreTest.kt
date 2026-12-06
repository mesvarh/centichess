package com.mtk.centichess

import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedLine
import com.mtk.centichess.classification.EvaluatedMove
import com.mtk.centichess.classification.EvaluationMath
import com.mtk.centichess.classification.GameClassifier
import com.mtk.centichess.classification.GamePhase
import com.mtk.centichess.classification.MoveClassifier
import com.mtk.centichess.data.MoveTree
import com.mtk.centichess.evaluation.StockfishEngineManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CentichessCoreTest {

    @Test
    fun chessBoard_startingPositionAndLegalMoves() {
        val board = ChessBoard()
        assertEquals(PieceColor.WHITE, board.turn())
        assertEquals(20, board.legalMoves().size)

        val e4 = board.moveSan("e4")
        assertNotNull(e4)
        assertEquals("e2", e4?.from)
        assertEquals("e4", e4?.to)
        assertEquals(PieceColor.BLACK, board.turn())
        assertEquals(20, board.legalMoves().size)
    }

    @Test
    fun chessBoard_enPassantAndCastling() {
        val board = ChessBoard()
        listOf("e4", "a6", "e5", "d5").forEach { assertNotNull(board.moveSan(it)) }
        val epMove = board.moveSan("exd6")
        assertNotNull(epMove)
        assertTrue(epMove!!.isEnPassant)
        assertEquals(null, board.get("d5"))

        val castleBoard = ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val ksCastle = castleBoard.moveSan("O-O")
        assertNotNull(ksCastle)
        assertTrue(ksCastle!!.isKingSideCastle)
        assertEquals(PieceType.KING, castleBoard.get("g1")?.type)
        assertEquals(PieceType.ROOK, castleBoard.get("f1")?.type)
    }

    @Test
    fun chessBoard_pgnParsingAndClockExtraction() {
        val samplePgn = """
            [Event "Live Chess"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]
            [TimeControl "180+2"]

            1. e4 {[%clk 0:03:01.5]} e5 {[%clk 0:02:59.0]} 2. Nf3 {[%clk 0:02:58.2]} Nc6 {[%clk 0:02:55.4]} 1-0
        """.trimIndent()

        val tree = MoveTree()
        val history = tree.buildFromPgn(samplePgn)
        assertEquals(4, history.size)
        assertEquals(5, tree.mainline.size) // root + 4 moves
        assertEquals("0:03:01.5", tree.mainline[1].clock)
        assertEquals("0:02:59.0", tree.mainline[2].clock)
        assertEquals("0:02:58.2", tree.mainline[3].clock)
        assertEquals("0:02:55.4", tree.mainline[4].clock)
    }

    @Test
    fun moveTree_variationsBranchingAndNavigation() {
        val tree = MoveTree()
        tree.buildFromPgn("1. e4 e5 2. Nf3 Nc6")
        val afterE4 = tree.mainline[1]
        tree.navigateTo(afterE4.id)

        val altBoard = ChessBoard(afterE4.fen)
        val c5 = altBoard.moveSan("c5")!!
        val varNode = tree.addMove(c5, afterE4.id)!!
        assertFalse(varNode.isMainline)
        assertEquals("c5", varNode.san)
        assertEquals(1, afterE4.children.size)

        val path = tree.getPathToNode(varNode.id)
        assertEquals(listOf("e4", "c5"), path.map { it.san })
    }

    @Test
    fun stockfishInterpret_invertsBlackNegamaxScores() {
        val blackFen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"
        val uci = listOf(
            "info depth 12 seldepth 16 multipv 1 score cp 35 nodes 1000 pv e7e5 g1f3",
            "info depth 12 seldepth 15 multipv 2 score cp 20 nodes 1000 pv c7c5 g1f3",
            "bestmove e7e5 ponder g1f3"
        )
        val lines = StockfishEngineManager.interpret(uci, blackFen, 12)
        assertEquals(2, lines.size)
        assertEquals(-35, lines[0].score)
        assertEquals("e7e5", lines[0].uciMove)
        assertEquals(-20, lines[1].score)
    }

    @Test
    fun moveClassifier_classifiesBestForcedAndBlunderMoves() {
        val rootFen = ChessBoard.DEFAULT_FEN
        val afterE4Fen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"

        val prev = EvaluatedMove(
            moveSan = "",
            fen = rootFen,
            uciMove = "",
            lines = listOf(
                EvaluatedLine(1, "e2e4", 14, 30, "cp", listOf("e2e4")),
                EvaluatedLine(2, "d2d4", 14, 25, "cp", listOf("d2d4"))
            )
        )
        val bestPlayed = EvaluatedMove(
            moveSan = "e4",
            fen = afterE4Fen,
            uciMove = "e2e4",
            lines = listOf(
                EvaluatedLine(1, "e7e5", 14, 28, "cp", listOf("e7e5")),
                EvaluatedLine(2, "c7c5", 14, 32, "cp", listOf("c7c5"))
            )
        )
        assertEquals(Classification.PERFECT, MoveClassifier.classifyMove(bestPlayed, prev, listOf("e4")))

        val forcedPrev = prev.copy(lines = listOf(EvaluatedLine(1, "e2e4", 14, 30, "cp", listOf("e2e4"))))
        val forcedMove = bestPlayed.copy()
        assertEquals(Classification.FORCED, MoveClassifier.classifyMove(forcedMove, forcedPrev, listOf("e4")))

        val blunderMove = EvaluatedMove(
            moveSan = "g4",
            fen = "rnbqkbnr/pppppppp/8/8/6P1/8/PPPPPP1P/RNBQKBNR b KQkq - 0 1",
            uciMove = "g2g4",
            lines = listOf(
                EvaluatedLine(1, "e7e5", 14, -400, "cp", listOf("e7e5")),
                EvaluatedLine(2, "d7d5", 14, -350, "cp", listOf("d7d5"))
            )
        )
        assertEquals(Classification.BLUNDER, MoveClassifier.classifyMove(blunderMove, prev, listOf("g4")))
    }

    @Test
    fun gamePhaseAndClassifier_detectsTransitionsAndSummary() {
        val board = ChessBoard()
        val pgn = "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. d3 b5 7. Bb3 d6 8. c3 O-O"
        assertTrue(board.loadPgn(pgn))
        val phases = GamePhase.getPhases(board.historySan())
        assertTrue(phases.isNotEmpty())

        val evals = listOf(0.5, 0.52, 0.48, 0.88, 0.9, 0.92)
        val summary = GameClassifier.classifyGame(evals, perspective = "w", gameResult = "1-0")
        assertEquals("blunder_decided", summary.classification)
        assertTrue(summary.message.isNotBlank())
        assertEquals(50.0, EvaluationMath.scoreToPercentage(0), 0.01)
    }

    @Test
    fun openingFixerAnalyzer_extractsMovesAndEvaluatesPlayerLosses() {
        val item = com.mtk.centichess.data.GameListItem(
            gameId = "g1",
            white = "Hero",
            whiteRating = 1500,
            black = "Villain",
            blackRating = 1500,
            result = "loss",
            timeMs = 180000L,
            timeControl = com.mtk.centichess.data.TimeControlFilter.BLITZ,
            accuracy = "-",
            isWhite = true,
            rated = true,
            endTimeSeconds = 1000L,
            platform = com.mtk.centichess.data.Platform.CHESSCOM,
            pgn = """
                [White "Hero"]
                [Black "Villain"]
                [Result "0-1"]
                [Opening "Italian Game"]

                1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Nxd5 0-1
            """.trimIndent()
        )
        val extracted = com.mtk.centichess.openingfixer.OpeningFixerAnalyzer.extractOpeningMovesFromGames(
            games = listOf(item),
            openingBook = null
        )
        assertEquals(1, extracted.size)
        assertEquals(5, extracted[0].playerMoves.size)
        assertEquals("e4", extracted[0].playerMoves[0].playedSan)
        assertEquals("Italian Game", extracted[0].openingName)

        // Verify eval loss computation for top move vs blunder
        val beforeLines = listOf(
            EvaluatedLine(1, "d2d4", 10, 40, "cp", listOf("d2d4")),
            EvaluatedLine(2, "b1c3", 10, 20, "cp", listOf("b1c3"))
        )
        val afterBlunder = listOf(
            EvaluatedLine(1, "d7d5", 10, -220, "cp", listOf("d7d5"))
        )
        val lossOutcome = com.mtk.centichess.openingfixer.OpeningFixerAnalyzer.evaluatePlayerMoveLoss(
            beforeLines = beforeLines,
            afterLines = afterBlunder,
            playedUci = "g1f3",
            playerIsWhite = true
        )
        assertNotNull(lossOutcome)
        assertEquals(260, lossOutcome!!.evalLossCp)
        assertEquals("d2d4", lossOutcome.bestMoveUci)
    }
}
