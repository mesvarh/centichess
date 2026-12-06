package com.mtk.centichess

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.mtk.centichess.data.GameListItem
import com.mtk.centichess.data.Platform
import com.mtk.centichess.data.TimeControlFilter
import com.mtk.centichess.ui.GamesTabUiState
import com.mtk.centichess.ui.MainViewModel
import com.mtk.centichess.ui.components.GamesTab
import com.mtk.centichess.ui.theme.CentichessTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GamesTabPgnExportRobolectricTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun gamesTab_copyPgnButtons_invokeCallbackForChessComAndLichessGames() {
        val chessComPgn = """
            [Event "Live Chess"]
            [Site "Chess.com"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 e5 2. Nf3 Nc6 1-0
        """.trimIndent()
        val lichessPgn = """
            [Event "Rated Blitz game"]
            [Site "https://lichess.org/abc12345"]
            [White "Alice"]
            [Black "Charlie"]
            [Result "0-1"]

            1. d4 d5 2. c4 e6 0-1
        """.trimIndent()

        val chessComGame = GameListItem(
            gameId = "cc_1",
            white = "Alice",
            whiteRating = 1500,
            black = "Bob",
            blackRating = 1520,
            result = "win",
            timeMs = 180000L,
            timeControl = TimeControlFilter.BLITZ,
            accuracy = "88.2",
            isWhite = true,
            rated = true,
            endTimeSeconds = 2000L,
            platform = Platform.CHESSCOM,
            pgn = chessComPgn
        )
        val lichessGame = GameListItem(
            gameId = "li_1",
            white = "Alice",
            whiteRating = 1600,
            black = "Charlie",
            blackRating = 1610,
            result = "loss",
            timeMs = 180000L,
            timeControl = TimeControlFilter.BLITZ,
            accuracy = "76.5",
            isWhite = true,
            rated = true,
            endTimeSeconds = 1900L,
            platform = Platform.LICHESS,
            pgn = lichessPgn
        )

        var copiedGame: GameListItem? = null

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
                GamesTab(
                    state = GamesTabUiState(
                        platform = Platform.CHESSCOM,
                        allGames = listOf(chessComGame, lichessGame),
                        filteredGames = listOf(chessComGame, lichessGame)
                    ),
                    onSelectPlatform = {},
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onApplyFilters = {},
                    onPgnTextChange = {},
                    onLoadPgn = { _, _ -> },
                    onSelectGame = {},
                    onLoadMore = {},
                    onCopyPgn = { copiedGame = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("copy_pgn_cc_1").assertIsDisplayed().performClick()
        assertEquals("cc_1", copiedGame?.gameId)

        composeTestRule.onNodeWithTag("copy_pgn_li_1").assertIsDisplayed().performClick()
        assertEquals("li_1", copiedGame?.gameId)
    }

    @Test
    fun mainViewModel_copyGamePgn_writesClipboardTextAndShowsSnackbar() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)
        val samplePgn = """
            [Event "Live Chess"]
            [Site "Chess.com"]
            [White "PlayerOne"]
            [Black "PlayerTwo"]
            [Result "1-0"]

            1. e4 c5 2. Nf3 d6 1-0
        """.trimIndent()
        val item = GameListItem(
            gameId = "cc_99",
            white = "PlayerOne",
            whiteRating = 1700,
            black = "PlayerTwo",
            blackRating = 1690,
            result = "win",
            timeMs = 300000L,
            timeControl = TimeControlFilter.BLITZ,
            accuracy = "91.0",
            isWhite = true,
            rated = true,
            endTimeSeconds = 3000L,
            platform = Platform.CHESSCOM,
            pgn = samplePgn
        )

        viewModel.copyGamePgn(item)

        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val copiedText = cm.primaryClip?.getItemAt(0)?.text?.toString()
        assertEquals(samplePgn, copiedText)
        assertEquals("PGN copied to clipboard", viewModel.uiState.value.snackbarMessage)
    }
}
