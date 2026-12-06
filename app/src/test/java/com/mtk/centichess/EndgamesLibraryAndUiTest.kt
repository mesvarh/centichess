package com.mtk.centichess

import android.app.Application
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.endgames.ENDGAME_LIBRARY
import com.mtk.centichess.endgames.EndgameChapter
import com.mtk.centichess.endgames.EndgameDrillStatus
import com.mtk.centichess.endgames.EndgamesTabUiState
import com.mtk.centichess.ui.MainViewModel
import com.mtk.centichess.ui.components.EndgamesTab
import com.mtk.centichess.ui.theme.CentichessTheme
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
