package com.mtk.centichess.data

enum class Platform(val id: String, val label: String) {
    CHESSCOM("chesscom", "Chess.com"),
    LICHESS("lichess", "Lichess"),
    PGN("pgn", "PGN")
}

enum class TimeControlFilter(val id: String, val label: String) {
    ALL("all", "All"),
    BULLET("bullet", "Bullet (< 3 min)"),
    BLITZ("blitz", "Blitz (3-10 min)"),
    RAPID("rapid", "Rapid (10+ min)"),
    OTHER("other", "Other")
}

enum class RatingFilter(val id: String, val label: String) {
    ALL("all", "All"),
    RATED("rated", "Rated"),
    CASUAL("casual", "Casual")
}

enum class ResultFilter(val id: String, val label: String) {
    ALL("all", "All"),
    WIN("win", "Wins"),
    LOSS("loss", "Losses"),
    DRAW("draw", "Draws")
}

data class GameFilterState(
    val result: ResultFilter = ResultFilter.ALL,
    val timeControl: TimeControlFilter = TimeControlFilter.ALL,
    val rated: RatingFilter = RatingFilter.ALL
)

data class PlayerInfo(
    val name: String,
    val elo: String = "Unrated",
    val avatarUrl: String? = null
)

data class GameListItem(
    val gameId: String,
    val white: String,
    val whiteRating: Int,
    val black: String,
    val blackRating: Int,
    val result: String, // "win", "loss", "draw"
    val timeMs: Long,
    val timeControl: TimeControlFilter,
    val accuracy: String, // e.g., "87.3" or "-"
    val isWhite: Boolean,
    val rated: Boolean,
    val endTimeSeconds: Long,
    val platform: Platform,
    val pgn: String? = null,
    val gameUrl: String? = null,
    val openingName: String? = null
)

data class LoadedGame(
    val username: String,
    val pgn: String,
    val result: String,
    val white: PlayerInfo,
    val black: PlayerInfo,
    val platform: Platform = Platform.PGN
)
