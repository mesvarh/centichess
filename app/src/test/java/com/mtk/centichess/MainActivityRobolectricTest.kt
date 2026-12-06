package com.mtk.centichess

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-port")
    fun mainActivity_rendersPortraitAndSwitchesAllTabsWithoutCrashing() {
        composeTestRule.waitForIdle()

        // Verify primary chrome, evaluation bar, chessboard, and report tab render cleanly
        composeTestRule.onNodeWithTag("app_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("evaluation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chessboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("controls_bar").assertIsDisplayed()

        // Switch to Moves tab
        composeTestRule.onNodeWithTag("tab_button_moves").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("moves_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("move_info_card").assertIsDisplayed()

        // Switch to Games tab and toggle PGN platform tab
        composeTestRule.onNodeWithTag("tab_button_games").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("games_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("platform_tab_pgn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pgn_input_field").assertIsDisplayed()

        // Switch to Opening Fixer tab and toggle platform & depth
        composeTestRule.onNodeWithTag("tab_button_fixer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("opening_fixer_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fixer_intro_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fixer_platform_lichess").performClick()
        composeTestRule.onNodeWithTag("fixer_depth_12").performClick()
        composeTestRule.waitForIdle()

        // Scroll section tabs to Endgames tab
        composeTestRule.onNodeWithTag("tab_button_endgames").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("endgames_tab").assertIsDisplayed()

        // Scroll to Settings tab
        composeTestRule.onNodeWithTag("tab_button_settings").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_tab").assertIsDisplayed()

        // Switch back to Report tab and flip board via quick menu
        composeTestRule.onNodeWithTag("tab_button_report").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_flip_board").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chessboard").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h470dp-port")
    fun mainActivity_rendersCompactPortraitWithoutCollapsingSidebar() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chessboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_tab").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h480dp-land")
    fun mainActivity_rendersWideLandscapeLayoutWithoutCrashing() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("evaluation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chessboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sidebar_pane").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report_tab").assertIsDisplayed()
    }
}
