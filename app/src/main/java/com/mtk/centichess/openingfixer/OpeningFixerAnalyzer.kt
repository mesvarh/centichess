package com.mtk.centichess.openingfixer

import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import com.mtk.centichess.classification.EvaluatedLine
import com.mtk.centichess.classification.OpeningBook
import com.mtk.centichess.data.GameListItem
import com.mtk.centichess.evaluation.EngineType
import com.mtk.centichess.evaluation.MoveEvaluator
import com.mtk.centichess.evaluation.StockfishEngineManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt

object OpeningFixerAnalyzer {

    const val MAX_OPENING_PLIES = 20 // First 10 full moves per side
    const val MIN_EVAL_LOSS_CP = 50
    private const val ALREADY_LOST_THRESHOLD_CP = -450

    data class ExtractedPlayerMove(
        val game: GameListItem,
        val openingName: String,
        val plyIndex: Int,
        val moveNumber: Int,
        val playerColor: PieceColor,
        val beforeFen: String,
        val beforeKey: String,
        val afterFen: String,
        val afterKey: String,
        val playedSan: String,
        val playedUci: String,
        val opponentLastMoveSquares: Pair<String, String>?,
        val moveHistorySan: List<String>
    )

    data class ExtractedGameOpenings(
        val game: GameListItem,
        val openingName: String,
        val playerColor: PieceColor,
        val playerMoves: List<ExtractedPlayerMove>
    )

    data class PositionEvalEvalOutcome(
        val evalBeforeWhiteCp: Int,
        val evalAfterWhiteCp: Int,
        val evalLossCp: Int,
        val isMateThreat: Boolean,
        val bestMoveUci: String,
        val topMovesLossCp: Map<String, Int>
    )

    fun normalizeFenKey(fen: String): String {
        val parts = fen.trim().split(' ')
        return if (parts.size >= 4) {
            "${parts[0]} ${parts[1]} ${parts[2]} ${parts[3]}"
        } else {
            fen.trim()
        }
    }

    fun extractOpeningMovesFromGames(
        games: List<GameListItem>,
        openingBook: OpeningBook?
    ): List<ExtractedGameOpenings> {
        val extracted = mutableListOf<ExtractedGameOpenings>()

        for (game in games) {
            val pgn = game.pgn?.trim().orEmpty()
            if (pgn.isBlank()) continue

            val headers = ChessBoard.parsePgnHeaders(pgn)
            val customFen = headers["fen"]
            if (customFen != null && customFen != ChessBoard.DEFAULT_FEN) continue

            val tokens = ChessBoard.tokenizePgnMoves(pgn)
            if (tokens.size < 2) continue

            val board = ChessBoard()
            val playedSanHistory = mutableListOf<String>()
            val playerColor = if (game.isWhite) PieceColor.WHITE else PieceColor.BLACK

            data class RawPly(
                val plyIndex: Int,
                val moveNumber: Int,
                val moverColor: PieceColor,
                val beforeFen: String,
                val afterFen: String,
                val san: String,
                val uci: String,
                val fromSq: String,
                val toSq: String,
                val opponentLastMove: Pair<String, String>?,
                val historyBefore: List<String>
            )

            val plies = mutableListOf<RawPly>()
            var prevMoveSquares: Pair<String, String>? = null
            val limit = minOf(MAX_OPENING_PLIES, tokens.size)

            for (ply in 0 until limit) {
                val token = tokens[ply]
                if (token in setOf("1-0", "0-1", "1/2-1/2", "*")) break
                val beforeFen = board.fen()
                val moverColor = board.turn()
                val moveNumber = (ply / 2) + 1
                val historySnapshot = playedSanHistory.toList()
                val moveObj = board.moveSan(token) ?: break
                val afterFen = board.fen()
                val uci = buildString {
                    append(moveObj.from)
                    append(moveObj.to)
                    if (moveObj.promotion != null) append(moveObj.promotion.code)
                }

                plies.add(
                    RawPly(
                        plyIndex = ply,
                        moveNumber = moveNumber,
                        moverColor = moverColor,
                        beforeFen = beforeFen,
                        afterFen = afterFen,
                        san = moveObj.san,
                        uci = uci,
                        fromSq = moveObj.from,
                        toSq = moveObj.to,
                        opponentLastMove = prevMoveSquares,
                        historyBefore = historySnapshot
                    )
                )

                playedSanHistory.add(moveObj.san)
                prevMoveSquares = moveObj.from to moveObj.to
            }

            if (plies.isEmpty()) continue

            val resolvedOpening = resolveOpeningName(
                playedSanHistory = playedSanHistory,
                gameOpening = game.openingName,
                headers = headers,
                openingBook = openingBook
            )

            val playerMoves = plies
                .filter { it.moverColor == playerColor }
                .map { ply ->
                    ExtractedPlayerMove(
                        game = game,
                        openingName = resolvedOpening,
                        plyIndex = ply.plyIndex,
                        moveNumber = ply.moveNumber,
                        playerColor = playerColor,
                        beforeFen = ply.beforeFen,
                        beforeKey = normalizeFenKey(ply.beforeFen),
                        afterFen = ply.afterFen,
                        afterKey = normalizeFenKey(ply.afterFen),
                        playedSan = ply.san,
                        playedUci = ply.uci,
                        opponentLastMoveSquares = ply.opponentLastMove,
                        moveHistorySan = ply.historyBefore
                    )
                }

            if (playerMoves.isNotEmpty()) {
                extracted.add(
                    ExtractedGameOpenings(
                        game = game,
                        openingName = resolvedOpening,
                        playerColor = playerColor,
                        playerMoves = playerMoves
                    )
                )
            }
        }

        return extracted
    }

    private fun resolveOpeningName(
        playedSanHistory: List<String>,
        gameOpening: String?,
        headers: Map<String, String>,
        openingBook: OpeningBook?
    ): String {
        openingBook?.findOpeningName(playedSanHistory)?.let { if (it.isNotBlank()) return it }
        if (!gameOpening.isNullOrBlank()) return gameOpening

        val headerOpening = headers["opening"]
        if (!headerOpening.isNullOrBlank()) {
            val eco = headers["eco"].orEmpty()
            return if (eco.isNotBlank()) "$eco: $headerOpening" else headerOpening
        }

        val ecoUrl = headers["ecourl"]
        if (!ecoUrl.isNullOrBlank()) {
            val slug = ecoUrl.substringAfterLast("/").substringBefore("?")
            if (slug.isNotBlank()) {
                val cleaned = slug.replace("-", " ").take(46).trim()
                val eco = headers["eco"].orEmpty()
                return if (eco.isNotBlank()) "$eco: $cleaned" else cleaned
            }
        }

        val eco = headers["eco"]
        if (!eco.isNullOrBlank()) return "Opening $eco"
        return "Unclassified Opening"
    }

    suspend fun scanGames(
        games: List<GameListItem>,
        engineManager: StockfishEngineManager,
        openingBook: OpeningBook?,
        engineType: EngineType,
        scanDepth: Int,
        isCancelled: AtomicBoolean,
        onProgress: (Int, String) -> Unit
    ): OpeningScanResult {
        openingBook?.ensureLoaded()
        onProgress(5, "Parsing opening moves from ${games.size} games…")

        val extractedGames = extractOpeningMovesFromGames(games, openingBook)
        val allPlayerMoves = extractedGames.flatMap { it.playerMoves }

        if (allPlayerMoves.isEmpty() || isCancelled.get()) {
            val wins = extractedGames.count { it.game.result == "win" }
            val losses = extractedGames.count { it.game.result == "loss" }
            val draws = extractedGames.size - wins - losses
            return OpeningScanResult(
                gamesScanned = extractedGames.size,
                wins = wins,
                draws = draws,
                losses = losses,
                mistakeGroups = emptyList(),
                openingStats = emptyList()
            )
        }

        val evalCache = ConcurrentHashMap<String, List<EvaluatedLine>>()
        evalCache[normalizeFenKey(ChessBoard.DEFAULT_FEN)] = MoveEvaluator.START_POSITION_EVALUATION.lines

        // Pass 1: Deduplicated positions BEFORE each player move (sorted early ply first)
        val uniqueBeforePositions = allPlayerMoves
            .sortedBy { it.plyIndex }
            .distinctBy { it.beforeKey }
            .filter { !evalCache.containsKey(it.beforeKey) }

        if (uniqueBeforePositions.isNotEmpty() && !isCancelled.get()) {
            evaluatePositionBatch(
                positions = uniqueBeforePositions.map { it.beforeKey to it.beforeFen },
                evalCache = evalCache,
                engineManager = engineManager,
                engineType = engineType,
                targetDepth = scanDepth,
                isCancelled = isCancelled,
                progressStart = 10,
                progressEnd = 65,
                phaseTitle = "Analyzing opening positions",
                onProgress = onProgress
            )
        }

        if (isCancelled.get()) {
            return OpeningScanResult(extractedGames.size, 0, 0, 0, emptyList(), emptyList())
        }

        // Pass 2: Only evaluate AFTER positions when playedUci was NOT in MultiPV top 3 of beforeLines
        val movesNeedingAfterEval = allPlayerMoves.filter { move ->
            if (evalCache.containsKey(move.afterKey)) return@filter false
            val beforeLines = evalCache[move.beforeKey].orEmpty()
            beforeLines.isNotEmpty() && beforeLines.none { it.uciMove == move.playedUci }
        }

        val uniqueAfterPositions = movesNeedingAfterEval
            .sortedBy { it.plyIndex }
            .distinctBy { it.afterKey }
            .filter { !evalCache.containsKey(it.afterKey) }

        if (uniqueAfterPositions.isNotEmpty() && !isCancelled.get()) {
            evaluatePositionBatch(
                positions = uniqueAfterPositions.map { it.afterKey to it.afterFen },
                evalCache = evalCache,
                engineManager = engineManager,
                engineType = engineType,
                targetDepth = scanDepth,
                isCancelled = isCancelled,
                progressStart = 65,
                progressEnd = 95,
                phaseTitle = "Checking non-top alternatives",
                onProgress = onProgress
            )
        }

        if (isCancelled.get()) {
            return OpeningScanResult(extractedGames.size, 0, 0, 0, emptyList(), emptyList())
        }

        onProgress(97, "Grouping recurring opening mistakes…")

        // Score & group mistakes
        val groupedByKey = linkedMapOf<Pair<String, String>, MutableList<Pair<ExtractedPlayerMove, PositionEvalEvalOutcome>>>()
        val gameHasMistakeSet = mutableSetOf<Pair<String, String>>() // gameId -> openingName

        for (move in allPlayerMoves) {
            val beforeLines = evalCache[move.beforeKey].orEmpty()
            if (beforeLines.isEmpty()) continue
            val afterLines = evalCache[move.afterKey].orEmpty()

            val outcome = evaluatePlayerMoveLoss(
                beforeLines = beforeLines,
                afterLines = afterLines,
                playedUci = move.playedUci,
                playerIsWhite = move.playerColor == PieceColor.WHITE
            ) ?: continue

            if (outcome.evalLossCp < MIN_EVAL_LOSS_CP) continue

            val key = move.beforeKey to move.playedUci
            groupedByKey.getOrPut(key) { mutableListOf() }.add(move to outcome)
            gameHasMistakeSet.add(move.game.gameId to move.openingName)
        }

        val mistakeGroups = groupedByKey.entries.mapNotNull { (key, entries) ->
            val firstMove = entries.first().first
            val firstOutcome = entries.first().second
            val beforeLines = evalCache[firstMove.beforeKey].orEmpty()
            val bestLine = beforeLines.firstOrNull { it.id == 1 } ?: return@mapNotNull null

            val bestSanMoves = convertPvUciToSan(
                fen = firstMove.beforeFen,
                moveNumber = firstMove.moveNumber,
                pvUci = bestLine.pv.ifEmpty { listOf(bestLine.uciMove) },
                maxMoves = 4
            )
            val bestMoveSan = convertSingleUciToSan(firstMove.beforeFen, firstOutcome.bestMoveUci)
                ?: return@mapNotNull null

            val avgLoss = entries.map { it.second.evalLossCp }.average().roundToInt()
            val severity = when {
                firstOutcome.isMateThreat || avgLoss >= 200 -> OpeningMistakeSeverity.BLUNDER
                avgLoss >= 100 -> OpeningMistakeSeverity.MISTAKE
                else -> OpeningMistakeSeverity.INACCURACY
            }

            val occurrences = entries
                .sortedByDescending { it.first.game.endTimeSeconds }
                .map { (m, out) ->
                    val oppName = if (m.game.isWhite) m.game.black else m.game.white
                    val oppRating = if (m.game.isWhite) m.game.blackRating else m.game.whiteRating
                    OpeningMistakeOccurrence(
                        gameId = m.game.gameId,
                        whiteName = m.game.white,
                        whiteRating = m.game.whiteRating,
                        blackName = m.game.black,
                        blackRating = m.game.blackRating,
                        opponent = oppName,
                        opponentRating = oppRating,
                        gameResult = m.game.result,
                        timeControl = m.game.timeControl,
                        accuracy = m.game.accuracy,
                        platform = m.game.platform,
                        endTimeSeconds = m.game.endTimeSeconds,
                        pgn = m.game.pgn.orEmpty(),
                        plyIndex = m.plyIndex,
                        moveNumber = m.moveNumber,
                        playerColor = m.playerColor,
                        playedSan = m.playedSan,
                        playedUci = m.playedUci,
                        evalLossCp = out.evalLossCp
                    )
                }

            val groupId = "${key.first.hashCode().toUInt()}_${key.second}"
            OpeningMistakeGroup(
                id = groupId,
                openingName = firstMove.openingName,
                playerColor = firstMove.playerColor,
                moveNumber = firstMove.moveNumber,
                plyIndex = firstMove.plyIndex,
                beforeFen = firstMove.beforeFen,
                opponentLastMoveSquares = firstMove.opponentLastMoveSquares,
                moveHistorySan = firstMove.moveHistorySan,
                playedSan = firstMove.playedSan,
                playedUci = firstMove.playedUci,
                bestMoveSan = bestMoveSan,
                bestMoveUci = firstOutcome.bestMoveUci,
                bestLinePvSan = bestSanMoves,
                topMovesLossCp = firstOutcome.topMovesLossCp,
                evalBeforeWhiteCp = firstOutcome.evalBeforeWhiteCp,
                evalAfterWhiteCp = firstOutcome.evalAfterWhiteCp,
                evalLossCp = avgLoss,
                isMateThreat = firstOutcome.isMateThreat,
                severity = severity,
                occurrences = occurrences
            )
        }.sortedWith(
            compareByDescending<OpeningMistakeGroup> { it.impactScore }
                .thenByDescending { it.frequency }
        )

        val mistakesPerOpening = mistakeGroups
            .groupBy { it.openingName to it.playerColor }
            .mapValues { (_, list) -> list.sumOf { it.frequency } }

        val openingStats = extractedGames
            .groupBy { it.openingName to it.playerColor }
            .map { (key, list) ->
                val (openingName, color) = key
                val wins = list.count { it.game.result == "win" }
                val losses = list.count { it.game.result == "loss" }
                val draws = list.size - wins - losses
                OpeningSummaryStat(
                    openingName = openingName,
                    playerColor = color,
                    gamesPlayed = list.size,
                    wins = wins,
                    draws = draws,
                    losses = losses,
                    mistakeCount = mistakesPerOpening[key] ?: 0
                )
            }
            .sortedByDescending { it.gamesPlayed }

        val totalWins = extractedGames.count { it.game.result == "win" }
        val totalLosses = extractedGames.count { it.game.result == "loss" }
        val totalDraws = extractedGames.size - totalWins - totalLosses

        onProgress(100, "Done")
        return OpeningScanResult(
            gamesScanned = extractedGames.size,
            wins = totalWins,
            draws = totalDraws,
            losses = totalLosses,
            mistakeGroups = mistakeGroups,
            openingStats = openingStats
        )
    }

    private suspend fun evaluatePositionBatch(
        positions: List<Pair<String, String>>,
        evalCache: ConcurrentHashMap<String, List<EvaluatedLine>>,
        engineManager: StockfishEngineManager,
        engineType: EngineType,
        targetDepth: Int,
        isCancelled: AtomicBoolean,
        progressStart: Int,
        progressEnd: Int,
        phaseTitle: String,
        onProgress: (Int, String) -> Unit
    ) = coroutineScope {
        val queue = ArrayDeque(positions)
        val total = queue.size
        val mutex = Mutex()
        val done = AtomicInteger(0)
        val workerCount = minOf(3, total)

        val jobs = (0 until workerCount).map { workerIdx ->
            val slotId = "fixer_$workerIdx"
            async {
                try {
                    while (!isCancelled.get()) {
                        val item = mutex.withLock {
                            if (queue.isEmpty()) null else queue.removeFirst()
                        } ?: break

                        val (fenKey, fullFen) = item
                        val result = engineManager.evaluate(
                            slotId = slotId,
                            fen = fullFen,
                            targetDepth = targetDepth,
                            preferredEngine = engineType
                        )
                        if (result.lines.isNotEmpty()) {
                            evalCache[fenKey] = result.lines
                        }
                        val finished = done.incrementAndGet()
                        val pct = progressStart + ((finished.toDouble() / total) * (progressEnd - progressStart)).roundToInt()
                        onProgress(pct.coerceIn(progressStart, progressEnd), "$phaseTitle ($finished/$total)")
                    }
                } finally {
                    engineManager.terminateSlot(slotId)
                }
            }
        }
        jobs.awaitAll()
    }

    fun evaluatePlayerMoveLoss(
        beforeLines: List<EvaluatedLine>,
        afterLines: List<EvaluatedLine>,
        playedUci: String,
        playerIsWhite: Boolean
    ): PositionEvalEvalOutcome? {
        val bestLine = beforeLines.firstOrNull { it.id == 1 } ?: return null
        val bestAdv = lineAdvantageForPlayerCp(bestLine, playerIsWhite)

        // Skip moves when position is already hopelessly lost from an earlier blunder
        if (bestAdv <= ALREADY_LOST_THRESHOLD_CP) return null

        val topMovesLoss = mutableMapOf<String, Int>()
        for (line in beforeLines) {
            if (line.uciMove.isBlank()) continue
            val adv = lineAdvantageForPlayerCp(line, playerIsWhite)
            topMovesLoss[line.uciMove] = (bestAdv - adv).coerceAtLeast(0)
        }

        if (playedUci == bestLine.uciMove) {
            val wScore = whitePerspectiveCp(bestLine)
            return PositionEvalEvalOutcome(
                evalBeforeWhiteCp = wScore,
                evalAfterWhiteCp = wScore,
                evalLossCp = 0,
                isMateThreat = false,
                bestMoveUci = bestLine.uciMove,
                topMovesLossCp = topMovesLoss
            )
        }

        val matchingBeforeLine = beforeLines.firstOrNull { it.uciMove == playedUci }
        val (afterAdv, evalAfterWhiteCp, afterIsMateAgainstPlayer) = if (matchingBeforeLine != null) {
            val adv = lineAdvantageForPlayerCp(matchingBeforeLine, playerIsWhite)
            val isMateAgainst = matchingBeforeLine.type == "mate" && adv <= -9000
            Triple(adv, whitePerspectiveCp(matchingBeforeLine), isMateAgainst)
        } else {
            val afterBest = afterLines.firstOrNull { it.id == 1 } ?: return null
            val adv = lineAdvantageForPlayerCp(afterBest, playerIsWhite)
            val isMateAgainst = afterBest.type == "mate" && adv <= -9000
            Triple(adv, whitePerspectiveCp(afterBest), isMateAgainst)
        }

        val rawLoss = (bestAdv - afterAdv).coerceAtLeast(0)
        val clampedLoss = if (afterIsMateAgainstPlayer) rawLoss.coerceAtMost(1500) else rawLoss.coerceAtMost(1200)

        return PositionEvalEvalOutcome(
            evalBeforeWhiteCp = whitePerspectiveCp(bestLine),
            evalAfterWhiteCp = evalAfterWhiteCp,
            evalLossCp = clampedLoss,
            isMateThreat = afterIsMateAgainstPlayer && bestAdv > -9000,
            bestMoveUci = bestLine.uciMove,
            topMovesLossCp = topMovesLoss
        )
    }

    private fun lineAdvantageForPlayerCp(line: EvaluatedLine, playerIsWhite: Boolean): Int {
        return if (line.type == "mate") {
            val whiteWins = line.score > 0
            val playerWins = if (playerIsWhite) whiteWins else !whiteWins
            val mateDistPenalty = abs(line.score) * 20
            if (playerWins) 10_000 - mateDistPenalty else -10_000 + mateDistPenalty
        } else {
            if (playerIsWhite) line.score else -line.score
        }
    }

    private fun whitePerspectiveCp(line: EvaluatedLine): Int {
        return if (line.type == "mate") {
            if (line.score > 0) 10_000 - abs(line.score) * 20 else -10_000 + abs(line.score) * 20
        } else {
            line.score
        }
    }

    private fun convertSingleUciToSan(fen: String, uci: String): String? {
        if (uci.length < 4) return null
        val board = ChessBoard(fen)
        val promo = uci.getOrNull(4)?.let { PieceType.fromCode(it) }
        return board.move(uci.substring(0, 2), uci.substring(2, 4), promo)?.san
    }

    private fun convertPvUciToSan(
        fen: String,
        moveNumber: Int,
        pvUci: List<String>,
        maxMoves: Int
    ): List<String> {
        val board = ChessBoard(fen)
        var currNum = moveNumber.coerceAtLeast(1)
        var isWhiteTurn = board.turn() == PieceColor.WHITE
        val list = mutableListOf<String>()

        for (uci in pvUci.take(maxMoves)) {
            if (uci.length < 4) break
            val promo = uci.getOrNull(4)?.let { PieceType.fromCode(it) }
            val moved = board.move(uci.substring(0, 2), uci.substring(2, 4), promo) ?: break
            val prefix = when {
                isWhiteTurn -> "$currNum. "
                list.isEmpty() -> "$currNum... "
                else -> ""
            }
            list.add(prefix + moved.san)
            if (!isWhiteTurn) currNum++
            isWhiteTurn = !isWhiteTurn
        }
        return list
    }

    fun formatCpFromWhite(cp: Int): String {
        if (abs(cp) >= 9000) {
            return if (cp > 0) "+M" else "-M"
        }
        val v = cp / 100.0
        return if (v >= 0) String.format("+%.2f", v) else String.format("%.2f", v)
    }

    fun formatLossPawns(lossCp: Int): String {
        return String.format("-%.2f", lossCp / 100.0)
    }
}
