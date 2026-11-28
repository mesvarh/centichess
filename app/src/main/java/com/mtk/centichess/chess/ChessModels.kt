package com.mtk.centichess.chess

enum class PieceColor(val code: Char) {
    WHITE('w'),
    BLACK('b');

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE

    companion object {
        fun fromCode(c: Char): PieceColor = if (c == 'b' || c == 'B') BLACK else WHITE
    }
}

enum class PieceType(val code: Char, val sanLetter: String, val value: Int) {
    PAWN('p', "", 1),
    KNIGHT('n', "N", 3),
    BISHOP('b', "B", 3),
    ROOK('r', "R", 5),
    QUEEN('q', "Q", 9),
    KING('k', "K", 1000);

    companion object {
        fun fromCode(c: Char): PieceType? = when (c.lowercaseChar()) {
            'p' -> PAWN
            'n' -> KNIGHT
            'b' -> BISHOP
            'r' -> ROOK
            'q' -> QUEEN
            'k' -> KING
            else -> null
        }
    }
}

data class Piece(
    val type: PieceType,
    val color: PieceColor
) {
    fun assetName(): String {
        val prefix = if (color == PieceColor.WHITE) "w" else "b"
        val suffix = type.code.uppercaseChar()
        return "$prefix$suffix"
    }

    fun fenChar(): Char = if (color == PieceColor.WHITE) {
        type.code.uppercaseChar()
    } else {
        type.code.lowercaseChar()
    }

    companion object {
        fun fromFenChar(c: Char): Piece? {
            val type = PieceType.fromCode(c) ?: return null
            val color = if (c.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            return Piece(type, color)
        }
    }
}

data class CastlingRights(
    val whiteKingSide: Boolean = true,
    val whiteQueenSide: Boolean = true,
    val blackKingSide: Boolean = true,
    val blackQueenSide: Boolean = true
) {
    fun toFenString(): String {
        val sb = StringBuilder()
        if (whiteKingSide) sb.append('K')
        if (whiteQueenSide) sb.append('Q')
        if (blackKingSide) sb.append('k')
        if (blackQueenSide) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        fun fromFenString(s: String): CastlingRights = CastlingRights(
            whiteKingSide = s.contains('K'),
            whiteQueenSide = s.contains('Q'),
            blackKingSide = s.contains('k'),
            blackQueenSide = s.contains('q')
        )
    }
}

data class ChessMove(
    val from: String,
    val to: String,
    val promotion: PieceType? = null,
    val piece: PieceType,
    val color: PieceColor,
    val captured: PieceType? = null,
    val san: String = "",
    val beforeFen: String = "",
    val afterFen: String = "",
    val isKingSideCastle: Boolean = false,
    val isQueenSideCastle: Boolean = false,
    val isEnPassant: Boolean = false,
    val isCheck: Boolean = false,
    val isCheckmate: Boolean = false
) {
    val uci: String
        get() = from + to + (promotion?.code?.toString() ?: "")

    val isCapture: Boolean
        get() = captured != null
}

object SquareUtils {
    fun algebraicToRowCol(square: String): Pair<Int, Int>? {
        if (square.length != 2) return null
        val file = square[0] - 'a'
        val rank = square[1] - '1'
        if (file !in 0..7 || rank !in 0..7) return null
        val row = 7 - rank
        return row to file
    }

    fun rowColToAlgebraic(row: Int, col: Int): String {
        val fileChar = ('a'.code + col).toChar()
        val rankChar = ('1'.code + (7 - row)).toChar()
        return "$fileChar$rankChar"
    }

    fun index64ToAlgebraic(index: Int, flipped: Boolean): String {
        val visualRow = index / 8
        val visualCol = index % 8
        val row = if (flipped) 7 - visualRow else visualRow
        val col = if (flipped) 7 - visualCol else visualCol
        return rowColToAlgebraic(row, col)
    }

    fun algebraicToIndex64(square: String, flipped: Boolean): Int {
        val (row, col) = algebraicToRowCol(square) ?: return -1
        val visualRow = if (flipped) 7 - row else row
        val visualCol = if (flipped) 7 - col else col
        return visualRow * 8 + visualCol
    }
}
