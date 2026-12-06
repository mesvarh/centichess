package com.mtk.centichess.openingfixer

import androidx.compose.ui.graphics.Color
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.data.Platform
import com.mtk.centichess.data.TimeControlFilter

enum class OpeningMistakeSeverity(
    val label: String,
    val classification: Classification,
    val color: Color
) {
    BLUNDER("Blunder", Classification.BLUNDER, Classification.BLUNDER.color),
    MISTAKE("Mistake", Classification.MISTAKE, Classification.MISTAKE.color),
    INACCURACY("Inaccuracy", Classification.INACCURACY, Classification.INACCURACY.color)
}

enum class ColorFilter(val label: String) {
    ALL("All"),
    WHITE("White"),
    BLACK("Black")
}

enum class FixerSort(val label: String) {
    IMPACT("Top Impact"),
    FREQUENCY("Most Frequent"),
    SEVERITY("Biggest Drop")
}

data class OpeningMistakeOccurrence(
    val gameId: String,
    val whiteName: String,
    val whiteRating: Int,
    val blackName: String,
    val blackRating: Int,
    val opponent: String,
    val opponentRating: Int,
    val gameResult: String,
    val timeControl: TimeControlFilter,
    val accuracy: String,
    val platform: Platform,
    val endTimeSeconds: Long,
    val pgn: String,
    val plyIndex: Int,
    val moveNumber: Int,
    val playerColor: PieceColor,
    val playedSan: String,
    val playedUci: String,
    val evalLossCp: Int
)

data class OpeningMistakeGroup(
    val id: String,
    val openingName: String,
    val playerColor: PieceColor,
    val moveNumber: Int,
    val plyIndex: Int,
    val beforeFen: String,
    val opponentLastMoveSquares: Pair<String, String>?,
    val moveHistorySan: List<String>,
    val playedSan: String,
    val playedUci: String,
    val bestMoveSan: String,
    val bestMoveUci: String,
    val bestLinePvSan: List<String>,
    val topMovesLossCp: Map<String, Int>,
    val evalBeforeWhiteCp: Int,
    val evalAfterWhiteCp: Int,
    val evalLossCp: Int,
    val isMateThreat: Boolean,
    val severity: OpeningMistakeSeverity,
    val occurrences: List<OpeningMistakeOccurrence>
) {
    val frequency: Int get() = occurrences.size
    val impactScore: Int get() = frequency * evalLossCp
}

data class OpeningSummaryStat(
    val openingName: String,
    val playerColor: PieceColor,
    val gamesPlayed: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val mistakeCount: Int
)

data class OpeningScanResult(
    val gamesScanned: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val mistakeGroups: List<OpeningMistakeGroup>,
    val openingStats: List<OpeningSummaryStat>
)

enum class DrillFeedbackStatus {
    PROMPT,
    HINT,
    WRONG_MOVE,
    ORIGINAL_MISTAKE,
    FIXED,
    REVEALED
}

enum class PracticeStatus {
    READY_TO_MOVE,
    OPPONENT_THINKING,
    WRONG_MOVE,
    ORIGINAL_MISTAKE,
    LINE_MASTERED,
    SPARRING,
    SESSION_COMPLETE
}

data class OpeningPracticeState(
    val mistakeId: String,
    val lineIndex: Int = 0,
    val totalLines: Int = 1,
    val startFromBeginning: Boolean = true,
    val playerColor: PieceColor = PieceColor.WHITE,
    val openingName: String = "",
    val boardFen: String = com.mtk.centichess.chess.ChessBoard.DEFAULT_FEN,
    val targetMovesSan: List<String> = emptyList(),
    val playedMovesSan: List<String> = emptyList(),
    val currentPlyIndex: Int = 0,
    val criticalPlyIndex: Int = 0,
    val status: PracticeStatus = PracticeStatus.READY_TO_MOVE,
    val evalScoreCp: Int = 0,
    val feedbackClassification: Classification? = null,
    val lastMoveSquares: Pair<String, String>? = null,
    val classificationBadge: Pair<String, Classification>? = null,
    val arrows: List<Pair<String, String>> = emptyList(),
    val feedbackTitle: String = "Your Turn",
    val feedbackMessage: String = "Play the opening moves on the board.",
    val streak: Int = 0,
    val linesMasteredCount: Int = 0,
    val isEngineEvaluating: Boolean = false,
    val isOpponentThinking: Boolean = false,
    val isSparring: Boolean = false,
    val hintMoveSan: String? = null
)

val DEMO_MISTAKE_GROUP: OpeningMistakeGroup by lazy {
    OpeningMistakeGroup(
        id = "demo_italian_fried_liver",
        openingName = "Italian Game: Two Knights Defense",
        playerColor = PieceColor.BLACK,
        moveNumber = 4,
        plyIndex = 7,
        beforeFen = "r1bqkb1r/pppp1ppp/2n2n2/4p1N1/2B1P3/8/PPPP1PPP/RNBQK2R b KQkq - 5 4",
        opponentLastMoveSquares = "g1" to "g5",
        moveHistorySan = listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Nf6", "Ng5"),
        playedSan = "Nxd5",
        playedUci = "f6d5",
        bestMoveSan = "d5",
        bestMoveUci = "d7d5",
        bestLinePvSan = listOf("d5", "exd5", "Na5", "Bb5+", "c6"),
        topMovesLossCp = mapOf("d7d5" to 0, "f6d5" to 280),
        evalBeforeWhiteCp = 20,
        evalAfterWhiteCp = 300,
        evalLossCp = 280,
        isMateThreat = false,
        severity = OpeningMistakeSeverity.BLUNDER,
        occurrences = emptyList()
    )
}

data class OpeningDrillState(
    val mistakeId: String,
    val boardFen: String,
    val flipped: Boolean,
    val lastMoveSquares: Pair<String, String>?,
    val classificationBadge: Pair<String, Classification>?,
    val arrows: List<Pair<String, String>>,
    val status: DrillFeedbackStatus,
    val feedbackMessage: String,
    val attemptedMoveSan: String? = null
)

data class OpeningFixerUiState(
    val platform: Platform = Platform.CHESSCOM,
    val username: String = "",
    val scanDepth: Int = 10,
    val colorFilter: ColorFilter = ColorFilter.ALL,
    val sortBy: FixerSort = FixerSort.IMPACT,
    val showRepertoireBreakdown: Boolean = false,
    val isScanning: Boolean = false,
    val scanPhaseLabel: String = "",
    val scanProgressPercent: Int = 0,
    val gamesScannedCount: Int = 0,
    val scanWins: Int = 0,
    val scanDraws: Int = 0,
    val scanLosses: Int = 0,
    val hasScanned: Boolean = false,
    val mistakeGroups: List<OpeningMistakeGroup> = emptyList(),
    val openingStats: List<OpeningSummaryStat> = emptyList(),
    val avatarMap: Map<String, String> = emptyMap(),
    val selectedMistakeId: String? = null,
    val selectedOccurrenceIndex: Int = 0,
    val drillState: OpeningDrillState? = null,
    val fixedIds: Set<String> = emptySet(),
    val errorMessage: String? = null,
    val isPracticeModeActive: Boolean = false,
    val practiceState: OpeningPracticeState? = null
) {
    val filteredMistakes: List<OpeningMistakeGroup>
        get() {
            val byColor = when (colorFilter) {
                ColorFilter.ALL -> mistakeGroups
                ColorFilter.WHITE -> mistakeGroups.filter { it.playerColor == PieceColor.WHITE }
                ColorFilter.BLACK -> mistakeGroups.filter { it.playerColor == PieceColor.BLACK }
            }
            return when (sortBy) {
                FixerSort.IMPACT -> byColor.sortedWith(
                    compareByDescending<OpeningMistakeGroup> { it.impactScore }
                        .thenByDescending { it.frequency }
                )
                FixerSort.FREQUENCY -> byColor.sortedWith(
                    compareByDescending<OpeningMistakeGroup> { it.frequency }
                        .thenByDescending { it.evalLossCp }
                )
                FixerSort.SEVERITY -> byColor.sortedWith(
                    compareByDescending<OpeningMistakeGroup> { it.evalLossCp }
                        .thenByDescending { it.frequency }
                )
            }
        }
}
