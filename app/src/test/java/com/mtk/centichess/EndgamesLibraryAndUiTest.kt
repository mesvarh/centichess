package com.mtk.centichess

import android.app.Application
import android.content.pm.ActivityInfo
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import com.mtk.centichess.endgames.ENDGAME_LIBRARY
import com.mtk.centichess.endgames.EndgameChapter
import com.mtk.centichess.endgames.EndgameDrillStatus
import com.mtk.centichess.endgames.EndgamesTabUiState
import com.mtk.centichess.ui.MainViewModel
import com.mtk.centichess.ui.components.EndgamesTab
import com.mtk.centichess.ui.theme.CentichessTheme
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EndgamesLibraryAndUiTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun endgameLibrary_containsOver100ValidPositionsAndLegalSolutionMoves() {
        assertTrue("Expected at least 100 endgames, got ${ENDGAME_LIBRARY.size}", ENDGAME_LIBRARY.size >= 100)
        assertEquals(ENDGAME_LIBRARY.size, ENDGAME_LIBRARY.map { it.id }.toSet().size)
        assertEquals(ENDGAME_LIBRARY.size, ENDGAME_LIBRARY.map { it.number }.toSet().size)

        val errors = mutableListOf<String>()
        ENDGAME_LIBRARY.forEachIndexed { idx, drill ->
            if (idx + 1 != drill.number) {
                errors.add("Sequential number mismatch at index $idx: ${drill.number}")
            }
            val board = ChessBoard()
            if (!board.load(drill.fen)) {
                errors.add("Invalid FEN for #${drill.number} ${drill.title}: ${drill.fen}")
                return@forEachIndexed
            }
            if (drill.solutionMovesSan.isEmpty()) {
                errors.add("Empty solution for #${drill.number} ${drill.title}")
            }
            drill.alternativeFirstMovesSan.forEach { altSan ->
                val altBoard = ChessBoard(drill.fen)
                if (altBoard.moveSan(altSan) == null) {
                    errors.add("Illegal alt move '$altSan' in #${drill.number} ${drill.title} (${drill.fen})")
                }
            }
            for ((moveIdx, san) in drill.solutionMovesSan.withIndex()) {
                val moved = board.moveSan(san)
                if (moved == null) {
                    errors.add("Illegal move #$moveIdx '$san' in #${drill.number} ${drill.title} (at FEN: ${board.fen()})")
                    break
                }
            }
        }
        assertTrue("Validation errors (${errors.size}):\n${errors.joinToString("\n")}", errors.isEmpty())
    }

    @Test
    fun mainViewModel_endgameDrillFlow_flipsForBlackAndSolvesOnCorrectMove() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)

        // Pick #77 Philidor (Black to move)
        val philidor = ENDGAME_LIBRARY.first { it.number == 77 }
        assertEquals(PieceColor.BLACK, philidor.playerColor)

        viewModel.startEndgameDrill(philidor)
        val started = viewModel.uiState.value
        assertTrue(started.flipped)
        assertEquals(philidor.fen, started.boardFen)
        assertEquals(EndgameDrillStatus.READY, started.endgamesTab.activeDrillState?.status)

        // Show hint and reveal
        viewModel.showEndgameHint()
        assertTrue(viewModel.uiState.value.arrows.isNotEmpty())

        viewModel.revealEndgameSolution()
        assertEquals(EndgameDrillStatus.REVEALED, viewModel.uiState.value.endgamesTab.activeDrillState?.status)

        // Retry resets cleanly
        viewModel.retryEndgameDrill()
        assertEquals(EndgameDrillStatus.READY, viewModel.uiState.value.endgamesTab.activeDrillState?.status)
        assertTrue(viewModel.uiState.value.arrows.isEmpty())

        // Play #100 (1-move winning Queen trade) via board click
        val eg100 = ENDGAME_LIBRARY.first { it.number == 100 }
        viewModel.startEndgameDrill(eg100)
        // Qe1+ -> e2 to e1
        viewModel.onPieceDragged("e2", "e1")
        val afterMove = viewModel.uiState.value
        assertEquals(EndgameDrillStatus.SOLVED, afterMove.endgamesTab.activeDrillState?.status)
        assertTrue(eg100.id in afterMove.endgamesTab.solvedIds)
    }

    @Test
    fun firstTenEndings_matchBookPositionsAndOpponentFirstDrillsWork() {
        val eg1 = ENDGAME_LIBRARY.first { it.number == 1 }
        val eg4 = ENDGAME_LIBRARY.first { it.number == 4 }
        val eg7 = ENDGAME_LIBRARY.first { it.number == 7 }
        val eg9 = ENDGAME_LIBRARY.first { it.number == 9 }
        val eg10 = ENDGAME_LIBRARY.first { it.number == 10 }

        assertEquals("6k1/8/8/8/8/8/P7/7K w - - 0 1", eg1.fen)
        assertEquals("8/8/8/8/8/6kp/8/6K1 w - - 0 1", eg4.fen)
        assertEquals(EndgameChapter.BASIC, eg7.chapter)
        assertEquals(PieceColor.BLACK, eg7.playerColor)
        assertEquals(PieceColor.BLACK, eg9.playerColor)
        assertEquals(EndgameChapter.KNIGHT, eg10.chapter)
        assertEquals("8/K7/8/8/8/1k6/1N1p4/8 w - - 0 1", eg10.fen)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)

        // Test #9: White auto-plays 1. Nf3, then user plays 1... Kxf3 to solve
        viewModel.startEndgameDrill(eg9)
        assertTrue(viewModel.uiState.value.flipped)
        assertEquals(EndgameDrillStatus.OPPONENT_THINKING, viewModel.uiState.value.endgamesTab.activeDrillState?.status)

        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))
        val ready9 = viewModel.uiState.value.endgamesTab.activeDrillState!!
        assertEquals(EndgameDrillStatus.READY, ready9.status)
        assertEquals(1, ready9.currentPlyIndex)
        assertEquals(listOf("Nf3"), ready9.playedMovesSan)

        viewModel.onPieceDragged("g3", "f3")
        val solved9 = viewModel.uiState.value.endgamesTab.activeDrillState!!
        assertEquals(EndgameDrillStatus.SOLVED, solved9.status)
        assertTrue(eg9.id in viewModel.uiState.value.endgamesTab.solvedIds)

        // Test #7: White auto-plays 1. Ra8+, then user can play 1... Bg8
        viewModel.startEndgameDrill(eg7)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))
        val ready7 = viewModel.uiState.value.endgamesTab.activeDrillState!!
        assertEquals(EndgameDrillStatus.READY, ready7.status)
        assertEquals(listOf("Ra8+"), ready7.playedMovesSan)
        viewModel.onPieceDragged("b3", "g8")
        assertEquals(EndgameDrillStatus.OPPONENT_THINKING, viewModel.uiState.value.endgamesTab.activeDrillState?.status)
    }

    @Test
    fun endingsElevenToTwenty_matchChaptersAndHandleOpponentFirstPromotion() {
        val eg11 = ENDGAME_LIBRARY.first { it.number == 11 }
        val eg14 = ENDGAME_LIBRARY.first { it.number == 14 }
        val eg16 = ENDGAME_LIBRARY.first { it.number == 16 }
        val eg19 = ENDGAME_LIBRARY.first { it.number == 19 }
        val eg20 = ENDGAME_LIBRARY.first { it.number == 20 }

        assertEquals(EndgameChapter.KNIGHT, eg11.chapter)
        assertEquals(PieceColor.BLACK, eg11.playerColor)
        assertEquals(EndgameChapter.KNIGHT, eg14.chapter)
        assertEquals(EndgameChapter.BASIC, eg16.chapter)
        assertEquals(EndgameChapter.BASIC, eg19.chapter)
        assertEquals(PieceColor.BLACK, eg19.playerColor)
        assertEquals(EndgameChapter.BASIC, eg20.chapter)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)

        // #19 starts on White's trick move (Qe6), auto-plays it, then Black promotes b2->b1=Q
        viewModel.startEndgameDrill(eg19)
        assertTrue(viewModel.uiState.value.flipped)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450))
        val ready19 = viewModel.uiState.value.endgamesTab.activeDrillState!!
        assertEquals(EndgameDrillStatus.READY, ready19.status)
        assertEquals(listOf("Qe6"), ready19.playedMovesSan)

        viewModel.onPieceDragged("b2", "b1")
        assertNotNull(viewModel.uiState.value.pendingPromotion)
        viewModel.confirmPromotion(PieceType.QUEEN)
        assertEquals(EndgameDrillStatus.OPPONENT_THINKING, viewModel.uiState.value.endgamesTab.activeDrillState?.status)
    }

    @Test
    fun endgamesTab_rendersListAndActiveDrill() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = app.packageName
                name = ComponentActivity::class.java.name
            }
        )
        var selectedId: String? = null
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent {
            CentichessTheme {
                EndgamesTab(
                    state = EndgamesTabUiState(
                        selectedChapter = EndgameChapter.ROOK_PAWN
                    ),
                    onSearchQueryChange = {},
                    onSelectChapter = {},
                    onSelectStatusFilter = {},
                    onSelectDrill = { selectedId = it.id },
                    onCloseDrill = {},
                    onHintClick = {},
                    onRevealClick = {},
                    onRetryClick = {},
                    onNextClick = {},
                    onStartSparring = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("endgames_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("endgames_header_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("endgame_card_eg_077").assertIsDisplayed().performClick()
        assertEquals("eg_077", selectedId)
    }
}
