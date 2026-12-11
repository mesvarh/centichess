package com.mtk.centichess.endgames

import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.classification.Classification

enum class EndgameChapter(val label: String, val shortLabel: String) {
    ALL("All Chapters", "All"),
    BASIC("Ch.1 Basic & Queen vs Pawn", "Basic"),
    PAWN("Ch.2 King & Pawn", "K+P"),
    KNIGHT("Ch.3 Knight Endgames", "Knight"),
    BISHOP("Ch.4 Same-Color Bishops", "Bishop"),
    OPPOSITE_BISHOPS("Ch.5 Opposite Bishops", "Opp.B"),
    BISHOP_VS_KNIGHT("Ch.6 Bishop vs Knight", "B vs N"),
    ROOK_VS_PAWNS("Ch.7 Rook vs Pawns", "R vs P"),
    ROOK_PAWN("Ch.8 Rook & Pawn vs Rook", "R+P"),
    QUEEN_AND_MINOR("Ch.9 Queen & Rook Minor", "Q / R+Minor")
}

enum class EndgameGoal(val label: String) {
    WIN("Win"),
    DRAW("Draw")
}

enum class EndgameDifficulty(val label: String) {
    ESSENTIAL("Essential"),
    INTERMEDIATE("Intermediate"),
    MASTER("Master")
}

enum class EndgameStatusFilter(val label: String) {
    ALL("All"),
    UNSOLVED("Unsolved"),
    SOLVED("Mastered")
}

data class EndgameDrillItem(
    val number: Int,
    val id: String,
    val title: String,
    val chapter: EndgameChapter,
    val goal: EndgameGoal,
    val difficulty: EndgameDifficulty,
    val fen: String,
    val solutionMovesSan: List<String>,
    val alternativeFirstMovesSan: Set<String> = emptySet(),
    val prompt: String,
    val keyIdea: String,
    val playerColorOverride: PieceColor? = null
) {
    val playerColor: PieceColor
        get() = playerColorOverride
            ?: if (fen.split(" ").getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE
}

enum class EndgameDrillStatus {
    READY,
    OPPONENT_THINKING,
    WRONG_MOVE,
    SOLVED,
    REVEALED,
    SPARRING
}

data class EndgameActiveDrillState(
    val drillId: String,
    val boardFen: String,
    val flipped: Boolean,
    val playerColor: PieceColor,
    val currentPlyIndex: Int = 0,
    val playedMovesSan: List<String> = emptyList(),
    val lastMoveSquares: Pair<String, String>? = null,
    val classificationBadge: Pair<String, Classification>? = null,
    val arrows: List<Pair<String, String>> = emptyList(),
    val status: EndgameDrillStatus = EndgameDrillStatus.READY,
    val feedbackTitle: String = "",
    val feedbackMessage: String = "",
    val isEngineEvaluating: Boolean = false,
    val isSparring: Boolean = false
)

data class EndgamesTabUiState(
    val searchQuery: String = "",
    val selectedChapter: EndgameChapter = EndgameChapter.ALL,
    val statusFilter: EndgameStatusFilter = EndgameStatusFilter.ALL,
    val drills: List<EndgameDrillItem> = ENDGAME_LIBRARY,
    val solvedIds: Set<String> = emptySet(),
    val activeDrillId: String? = null,
    val activeDrillState: EndgameActiveDrillState? = null
) {
    val filteredDrills: List<EndgameDrillItem>
        get() = drills.filter { item ->
            val matchesChapter = selectedChapter == EndgameChapter.ALL || item.chapter == selectedChapter
            val matchesStatus = when (statusFilter) {
                EndgameStatusFilter.ALL -> true
                EndgameStatusFilter.UNSOLVED -> item.id !in solvedIds
                EndgameStatusFilter.SOLVED -> item.id in solvedIds
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                item.title.contains(q, ignoreCase = true) ||
                item.number.toString() == q ||
                "#${item.number}".equals(q, ignoreCase = true) ||
                item.keyIdea.contains(q, ignoreCase = true) ||
                item.prompt.contains(q, ignoreCase = true) ||
                item.chapter.label.contains(q, ignoreCase = true)
            matchesChapter && matchesStatus && matchesQuery
        }
}

val ENDGAME_LIBRARY: List<EndgameDrillItem> by lazy {
    ENDGAME_CHAPTERS_PART_1 + ENDGAME_CHAPTERS_PART_2
}
