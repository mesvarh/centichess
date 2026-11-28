package com.mtk.centichess.classification

import androidx.compose.ui.graphics.Color
import com.mtk.centichess.chess.PieceType

enum class Classification(
    val type: String,
    val assetFileName: String,
    val accuracy: Double,
    val comment: String,
    val color: Color,
    val bgStartColor: Color,
    val bgEndColor: Color
) {
    BRILLIANT(
        type = "brilliant",
        assetFileName = "brilliant.svg",
        accuracy = 1.0,
        comment = "is a brilliant move!",
        color = Color(0xFF14E6E6),
        bgStartColor = Color(0xBD1AC9C9),
        bgEndColor = Color(0xBD1AC9C9)
    ),
    GREAT(
        type = "great",
        assetFileName = "great.svg",
        accuracy = 1.0,
        comment = "is a great move!",
        color = Color(0xFF38A5FF),
        bgStartColor = Color(0x77149FF0),
        bgEndColor = Color(0x932881C5)
    ),
    PERFECT(
        type = "perfect",
        assetFileName = "perfect.svg",
        accuracy = 1.0,
        comment = "is perfect.",
        color = Color(0xFF7BCC18),
        bgStartColor = Color(0xBD7AC91A),
        bgEndColor = Color(0x7A7FD812)
    ),
    EXCELLENT(
        type = "excellent",
        assetFileName = "excellent.svg",
        accuracy = 0.9,
        comment = "is an excellent move.",
        color = Color(0xFF7BCC18),
        bgStartColor = Color(0xBD7AC91A),
        bgEndColor = Color(0x7A7FD812)
    ),
    GOOD(
        type = "good",
        assetFileName = "good.svg",
        accuracy = 0.7,
        comment = "is a good move.",
        color = Color(0xFF088A28),
        bgStartColor = Color(0x8A2DB333),
        bgEndColor = Color(0xFF6DA451)
    ),
    THEORY(
        type = "theory",
        assetFileName = "theory.svg",
        accuracy = 1.0,
        comment = "is theory.",
        color = Color(0xFFE09D0D),
        bgStartColor = Color(0xA9B19000),
        bgEndColor = Color(0xFF4D3500)
    ),
    INACCURACY(
        type = "inaccuracy",
        assetFileName = "inaccuracy.svg",
        accuracy = 0.4,
        comment = "is an inaccuracy.",
        color = Color(0xFFDDD015),
        bgStartColor = Color(0xCECFAA15),
        bgEndColor = Color(0xFFE8BA02)
    ),
    MISTAKE(
        type = "mistake",
        assetFileName = "mistake.svg",
        accuracy = 0.2,
        comment = "is a mistake.",
        color = Color(0xFFE5820D),
        bgStartColor = Color(0x7CFF8C00),
        bgEndColor = Color(0xFFE5820D)
    ),
    BLUNDER(
        type = "blunder",
        assetFileName = "blunder.svg",
        accuracy = 0.0,
        comment = "was a blunder!",
        color = Color(0xFFD44242),
        bgStartColor = Color(0xADC73120),
        bgEndColor = Color(0xFFCF3120)
    ),
    FORCED(
        type = "forced",
        assetFileName = "forced.svg",
        accuracy = 1.0,
        comment = "was forced.",
        color = Color(0xFF088A28),
        bgStartColor = Color(0xAB7EC7A8),
        bgEndColor = Color(0xFF6DA451)
    ),
    MISS(
        type = "miss",
        assetFileName = "miss.svg",
        accuracy = 0.0,
        comment = "was a miss.",
        color = Color(0xFFD44242),
        bgStartColor = Color(0xADC73120),
        bgEndColor = Color(0xFFCF3120)
    );

    val assetUri: String get() = "file:///android_asset/classifications/$assetFileName"

    companion object {
        val IGNORED_SUGGESTION_TYPES = setOf(BRILLIANT, GREAT, PERFECT, THEORY, FORCED)

        fun fromType(type: String?): Classification? =
            entries.firstOrNull { it.type.equals(type, ignoreCase = true) }
    }
}

enum class CommentType {
    NONE,
    MISS,
    STALEMATE,
    WON,
    FORCED,
    GOT_MATED,
    WILL_MATE,
    STILL_WINNING
}

data class EvaluatedLine(
    val id: Int,
    val uciMove: String,
    val depth: Int,
    val score: Int,
    val type: String, // "cp" or "mate"
    val pv: List<String>
)

data class SacrificedPieceInfo(
    val type: PieceType,
    val square: String
)

data class CommentData(
    val mateIn: Int? = null,
    val prevMateIn: Int? = null,
    val piecesViablyCapturable: List<SacrificedPieceInfo> = emptyList(),
    val thrownAwayPiece: SacrificedPieceInfo? = null
)

data class EvaluatedMove(
    val moveSan: String,
    val fen: String,
    val uciMove: String,
    val index: Int = 0,
    val lines: List<EvaluatedLine> = emptyList(),
    val engine: String = "",
    var classification: Classification = Classification.GOOD,
    var graph: Double = 50.0,
    var win: Double = 50.0,
    var centipawnLoss: Double = 0.0,
    var commentType: CommentType = CommentType.NONE,
    var commentData: CommentData = CommentData(),
    var comment: String = ""
)

data class PlayerAnalysisStats(
    val accuracy: Double = 0.0,
    val counts: Map<Classification, Int> = emptyMap(),
    val elo: Double = 0.0
)

data class PhaseClassificationSet(
    val opening: Classification? = null,
    val middlegame: Classification? = null,
    val endgame: Classification? = null
)

data class PhaseClassifications(
    val white: PhaseClassificationSet = PhaseClassificationSet(),
    val black: PhaseClassificationSet = PhaseClassificationSet()
)

data class GameAnalysisResult(
    val white: PlayerAnalysisStats = PlayerAnalysisStats(),
    val black: PlayerAnalysisStats = PlayerAnalysisStats(),
    val phaseClassifications: PhaseClassifications = PhaseClassifications(),
    val moves: List<EvaluatedMove> = emptyList()
)
