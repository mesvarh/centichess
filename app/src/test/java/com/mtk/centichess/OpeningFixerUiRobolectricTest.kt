package com.mtk.centichess

import android.app.Application
import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.data.Platform
import com.mtk.centichess.data.TimeControlFilter
import com.mtk.centichess.openingfixer.DrillFeedbackStatus
import com.mtk.centichess.openingfixer.OpeningDrillState
import com.mtk.centichess.openingfixer.OpeningFixerUiState
import com.mtk.centichess.openingfixer.OpeningMistakeGroup
import com.mtk.centichess.openingfixer.OpeningMistakeOccurrence
import com.mtk.centichess.openingfixer.OpeningMistakeSeverity
import com.mtk.centichess.ui.components.OpeningFixerTab
import com.mtk.centichess.ui.theme.CentichessTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpeningFixerUiRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-port")
    fun openingFixerTab_displaysPlayerInfoInSummaryDrillAndMistakeCards() {
        val occ = OpeningMistakeOccurrence(
            gameId = "g1",
            whiteName = "HeroPlayer",
            whiteRating = 1580,
            blackName = "VillainPlayer",
            blackRating = 1620,
            opponent = "VillainPlayer",
            opponentRating = 1620,
            gameResult = "loss",
            timeControl = TimeControlFilter.BLITZ,
            accuracy = "78.4",
            platform = Platform.LICHESS,
            endTimeSeconds = 1000L,
            pgn = "1. e4 e5 2. Qh5 Nc6 0-1",
            plyIndex = 2,
            moveNumber = 2,
            playerColor = PieceColor.WHITE,
            playedSan = "Qh5",
            playedUci = "d1h5",
            evalLossCp = 120
        )
        val group = OpeningMistakeGroup(
            id = "m1",
            openingName = "King's Pawn Game",
            playerColor = PieceColor.WHITE,
            moveNumber = 2,
            plyIndex = 2,
            beforeFen = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2",
            opponentLastMoveSquares = "e7" to "e5",
            moveHistorySan = listOf("e4", "e5"),
            playedSan = "Qh5",
            playedUci = "d1h5",
            bestMoveSan = "Nf3",
            bestMoveUci = "g1f3",
            bestLinePvSan = listOf("2. Nf3", "Nc6"),
            topMovesLossCp = mapOf("g1f3" to 0),
            evalBeforeWhiteCp = 30,
            evalAfterWhiteCp = -90,
            evalLossCp = 120,
            isMateThreat = false,
            severity = OpeningMistakeSeverity.MISTAKE,
            occurrences = listOf(occ)
        )
        val drill = OpeningDrillState(
            mistakeId = "m1",
            boardFen = group.beforeFen,
            flipped = false,
            lastMoveSquares = group.opponentLastMoveSquares,
            classificationBadge = null,
            arrows = emptyList(),
            status = DrillFeedbackStatus.PROMPT,
            feedbackMessage = "Move 2: You played Qh5. Play the fix on the board!"
        )
        val uiState = OpeningFixerUiState(
            platform = Platform.LICHESS,
            username = "HeroPlayer",
            hasScanned = true,
            gamesScannedCount = 12,
            scanWins = 7,
            scanDraws = 1,
            scanLosses = 4,
            mistakeGroups = listOf(group),
            selectedMistakeId = "m1",
            selectedOccurrenceIndex = 0,
            drillState = drill
        )

        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = app.packageName
                name = ComponentActivity::class.java.name
            }
        )
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent {
            CentichessTheme {
                OpeningFixerTab(
                    state = uiState,
                    onSelectPlatform = {},
                    onUsernameChange = {},
                    onSelectDepth = {},
                    onScanClick = {},
                    onCancelScan = {},
                    onSelectColorFilter = {},
                    onSelectSort = {},
                    onToggleRepertoire = {},
                    onSelectMistake = {},
                    onSelectOccurrence = {},
                    onHintClick = {},
                    onRevealClick = {},
                    onRetryClick = {},
                    onNextClick = {},
                    onOpenGameClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("fixer_player_header").assertIsDisplayed()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("HeroPlayer") and
                androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fixer_player_header"))
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Lichess · 7W 1D 4L").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fixer_drill_players_row").assertIsDisplayed()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("vs VillainPlayer (1620)") and
                androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.hasTestTag("fixer_drill_players_row"))
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("You: 1580 · 78.4% · Loss").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fixer_mistake_card_m1").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-port")
    fun openingFixerTab_rendersPracticeModeWhenActive() {
        val practice = com.mtk.centichess.openingfixer.OpeningPracticeState(
            mistakeId = "demo_italian_fried_liver",
            lineIndex = 0,
            totalLines = 3,
            startFromBeginning = true,
            playerColor = PieceColor.BLACK,
            openingName = "Italian Game: Two Knights Defense",
            targetMovesSan = listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5", "d5"),
            playedMovesSan = listOf("e4", "e5", "Nf3", "Nc6"),
            currentPlyIndex = 4,
            criticalPlyIndex = 7,
            status = com.mtk.centichess.openingfixer.PracticeStatus.READY_TO_MOVE,
            evalScoreCp = 35,
            streak = 2
        )
        val uiState = OpeningFixerUiState(
            platform = Platform.CHESSCOM,
            username = "MagnusPlayer",
            hasScanned = true,
            isPracticeModeActive = true,
            practiceState = practice
        )

        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app.packageManager).addOrUpdateActivity(
            ActivityInfo().apply {
                packageName = app.packageName
                name = ComponentActivity::class.java.name
            }
        )
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent {
            CentichessTheme {
                OpeningFixerTab(
                    state = uiState,
                    onSelectPlatform = {},
                    onUsernameChange = {},
                    onSelectDepth = {},
                    onScanClick = {},
                    onCancelScan = {},
                    onSelectColorFilter = {},
                    onSelectSort = {},
                    onToggleRepertoire = {},
                    onSelectMistake = {},
                    onSelectOccurrence = {},
                    onHintClick = {},
                    onRevealClick = {},
                    onRetryClick = {},
                    onNextClick = {},
                    onOpenGameClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("fixer_practice_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_exit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_streak_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_toggle_mode_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_opening_info").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_move_history").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_feedback_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("practice_action_row").assertIsDisplayed()
    }
}

