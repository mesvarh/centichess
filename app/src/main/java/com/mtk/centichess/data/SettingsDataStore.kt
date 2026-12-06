package com.mtk.centichess.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mtk.centichess.evaluation.EngineType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "centichess_settings")

data class BoardThemePreset(
    val id: String,
    val label: String,
    val lightColor: Color,
    val darkColor: Color
)

data class PieceThemePreset(
    val folder: String,
    val label: String
)

data class AppSettings(
    val boardThemeId: String = "green",
    val lightSquareColor: Color = Color(0xFFE0E0E0),
    val darkSquareColor: Color = Color(0xFF6EA176),
    val pieceTheme: String = "cburnett",
    val engineType: EngineType = EngineType.STOCKFISH_17_LITE,
    val engineDepth: Int = 14,
    val variationEngineDepth: Int = 14,
    val showBoardLabels: Boolean = true,
    val audioEnabled: Boolean = true,
    val lastUserChessCom: String = "",
    val lastUserLichess: String = "",
    val lastPgn: String = "",
    val solvedEndgameIds: Set<String> = emptySet()
)

class SettingsDataStore(private val context: Context) {

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val lightInt = prefs[KEY_LIGHT_COLOR]
        val darkInt = prefs[KEY_DARK_COLOR]
        AppSettings(
            boardThemeId = prefs[KEY_BOARD_THEME] ?: "green",
            lightSquareColor = lightInt?.let { Color(it) } ?: Color(0xFFE0E0E0),
            darkSquareColor = darkInt?.let { Color(it) } ?: Color(0xFF6EA176),
            pieceTheme = prefs[KEY_PIECE_THEME] ?: "cburnett",
            engineType = EngineType.fromId(prefs[KEY_ENGINE_TYPE]),
            engineDepth = (prefs[KEY_ENGINE_DEPTH] ?: 14).coerceIn(2, 24),
            variationEngineDepth = (prefs[KEY_VARIATION_DEPTH] ?: 14).coerceIn(2, 24),
            showBoardLabels = prefs[KEY_SHOW_LABELS] ?: true,
            audioEnabled = prefs[KEY_AUDIO_ENABLED] ?: true,
            lastUserChessCom = prefs[KEY_LAST_USER_CHESSCOM] ?: "",
            lastUserLichess = prefs[KEY_LAST_USER_LICHESS] ?: "",
            lastPgn = prefs[KEY_LAST_PGN] ?: "",
            solvedEndgameIds = prefs[KEY_SOLVED_ENDGAMES] ?: emptySet()
        )
    }

    suspend fun selectBoardTheme(preset: BoardThemePreset) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BOARD_THEME] = preset.id
            prefs[KEY_LIGHT_COLOR] = preset.lightColor.toArgb()
            prefs[KEY_DARK_COLOR] = preset.darkColor.toArgb()
        }
    }

    suspend fun setCustomBoardColors(light: Color, dark: Color) {
        val matchingPreset = BOARD_THEMES.firstOrNull {
            it.lightColor.toArgb() == light.toArgb() && it.darkColor.toArgb() == dark.toArgb()
        }
        context.dataStore.edit { prefs ->
            prefs[KEY_BOARD_THEME] = matchingPreset?.id ?: "custom"
            prefs[KEY_LIGHT_COLOR] = light.toArgb()
            prefs[KEY_DARK_COLOR] = dark.toArgb()
        }
    }

    suspend fun setPieceTheme(folder: String) {
        context.dataStore.edit { it[KEY_PIECE_THEME] = folder }
    }

    suspend fun setEngineType(engineType: EngineType) {
        context.dataStore.edit { it[KEY_ENGINE_TYPE] = engineType.id }
    }

    suspend fun setEngineDepth(depth: Int) {
        context.dataStore.edit { it[KEY_ENGINE_DEPTH] = depth.coerceIn(2, 24) }
    }

    suspend fun setVariationEngineDepth(depth: Int) {
        context.dataStore.edit { it[KEY_VARIATION_DEPTH] = depth.coerceIn(2, 24) }
    }

    suspend fun setShowBoardLabels(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_LABELS] = enabled }
    }

    suspend fun setAudioEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUDIO_ENABLED] = enabled }
    }

    suspend fun setLastSearch(platform: Platform, value: String) {
        context.dataStore.edit { prefs ->
            when (platform) {
                Platform.CHESSCOM -> prefs[KEY_LAST_USER_CHESSCOM] = value
                Platform.LICHESS -> prefs[KEY_LAST_USER_LICHESS] = value
                Platform.PGN -> prefs[KEY_LAST_PGN] = value
            }
        }
    }

    suspend fun markEndgameSolved(drillId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_SOLVED_ENDGAMES] ?: emptySet()
            prefs[KEY_SOLVED_ENDGAMES] = current + drillId
        }
    }

    companion object {
        private val KEY_BOARD_THEME = stringPreferencesKey("board_theme")
        private val KEY_LIGHT_COLOR = intPreferencesKey("board_light_color")
        private val KEY_DARK_COLOR = intPreferencesKey("board_dark_color")
        private val KEY_PIECE_THEME = stringPreferencesKey("piece_theme")
        private val KEY_ENGINE_TYPE = stringPreferencesKey("engine_type")
        private val KEY_ENGINE_DEPTH = intPreferencesKey("engine_depth")
        private val KEY_VARIATION_DEPTH = intPreferencesKey("variation_engine_depth")
        private val KEY_SHOW_LABELS = booleanPreferencesKey("show_board_labels")
        private val KEY_AUDIO_ENABLED = booleanPreferencesKey("audio_enabled")
        private val KEY_LAST_USER_CHESSCOM = stringPreferencesKey("last_user_chesscom")
        private val KEY_LAST_USER_LICHESS = stringPreferencesKey("last_user_lichess")
        private val KEY_LAST_PGN = stringPreferencesKey("last_pgn")
        private val KEY_SOLVED_ENDGAMES = stringSetPreferencesKey("solved_endgame_ids")

        val BOARD_THEMES = listOf(
            BoardThemePreset("classic", "Classic", Color(0xFFF0D9B5), Color(0xFFB58863)),
            BoardThemePreset("green", "Green", Color(0xFFE0E0E0), Color(0xFF6EA176)),
            BoardThemePreset("blue", "Blue", Color(0xFFDEE3E6), Color(0xFF8CA2AD)),
            BoardThemePreset("purple", "Purple", Color(0xFFE8E4F0), Color(0xFF9B7AA0)),
            BoardThemePreset("red", "Red", Color(0xFFFFE6E6), Color(0xFFCC5555)),
            BoardThemePreset("orange", "Orange", Color(0xFFFFE6E6), Color(0xFFCD8042))
        )

        val PIECE_THEMES = listOf(
            PieceThemePreset("cburnett", "Classic"),
            PieceThemePreset("alpha", "Alpha"),
            PieceThemePreset("anarcandy", "Anarcandy"),
            PieceThemePreset("caliente", "Caliente"),
            PieceThemePreset("california", "California"),
            PieceThemePreset("cardinal", "Cardinal"),
            PieceThemePreset("celtic", "Celtic"),
            PieceThemePreset("chess7", "Chess7"),
            PieceThemePreset("chessnut", "Chessnut"),
            PieceThemePreset("companion", "Companion"),
            PieceThemePreset("cooke", "Cooke"),
            PieceThemePreset("dubrovny", "Dubrovny"),
            PieceThemePreset("fantasy", "Fantasy"),
            PieceThemePreset("firi", "Firi"),
            PieceThemePreset("fresca", "Fresca"),
            PieceThemePreset("gioco", "Gioco"),
            PieceThemePreset("governor", "Governor"),
            PieceThemePreset("horsey", "Horsey"),
            PieceThemePreset("icpieces", "IC Pieces"),
            PieceThemePreset("kiwen-suwi", "Kiwen Suwi"),
            PieceThemePreset("kosal", "Kosal"),
            PieceThemePreset("leipzig", "Leipzig"),
            PieceThemePreset("maestro", "Maestro"),
            PieceThemePreset("merida", "Merida"),
            PieceThemePreset("monarchy", "Monarchy"),
            PieceThemePreset("mpchess", "MP Chess"),
            PieceThemePreset("pirouetti", "Pirouetti"),
            PieceThemePreset("pixel", "Pixel"),
            PieceThemePreset("reillycraig", "Reilly Craig"),
            PieceThemePreset("rhosgfx", "Rhos GFX"),
            PieceThemePreset("riohacha", "Riohacha"),
            PieceThemePreset("shapes", "Shapes"),
            PieceThemePreset("spatial", "Spatial"),
            PieceThemePreset("staunty", "Staunty"),
            PieceThemePreset("tatiana", "Tatiana"),
            PieceThemePreset("xkcd", "XKCD")
        )
    }
}
