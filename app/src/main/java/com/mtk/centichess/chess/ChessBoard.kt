package com.mtk.centichess.chess

import kotlin.math.abs

class ChessBoard(initialFen: String = DEFAULT_FEN) {

    private data class UndoEntry(
        val boardCopy: Array<Array<Piece?>>,
        val turn: PieceColor,
        val castling: CastlingRights,
        val enPassantTarget: String?,
        val halfMoveClock: Int,
        val fullMoveNumber: Int,
        val move: ChessMove
    )

    private val grid: Array<Array<Piece?>> = Array(8) { arrayOfNulls(8) }
    private var currentTurn: PieceColor = PieceColor.WHITE
    private var castlingRights: CastlingRights = CastlingRights()
    private var enPassantSquare: String? = null
    private var halfMoveClock: Int = 0
    private var fullMoveNumber: Int = 1

    private val historyStack = mutableListOf<UndoEntry>()
    private val positionCounts = mutableMapOf<String, Int>()

    init {
        load(initialFen)
    }

    fun reset() {
        load(DEFAULT_FEN)
    }

    fun load(fenString: String): Boolean {
        val parts = fenString.trim().split(Regex("\\s+"))
        if (parts.size < 4) return false

        val rows = parts[0].split('/')
        if (rows.size != 8) return false

        for (r in 0..7) {
            for (c in 0..7) {
                grid[r][c] = null
            }
            var c = 0
            for (ch in rows[r]) {
                if (ch.isDigit()) {
                    c += ch.digitToInt()
                } else {
                    if (c !in 0..7) return false
                    val piece = Piece.fromFenChar(ch) ?: return false
                    grid[r][c] = piece
                    c++
                }
            }
            if (c != 8) return false
        }

        currentTurn = if (parts[1] == "b") PieceColor.BLACK else PieceColor.WHITE
        castlingRights = CastlingRights.fromFenString(parts[2])
        enPassantSquare = if (parts[3] == "-") null else parts[3]
        halfMoveClock = parts.getOrNull(4)?.toIntOrNull() ?: 0
        fullMoveNumber = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        historyStack.clear()
        positionCounts.clear()
        recordCurrentPosition()
        return true
    }

    fun fen(): String {
        val sb = StringBuilder()
        for (r in 0..7) {
            var emptyCount = 0
            for (c in 0..7) {
                val p = grid[r][c]
                if (p == null) {
                    emptyCount++
                } else {
                    if (emptyCount > 0) {
                        sb.append(emptyCount)
                        emptyCount = 0
                    }
                    sb.append(p.fenChar())
                }
            }
            if (emptyCount > 0) sb.append(emptyCount)
            if (r < 7) sb.append('/')
        }
        sb.append(' ').append(currentTurn.code)
        sb.append(' ').append(castlingRights.toFenString())
        sb.append(' ').append(enPassantSquare ?: "-")
        sb.append(' ').append(halfMoveClock)
        sb.append(' ').append(fullMoveNumber)
        return sb.toString()
    }

    private fun positionKey(): String {
        val fullFen = fen()
        val parts = fullFen.split(' ')
        return "${parts[0]} ${parts[1]} ${parts[2]} ${parts[3]}"
    }

    private fun recordCurrentPosition() {
        val key = positionKey()
        positionCounts[key] = (positionCounts[key] ?: 0) + 1
    }

    private fun decrementCurrentPosition() {
        val key = positionKey()
        val count = positionCounts[key] ?: 0
        if (count <= 1) positionCounts.remove(key) else positionCounts[key] = count - 1
    }

    fun turn(): PieceColor = currentTurn
    fun moveNumber(): Int = fullMoveNumber
    fun getCastlingRights(): CastlingRights = castlingRights

    fun get(square: String): Piece? {
        val (r, c) = SquareUtils.algebraicToRowCol(square) ?: return null
        return grid[r][c]
    }

    fun put(piece: Piece, square: String): Boolean {
        val (r, c) = SquareUtils.algebraicToRowCol(square) ?: return false
        grid[r][c] = piece
        return true
    }

    fun remove(square: String): Piece? {
        val (r, c) = SquareUtils.algebraicToRowCol(square) ?: return null
        val old = grid[r][c]
        grid[r][c] = null
        return old
    }

    fun setTurn(color: PieceColor) {
        currentTurn = color
    }

    fun boardWithSquares(): List<Pair<String, Piece>> {
        val list = mutableListOf<Pair<String, Piece>>()
        for (r in 0..7) {
            for (c in 0..7) {
                val p = grid[r][c] ?: continue
                list.add(SquareUtils.rowColToAlgebraic(r, c) to p)
            }
        }
        return list
    }

    fun findKingSquare(color: PieceColor): String? {
        for (r in 0..7) {
            for (c in 0..7) {
                val p = grid[r][c]
                if (p?.type == PieceType.KING && p.color == color) {
                    return SquareUtils.rowColToAlgebraic(r, c)
                }
            }
        }
        return null
    }

    fun isSquareAttacked(square: String, byColor: PieceColor): Boolean {
        val (targetR, targetC) = SquareUtils.algebraicToRowCol(square) ?: return false
        return isSquareAttackedRC(targetR, targetC, byColor)
    }

    private fun isSquareAttackedRC(r: Int, c: Int, byColor: PieceColor): Boolean {
        // Pawn attacks
        val pawnSourceRow = if (byColor == PieceColor.WHITE) r + 1 else r - 1
        if (pawnSourceRow in 0..7) {
            for (dc in intArrayOf(-1, 1)) {
                val sc = c + dc
                if (sc in 0..7) {
                    val p = grid[pawnSourceRow][sc]
                    if (p?.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for ((dr, dc) in KNIGHT_DELTAS) {
            val sr = r + dr
            val sc = c + dc
            if (sr in 0..7 && sc in 0..7) {
                val p = grid[sr][sc]
                if (p?.color == byColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for ((dr, dc) in KING_DELTAS) {
            val sr = r + dr
            val sc = c + dc
            if (sr in 0..7 && sc in 0..7) {
                val p = grid[sr][sc]
                if (p?.color == byColor && p.type == PieceType.KING) return true
            }
        }

        // Bishop / Queen diagonal attacks
        for ((dr, dc) in BISHOP_DIRS) {
            var sr = r + dr
            var sc = c + dc
            while (sr in 0..7 && sc in 0..7) {
                val p = grid[sr][sc]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                sr += dr
                sc += dc
            }
        }

        // Rook / Queen orthogonal attacks
        for ((dr, dc) in ROOK_DIRS) {
            var sr = r + dr
            var sc = c + dc
            while (sr in 0..7 && sc in 0..7) {
                val p = grid[sr][sc]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                sr += dr
                sc += dc
            }
        }

        return false
    }

    fun inCheck(color: PieceColor = currentTurn): Boolean {
        val kingSq = findKingSquare(color) ?: return false
        return isSquareAttacked(kingSq, color.opposite())
    }

    fun legalMoves(fromSquare: String? = null): List<ChessMove> {
        val pseudoMoves = generatePseudoLegalMoves(fromSquare)
        val legal = mutableListOf<ChessMove>()
        val color = currentTurn

        for (candidate in pseudoMoves) {
            val savedGrid = copyGrid()
            val savedTurn = currentTurn
            val savedCastling = castlingRights
            val savedEp = enPassantSquare
            val savedHalf = halfMoveClock
            val savedFull = fullMoveNumber

            applyMoveRaw(candidate)
            val leavesKingInCheck = inCheck(color)
            val opponentInCheck = !leavesKingInCheck && inCheck(color.opposite())
            var isCheckmate = false
            if (opponentInCheck) {
                isCheckmate = !hasAnyLegalResponse(color.opposite())
            }

            restoreRaw(savedGrid, savedTurn, savedCastling, savedEp, savedHalf, savedFull)

            if (!leavesKingInCheck) {
                legal.add(
                    candidate.copy(
                        isCheck = opponentInCheck && !isCheckmate,
                        isCheckmate = isCheckmate
                    )
                )
            }
        }

        // Compute SAN for all legal moves in this position
        return legal.map { move ->
            val san = buildSan(move, legal)
            move.copy(san = san)
        }
    }

    private fun hasAnyLegalResponse(color: PieceColor): Boolean {
        val savedTurn = currentTurn
        currentTurn = color
        val pseudo = generatePseudoLegalMoves(null)
        for (candidate in pseudo) {
            val savedGrid = copyGrid()
            val savedCastling = castlingRights
            val savedEp = enPassantSquare
            val savedHalf = halfMoveClock
            val savedFull = fullMoveNumber

            applyMoveRaw(candidate)
            val ok = !inCheck(color)
            restoreRaw(savedGrid, color, savedCastling, savedEp, savedHalf, savedFull)
            if (ok) {
                currentTurn = savedTurn
                return true
            }
        }
        currentTurn = savedTurn
        return false
    }

    private fun generatePseudoLegalMoves(filterSquare: String?): List<ChessMove> {
        val moves = mutableListOf<ChessMove>()
        val color = currentTurn
        val enemy = color.opposite()

        for (r in 0..7) {
            for (c in 0..7) {
                val piece = grid[r][c] ?: continue
                if (piece.color != color) continue
                val fromSq = SquareUtils.rowColToAlgebraic(r, c)
                if (filterSquare != null && filterSquare != fromSq) continue

                when (piece.type) {
                    PieceType.PAWN -> {
                        val dir = if (color == PieceColor.WHITE) -1 else 1
                        val startRow = if (color == PieceColor.WHITE) 6 else 1
                        val promoRow = if (color == PieceColor.WHITE) 0 else 7

                        val oneR = r + dir
                        if (oneR in 0..7 && grid[oneR][c] == null) {
                            val toSq = SquareUtils.rowColToAlgebraic(oneR, c)
                            if (oneR == promoRow) {
                                for (promo in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                                    moves.add(ChessMove(from = fromSq, to = toSq, promotion = promo, piece = PieceType.PAWN, color = color))
                                }
                            } else {
                                moves.add(ChessMove(from = fromSq, to = toSq, piece = PieceType.PAWN, color = color))
                                val twoR = r + 2 * dir
                                if (r == startRow && twoR in 0..7 && grid[twoR][c] == null) {
                                    val twoSq = SquareUtils.rowColToAlgebraic(twoR, c)
                                    moves.add(ChessMove(from = fromSq, to = twoSq, piece = PieceType.PAWN, color = color))
                                }
                            }
                        }

                        for (dc in intArrayOf(-1, 1)) {
                            val capC = c + dc
                            if (oneR in 0..7 && capC in 0..7) {
                                val toSq = SquareUtils.rowColToAlgebraic(oneR, capC)
                                val target = grid[oneR][capC]
                                if (target != null && target.color == enemy) {
                                    if (oneR == promoRow) {
                                        for (promo in listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                                            moves.add(
                                                ChessMove(
                                                    from = fromSq,
                                                    to = toSq,
                                                    promotion = promo,
                                                    piece = PieceType.PAWN,
                                                    color = color,
                                                    captured = target.type
                                                )
                                            )
                                        }
                                    } else {
                                        moves.add(
                                            ChessMove(
                                                from = fromSq,
                                                to = toSq,
                                                piece = PieceType.PAWN,
                                                color = color,
                                                captured = target.type
                                            )
                                        )
                                    }
                                } else if (enPassantSquare == toSq) {
                                    moves.add(
                                        ChessMove(
                                            from = fromSq,
                                            to = toSq,
                                            piece = PieceType.PAWN,
                                            color = color,
                                            captured = PieceType.PAWN,
                                            isEnPassant = true
                                        )
                                    )
                                }
                            }
                        }
                    }

                    PieceType.KNIGHT -> {
                        for ((dr, dc) in KNIGHT_DELTAS) {
                            val nr = r + dr
                            val nc = c + dc
                            if (nr in 0..7 && nc in 0..7) {
                                val target = grid[nr][nc]
                                if (target == null || target.color == enemy) {
                                    moves.add(
                                        ChessMove(
                                            from = fromSq,
                                            to = SquareUtils.rowColToAlgebraic(nr, nc),
                                            piece = PieceType.KNIGHT,
                                            color = color,
                                            captured = target?.type
                                        )
                                    )
                                }
                            }
                        }
                    }

                    PieceType.BISHOP -> addSlidingMoves(r, c, fromSq, PieceType.BISHOP, color, BISHOP_DIRS, moves)
                    PieceType.ROOK -> addSlidingMoves(r, c, fromSq, PieceType.ROOK, color, ROOK_DIRS, moves)
                    PieceType.QUEEN -> addSlidingMoves(r, c, fromSq, PieceType.QUEEN, color, QUEEN_DIRS, moves)

                    PieceType.KING -> {
                        for ((dr, dc) in KING_DELTAS) {
                            val nr = r + dr
                            val nc = c + dc
                            if (nr in 0..7 && nc in 0..7) {
                                val target = grid[nr][nc]
                                if (target == null || target.color == enemy) {
                                    moves.add(
                                        ChessMove(
                                            from = fromSq,
                                            to = SquareUtils.rowColToAlgebraic(nr, nc),
                                            piece = PieceType.KING,
                                            color = color,
                                            captured = target?.type
                                        )
                                    )
                                }
                            }
                        }
                        // Castling
                        val homeRow = if (color == PieceColor.WHITE) 7 else 0
                        if (r == homeRow && c == 4 && !isSquareAttackedRC(homeRow, 4, enemy)) {
                            val canKingSide = if (color == PieceColor.WHITE) castlingRights.whiteKingSide else castlingRights.blackKingSide
                            if (canKingSide &&
                                grid[homeRow][5] == null &&
                                grid[homeRow][6] == null &&
                                grid[homeRow][7]?.let { it.type == PieceType.ROOK && it.color == color } == true &&
                                !isSquareAttackedRC(homeRow, 5, enemy) &&
                                !isSquareAttackedRC(homeRow, 6, enemy)
                            ) {
                                moves.add(
                                    ChessMove(
                                        from = fromSq,
                                        to = SquareUtils.rowColToAlgebraic(homeRow, 6),
                                        piece = PieceType.KING,
                                        color = color,
                                        isKingSideCastle = true
                                    )
                                )
                            }
                            val canQueenSide = if (color == PieceColor.WHITE) castlingRights.whiteQueenSide else castlingRights.blackQueenSide
                            if (canQueenSide &&
                                grid[homeRow][3] == null &&
                                grid[homeRow][2] == null &&
                                grid[homeRow][1] == null &&
                                grid[homeRow][0]?.let { it.type == PieceType.ROOK && it.color == color } == true &&
                                !isSquareAttackedRC(homeRow, 3, enemy) &&
                                !isSquareAttackedRC(homeRow, 2, enemy)
                            ) {
                                moves.add(
                                    ChessMove(
                                        from = fromSq,
                                        to = SquareUtils.rowColToAlgebraic(homeRow, 2),
                                        piece = PieceType.KING,
                                        color = color,
                                        isQueenSideCastle = true
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun addSlidingMoves(
        r: Int,
        c: Int,
        fromSq: String,
        type: PieceType,
        color: PieceColor,
        dirs: Array<Pair<Int, Int>>,
        moves: MutableList<ChessMove>
    ) {
        val enemy = color.opposite()
        for ((dr, dc) in dirs) {
            var nr = r + dr
            var nc = c + dc
            while (nr in 0..7 && nc in 0..7) {
                val target = grid[nr][nc]
                if (target == null) {
                    moves.add(
                        ChessMove(
                            from = fromSq,
                            to = SquareUtils.rowColToAlgebraic(nr, nc),
                            piece = type,
                            color = color
                        )
                    )
                } else {
                    if (target.color == enemy) {
                        moves.add(
                            ChessMove(
                                from = fromSq,
                                to = SquareUtils.rowColToAlgebraic(nr, nc),
                                piece = type,
                                color = color,
                                captured = target.type
                            )
                        )
                    }
                    break
                }
                nr += dr
                nc += dc
            }
        }
    }

    private fun buildSan(move: ChessMove, allLegal: List<ChessMove>): String {
        val checkSuffix = when {
            move.isCheckmate -> "#"
            move.isCheck -> "+"
            else -> ""
        }
        if (move.isKingSideCastle) return "O-O$checkSuffix"
        if (move.isQueenSideCastle) return "O-O-O$checkSuffix"

        val sb = StringBuilder()
        if (move.piece == PieceType.PAWN) {
            if (move.isCapture) {
                sb.append(move.from[0]).append('x')
            }
            sb.append(move.to)
            if (move.promotion != null) {
                sb.append('=').append(move.promotion.sanLetter)
            }
        } else {
            sb.append(move.piece.sanLetter)
            val ambiguous = allLegal.filter {
                it.piece == move.piece &&
                    it.to == move.to &&
                    it.from != move.from
            }
            if (ambiguous.isNotEmpty()) {
                val sameFile = ambiguous.any { it.from[0] == move.from[0] }
                val sameRank = ambiguous.any { it.from[1] == move.from[1] }
                if (!sameFile) {
                    sb.append(move.from[0])
                } else if (!sameRank) {
                    sb.append(move.from[1])
                } else {
                    sb.append(move.from)
                }
            }
            if (move.isCapture) sb.append('x')
            sb.append(move.to)
        }
        sb.append(checkSuffix)
        return sb.toString()
    }

    fun isPawnPromotionMove(from: String, to: String): Boolean {
        val piece = get(from) ?: return false
        if (piece.type != PieceType.PAWN || piece.color != currentTurn) return false
        val targetRank = to.getOrNull(1) ?: return false
        val isPromoRank = (piece.color == PieceColor.WHITE && targetRank == '8') ||
            (piece.color == PieceColor.BLACK && targetRank == '1')
        if (!isPromoRank) return false
        return legalMoves(from).any { it.to == to }
    }

    fun move(from: String, to: String, promotion: PieceType? = null): ChessMove? {
        val candidates = legalMoves(from).filter { it.to == to }
        if (candidates.isEmpty()) return null
        val chosen = if (candidates.size == 1) {
            if (candidates[0].promotion != null && promotion != null && candidates[0].promotion != promotion) {
                null
            } else {
                candidates[0]
            }
        } else {
            candidates.find { it.promotion == (promotion ?: PieceType.QUEEN) }
        } ?: return null

        return executeMove(chosen)
    }

    fun moveUci(uci: String): ChessMove? {
        if (uci.length < 4) return null
        val from = uci.substring(0, 2)
        val to = uci.substring(2, 4)
        val promo = uci.getOrNull(4)?.let { PieceType.fromCode(it) }
        return move(from, to, promo)
    }

    fun moveSan(rawSan: String): ChessMove? {
        val normalized = normalizeSan(rawSan)
        val candidates = legalMoves(null)
        val matched = candidates.firstOrNull { normalizeSan(it.san) == normalized } ?: return null
        return executeMove(matched)
    }

    private fun normalizeSan(san: String): String {
        return san.trim()
            .replace("0-0-0", "O-O-O")
            .replace("0-0", "O-O")
            .trimEnd('+', '#', '!', '?')
    }

    private fun executeMove(chosen: ChessMove): ChessMove {
        val beforeFen = fen()
        val savedGrid = copyGrid()
        val savedTurn = currentTurn
        val savedCastling = castlingRights
        val savedEp = enPassantSquare
        val savedHalf = halfMoveClock
        val savedFull = fullMoveNumber

        applyMoveRaw(chosen)
        val afterFen = fen()
        recordCurrentPosition()

        val completed = chosen.copy(
            beforeFen = beforeFen,
            afterFen = afterFen
        )

        historyStack.add(
            UndoEntry(
                boardCopy = savedGrid,
                turn = savedTurn,
                castling = savedCastling,
                enPassantTarget = savedEp,
                halfMoveClock = savedHalf,
                fullMoveNumber = savedFull,
                move = completed
            )
        )
        return completed
    }

    fun undo(): ChessMove? {
        if (historyStack.isEmpty()) return null
        val entry = historyStack.removeAt(historyStack.lastIndex)
        decrementCurrentPosition()
        restoreRaw(
            entry.boardCopy,
            entry.turn,
            entry.castling,
            entry.enPassantTarget,
            entry.halfMoveClock,
            entry.fullMoveNumber
        )
        return entry.move
    }

    fun historyVerbose(): List<ChessMove> = historyStack.map { it.move }
    fun historySan(): List<String> = historyStack.map { it.move.san }

    private fun applyMoveRaw(move: ChessMove) {
        val (fromR, fromC) = SquareUtils.algebraicToRowCol(move.from) ?: return
        val (toR, toC) = SquareUtils.algebraicToRowCol(move.to) ?: return
        val movingPiece = grid[fromR][fromC] ?: return

        grid[fromR][fromC] = null

        if (move.isEnPassant) {
            val capturedRow = if (movingPiece.color == PieceColor.WHITE) toR + 1 else toR - 1
            grid[capturedRow][toC] = null
        }

        val placedPiece = if (move.promotion != null) {
            Piece(move.promotion, movingPiece.color)
        } else {
            movingPiece
        }
        grid[toR][toC] = placedPiece

        if (move.isKingSideCastle) {
            grid[fromR][5] = grid[fromR][7]
            grid[fromR][7] = null
        } else if (move.isQueenSideCastle) {
            grid[fromR][3] = grid[fromR][0]
            grid[fromR][0] = null
        }

        // Update castling rights
        var wk = castlingRights.whiteKingSide
        var wq = castlingRights.whiteQueenSide
        var bk = castlingRights.blackKingSide
        var bq = castlingRights.blackQueenSide

        if (movingPiece.type == PieceType.KING) {
            if (movingPiece.color == PieceColor.WHITE) {
                wk = false; wq = false
            } else {
                bk = false; bq = false
            }
        }
        if (move.from == "h1" || move.to == "h1") wk = false
        if (move.from == "a1" || move.to == "a1") wq = false
        if (move.from == "h8" || move.to == "h8") bk = false
        if (move.from == "a8" || move.to == "a8") bq = false
        castlingRights = CastlingRights(wk, wq, bk, bq)

        // Update en passant square
        enPassantSquare = if (movingPiece.type == PieceType.PAWN && abs(toR - fromR) == 2) {
            val epRow = (fromR + toR) / 2
            SquareUtils.rowColToAlgebraic(epRow, fromC)
        } else {
            null
        }

        // Update halfmove & fullmove clocks
        halfMoveClock = if (movingPiece.type == PieceType.PAWN || move.isCapture) 0 else halfMoveClock + 1
        if (currentTurn == PieceColor.BLACK) {
            fullMoveNumber++
        }
        currentTurn = currentTurn.opposite()
    }

    private fun copyGrid(): Array<Array<Piece?>> = Array(8) { r ->
        Array(8) { c -> grid[r][c] }
    }

    private fun restoreRaw(
        savedGrid: Array<Array<Piece?>>,
        turn: PieceColor,
        castling: CastlingRights,
        ep: String?,
        half: Int,
        full: Int
    ) {
        for (r in 0..7) {
            for (c in 0..7) {
                grid[r][c] = savedGrid[r][c]
            }
        }
        currentTurn = turn
        castlingRights = castling
        enPassantSquare = ep
        halfMoveClock = half
        fullMoveNumber = full
    }

    fun isCheckmate(): Boolean = inCheck() && legalMoves().isEmpty()
    fun isStalemate(): Boolean = !inCheck() && legalMoves().isEmpty()
    fun isThreefoldRepetition(): Boolean = (positionCounts[positionKey()] ?: 0) >= 3
    fun isFiftyMoveRule(): Boolean = halfMoveClock >= 100

    fun isInsufficientMaterial(): Boolean {
        val whitePieces = mutableListOf<Pair<PieceType, Int>>() // type + square color parity
        val blackPieces = mutableListOf<Pair<PieceType, Int>>()
        for (r in 0..7) {
            for (c in 0..7) {
                val p = grid[r][c] ?: continue
                if (p.type == PieceType.KING) continue
                if (p.type == PieceType.PAWN || p.type == PieceType.ROOK || p.type == PieceType.QUEEN) {
                    return false
                }
                val sqColor = (r + c) % 2
                if (p.color == PieceColor.WHITE) whitePieces.add(p.type to sqColor)
                else blackPieces.add(p.type to sqColor)
            }
        }
        if (whitePieces.isEmpty() && blackPieces.isEmpty()) return true
        if (whitePieces.size == 1 && blackPieces.isEmpty()) return true
        if (blackPieces.size == 1 && whitePieces.isEmpty()) return true
        if (whitePieces.size == 1 && blackPieces.size == 1 &&
            whitePieces[0].first == PieceType.BISHOP &&
            blackPieces[0].first == PieceType.BISHOP &&
            whitePieces[0].second == blackPieces[0].second
        ) {
            return true
        }
        return false
    }

    fun isDraw(): Boolean = isStalemate() || isInsufficientMaterial() || isThreefoldRepetition() || isFiftyMoveRule()
    fun isGameOver(): Boolean = isCheckmate() || isDraw()

    /**
     * Parses PGN text, loads optional [FEN "..."] header, and plays all mainline moves.
     */
    fun loadPgn(pgn: String): Boolean {
        val headers = parsePgnHeaders(pgn)
        val startFen = headers["fen"] ?: DEFAULT_FEN
        if (!load(startFen)) return false

        val tokens = tokenizePgnMoves(pgn)
        for (token in tokens) {
            if (token in setOf("1-0", "0-1", "1/2-1/2", "*")) break
            val moved = moveSan(token)
            if (moved == null) {
                // Stop gracefully if malformed trailing token, preserve parsed moves so far
                break
            }
        }
        return true
    }

    companion object {
        const val DEFAULT_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        private val KNIGHT_DELTAS = arrayOf(
            -2 to -1, -2 to 1, -1 to -2, -1 to 2,
            1 to -2, 1 to 2, 2 to -1, 2 to 1
        )
        private val KING_DELTAS = arrayOf(
            -1 to -1, -1 to 0, -1 to 1, 0 to -1,
            0 to 1, 1 to -1, 1 to 0, 1 to 1
        )
        private val BISHOP_DIRS = arrayOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
        private val ROOK_DIRS = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        private val QUEEN_DIRS = BISHOP_DIRS + ROOK_DIRS

        private val HEADER_REGEX = Regex("""\[(\w+)\s+"([^"]*)"\]""")
        private val CLK_REGEX = Regex("""\[%clk\s+([^\]]+)\]""")

        fun parsePgnHeaders(pgn: String): Map<String, String> {
            val map = linkedMapOf<String, String>()
            for (match in HEADER_REGEX.findAll(pgn)) {
                map[match.groupValues[1].lowercase()] = match.groupValues[2]
            }
            return map
        }

        fun tokenizePgnMoves(pgn: String): List<String> {
            val cleaned = stripHeaders(pgn)
            val result = mutableListOf<String>()
            var i = 0
            var parenDepth = 0
            while (i < cleaned.length) {
                val ch = cleaned[i]
                when {
                    ch == '{' -> {
                        val end = cleaned.indexOf('}', i + 1)
                        i = if (end == -1) cleaned.length else end + 1
                    }
                    ch == ';' -> {
                        val end = cleaned.indexOf('\n', i + 1)
                        i = if (end == -1) cleaned.length else end + 1
                    }
                    ch == '(' -> {
                        parenDepth++
                        i++
                    }
                    ch == ')' -> {
                        if (parenDepth > 0) parenDepth--
                        i++
                    }
                    ch.isWhitespace() -> i++
                    else -> {
                        val start = i
                        while (i < cleaned.length && !cleaned[i].isWhitespace() && cleaned[i] !in charArrayOf('{', '}', '(', ')', ';')) {
                            i++
                        }
                        if (parenDepth == 0) {
                            var token = cleaned.substring(start, i)
                            // Strip move number prefixes like "1." or "12..."
                            token = token.replace(Regex("""^\d+\.+"""), "")
                            if (token.isNotEmpty() && !token.startsWith("$")) {
                                result.add(token)
                            }
                        }
                    }
                }
            }
            return result
        }

        /**
         * Extracts clock string per mainline move index (0-based).
         */
        fun extractClockMap(pgn: String): Map<Int, String> {
            val body = stripHeaders(pgn)
            val map = mutableMapOf<Int, String>()
            var i = 0
            var parenDepth = 0
            var moveIdx = -1

            while (i < body.length) {
                val ch = body[i]
                when {
                    ch == '{' -> {
                        val end = body.indexOf('}', i + 1)
                        val comment = if (end == -1) body.substring(i + 1) else body.substring(i + 1, end)
                        if (parenDepth == 0 && moveIdx >= 0) {
                            val clk = CLK_REGEX.find(comment)?.groupValues?.get(1)?.trim()
                            if (clk != null && !map.containsKey(moveIdx)) {
                                map[moveIdx] = clk
                            }
                        }
                        i = if (end == -1) body.length else end + 1
                    }
                    ch == ';' -> {
                        val end = body.indexOf('\n', i + 1)
                        i = if (end == -1) body.length else end + 1
                    }
                    ch == '(' -> {
                        parenDepth++
                        i++
                    }
                    ch == ')' -> {
                        if (parenDepth > 0) parenDepth--
                        i++
                    }
                    ch.isWhitespace() -> i++
                    else -> {
                        val start = i
                        while (i < body.length && !body[i].isWhitespace() && body[i] !in charArrayOf('{', '}', '(', ')', ';')) {
                            i++
                        }
                        if (parenDepth == 0) {
                            val token = body.substring(start, i).replace(Regex("""^\d+\.+"""), "")
                            if (token.isNotEmpty() && !token.startsWith("$") && token !in setOf("1-0", "0-1", "1/2-1/2", "*")) {
                                moveIdx++
                            }
                        }
                    }
                }
            }
            return map
        }

        private fun stripHeaders(pgn: String): String {
            return pgn.lines()
                .filterNot { it.trimStart().startsWith("[") && it.trimEnd().endsWith("]") }
                .joinToString("\n")
        }
    }
}
