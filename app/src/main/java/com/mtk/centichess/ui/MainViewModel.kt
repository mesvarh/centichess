package com.mtk.centichess.ui

import android.app.Application
import android.webkit.WebView
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.ChessMove
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedLine
import com.mtk.centichess.classification.GameAnalysisResult
import com.mtk.centichess.classification.GameClassifier
import com.mtk.centichess.classification.OpeningBook
import com.mtk.centichess.data.AppSettings
import com.mtk.centichess.data.BoardThemePreset
import com.mtk.centichess.data.GameFilterState
import com.mtk.centichess.data.GameListItem
import com.mtk.centichess.data.GamesRepository
import com.mtk.centichess.data.LoadedGame
import com.mtk.centichess.data.MoveNode
import com.mtk.centichess.data.MoveTree
import com.mtk.centichess.data.Platform
import com.mtk.centichess.data.PlayerInfo
import com.mtk.centichess.data.SettingsDataStore
import com.mtk.centichess.data.SoundPlayer
import com.mtk.centichess.evaluation.EngineType
import com.mtk.centichess.evaluation.EvaluationQueue
import com.mtk.centichess.evaluation.MoveEvaluator
import com.mtk.centichess.evaluation.StockfishEngineManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class AppTab(val label: String) {
    REPORT("Report"),
    MOVES("Moves"),
    GAMES("Games"),
    SETTINGS("Settings")
}

data class EvalBarUiState(
    val evalScore: Int = 0,
    val evalType: String = "cp",
    val mateForBlack: Boolean = false
)

data class ClockUiState(
    val whiteTime: String = "--:--",
    val blackTime: String = "--:--",
    val whiteLowTime: Boolean = false,
    val blackLowTime: Boolean = false,
    val activeTurn: PieceColor? = null
)

data class PendingPromotion(
    val from: String,
    val to: String
)

data class GamesTabUiState(
    val platform: Platform = Platform.CHESSCOM,
    val searchQuery: String = "",
    val pgnInputText: String = "",
    val selectedPgnFileName: String = "",
    val filters: GameFilterState = GameFilterState(),
    val allGames: List<GameListItem> = emptyList(),
    val filteredGames: List<GameListItem> = emptyList(),
    val visibleCount: Int = 15,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val avatarMap: Map<String, String> = emptyMap(),
    val canLoadMoreLichess: Boolean = false
)

data class MainUiState(
    val activeTab: AppTab = AppTab.REPORT,
    val boardFen: String = ChessBoard.DEFAULT_FEN,
    val turn: PieceColor = PieceColor.WHITE,
    val flipped: Boolean = false,
    val lastMoveSquares: Pair<String, String>? = null,
    val selectedSquare: String? = null,
    val legalDestinations: Map<String, Boolean> = emptyMap(),
    val moveClassificationBadge: Pair<String, Classification>? = null,
    val pendingPromotion: PendingPromotion? = null,
    val markedSquares: Set<String> = emptySet(),
    val arrows: List<Pair<String, String>> = emptyList(),
    val whitePlayer: PlayerInfo = PlayerInfo("White", "Unrated"),
    val blackPlayer: PlayerInfo = PlayerInfo("Black", "Unrated"),
    val clocks: ClockUiState = ClockUiState(),
    val evalBar: EvalBarUiState = EvalBarUiState(),
    val isAnalyzingGame: Boolean = false,
    val analysisProgress: Int = 0,
    val currentFunFact: String = MainViewModel.FUN_FACTS.first(),
    val miniEvalProgress: Int? = null,
    val gameSummaryMessage: String = GameClassifier.DEFAULT_EMPTY_MESSAGE,
    val analysisResult: GameAnalysisResult? = null,
    val currentNode: MoveNode = MoveNode(
        id = "root",
        moveNumber = null,
        san = null,
        move = null,
        fen = ChessBoard.DEFAULT_FEN,
        isMainline = true
    ),
    val previousNode: MoveNode? = null,
    val bestMoveSuggestionSan: String? = null,
    val isGameOver: Boolean = false,
    val gameOverMessage: String = "",
    val moveTreeVersion: Int = 0,
    val settings: AppSettings = AppSettings(),
    val gamesTab: GamesTabUiState = GamesTabUiState(),
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)
    private val repository = GamesRepository()
    private val engineManager = StockfishEngineManager(application)
    private val soundPlayer = SoundPlayer(application)
    private val openingBook = OpeningBook(application)

    val moveTree = MoveTree()
    private val evaluationQueue = EvaluationQueue(engineManager, openingBook, viewModelScope)

    private var currentGame: LoadedGame = repository.loadEmptyGame()
    private var analysisJob: Job? = null
    private var analysisCancelled = AtomicBoolean(false)
    private var factCycleJob: Job? = null
    private var lichessUntilTimestamp: Long? = null
    private var lastLoadedPlatformCache = mutableMapOf<Platform, String>()

    private val _uiState = MutableStateFlow(
        MainUiState(
            currentNode = moveTree.mainline.first().also {
                it.evaluatedMove = MoveEvaluator.START_POSITION_EVALUATION
            }
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        evaluationQueue.onMiniProgressChanged = { pct ->
            _uiState.update { it.copy(miniEvalProgress = pct) }
        }
        evaluationQueue.engineTypeProvider = { _uiState.value.settings.engineType }
        evaluationQueue.variationDepthProvider = { _uiState.value.settings.variationEngineDepth }

        viewModelScope.launch {
            openingBook.ensureLoaded()
        }

        viewModelScope.launch {
            var lastVisual: VisualSettings? = null
            settingsDataStore.settingsFlow.collect { newSettings ->
                val visual = VisualSettings(newSettings)
                val firstLoad = lastLoadedPlatformCache.isEmpty()

                if (firstLoad || visual != lastVisual) {
                    lastVisual = visual
                    _uiState.update { state ->
                        state.copy(
                            settings = newSettings,
                            gamesTab = if (firstLoad) {
                                state.gamesTab.copy(
                                    searchQuery = newSettings.lastUserChessCom,
                                    pgnInputText = newSettings.lastPgn
                                )
                            } else {
                                state.gamesTab
                            }
                        )
                    }
                }

                if (firstLoad) {
                    lastLoadedPlatformCache[Platform.CHESSCOM] = newSettings.lastUserChessCom
                    lastLoadedPlatformCache[Platform.LICHESS] = newSettings.lastUserLichess
                    lastLoadedPlatformCache[Platform.PGN] = newSettings.lastPgn
                    if (newSettings.lastUserChessCom.isNotBlank()) {
                        searchGames(newSettings.lastUserChessCom, Platform.CHESSCOM, saveSetting = false)
                    }
                }
            }
        }
    }

    fun attachEngineWebView(webView: WebView) {
        engineManager.attachWebView(webView)
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    // --- Board Interaction & Move Navigation ---

    fun onSquareClicked(square: String) {
        val state = _uiState.value
        if (state.isAnalyzingGame) return

        // Always clear user arrows/markers on tap (matches Chessboard.js)
        val clearedState = state.copy(markedSquares = emptySet(), arrows = emptyList())

        val board = ChessBoard(clearedState.boardFen)
        val currentlySelected = clearedState.selectedSquare

        if (currentlySelected != null && square == currentlySelected) {
            _uiState.value = clearedState.copy(selectedSquare = null, legalDestinations = emptyMap())
            return
        }

        if (currentlySelected != null && clearedState.legalDestinations.containsKey(square)) {
            attemptBoardMove(currentlySelected, square, board)
            return
        }

        val piece = board.get(square)
        if (piece != null && piece.color == board.turn()) {
            val legalMoves = board.legalMoves(square)
            val destMap = legalMoves.associate { it.to to (it.isCapture || it.isEnPassant) }
            _uiState.value = clearedState.copy(
                selectedSquare = square,
                legalDestinations = destMap
            )
        } else {
            _uiState.value = clearedState.copy(selectedSquare = null, legalDestinations = emptyMap())
        }
    }

    fun onPieceDragged(from: String, to: String) {
        val state = _uiState.value
        if (state.isAnalyzingGame || from == to) return

        val board = ChessBoard(state.boardFen)
        val piece = board.get(from) ?: return
        if (piece.color != board.turn()) return

        val legalMoves = board.legalMoves(from)
        if (legalMoves.any { it.to == to }) {
            attemptBoardMove(from, to, board)
        }
    }

    fun onSquareLongPressed(square: String) {
        _uiState.update { state ->
            val updated = state.markedSquares.toMutableSet()
            if (!updated.add(square)) updated.remove(square)
            state.copy(markedSquares = updated)
        }
    }

    fun onArrowDrawn(from: String, to: String) {
        if (from == to) {
            onSquareLongPressed(from)
            return
        }
        _uiState.update { state ->
            val pair = from to to
            val updated = state.arrows.toMutableList()
            if (updated.contains(pair)) updated.remove(pair) else updated.add(pair)
            state.copy(arrows = updated)
        }
    }

    fun confirmPromotion(pieceType: PieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        _uiState.update { it.copy(pendingPromotion = null) }
        executeValidatedMove(pending.from, pending.to, pieceType)
    }

    fun cancelPromotion() {
        _uiState.update {
            it.copy(
                pendingPromotion = null,
                selectedSquare = null,
                legalDestinations = emptyMap()
            )
        }
    }

    private fun attemptBoardMove(from: String, to: String, board: ChessBoard) {
        val legalMatching = board.legalMoves(from).filter { it.to == to }
        if (legalMatching.isEmpty()) {
            _uiState.update { it.copy(selectedSquare = null, legalDestinations = emptyMap()) }
            return
        }

        val needsPromotion = legalMatching.any { it.promotion != null }
        if (needsPromotion) {
            _uiState.update {
                it.copy(
                    pendingPromotion = PendingPromotion(from, to),
                    selectedSquare = null,
                    legalDestinations = emptyMap()
                )
            }
        } else {
            executeValidatedMove(from, to, null)
        }
    }

    private fun executeValidatedMove(from: String, to: String, promotion: PieceType?) {
        val currentNode = moveTree.currentNode
        val board = ChessBoard(currentNode.fen)
        val moveObj = board.move(from, to, promotion) ?: return

        val existingNode = moveTree.findExistingMove(currentNode, moveObj)
        val targetNode: MoveNode
        if (existingNode != null) {
            targetNode = existingNode
        } else {
            val newNode = moveTree.addMove(moveObj, currentNode.id) ?: return
            newNode.evaluationPending = true
            targetNode = newNode
            evaluationQueue.addToQueue(
                node = newNode,
                fen = newNode.fen,
                previousFen = currentNode.fen,
                moveTree = moveTree
            ) { result ->
                moveTree.updateClassification(result.nodeId, result.evaluatedMove)
                if (moveTree.currentNode.id == result.nodeId) {
                    syncBoardToNode(moveTree.currentNode, playSound = false)
                } else {
                    _uiState.update { it.copy(moveTreeVersion = it.moveTreeVersion + 1) }
                }
            }
        }

        navigateToNode(targetNode, playSound = true)
    }

    fun navigateToNode(node: MoveNode, playSound: Boolean = true) {
        moveTree.navigateTo(node.id)
        syncBoardToNode(node, playSound = playSound)
    }

    fun handleRestart() {
        val root = moveTree.mainline.firstOrNull() ?: return
        navigateToNode(root, playSound = false)
    }

    fun handlePrevious() {
        val prev = moveTree.getPreviousMove() ?: return
        navigateToNode(prev, playSound = false)
    }

    fun handleNext() {
        val next = moveTree.getNextMove() ?: return
        navigateToNode(next, playSound = true)
    }

    fun handleSkipToEnd() {
        val last = moveTree.mainline.lastOrNull() ?: return
        navigateToNode(last, playSound = false)
    }

    fun handleFlipBoard() {
        _uiState.update { it.copy(flipped = !it.flipped) }
    }

    fun handleGraphMoveClicked(moveIndex: Int) {
        val target = moveTree.mainline.getOrNull(moveIndex + 1) ?: return
        navigateToNode(target, playSound = true)
    }

    fun handleEngineLineClicked(line: EvaluatedLine, movesToPlay: Int) {
        val curr = moveTree.currentNode
        val moves = line.pv.take(movesToPlay)
        if (moves.isEmpty()) return

        val tempBoard = ChessBoard(curr.fen)
        var nodeToPlayFrom = curr

        for (uciMove in moves) {
            if (uciMove.length < 4) break
            val from = uciMove.substring(0, 2)
            val to = uciMove.substring(2, 4)
            val promo = if (uciMove.length > 4) PieceType.fromCode(uciMove[4]) else null
            val moveObj = tempBoard.move(from, to, promo) ?: break

            val existing = moveTree.findExistingMove(nodeToPlayFrom, moveObj)
            if (existing != null) {
                nodeToPlayFrom = existing
            } else {
                val created = moveTree.addMove(moveObj, nodeToPlayFrom.id) ?: break
                created.evaluationPending = true
                val parentFen = nodeToPlayFrom.fen
                evaluationQueue.addToQueue(
                    node = created,
                    fen = created.fen,
                    previousFen = parentFen,
                    moveTree = moveTree
                ) { result ->
                    moveTree.updateClassification(result.nodeId, result.evaluatedMove)
                    if (moveTree.currentNode.id == result.nodeId) {
                        syncBoardToNode(moveTree.currentNode, playSound = false)
                    } else {
                        _uiState.update { it.copy(moveTreeVersion = it.moveTreeVersion + 1) }
                    }
                }
                nodeToPlayFrom = created
            }
        }

        navigateToNode(nodeToPlayFrom, playSound = true)
    }

    private fun syncBoardToNode(node: MoveNode, playSound: Boolean) {
        if (node.id == "root" && node.evaluatedMove == null) {
            node.evaluatedMove = MoveEvaluator.START_POSITION_EVALUATION
        }

        val board = ChessBoard(node.fen)
        if (playSound && node.move != null) {
            soundPlayer.playMoveSound(node.move, _uiState.value.settings.audioEnabled)
        }

        val prevNode = when {
            node.isMainline && node.parentIndex != null -> moveTree.mainline.getOrNull(node.parentIndex)
            node.parentId != null -> moveTree.nodeMap[node.parentId]
            else -> null
        }

        // Compute best move suggestion for MoveInformation
        val bestSuggestionSan = computeBestMoveSuggestionSan(node, prevNode)

        // Determine EvalBar state & GameOver status
        val isGameOver = board.isGameOver()
        val gameOverMsg = when {
            board.isCheckmate() -> "${if (board.turn() == PieceColor.WHITE) "Black" else "White"} won by checkmate"
            board.isStalemate() -> "Draw by stalemate"
            board.isInsufficientMaterial() -> "Draw by insufficient material"
            board.isThreefoldRepetition() -> "Draw by threefold repetition"
            board.isFiftyMoveRule() -> "Draw by 50-move rule"
            else -> ""
        }

        val evalBarState = when {
            isGameOver -> EvalBarUiState(
                evalScore = 0,
                evalType = if (board.isCheckmate()) "mate" else "cp",
                mateForBlack = board.isCheckmate() && board.turn() == PieceColor.WHITE
            )
            node.evaluatedMove?.lines?.firstOrNull { it.id == 1 } != null -> {
                val top = node.evaluatedMove!!.lines.first { it.id == 1 }
                EvalBarUiState(
                    evalScore = top.score,
                    evalType = top.type,
                    mateForBlack = top.type == "mate" && top.score < 0
                )
            }
            node.evalScore != null -> EvalBarUiState(
                evalScore = node.evalScore!!,
                evalType = node.evalType,
                mateForBlack = node.evalType == "mate" && node.evalScore!! < 0
            )
            else -> _uiState.value.evalBar
        }

        val lastMoveSq = node.move?.let { it.from to it.to }
        val badge = if (node.move != null && node.classification != null) {
            node.move.to to node.classification!!
        } else {
            null
        }

        val clocksState = computeClocksState(node)

        _uiState.update { state ->
            state.copy(
                boardFen = node.fen,
                turn = board.turn(),
                lastMoveSquares = lastMoveSq,
                selectedSquare = null,
                legalDestinations = emptyMap(),
                moveClassificationBadge = badge,
                markedSquares = emptySet(),
                arrows = emptyList(),
                clocks = clocksState,
                evalBar = evalBarState,
                currentNode = node,
                previousNode = prevNode,
                bestMoveSuggestionSan = bestSuggestionSan,
                isGameOver = isGameOver,
                gameOverMessage = gameOverMsg,
                moveTreeVersion = state.moveTreeVersion + 1
            )
        }
    }

    private fun computeBestMoveSuggestionSan(node: MoveNode, prevNode: MoveNode?): String? {
        val classification = node.classification ?: return null
        if (classification in Classification.IGNORED_SUGGESTION_TYPES) return null
        val prevLines = prevNode?.evaluatedMove?.lines ?: return null
        val bestLine = prevLines.firstOrNull { it.id == 1 } ?: return null
        val bestUci = bestLine.uciMove.ifBlank { bestLine.pv.firstOrNull().orEmpty() }
        if (bestUci.length < 4) return null

        val tempBoard = ChessBoard(prevNode.fen)
        val from = bestUci.substring(0, 2)
        val to = bestUci.substring(2, 4)
        val promo = if (bestUci.length > 4) PieceType.fromCode(bestUci[4]) else null
        return tempBoard.move(from, to, promo)?.san
    }

    private fun computeClocksState(currentNode: MoveNode): ClockUiState {
        val pgn = currentGame.pgn
        val initialRaw = extractTimeControlBaseClock(pgn)
            ?: moveTree.mainline.getOrNull(1)?.clock

        if (currentNode.id == "root") {
            val formatted = initialRaw?.let { formatClock(it) } ?: "--:--"
            val secs = initialRaw?.let { parseClockSeconds(it) }
            return ClockUiState(
                whiteTime = formatted,
                blackTime = formatted,
                whiteLowTime = secs != null && secs < 10,
                blackLowTime = secs != null && secs < 10,
                activeTurn = PieceColor.WHITE
            )
        }

        var whiteRaw: String? = null
        var blackRaw: String? = null
        var nextTurn = PieceColor.WHITE

        val idx = moveTree.getNodeIndex(currentNode)
        if (idx != -1) {
            if (currentNode.move != null) {
                nextTurn = currentNode.move.color.opposite()
            }
            for (i in idx downTo 1) {
                val n = moveTree.mainline[i]
                val c = n.clock
                val color = n.move?.color
                if (c != null && color != null) {
                    if (color == PieceColor.WHITE && whiteRaw == null) whiteRaw = c
                    if (color == PieceColor.BLACK && blackRaw == null) blackRaw = c
                }
                if (whiteRaw != null && blackRaw != null) break
            }
        } else {
            val board = ChessBoard(currentNode.fen)
            nextTurn = board.turn()
        }

        if (whiteRaw == null) whiteRaw = initialRaw
        if (blackRaw == null) blackRaw = initialRaw

        val whiteSecs = whiteRaw?.let { parseClockSeconds(it) }
        val blackSecs = blackRaw?.let { parseClockSeconds(it) }

        return ClockUiState(
            whiteTime = whiteRaw?.let { formatClock(it) } ?: "--:--",
            blackTime = blackRaw?.let { formatClock(it) } ?: "--:--",
            whiteLowTime = whiteSecs != null && whiteSecs < 10,
            blackLowTime = blackSecs != null && blackSecs < 10,
            activeTurn = nextTurn
        )
    }

    private fun extractTimeControlBaseClock(pgn: String): String? {
        if (pgn.isBlank()) return null
        val tc = ChessBoard.parsePgnHeaders(pgn)["timecontrol"] ?: return null
        if (tc == "-") return null
        val baseSec = tc.substringBefore("+").toIntOrNull() ?: return null
        val hrs = baseSec / 3600
        val mins = (baseSec % 3600) / 60
        val secs = baseSec % 60
        return if (hrs > 0) String.format("%d:%02d:%02d", hrs, mins, secs)
        else String.format("%d:%02d", mins, secs)
    }

    private fun formatClock(raw: String): String {
        val parts = raw.trim().split(":")
        return when {
            parts.size >= 3 -> {
                val h = parts[0].toIntOrNull() ?: 0
                val m = parts[1].toIntOrNull() ?: 0
                val s = parts[2].substringBefore(".").toIntOrNull() ?: 0
                if (h > 0) String.format("%d:%02d:%02d", h, m, s)
                else String.format("%d:%02d", m, s)
            }
            parts.size == 2 -> {
                val m = parts[0].toIntOrNull() ?: 0
                val s = parts[1].substringBefore(".").toIntOrNull() ?: 0
                String.format("%d:%02d", m, s)
            }
            else -> raw
        }
    }

    private fun parseClockSeconds(raw: String): Int? {
        val parts = raw.trim().split(":")
        return when {
            parts.size >= 3 -> {
                val h = parts[0].toIntOrNull() ?: return null
                val m = parts[1].toIntOrNull() ?: return null
                val s = parts[2].substringBefore(".").toIntOrNull() ?: return null
                h * 3600 + m * 60 + s
            }
            parts.size == 2 -> {
                val m = parts[0].toIntOrNull() ?: return null
                val s = parts[1].substringBefore(".").toIntOrNull() ?: return null
                m * 60 + s
            }
            else -> null
        }
    }

    // --- Game Loading & Analysis ---

    fun selectAndAnalyzeGame(item: GameListItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(activeTab = AppTab.REPORT, isAnalyzingGame = true, analysisProgress = 0) }
            try {
                val loaded = repository.loadFullGame(item, _uiState.value.gamesTab.searchQuery)
                loadAndAnalyzeGame(loaded)
            } catch (e: Exception) {
                stopFactCycling()
                _uiState.update {
                    it.copy(
                        isAnalyzingGame = false,
                        snackbarMessage = e.message ?: "Failed to load game"
                    )
                }
            }
        }
    }

    fun loadAndAnalyzePgn(pgnText: String, fileName: String = "") {
        val trimmed = pgnText.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            settingsDataStore.setLastSearch(Platform.PGN, trimmed)
            val pgnItem = repository.processPgnItem(trimmed)
            val loaded = repository.loadGameFromPgn(trimmed)
            _uiState.update { state ->
                val updatedTab = state.gamesTab.copy(
                    pgnInputText = trimmed,
                    selectedPgnFileName = fileName.ifBlank { state.gamesTab.selectedPgnFileName },
                    allGames = listOf(pgnItem),
                    filteredGames = listOf(pgnItem),
                    visibleCount = 15,
                    errorMessage = null
                )
                state.copy(gamesTab = updatedTab, activeTab = AppTab.REPORT)
            }
            loadAndAnalyzeGame(loaded)
        }
    }

    fun loadAndAnalyzeGame(game: LoadedGame) {
        analysisCancelled.set(true)
        analysisJob?.cancel()
        evaluationQueue.clear()

        currentGame = game
        moveTree.buildFromPgn(game.pgn)
        val root = moveTree.mainline.first()
        root.evaluatedMove = MoveEvaluator.START_POSITION_EVALUATION

        val userIsBlack = game.username.equals(game.black.name, ignoreCase = true)

        analysisCancelled = AtomicBoolean(false)
        startFactCycling()

        _uiState.update { state ->
            state.copy(
                activeTab = AppTab.REPORT,
                boardFen = root.fen,
                turn = ChessBoard(root.fen).turn(),
                flipped = userIsBlack,
                lastMoveSquares = null,
                selectedSquare = null,
                legalDestinations = emptyMap(),
                moveClassificationBadge = null,
                markedSquares = emptySet(),
                arrows = emptyList(),
                whitePlayer = game.white,
                blackPlayer = game.black,
                clocks = computeClocksState(root),
                evalBar = EvalBarUiState(),
                isAnalyzingGame = moveTree.mainline.size > 1,
                analysisProgress = 0,
                analysisResult = null,
                gameSummaryMessage = GameClassifier.DEFAULT_EMPTY_MESSAGE,
                currentNode = root,
                previousNode = null,
                bestMoveSuggestionSan = null,
                isGameOver = false,
                gameOverMessage = "",
                moveTreeVersion = state.moveTreeVersion + 1
            )
        }

        if (moveTree.mainline.size <= 1) {
            stopFactCycling()
            return
        }

        val currentSettings = _uiState.value.settings
        val cancelFlag = analysisCancelled

        analysisJob = viewModelScope.launch {
            val result = MoveEvaluator.analyzeGame(
                pgn = game.pgn,
                whiteEloStr = game.white.elo,
                blackEloStr = game.black.elo,
                engineManager = engineManager,
                openingBook = openingBook,
                engineType = currentSettings.engineType,
                engineDepth = currentSettings.engineDepth,
                isCancelled = cancelFlag,
                onProgress = { pct ->
                    if (!cancelFlag.get()) {
                        _uiState.update { it.copy(analysisProgress = pct) }
                    }
                }
            )

            if (cancelFlag.get()) return@launch

            stopFactCycling()
            MoveEvaluator.applyClassificationsToMoveTree(moveTree, result.moves)

            val graphedMoves = result.moves.map { it.graph / 100.0 }
            val summary = GameClassifier.classifyGame(
                evaluations = graphedMoves,
                perspective = if (userIsBlack) "w" else "b",
                gameResult = game.result
            )

            _uiState.update { state ->
                state.copy(
                    isAnalyzingGame = false,
                    analysisProgress = 100,
                    analysisResult = result,
                    gameSummaryMessage = summary.message,
                    moveTreeVersion = state.moveTreeVersion + 1
                )
            }
            syncBoardToNode(moveTree.currentNode, playSound = false)
        }
    }

    fun cancelAnalysis() {
        analysisCancelled.set(true)
        analysisJob?.cancel()
        stopFactCycling()
        _uiState.update { it.copy(isAnalyzingGame = false) }
    }

    private fun startFactCycling() {
        factCycleJob?.cancel()
        _uiState.update { it.copy(currentFunFact = FUN_FACTS.random()) }
        factCycleJob = viewModelScope.launch {
            while (isActive) {
                delay(7107L)
                val current = _uiState.value.currentFunFact
                var next = FUN_FACTS.random()
                if (FUN_FACTS.size > 1 && next == current) {
                    next = FUN_FACTS[(FUN_FACTS.indexOf(current) + 1) % FUN_FACTS.size]
                }
                _uiState.update { it.copy(currentFunFact = next) }
            }
        }
    }

    private fun stopFactCycling() {
        factCycleJob?.cancel()
        factCycleJob = null
    }

    // --- Games Tab Actions ---

    fun selectPlatform(platform: Platform) {
        lichessUntilTimestamp = null
        val savedValue = when (platform) {
            Platform.CHESSCOM -> _uiState.value.settings.lastUserChessCom
            Platform.LICHESS -> _uiState.value.settings.lastUserLichess
            Platform.PGN -> _uiState.value.settings.lastPgn
        }
        _uiState.update { state ->
            state.copy(
                gamesTab = state.gamesTab.copy(
                    platform = platform,
                    searchQuery = if (platform != Platform.PGN) savedValue else state.gamesTab.searchQuery,
                    pgnInputText = if (platform == Platform.PGN) savedValue else state.gamesTab.pgnInputText,
                    allGames = emptyList(),
                    filteredGames = emptyList(),
                    visibleCount = 15,
                    errorMessage = null,
                    canLoadMoreLichess = false
                )
            )
        }

        if (platform != Platform.PGN && savedValue.isNotBlank()) {
            searchGames(savedValue, platform, saveSetting = false)
        } else if (platform == Platform.PGN && savedValue.isNotBlank()) {
            val item = repository.processPgnItem(savedValue)
            _uiState.update { state ->
                val filtered = listOf(item).filter { repository.matchesFilters(it, state.gamesTab.filters) }
                state.copy(
                    gamesTab = state.gamesTab.copy(
                        allGames = listOf(item),
                        filteredGames = filtered,
                        visibleCount = 15
                    )
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(gamesTab = it.gamesTab.copy(searchQuery = query)) }
    }

    fun updatePgnInputText(text: String) {
        _uiState.update { it.copy(gamesTab = it.gamesTab.copy(pgnInputText = text)) }
    }

    fun searchGames(
        username: String = _uiState.value.gamesTab.searchQuery,
        platform: Platform = _uiState.value.gamesTab.platform,
        saveSetting: Boolean = true
    ) {
        val clean = username.trim()
        if (clean.isBlank() || platform == Platform.PGN) return

        viewModelScope.launch {
            if (saveSetting) {
                settingsDataStore.setLastSearch(platform, clean)
            }
            lichessUntilTimestamp = null
            _uiState.update {
                it.copy(
                    gamesTab = it.gamesTab.copy(
                        isLoading = true,
                        errorMessage = null,
                        allGames = emptyList(),
                        filteredGames = emptyList(),
                        visibleCount = 15
                    )
                )
            }

            try {
                val loadedList = if (platform == Platform.LICHESS) {
                    val (games, oldest) = repository.fetchLichessGames(clean, maxGames = 15)
                    lichessUntilTimestamp = oldest
                    games
                } else {
                    repository.fetchChessComGames(clean)
                }

                val currentFilters = _uiState.value.gamesTab.filters
                val filtered = loadedList.filter { repository.matchesFilters(it, currentFilters) }

                _uiState.update { state ->
                    state.copy(
                        gamesTab = state.gamesTab.copy(
                            allGames = loadedList,
                            filteredGames = filtered,
                            visibleCount = 15,
                            isLoading = false,
                            errorMessage = if (loadedList.isEmpty()) "No games found for $clean."
                            else if (filtered.isEmpty()) "No games match the selected filters."
                            else null,
                            canLoadMoreLichess = platform == Platform.LICHESS && loadedList.isNotEmpty()
                        )
                    )
                }

                if (platform == Platform.CHESSCOM) {
                    fetchAvatarsForGames(loadedList.take(15))
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        gamesTab = state.gamesTab.copy(
                            isLoading = false,
                            errorMessage = "Error loading games. Check username and connection."
                        )
                    )
                }
            }
        }
    }

    fun loadMoreGames() {
        val tabState = _uiState.value.gamesTab
        if (tabState.isLoadingMore || tabState.isLoading) return

        if (tabState.platform == Platform.LICHESS && tabState.visibleCount >= tabState.filteredGames.size) {
            val clean = tabState.searchQuery.trim()
            if (clean.isBlank()) return
            viewModelScope.launch {
                _uiState.update { it.copy(gamesTab = it.gamesTab.copy(isLoadingMore = true)) }
                try {
                    val untilParam = lichessUntilTimestamp?.let { it - 1L }
                    val (more, oldest) = repository.fetchLichessGames(clean, maxGames = 15, untilTimestampMs = untilParam)
                    if (oldest != null) lichessUntilTimestamp = oldest
                    val combined = tabState.allGames + more
                    val filtered = combined.filter { repository.matchesFilters(it, tabState.filters) }
                    _uiState.update { state ->
                        state.copy(
                            gamesTab = state.gamesTab.copy(
                                allGames = combined,
                                filteredGames = filtered,
                                visibleCount = state.gamesTab.visibleCount + 30,
                                isLoadingMore = false,
                                canLoadMoreLichess = more.isNotEmpty()
                            )
                        )
                    }
                } catch (_: Exception) {
                    _uiState.update { it.copy(gamesTab = it.gamesTab.copy(isLoadingMore = false)) }
                }
            }
        } else {
            val newVisible = tabState.visibleCount + 30
            _uiState.update { it.copy(gamesTab = it.gamesTab.copy(visibleCount = newVisible)) }
            if (tabState.platform == Platform.CHESSCOM) {
                fetchAvatarsForGames(tabState.filteredGames.take(newVisible))
            }
        }
    }

    fun applyFilters(filters: GameFilterState) {
        _uiState.update { state ->
            val filtered = state.gamesTab.allGames.filter { repository.matchesFilters(it, filters) }
            state.copy(
                gamesTab = state.gamesTab.copy(
                    filters = filters,
                    filteredGames = filtered,
                    visibleCount = 15,
                    errorMessage = if (state.gamesTab.allGames.isNotEmpty() && filtered.isEmpty()) {
                        "No games match the selected filters."
                    } else null
                )
            )
        }
    }

    private fun fetchAvatarsForGames(games: List<GameListItem>) {
        val opponents = games.map { if (it.isWhite) it.black else it.white }.distinct()
        viewModelScope.launch {
            for (opponent in opponents) {
                if (_uiState.value.gamesTab.avatarMap.containsKey(opponent)) continue
                val url = repository.getCachedAvatar(opponent) ?: repository.fetchChessComAvatar(opponent)
                if (url != null) {
                    _uiState.update { state ->
                        state.copy(
                            gamesTab = state.gamesTab.copy(
                                avatarMap = state.gamesTab.avatarMap + (opponent to url)
                            )
                        )
                    }
                }
            }
        }
    }

    // --- Settings Actions ---

    fun selectBoardTheme(preset: BoardThemePreset) {
        viewModelScope.launch { settingsDataStore.selectBoardTheme(preset) }
    }

    fun setCustomBoardColors(light: Color, dark: Color) {
        viewModelScope.launch { settingsDataStore.setCustomBoardColors(light, dark) }
    }

    fun setPieceTheme(folder: String) {
        viewModelScope.launch { settingsDataStore.setPieceTheme(folder) }
    }

    fun setEngineType(type: EngineType) {
        viewModelScope.launch { settingsDataStore.setEngineType(type) }
    }

    fun setEngineDepth(depth: Int) {
        viewModelScope.launch { settingsDataStore.setEngineDepth(depth) }
    }

    fun setVariationEngineDepth(depth: Int) {
        viewModelScope.launch { settingsDataStore.setVariationEngineDepth(depth) }
    }

    fun setShowBoardLabels(show: Boolean) {
        viewModelScope.launch { settingsDataStore.setShowBoardLabels(show) }
    }

    fun setAudioEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAudioEnabled(enabled) }
    }

    fun getExportPgn(): String {
        val raw = currentGame.pgn.trim()
        if (raw.isNotBlank()) return raw
        return moveTree.toPgn(
            whiteName = currentGame.white.name,
            blackName = currentGame.black.name,
            result = currentGame.result
        )
    }

    override fun onCleared() {
        super.onCleared()
        analysisCancelled.set(true)
        engineManager.terminateAll()
        soundPlayer.release()
    }

    companion object {
        val FUN_FACTS = listOf(
            "The longest chess game theoretically possible is 5,949 moves. That's more than 3 moves!",
            "As late as 1560, Castling was actually two separate moves. You had to play R-KB1 on one move and K-KN1 on the next move.",
            "The word \"Checkmate\" in Chess comes from the Persian phrase \"Shah Mat,\" which means \"the King is dead.\"",
            "The Police raided a Chess Tournament in Cleveland in 1973, arrested the Tournament director and confiscated the Chess sets on charges of allowing gambling and possession of gambling devices.",
            "The longest official chess game lasted 269 moves (I. Nikolic - Arsovic, Belgrade 1989) and ended in a draw. That's at least 3 moves!",
            "Initially, the Queen could only move one square at a time, diagonally. Later, she could move two squares at a time, diagonally.",
            "Chess pieces don't look more realistic because before the game reached Europe, it passed through the Islamic world where sculpting figures was avoided.",
            "In many languages, the Pawn is a foot soldier, but in German and Spanish, it's a peasant or farmer, instead!",
            "About six hundred million (600,000,000) people know how to play chess worldwide!",
            "Chess is often cited by psychologists as an effective way to improve memory function.",
            "From the starting position, there are eight different ways to Mate in two moves and 355 different ways to Mate in three moves.",
            "Shogi legend Yoshiharu Habu took up chess as a hobby in his twenties and finished his first FIDE tournament with a 2342 rating.",
            "The maximum number of Knights you can place on a chessboard without any attacking another is 32.",
            "There are more possible chess games than there are atoms in the universe!",
            "Frank James Marshall waited 8 years to test the Marshall Attack over the board. He finally unleashed it in 1918 against Capablanca, and lost.",
            "The double pawn move, where pawns were allowed to advance two squares on their first move instead of one, was first introduced in Spain in 1281.",
            "The first chess game played between space and earth was on June 9, 1970 by the Soyuz-9 crew. The game ended in a draw.",
            "The Ponomariov vs Fritz game on November 21, 2005 is the last known win by a human against a top performing computer under tournament conditions.",
            "In 1956, at only 13 years old, Bobby Fischer beat Donald Byrne in what became known as the \"Game of the Century.\"",
            "Bobby Fischer was one of the youngest grandmasters in history, earning the title at age 15.",
            "Magnus Carlsen is the first chess champion to win in all three categories—blitz, classical, and rapid—in the same year.",
            "Devised in the 19th century by Otto Blathy, the longest known chess problem takes 290 moves to get to checkmate.",
            "The first mechanical clock to be used instead of hourglasses was invented by Thomas Wilson in 1883.",
            "The folding Chess board was invented in 1125 by a Chess-playing priest who disguised it as two books stacked together.",
            "The first computer program for playing chess was developed in 1951 by Alan Turing, who simulated it by hand on paper.",
            "The first Chessboard with alternating light and dark squares appeared in Europe in 1090!",
            "The second book ever printed in the English language was about chess!",
            "The rook is named from the Persian/Arabic word rukh, meaning chariot.",
            "In German, the knight is called 'Springer', which translates to 'jumper'.",
            "World Chess Champion Magnus Carlsen can recall hundreds of positions from his past games from memory.",
            "Chess boxing combines chess and boxing, alternating between rounds of chess and boxing.",
            "In 1960, Hungarian Grandmaster Janos Flesch played 52 opponents simultaneously while blindfolded, winning 31 games.",
            "\"I spend hours playing chess because I find it so much fun. The day it stops being fun is the day I give up.\" - Magnus Carlsen",
            "\"There are two types of sacrifices: Correct ones, and mine.\" - Mikhail Tal",
            "\"If your opponent offers you a draw, try to work out why he thinks he's worse off.\" - Nigel Short",
            "\"Even a poor plan is better than no plan at all.\" - Mikhail Chigorin",
            "Armenia is the first country to make chess a mandatory subject in schools."
        )
    }
}

private data class VisualSettings(
    val boardThemeId: String,
    val lightSquareColor: Color,
    val darkSquareColor: Color,
    val pieceTheme: String,
    val engineType: EngineType,
    val engineDepth: Int,
    val variationEngineDepth: Int,
    val showBoardLabels: Boolean,
    val audioEnabled: Boolean
) {
    constructor(s: AppSettings) : this(
        s.boardThemeId, s.lightSquareColor, s.darkSquareColor, s.pieceTheme,
        s.engineType, s.engineDepth, s.variationEngineDepth, s.showBoardLabels, s.audioEnabled
    )
}
