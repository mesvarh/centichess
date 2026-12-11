package com.mtk.centichess.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import com.mtk.centichess.openingfixer.ColorFilter
import com.mtk.centichess.openingfixer.DEMO_MISTAKE_GROUP
import com.mtk.centichess.openingfixer.DrillFeedbackStatus
import com.mtk.centichess.openingfixer.FixerSort
import com.mtk.centichess.openingfixer.OpeningDrillState
import com.mtk.centichess.openingfixer.OpeningFixerAnalyzer
import com.mtk.centichess.openingfixer.OpeningFixerUiState
import com.mtk.centichess.openingfixer.OpeningMistakeGroup
import com.mtk.centichess.openingfixer.OpeningPracticeState
import com.mtk.centichess.openingfixer.PracticeStatus
import com.mtk.centichess.endgames.*
import com.mtk.centichess.openings.*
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
    FIXER("Fixer"),
    OPENINGS("Openings"),
    ENDGAMES("Endgames"),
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
    val openingFixer: OpeningFixerUiState = OpeningFixerUiState(),
    val openingsTab: OpeningsTabUiState = OpeningsTabUiState(),
    val endgamesTab: EndgamesTabUiState = EndgamesTabUiState(),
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
    private var fixerScanJob: Job? = null
    private var fixerCancelled = AtomicBoolean(false)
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
                            },
                            openingFixer = if (firstLoad && state.openingFixer.username.isBlank()) {
                                val initialUser = if (state.openingFixer.platform == Platform.LICHESS) {
                                    newSettings.lastUserLichess
                                } else {
                                    newSettings.lastUserChessCom
                                }
                                state.openingFixer.copy(username = initialUser)
                            } else {
                                state.openingFixer
                            },
                            endgamesTab = state.endgamesTab.copy(
                                solvedIds = state.endgamesTab.solvedIds + newSettings.solvedEndgameIds
                            )
                        )
                    }
                } else if (newSettings.solvedEndgameIds != _uiState.value.endgamesTab.solvedIds) {
                    _uiState.update { state ->
                        state.copy(
                            endgamesTab = state.endgamesTab.copy(
                                solvedIds = state.endgamesTab.solvedIds + newSettings.solvedEndgameIds
                            )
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
        val prevTab = _uiState.value.activeTab
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.FIXER) {
            val fixer = _uiState.value.openingFixer
            if (fixer.isPracticeModeActive && fixer.practiceState != null) {
                applyPracticeToBoard(fixer.practiceState)
            } else {
                val drill = fixer.drillState
                if (drill != null) {
                    applyDrillToBoard(drill)
                }
            }
        } else if (tab == AppTab.ENDGAMES) {
            val activeEndgame = _uiState.value.endgamesTab.activeDrillState
            if (activeEndgame != null) {
                applyEndgameToBoard(activeEndgame)
            }
        } else if (prevTab == AppTab.FIXER || prevTab == AppTab.ENDGAMES) {
            val userIsBlack = currentGame.username.equals(currentGame.black.name, ignoreCase = true)
            _uiState.update {
                it.copy(
                    flipped = userIsBlack,
                    whitePlayer = currentGame.white,
                    blackPlayer = currentGame.black
                )
            }
            syncBoardToNode(moveTree.currentNode, playSound = false)
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    // --- Board Interaction & Move Navigation ---

    private fun maybeAutoResetFixerWrongAttempt(squareToCheck: String): MainUiState {
        val state = _uiState.value
        if (state.activeTab != AppTab.FIXER) return state

        if (state.openingFixer.isPracticeModeActive) {
            val practice = state.openingFixer.practiceState ?: return state
            if (practice.status == PracticeStatus.WRONG_MOVE || practice.status == PracticeStatus.ORIGINAL_MISTAKE) {
                val board = ChessBoard(practice.boardFen)
                val piece = board.get(squareToCheck)
                if (piece != null && piece.color == practice.playerColor) {
                    val reset = practice.copy(
                        status = PracticeStatus.READY_TO_MOVE,
                        classificationBadge = null,
                        arrows = emptyList(),
                        feedbackTitle = "Try Again",
                        feedbackMessage = "Choose your move carefully."
                    )
                    _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = reset)) }
                    applyPracticeToBoard(reset)
                    return _uiState.value
                }
            }
            return state
        }

        val drill = state.openingFixer.drillState ?: return state
        if (drill.status != DrillFeedbackStatus.WRONG_MOVE &&
            drill.status != DrillFeedbackStatus.ORIGINAL_MISTAKE
        ) {
            return state
        }
        val mistake = state.openingFixer.mistakeGroups.firstOrNull { it.id == drill.mistakeId } ?: return state
        val pieceOnBefore = ChessBoard(mistake.beforeFen).get(squareToCheck)
        if (pieceOnBefore != null && pieceOnBefore.color == mistake.playerColor) {
            val resetDrill = buildInitialDrillState(mistake)
            _uiState.update { it.copy(openingFixer = it.openingFixer.copy(drillState = resetDrill)) }
            applyDrillToBoard(resetDrill, mistake)
            return _uiState.value
        }
        return state
    }

    fun onSquareClicked(square: String) {
        val baseState = maybeAutoResetFixerWrongAttempt(square)
        if (baseState.isAnalyzingGame) return
        if (baseState.activeTab == AppTab.ENDGAMES) {
            val activeEndgame = baseState.endgamesTab.activeDrillState
            if (activeEndgame != null &&
                (activeEndgame.status == EndgameDrillStatus.OPPONENT_THINKING ||
                    ChessBoard(activeEndgame.boardFen).turn() != activeEndgame.playerColor)
            ) {
                return
            }
        }

        val keepHintArrows = (baseState.activeTab == AppTab.FIXER &&
            (baseState.openingFixer.drillState?.status == DrillFeedbackStatus.HINT ||
             baseState.openingFixer.practiceState?.arrows?.isNotEmpty() == true)) ||
            (baseState.activeTab == AppTab.ENDGAMES &&
             baseState.endgamesTab.activeDrillState?.arrows?.isNotEmpty() == true)
        val clearedState = baseState.copy(
            markedSquares = emptySet(),
            arrows = if (keepHintArrows) baseState.arrows else emptyList()
        )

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
        val state = maybeAutoResetFixerWrongAttempt(from)
        if (state.isAnalyzingGame || from == to) return
        if (state.activeTab == AppTab.ENDGAMES) {
            val activeEndgame = state.endgamesTab.activeDrillState
            if (activeEndgame != null &&
                (activeEndgame.status == EndgameDrillStatus.OPPONENT_THINKING ||
                    ChessBoard(activeEndgame.boardFen).turn() != activeEndgame.playerColor)
            ) {
                return
            }
        }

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
        val state = _uiState.value
        if (state.activeTab == AppTab.FIXER) {
            if (state.openingFixer.isPracticeModeActive && state.openingFixer.practiceState != null) {
                executeFixerPracticeMove(from, to, promotion)
                return
            }
            if (state.openingFixer.drillState != null) {
                executeFixerDrillMove(from, to, promotion)
                return
            }
        }
        if (state.activeTab == AppTab.ENDGAMES && state.endgamesTab.activeDrillState != null) {
            executeEndgameMove(from, to, promotion)
            return
        }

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

    fun copyGamePgn(item: GameListItem) {
        viewModelScope.launch {
            try {
                val pgn = if (!item.pgn.isNullOrBlank()) {
                    item.pgn
                } else {
                    val loaded = repository.loadFullGame(item, _uiState.value.gamesTab.searchQuery)
                    loaded.pgn
                }
                if (pgn.isBlank()) {
                    _uiState.update { it.copy(snackbarMessage = "No PGN available for this game") }
                    return@launch
                }
                val app = getApplication<Application>()
                val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Centichess PGN", pgn))
                _uiState.update { it.copy(snackbarMessage = "PGN copied to clipboard") }
            } catch (e: Exception) {
                _uiState.update { it.copy(snackbarMessage = e.message ?: "Failed to copy PGN") }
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

    // --- Opening Fixer Actions ---

    fun setFixerPlatform(platform: Platform) {
        val savedUser = when (platform) {
            Platform.CHESSCOM -> _uiState.value.settings.lastUserChessCom
            Platform.LICHESS -> _uiState.value.settings.lastUserLichess
            Platform.PGN -> ""
        }
        _uiState.update { state ->
            state.copy(
                openingFixer = state.openingFixer.copy(
                    platform = platform,
                    username = if (platform == Platform.PGN) "" else savedUser.ifBlank { state.openingFixer.username },
                    errorMessage = null
                )
            )
        }
    }

    fun setFixerUsername(username: String) {
        _uiState.update { state ->
            state.copy(openingFixer = state.openingFixer.copy(username = username, errorMessage = null))
        }
    }

    fun setFixerDepth(depth: Int) {
        _uiState.update { state ->
            state.copy(openingFixer = state.openingFixer.copy(scanDepth = depth.coerceIn(6, 16)))
        }
    }

    fun setFixerColorFilter(filter: ColorFilter) {
        _uiState.update { state ->
            state.copy(openingFixer = state.openingFixer.copy(colorFilter = filter))
        }
    }

    fun setFixerSort(sort: FixerSort) {
        _uiState.update { state ->
            state.copy(openingFixer = state.openingFixer.copy(sortBy = sort))
        }
    }

    fun toggleFixerRepertoireBreakdown() {
        _uiState.update { state ->
            state.copy(
                openingFixer = state.openingFixer.copy(
                    showRepertoireBreakdown = !state.openingFixer.showRepertoireBreakdown
                )
            )
        }
    }

    fun scanOpeningMistakes() {
        val fixer = _uiState.value.openingFixer
        val cleanUser = fixer.username.trim()
        if (cleanUser.isBlank()) {
            _uiState.update {
                it.copy(openingFixer = it.openingFixer.copy(errorMessage = "Enter a Chess.com or Lichess username first."))
            }
            return
        }

        fixerCancelled.set(true)
        fixerScanJob?.cancel()
        fixerCancelled = AtomicBoolean(false)
        val cancelFlag = fixerCancelled

        _uiState.update { state ->
            state.copy(
                openingFixer = state.openingFixer.copy(
                    isScanning = true,
                    scanPhaseLabel = "Fetching last 50 ${fixer.platform.label} games…",
                    scanProgressPercent = 2,
                    errorMessage = null
                )
            )
        }

        fixerScanJob = viewModelScope.launch {
            try {
                settingsDataStore.setLastSearch(fixer.platform, cleanUser)
                val games = repository.fetchLastGamesForFixer(cleanUser, fixer.platform, limit = 50)
                if (cancelFlag.get()) return@launch

                if (games.isEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            openingFixer = state.openingFixer.copy(
                                isScanning = false,
                                hasScanned = true,
                                gamesScannedCount = 0,
                                mistakeGroups = emptyList(),
                                openingStats = emptyList(),
                                selectedMistakeId = null,
                                drillState = null,
                                errorMessage = "No standard chess games found for $cleanUser on ${fixer.platform.label}."
                            )
                        )
                    }
                    return@launch
                }

                val result = OpeningFixerAnalyzer.scanGames(
                    games = games,
                    engineManager = engineManager,
                    openingBook = openingBook,
                    engineType = _uiState.value.settings.engineType,
                    scanDepth = fixer.scanDepth,
                    isCancelled = cancelFlag,
                    onProgress = { pct, label ->
                        if (!cancelFlag.get()) {
                            _uiState.update { state ->
                                state.copy(
                                    openingFixer = state.openingFixer.copy(
                                        scanProgressPercent = pct,
                                        scanPhaseLabel = label
                                    )
                                )
                            }
                        }
                    }
                )

                if (cancelFlag.get()) return@launch

                val firstMistake = result.mistakeGroups.firstOrNull()
                val initialDrill = firstMistake?.let { buildInitialDrillState(it) }
                val cachedAvatars = buildMap {
                    putAll(_uiState.value.gamesTab.avatarMap)
                    putAll(_uiState.value.openingFixer.avatarMap)
                    repository.getCachedAvatar(cleanUser)?.let { put(cleanUser, it) }
                    for (group in result.mistakeGroups) {
                        for (occ in group.occurrences) {
                            repository.getCachedAvatar(occ.whiteName)?.let { put(occ.whiteName, it) }
                            repository.getCachedAvatar(occ.blackName)?.let { put(occ.blackName, it) }
                        }
                    }
                }

                _uiState.update { state ->
                    state.copy(
                        openingFixer = state.openingFixer.copy(
                            isScanning = false,
                            hasScanned = true,
                            scanProgressPercent = 100,
                            scanPhaseLabel = "Complete",
                            gamesScannedCount = result.gamesScanned,
                            scanWins = result.wins,
                            scanDraws = result.draws,
                            scanLosses = result.losses,
                            mistakeGroups = result.mistakeGroups,
                            openingStats = result.openingStats,
                            avatarMap = cachedAvatars,
                            selectedMistakeId = firstMistake?.id,
                            selectedOccurrenceIndex = 0,
                            drillState = initialDrill,
                            fixedIds = emptySet(),
                            errorMessage = null
                        )
                    )
                }

                if (initialDrill != null && _uiState.value.activeTab == AppTab.FIXER) {
                    applyDrillToBoard(initialDrill, firstMistake)
                }

                if (fixer.platform == Platform.CHESSCOM) {
                    fetchAvatarsForFixer(cleanUser, result.mistakeGroups)
                }
            } catch (e: Exception) {
                if (cancelFlag.get()) return@launch
                _uiState.update { state ->
                    state.copy(
                        openingFixer = state.openingFixer.copy(
                            isScanning = false,
                            errorMessage = e.message ?: "Failed to scan opening games."
                        )
                    )
                }
            }
        }
    }

    fun cancelOpeningScan() {
        fixerCancelled.set(true)
        fixerScanJob?.cancel()
        _uiState.update { state ->
            state.copy(openingFixer = state.openingFixer.copy(isScanning = false, scanPhaseLabel = "Cancelled"))
        }
    }

    fun selectMistakeForDrill(mistake: OpeningMistakeGroup) {
        val drill = buildInitialDrillState(mistake)
        _uiState.update { state ->
            state.copy(
                openingFixer = state.openingFixer.copy(
                    selectedMistakeId = mistake.id,
                    selectedOccurrenceIndex = 0,
                    drillState = drill
                )
            )
        }
        applyDrillToBoard(drill, mistake, occurrenceIndex = 0)
    }

    fun selectMistakeOccurrence(index: Int) {
        val fixer = _uiState.value.openingFixer
        val mistake = fixer.mistakeGroups.firstOrNull { it.id == fixer.selectedMistakeId } ?: return
        if (mistake.occurrences.isEmpty()) return
        val safeIdx = ((index % mistake.occurrences.size) + mistake.occurrences.size) % mistake.occurrences.size
        _uiState.update { state ->
            state.copy(openingFixer = state.openingFixer.copy(selectedOccurrenceIndex = safeIdx))
        }
        val drill = _uiState.value.openingFixer.drillState ?: return
        applyDrillToBoard(drill, mistake, occurrenceIndex = safeIdx)
    }

    fun showFixerHint() {
        val state = _uiState.value
        val mistake = state.openingFixer.mistakeGroups.firstOrNull { it.id == state.openingFixer.selectedMistakeId } ?: return
        if (mistake.bestMoveUci.length < 4) return
        val from = mistake.bestMoveUci.substring(0, 2)
        val to = mistake.bestMoveUci.substring(2, 4)

        val updatedDrill = buildInitialDrillState(mistake).copy(
            arrows = listOf(from to to),
            status = DrillFeedbackStatus.HINT,
            feedbackMessage = "Hint: Look at moving from ${from.uppercase()} to ${to.uppercase()}."
        )
        _uiState.update { it.copy(openingFixer = it.openingFixer.copy(drillState = updatedDrill)) }
        applyDrillToBoard(updatedDrill, mistake)
    }

    fun revealFixerSolution() {
        val state = _uiState.value
        val mistake = state.openingFixer.mistakeGroups.firstOrNull { it.id == state.openingFixer.selectedMistakeId } ?: return
        val uci = mistake.bestMoveUci
        if (uci.length < 4) return

        val board = ChessBoard(mistake.beforeFen)
        val promo = uci.getOrNull(4)?.let { PieceType.fromCode(it) }
        val moved = board.move(uci.substring(0, 2), uci.substring(2, 4), promo) ?: return
        soundPlayer.playMoveSound(moved, state.settings.audioEnabled)

        val lineText = if (mistake.bestLinePvSan.isNotEmpty()) {
            " Best line: ${mistake.bestLinePvSan.joinToString(" ")}"
        } else ""

        val updatedDrill = OpeningDrillState(
            mistakeId = mistake.id,
            boardFen = board.fen(),
            flipped = mistake.playerColor == PieceColor.BLACK,
            lastMoveSquares = moved.from to moved.to,
            classificationBadge = moved.to to Classification.PERFECT,
            arrows = emptyList(),
            status = DrillFeedbackStatus.REVEALED,
            feedbackMessage = "Best is ${mistake.bestMoveSan} (${OpeningFixerAnalyzer.formatCpFromWhite(mistake.evalBeforeWhiteCp)}).$lineText",
            attemptedMoveSan = moved.san
        )
        _uiState.update { it.copy(openingFixer = it.openingFixer.copy(drillState = updatedDrill)) }
        applyDrillToBoard(updatedDrill, mistake, evalWhiteCp = mistake.evalBeforeWhiteCp)
    }

    fun retryFixerDrill() {
        val state = _uiState.value
        val mistake = state.openingFixer.mistakeGroups.firstOrNull { it.id == state.openingFixer.selectedMistakeId } ?: return
        selectMistakeForDrill(mistake)
    }

    fun drillNextMistake() {
        val fixer = _uiState.value.openingFixer
        val list = fixer.filteredMistakes
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == fixer.selectedMistakeId }
        val unfixedNext = list.drop((currentIdx + 1).coerceAtLeast(0)).firstOrNull { it.id !in fixer.fixedIds }
            ?: list.firstOrNull { it.id !in fixer.fixedIds && it.id != fixer.selectedMistakeId }
            ?: list[(currentIdx + 1) % list.size]
        selectMistakeForDrill(unfixedNext)
    }

    fun openMistakeGame(mistake: OpeningMistakeGroup) {
        val fixer = _uiState.value.openingFixer
        val occurrence = mistake.occurrences.getOrNull(fixer.selectedOccurrenceIndex)
            ?: mistake.occurrences.firstOrNull()
            ?: return
        if (occurrence.pgn.isBlank()) return
        val loaded = repository.loadGameFromPgn(occurrence.pgn)
        val avatars = fixer.avatarMap
        val whitePlayerInfo = loaded.white.copy(
            avatarUrl = loaded.white.avatarUrl ?: findAvatar(avatars, occurrence.whiteName)
        )
        val blackPlayerInfo = loaded.black.copy(
            avatarUrl = loaded.black.avatarUrl ?: findAvatar(avatars, occurrence.blackName)
        )
        val withPlayer = loaded.copy(
            username = fixer.username.trim().ifBlank { loaded.username },
            white = whitePlayerInfo,
            black = blackPlayerInfo
        )
        loadAndAnalyzeGame(withPlayer)
    }

    fun copyMistakeGamePgn(mistake: OpeningMistakeGroup) {
        val fixer = _uiState.value.openingFixer
        val occurrence = mistake.occurrences.getOrNull(fixer.selectedOccurrenceIndex)
            ?: mistake.occurrences.firstOrNull()
            ?: return
        val pgn = occurrence.pgn.trim()
        if (pgn.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = "No PGN available for this game") }
            return
        }
        val app = getApplication<Application>()
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Centichess PGN", pgn))
        _uiState.update { it.copy(snackbarMessage = "PGN copied to clipboard") }
    }

    // --- Openings Library Methods ---

    fun updateOpeningsSearchQuery(query: String) {
        _uiState.update { it.copy(openingsTab = it.openingsTab.copy(searchQuery = query)) }
    }

    fun selectOpeningsCategory(category: String) {
        _uiState.update { it.copy(openingsTab = it.openingsTab.copy(selectedCategory = category)) }
    }

    fun loadOpeningVariation(variation: OpeningVariation) {
        val group = CURATED_OPENINGS_LIBRARY.firstOrNull { g -> g.variations.any { it.id == variation.id } }
        val isBlack = group?.side == PieceColor.BLACK

        val pgnBuilder = StringBuilder()
        var moveNum = 1
        for (i in variation.movesSan.indices) {
            if (i % 2 == 0) {
                pgnBuilder.append("$moveNum. ")
            }
            pgnBuilder.append("${variation.movesSan[i]} ")
            if (i % 2 != 0) {
                moveNum++
            }
        }
        val pgn = pgnBuilder.toString().trim()
        val loaded = LoadedGame(
            username = variation.name,
            pgn = pgn,
            result = "*",
            white = PlayerInfo("White"),
            black = PlayerInfo("Black"),
            platform = Platform.PGN
        )
        loadAndAnalyzeGame(loaded)
        _uiState.update { it.copy(flipped = isBlack) }
        selectTab(AppTab.MOVES)
        showMessage("Loaded variation: ${variation.name} (${if (isBlack) "Black perspective" else "White perspective"})")
    }

    // --- 100+ Endgames Training Drills ---

    fun updateEndgamesSearchQuery(query: String) {
        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(searchQuery = query)) }
    }

    fun selectEndgameChapter(chapter: EndgameChapter) {
        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(selectedChapter = chapter)) }
    }

    fun selectEndgameStatusFilter(filter: EndgameStatusFilter) {
        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(statusFilter = filter)) }
    }

    fun startEndgameDrill(drill: EndgameDrillItem) {
        val board = ChessBoard(drill.fen)
        val flipped = drill.playerColor == PieceColor.BLACK
        val opponentMovesFirst = board.turn() != drill.playerColor && drill.solutionMovesSan.isNotEmpty()
        val initial = if (opponentMovesFirst) {
            EndgameActiveDrillState(
                drillId = drill.id,
                boardFen = drill.fen,
                flipped = flipped,
                playerColor = drill.playerColor,
                currentPlyIndex = 0,
                playedMovesSan = emptyList(),
                lastMoveSquares = null,
                classificationBadge = null,
                arrows = emptyList(),
                status = EndgameDrillStatus.OPPONENT_THINKING,
                feedbackTitle = "Setting Up Position...",
                feedbackMessage = "Opponent is playing ${drill.solutionMovesSan.first()}..."
            )
        } else {
            EndgameActiveDrillState(
                drillId = drill.id,
                boardFen = drill.fen,
                flipped = flipped,
                playerColor = drill.playerColor,
                currentPlyIndex = 0,
                playedMovesSan = emptyList(),
                lastMoveSquares = null,
                classificationBadge = null,
                arrows = emptyList(),
                status = EndgameDrillStatus.READY,
                feedbackTitle = "${if (drill.playerColor == PieceColor.WHITE) "White" else "Black"} to ${drill.goal.label}",
                feedbackMessage = drill.prompt
            )
        }
        _uiState.update {
            it.copy(
                activeTab = AppTab.ENDGAMES,
                endgamesTab = it.endgamesTab.copy(
                    activeDrillId = drill.id,
                    activeDrillState = initial
                )
            )
        }
        applyEndgameToBoard(initial)

        if (opponentMovesFirst) {
            viewModelScope.launch {
                delay(350)
                val cur = _uiState.value.endgamesTab.activeDrillState ?: return@launch
                if (cur.drillId != drill.id || cur.status != EndgameDrillStatus.OPPONENT_THINKING || cur.currentPlyIndex != 0) {
                    return@launch
                }
                val oppSan = drill.solutionMovesSan.firstOrNull() ?: return@launch
                val oppBoard = ChessBoard(cur.boardFen)
                val oppMove = oppBoard.moveSan(oppSan) ?: return@launch
                soundPlayer.playMoveSound(oppMove, _uiState.value.settings.audioEnabled)
                val afterOppState = cur.copy(
                    boardFen = oppBoard.fen(),
                    currentPlyIndex = 1,
                    playedMovesSan = listOf(oppMove.san),
                    lastMoveSquares = oppMove.from to oppMove.to,
                    status = EndgameDrillStatus.READY,
                    feedbackTitle = "${if (drill.playerColor == PieceColor.WHITE) "White" else "Black"} to ${drill.goal.label}",
                    feedbackMessage = "Opponent played ${oppMove.san}. ${drill.prompt}"
                )
                _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = afterOppState)) }
                applyEndgameToBoard(afterOppState)
            }
        }
    }

    fun closeEndgameDrill() {
        _uiState.update {
            it.copy(
                endgamesTab = it.endgamesTab.copy(
                    activeDrillId = null,
                    activeDrillState = null
                )
            )
        }
        val userIsBlack = currentGame.username.equals(currentGame.black.name, ignoreCase = true)
        _uiState.update {
            it.copy(
                flipped = userIsBlack,
                whitePlayer = currentGame.white,
                blackPlayer = currentGame.black
            )
        }
        syncBoardToNode(moveTree.currentNode, playSound = false)
    }

    fun showEndgameHint() {
        val current = _uiState.value.endgamesTab.activeDrillState ?: return
        if (current.status == EndgameDrillStatus.OPPONENT_THINKING) return
        val drill = _uiState.value.endgamesTab.drills.firstOrNull { it.id == current.drillId } ?: return
        val expectedSan = drill.solutionMovesSan.getOrNull(current.currentPlyIndex) ?: return
        val board = ChessBoard(current.boardFen)
        val moveObj = board.legalMoves().firstOrNull { normalizeSanForEndgame(it.san) == normalizeSanForEndgame(expectedSan) }
        if (moveObj == null) {
            showMessage("Tap Play vs Stockfish to continue this endgame")
            return
        }
        val updated = current.copy(
            arrows = listOf(moveObj.from to moveObj.to),
            feedbackTitle = "Hint",
            feedbackMessage = "Look at moving from ${moveObj.from.uppercase()} to ${moveObj.to.uppercase()} (${moveObj.san})."
        )
        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = updated)) }
        applyEndgameToBoard(updated)
    }

    fun revealEndgameSolution() {
        val current = _uiState.value.endgamesTab.activeDrillState ?: return
        if (current.status == EndgameDrillStatus.OPPONENT_THINKING) return
        val drill = _uiState.value.endgamesTab.drills.firstOrNull { it.id == current.drillId } ?: return
        val board = ChessBoard(current.boardFen)
        val nextSan = drill.solutionMovesSan.getOrNull(current.currentPlyIndex)
        val nextMoveObj = if (nextSan != null) {
            board.legalMoves().firstOrNull { normalizeSanForEndgame(it.san) == normalizeSanForEndgame(nextSan) }
        } else null
        val updated = current.copy(
            arrows = if (nextMoveObj != null) listOf(nextMoveObj.from to nextMoveObj.to) else emptyList(),
            status = EndgameDrillStatus.REVEALED,
            feedbackTitle = "Theoretical Solution",
            feedbackMessage = "Key line: ${drill.solutionMovesSan.joinToString(" ")}. ${drill.keyIdea}"
        )
        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = updated)) }
        applyEndgameToBoard(updated)
    }

    fun retryEndgameDrill() {
        val current = _uiState.value.endgamesTab.activeDrillState ?: return
        val drill = _uiState.value.endgamesTab.drills.firstOrNull { it.id == current.drillId } ?: return
        startEndgameDrill(drill)
    }

    fun nextEndgameDrill() {
        val tab = _uiState.value.endgamesTab
        val list = tab.filteredDrills.ifEmpty { tab.drills }
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == tab.activeDrillId }
        val nextDrill = if (currentIdx >= 0) list[(currentIdx + 1) % list.size] else list.first()
        startEndgameDrill(nextDrill)
    }

    fun startEndgameSparring() {
        val current = _uiState.value.endgamesTab.activeDrillState ?: return
        if (current.status == EndgameDrillStatus.OPPONENT_THINKING) return
        val updated = current.copy(
            isSparring = true,
            status = EndgameDrillStatus.SPARRING,
            arrows = emptyList(),
            feedbackTitle = "Sparring vs Stockfish",
            feedbackMessage = "Play your moves on the board — Stockfish will defend every move!"
        )
        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = updated)) }
        applyEndgameToBoard(updated)
    }

    private fun normalizeSanForEndgame(san: String): String =
        san.trim().replace("0-0-0", "O-O-O").replace("0-0", "O-O").trimEnd('+', '#', '!', '?')

    private fun executeEndgameMove(from: String, to: String, promotion: PieceType?) {
        val state = _uiState.value
        val active = state.endgamesTab.activeDrillState ?: return
        if (active.status == EndgameDrillStatus.OPPONENT_THINKING) return
        val drill = state.endgamesTab.drills.firstOrNull { it.id == active.drillId } ?: return

        val board = ChessBoard(active.boardFen)
        val moveObj = board.move(from, to, promotion) ?: return
        soundPlayer.playMoveSound(moveObj, state.settings.audioEnabled)

        if (active.isSparring) {
            handleEndgameSparringMove(board, moveObj, active, drill)
            return
        }

        val playedNorm = normalizeSanForEndgame(moveObj.san)
        val expectedSan = drill.solutionMovesSan.getOrNull(active.currentPlyIndex)
        val expectedNorm = expectedSan?.let { normalizeSanForEndgame(it) }
        val isExpected = expectedNorm != null && playedNorm == expectedNorm
        val isAltFirst = active.currentPlyIndex == 0 &&
            drill.alternativeFirstMovesSan.any { normalizeSanForEndgame(it) == playedNorm }

        if (isExpected || isAltFirst || board.isCheckmate()) {
            val nextPly = active.currentPlyIndex + 1
            val hasOppReply = !isAltFirst && nextPly < drill.solutionMovesSan.size && !board.isGameOver()
            val completedDrill = !hasOppReply

            if (completedDrill) {
                markEndgameSolved(drill.id)
                val solvedState = active.copy(
                    boardFen = board.fen(),
                    currentPlyIndex = nextPly,
                    playedMovesSan = active.playedMovesSan + moveObj.san,
                    lastMoveSquares = moveObj.from to moveObj.to,
                    classificationBadge = moveObj.to to Classification.PERFECT,
                    arrows = emptyList(),
                    status = EndgameDrillStatus.SOLVED,
                    feedbackTitle = "Endgame #${drill.number} Mastered!",
                    feedbackMessage = "${moveObj.san} completes the key technique! Tap Play vs Stockfish to convert/hold further or Next for #${(drill.number % state.endgamesTab.drills.size) + 1}."
                )
                _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = solvedState)) }
                applyEndgameToBoard(solvedState)
            } else {
                val waitingState = active.copy(
                    boardFen = board.fen(),
                    currentPlyIndex = nextPly,
                    playedMovesSan = active.playedMovesSan + moveObj.san,
                    lastMoveSquares = moveObj.from to moveObj.to,
                    classificationBadge = moveObj.to to Classification.EXCELLENT,
                    arrows = emptyList(),
                    status = EndgameDrillStatus.OPPONENT_THINKING,
                    feedbackTitle = "Accurate Move!",
                    feedbackMessage = "${moveObj.san} matches theory. Opponent is responding..."
                )
                _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = waitingState)) }
                applyEndgameToBoard(waitingState)

                viewModelScope.launch {
                    delay(380)
                    val cur = _uiState.value.endgamesTab.activeDrillState ?: return@launch
                    if (cur.drillId != drill.id || cur.status != EndgameDrillStatus.OPPONENT_THINKING) return@launch
                    val oppSan = drill.solutionMovesSan.getOrNull(nextPly) ?: return@launch
                    val oppBoard = ChessBoard(cur.boardFen)
                    val oppMove = oppBoard.moveSan(oppSan)
                    if (oppMove != null) {
                        soundPlayer.playMoveSound(oppMove, _uiState.value.settings.audioEnabled)
                        val afterOppPly = nextPly + 1
                        val finishedAfterOpp = afterOppPly >= drill.solutionMovesSan.size || oppBoard.isGameOver()
                        if (finishedAfterOpp) {
                            markEndgameSolved(drill.id)
                        }
                        val afterOppState = cur.copy(
                            boardFen = oppBoard.fen(),
                            currentPlyIndex = afterOppPly,
                            playedMovesSan = cur.playedMovesSan + oppMove.san,
                            lastMoveSquares = oppMove.from to oppMove.to,
                            classificationBadge = null,
                            status = if (finishedAfterOpp) EndgameDrillStatus.SOLVED else EndgameDrillStatus.READY,
                            feedbackTitle = if (finishedAfterOpp) "Endgame #${drill.number} Mastered!" else "Your Turn",
                            feedbackMessage = if (finishedAfterOpp) {
                                "Opponent played ${oppMove.san}. Theoretical drill complete!"
                            } else {
                                "Opponent played ${oppMove.san}. Find the next accurate move!"
                            }
                        )
                        _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = afterOppState)) }
                        applyEndgameToBoard(afterOppState)
                    }
                }
            }
        } else {
            // Wrong / non-theoretical move: explain and keep board at active.boardFen for immediate retry
            val wrongState = active.copy(
                lastMoveSquares = moveObj.from to moveObj.to,
                classificationBadge = moveObj.to to Classification.MISTAKE,
                arrows = emptyList(),
                status = EndgameDrillStatus.WRONG_MOVE,
                feedbackTitle = "Try Again",
                feedbackMessage = "${moveObj.san} misses the theoretical technique (${drill.goal.label}). Tap Hint or try another move on the board!"
            )
            _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = wrongState)) }
            applyEndgameToBoard(wrongState)
        }
    }

    private fun handleEndgameSparringMove(
        board: ChessBoard,
        moveObj: ChessMove,
        active: EndgameActiveDrillState,
        drill: EndgameDrillItem
    ) {
        if (board.isGameOver()) {
            val endMsg = when {
                board.isCheckmate() -> "Checkmate with ${moveObj.san}! Endgame won!"
                board.isStalemate() -> "Stalemate reached!"
                else -> "Draw by rule!"
            }
            if ((board.isCheckmate() && drill.goal == EndgameGoal.WIN) ||
                (!board.isCheckmate() && drill.goal == EndgameGoal.DRAW)
            ) {
                markEndgameSolved(drill.id)
            }
            val done = active.copy(
                boardFen = board.fen(),
                playedMovesSan = active.playedMovesSan + moveObj.san,
                lastMoveSquares = moveObj.from to moveObj.to,
                classificationBadge = moveObj.to to Classification.PERFECT,
                status = EndgameDrillStatus.SOLVED,
                isEngineEvaluating = false,
                feedbackTitle = "Game Finished",
                feedbackMessage = endMsg
            )
            _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = done)) }
            applyEndgameToBoard(done)
            return
        }

        viewModelScope.launch {
            val thinking = active.copy(
                boardFen = board.fen(),
                playedMovesSan = active.playedMovesSan + moveObj.san,
                lastMoveSquares = moveObj.from to moveObj.to,
                classificationBadge = null,
                arrows = emptyList(),
                status = EndgameDrillStatus.OPPONENT_THINKING,
                isEngineEvaluating = true,
                feedbackTitle = "Stockfish Thinking...",
                feedbackMessage = "You played ${moveObj.san}. Stockfish is finding the toughest defense..."
            )
            _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = thinking)) }
            applyEndgameToBoard(thinking)

            val eval = engineManager.evaluate("endgame_slot", board.fen(), 10, _uiState.value.settings.engineType)
            delay(360)
            val oppBoard = ChessBoard(board.fen())
            val uci = eval.lines.firstOrNull()?.uciMove
            val oppMove = if (uci != null) oppBoard.moveUci(uci) else oppBoard.legalMoves().firstOrNull()?.let { oppBoard.move(it.from, it.to, it.promotion) }
            if (oppMove != null) {
                soundPlayer.playMoveSound(oppMove, _uiState.value.settings.audioEnabled)
                val oppOver = oppBoard.isGameOver()
                val nextState = thinking.copy(
                    boardFen = oppBoard.fen(),
                    playedMovesSan = thinking.playedMovesSan + oppMove.san,
                    lastMoveSquares = oppMove.from to oppMove.to,
                    status = if (oppOver) EndgameDrillStatus.SOLVED else EndgameDrillStatus.SPARRING,
                    isEngineEvaluating = false,
                    feedbackTitle = if (oppOver) "Game Over" else "Your Turn (Sparring)",
                    feedbackMessage = if (oppOver) {
                        "Stockfish played ${oppMove.san} — game concluded."
                    } else {
                        "Stockfish played ${oppMove.san}. Continue playing!"
                    }
                )
                _uiState.update { it.copy(endgamesTab = it.endgamesTab.copy(activeDrillState = nextState)) }
                applyEndgameToBoard(nextState)
            }
        }
    }

    private fun markEndgameSolved(drillId: String) {
        _uiState.update { state ->
            state.copy(endgamesTab = state.endgamesTab.copy(solvedIds = state.endgamesTab.solvedIds + drillId))
        }
        viewModelScope.launch {
            settingsDataStore.markEndgameSolved(drillId)
        }
    }

    private fun applyEndgameToBoard(active: EndgameActiveDrillState) {
        val board = ChessBoard(active.boardFen)
        val drill = _uiState.value.endgamesTab.drills.firstOrNull { it.id == active.drillId }
        _uiState.update { state ->
            state.copy(
                boardFen = active.boardFen,
                turn = board.turn(),
                flipped = active.flipped,
                lastMoveSquares = active.lastMoveSquares,
                selectedSquare = null,
                legalDestinations = emptyMap(),
                moveClassificationBadge = active.classificationBadge,
                arrows = active.arrows,
                whitePlayer = if (active.playerColor == PieceColor.WHITE) {
                    PlayerInfo("You", "#${drill?.number ?: ""}")
                } else {
                    PlayerInfo("Theory / Stockfish", "")
                },
                blackPlayer = if (active.playerColor == PieceColor.BLACK) {
                    PlayerInfo("You", "#${drill?.number ?: ""}")
                } else {
                    PlayerInfo("Theory / Stockfish", "")
                }
            )
        }
    }

    // --- Practice Mode Methods ---

    fun startPracticeSession(fromBeginning: Boolean = true) {
        val fixer = _uiState.value.openingFixer
        val lines = fixer.filteredMistakes
            .ifEmpty { fixer.mistakeGroups }
            .ifEmpty { listOf(DEMO_MISTAKE_GROUP) }
        startPracticeLine(
            mistake = lines[0],
            lineIndex = 0,
            totalLines = lines.size,
            fromBeginning = fromBeginning,
            linesList = lines
        )
    }

    fun startPracticeLine(
        mistake: OpeningMistakeGroup,
        lineIndex: Int = 0,
        totalLines: Int = 1,
        fromBeginning: Boolean = true,
        linesList: List<OpeningMistakeGroup> = listOf(mistake)
    ) {
        val targetMoves = mistake.moveHistorySan + listOf(mistake.bestMoveSan) + mistake.bestLinePvSan
        val criticalPly = mistake.moveHistorySan.size

        val initialBoardFen: String
        val playedMoves: List<String>
        val currentPly: Int
        val status: PracticeStatus
        val isOpponentThinking: Boolean
        val title: String
        val msg: String

        if (fromBeginning) {
            initialBoardFen = ChessBoard.DEFAULT_FEN
            playedMoves = emptyList()
            currentPly = 0
            if (mistake.playerColor == PieceColor.WHITE) {
                status = PracticeStatus.READY_TO_MOVE
                isOpponentThinking = false
                title = "Step 1: Open the Game"
                val targetFirst = targetMoves.firstOrNull() ?: "e4"
                msg = "You are White. Play $targetFirst to begin the ${mistake.openingName}."
            } else {
                status = PracticeStatus.OPPONENT_THINKING
                isOpponentThinking = true
                title = "Stockfish Opening..."
                msg = "You are Black. Stockfish is making the first move of the ${mistake.openingName}..."
            }
        } else {
            initialBoardFen = mistake.beforeFen
            playedMoves = mistake.moveHistorySan
            currentPly = criticalPly
            status = PracticeStatus.READY_TO_MOVE
            isOpponentThinking = false
            title = "⚡ Critical Test Moment"
            msg = "Move ${mistake.moveNumber}: You previously played ${mistake.playedSan}. Find the engine fix!"
        }

        val practice = OpeningPracticeState(
            mistakeId = mistake.id,
            lineIndex = lineIndex,
            totalLines = totalLines,
            startFromBeginning = fromBeginning,
            playerColor = mistake.playerColor,
            openingName = mistake.openingName,
            boardFen = initialBoardFen,
            targetMovesSan = targetMoves,
            playedMovesSan = playedMoves,
            currentPlyIndex = currentPly,
            criticalPlyIndex = criticalPly,
            status = status,
            evalScoreCp = if (fromBeginning) 20 else mistake.evalBeforeWhiteCp,
            feedbackClassification = null,
            lastMoveSquares = if (!fromBeginning) mistake.opponentLastMoveSquares else null,
            classificationBadge = null,
            arrows = emptyList(),
            feedbackTitle = title,
            feedbackMessage = msg,
            streak = _uiState.value.openingFixer.practiceState?.streak ?: 0,
            linesMasteredCount = _uiState.value.openingFixer.practiceState?.linesMasteredCount ?: 0,
            isEngineEvaluating = false,
            isOpponentThinking = isOpponentThinking,
            isSparring = false
        )

        _uiState.update {
            it.copy(
                activeTab = AppTab.FIXER,
                openingFixer = it.openingFixer.copy(
                    isPracticeModeActive = true,
                    practiceState = practice,
                    selectedMistakeId = mistake.id
                )
            )
        }
        applyPracticeToBoard(practice)

        if (fromBeginning && mistake.playerColor == PieceColor.BLACK) {
            triggerOpponentPracticeResponse(practice, mistake)
        }
    }

    fun exitPracticeMode() {
        _uiState.update {
            it.copy(
                openingFixer = it.openingFixer.copy(
                    isPracticeModeActive = false,
                    practiceState = null
                )
            )
        }
        val activeDrill = _uiState.value.openingFixer.drillState
        val activeMistake = _uiState.value.openingFixer.mistakeGroups.firstOrNull { it.id == _uiState.value.openingFixer.selectedMistakeId }
        if (activeDrill != null && activeMistake != null) {
            applyDrillToBoard(activeDrill, activeMistake)
        } else {
            syncBoardToNode(moveTree.currentNode, playSound = false)
        }
    }

    fun retryPracticeLine() {
        val current = _uiState.value.openingFixer.practiceState ?: return
        val mistake = _uiState.value.openingFixer.mistakeGroups.firstOrNull { it.id == current.mistakeId } ?: DEMO_MISTAKE_GROUP
        val lines = _uiState.value.openingFixer.filteredMistakes
            .ifEmpty { _uiState.value.openingFixer.mistakeGroups }
            .ifEmpty { listOf(DEMO_MISTAKE_GROUP) }
        startPracticeLine(
            mistake = mistake,
            lineIndex = current.lineIndex,
            totalLines = current.totalLines,
            fromBeginning = current.startFromBeginning,
            linesList = lines
        )
    }

    fun togglePracticeStartMode() {
        val current = _uiState.value.openingFixer.practiceState ?: return
        val mistake = _uiState.value.openingFixer.mistakeGroups.firstOrNull { it.id == current.mistakeId } ?: DEMO_MISTAKE_GROUP
        val lines = _uiState.value.openingFixer.filteredMistakes
            .ifEmpty { _uiState.value.openingFixer.mistakeGroups }
            .ifEmpty { listOf(DEMO_MISTAKE_GROUP) }
        startPracticeLine(
            mistake = mistake,
            lineIndex = current.lineIndex,
            totalLines = current.totalLines,
            fromBeginning = !current.startFromBeginning,
            linesList = lines
        )
    }

    fun nextPracticeLine() {
        val current = _uiState.value.openingFixer.practiceState ?: return
        val lines = _uiState.value.openingFixer.filteredMistakes
            .ifEmpty { _uiState.value.openingFixer.mistakeGroups }
            .ifEmpty { listOf(DEMO_MISTAKE_GROUP) }
        val nextIdx = current.lineIndex + 1
        if (nextIdx < lines.size) {
            startPracticeLine(
                mistake = lines[nextIdx],
                lineIndex = nextIdx,
                totalLines = lines.size,
                fromBeginning = current.startFromBeginning,
                linesList = lines
            )
        } else {
            val completePractice = current.copy(
                status = PracticeStatus.SESSION_COMPLETE,
                feedbackTitle = "Practice Session Complete! 🏆",
                feedbackMessage = "You mastered ${current.linesMasteredCount} of ${lines.size} opening mistake lines!"
            )
            _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = completePractice)) }
        }
    }

    fun startPracticeSparring() {
        val current = _uiState.value.openingFixer.practiceState ?: return
        val mistake = _uiState.value.openingFixer.mistakeGroups.firstOrNull { it.id == current.mistakeId } ?: DEMO_MISTAKE_GROUP
        val sparPractice = current.copy(
            isSparring = true,
            status = PracticeStatus.OPPONENT_THINKING,
            isOpponentThinking = true,
            feedbackTitle = "Stockfish Calculating...",
            feedbackMessage = "Engine is responding to your opening move..."
        )
        _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = sparPractice)) }
        triggerOpponentPracticeResponse(sparPractice, mistake)
    }

    fun showPracticeHint() {
        val current = _uiState.value.openingFixer.practiceState ?: return
        val mistake = _uiState.value.openingFixer.mistakeGroups.firstOrNull { it.id == current.mistakeId } ?: DEMO_MISTAKE_GROUP
        val isCritical = current.currentPlyIndex == current.criticalPlyIndex
        val targetSan = if (isCritical) mistake.bestMoveSan else current.targetMovesSan.getOrNull(current.currentPlyIndex) ?: mistake.bestMoveSan

        val board = ChessBoard(current.boardFen)
        val moveObj = board.legalMoves().firstOrNull { it.san == targetSan }
        val arrow = if (moveObj != null) listOf(moveObj.from to moveObj.to) else emptyList()
        val updated = current.copy(
            arrows = arrow,
            hintMoveSan = targetSan,
            feedbackMessage = "Hint: Look for $targetSan! Play to ${moveObj?.to?.uppercase() ?: targetSan}."
        )
        _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = updated)) }
        applyPracticeToBoard(updated)
    }

    private fun executeFixerPracticeMove(from: String, to: String, promotion: PieceType?) {
        val state = _uiState.value
        val practice = state.openingFixer.practiceState ?: return
        if (practice.status == PracticeStatus.OPPONENT_THINKING || practice.isOpponentThinking) return
        if (practice.status == PracticeStatus.SESSION_COMPLETE) return

        val board = ChessBoard(practice.boardFen)
        val moveObj = board.move(from, to, promotion) ?: return
        soundPlayer.playMoveSound(moveObj, state.settings.audioEnabled)

        val playedSan = moveObj.san
        val playedUci = buildString {
            append(moveObj.from)
            append(moveObj.to)
            if (moveObj.promotion != null) append(moveObj.promotion.code)
        }
        val mistake = state.openingFixer.mistakeGroups.firstOrNull { it.id == practice.mistakeId } ?: DEMO_MISTAKE_GROUP

        if (practice.isSparring) {
            handlePracticeSparringMove(board, moveObj, practice, mistake)
            return
        }

        val isCritical = (practice.currentPlyIndex == practice.criticalPlyIndex)
        val expectedSan = practice.targetMovesSan.getOrNull(practice.currentPlyIndex)

        if (isCritical) {
            val altLoss = mistake.topMovesLossCp[playedUci]
            val isTopFix = (playedSan == mistake.bestMoveSan || playedUci == mistake.bestMoveUci)
            val isStrongAlternative = altLoss != null && altLoss <= 30
            val isOriginalMistake = (playedSan == mistake.playedSan || playedUci == mistake.playedUci)

            if (isTopFix || isStrongAlternative) {
                val badge = if (isTopFix) Classification.PERFECT else Classification.EXCELLENT
                val feedback = if (isTopFix) {
                    "Mastered! ${moveObj.san} is the top engine fix (${OpeningFixerAnalyzer.formatCpFromWhite(mistake.evalBeforeWhiteCp)}). Great job fixing your opening mistake!"
                } else {
                    "Strong move! ${moveObj.san} is nearly equal to ${mistake.bestMoveSan}."
                }
                val newFixed = state.openingFixer.fixedIds + mistake.id
                val newStreak = practice.streak + 1
                val newMastered = practice.linesMasteredCount + 1
                val updatedPractice = practice.copy(
                    boardFen = board.fen(),
                    playedMovesSan = practice.playedMovesSan + playedSan,
                    currentPlyIndex = practice.currentPlyIndex + 1,
                    status = PracticeStatus.LINE_MASTERED,
                    feedbackClassification = badge,
                    lastMoveSquares = moveObj.from to moveObj.to,
                    classificationBadge = moveObj.to to badge,
                    arrows = emptyList(),
                    evalScoreCp = mistake.evalBeforeWhiteCp,
                    feedbackTitle = "Line Mastered! 🎉",
                    feedbackMessage = feedback,
                    streak = newStreak,
                    linesMasteredCount = newMastered
                )
                _uiState.update {
                    it.copy(
                        openingFixer = it.openingFixer.copy(
                            practiceState = updatedPractice,
                            fixedIds = newFixed
                        )
                    )
                }
                applyPracticeToBoard(updatedPractice)
            } else if (isOriginalMistake) {
                val updatedPractice = practice.copy(
                    boardFen = board.fen(),
                    status = PracticeStatus.ORIGINAL_MISTAKE,
                    feedbackClassification = mistake.severity.classification,
                    lastMoveSquares = moveObj.from to moveObj.to,
                    classificationBadge = moveObj.to to mistake.severity.classification,
                    arrows = emptyList(),
                    evalScoreCp = mistake.evalAfterWhiteCp,
                    feedbackTitle = "Original Mistake",
                    feedbackMessage = "You played ${moveObj.san} in your game (${OpeningFixerAnalyzer.formatLossPawns(mistake.evalLossCp)}). Try again or tap Hint!"
                )
                _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = updatedPractice)) }
                applyPracticeToBoard(updatedPractice)
            } else {
                evaluateUnknownPracticeMove(board, moveObj, practice, mistake, isCritical = true)
            }
        } else {
            val isTargetMove = expectedSan != null && playedSan == expectedSan
            if (isTargetMove) {
                val updatedPractice = practice.copy(
                    boardFen = board.fen(),
                    playedMovesSan = practice.playedMovesSan + playedSan,
                    currentPlyIndex = practice.currentPlyIndex + 1,
                    status = PracticeStatus.OPPONENT_THINKING,
                    isOpponentThinking = true,
                    feedbackClassification = Classification.THEORY,
                    lastMoveSquares = moveObj.from to moveObj.to,
                    classificationBadge = moveObj.to to Classification.THEORY,
                    arrows = emptyList(),
                    feedbackTitle = "Theory Move",
                    feedbackMessage = "${moveObj.san} is standard opening theory."
                )
                _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = updatedPractice)) }
                applyPracticeToBoard(updatedPractice)
                triggerOpponentPracticeResponse(updatedPractice, mistake)
            } else {
                evaluateUnknownPracticeMove(board, moveObj, practice, mistake, isCritical = false)
            }
        }
    }

    private fun triggerOpponentPracticeResponse(practice: OpeningPracticeState, mistake: OpeningMistakeGroup) {
        viewModelScope.launch {
            delay(420)
            val current = _uiState.value.openingFixer.practiceState ?: return@launch
            if (current.status != PracticeStatus.OPPONENT_THINKING && !current.isOpponentThinking) return@launch

            val oppExpectedSan = current.targetMovesSan.getOrNull(current.currentPlyIndex)
            val board = ChessBoard(current.boardFen)
            val oppMoveObj = if (oppExpectedSan != null) {
                board.moveSan(oppExpectedSan)
            } else {
                val eval = engineManager.evaluate("practice_slot", board.fen(), 10, _uiState.value.settings.engineType)
                val uci = eval.lines.firstOrNull()?.uciMove
                if (uci != null) board.moveUci(uci) else board.legalMoves().firstOrNull()?.let { board.move(it.from, it.to, it.promotion) }
            }

            if (oppMoveObj != null) {
                soundPlayer.playMoveSound(oppMoveObj, _uiState.value.settings.audioEnabled)
                val nextPly = current.currentPlyIndex + 1
                val nextIsCritical = (nextPly == current.criticalPlyIndex)
                val updated = current.copy(
                    boardFen = board.fen(),
                    playedMovesSan = current.playedMovesSan + oppMoveObj.san,
                    currentPlyIndex = nextPly,
                    status = PracticeStatus.READY_TO_MOVE,
                    isOpponentThinking = false,
                    lastMoveSquares = oppMoveObj.from to oppMoveObj.to,
                    classificationBadge = null,
                    arrows = emptyList(),
                    feedbackTitle = if (nextIsCritical) "⚡ Critical Moment Ahead!" else "Your Turn",
                    feedbackMessage = if (nextIsCritical) {
                        "Opponent played ${oppMoveObj.san}. Move ${mistake.moveNumber}: You blundered here in your games. Play the engine fix!"
                    } else {
                        "Opponent played ${oppMoveObj.san}. Continue the opening line."
                    }
                )
                _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = updated)) }
                applyPracticeToBoard(updated)
            }
        }
    }

    private fun evaluateUnknownPracticeMove(
        board: ChessBoard,
        moveObj: ChessMove,
        practice: OpeningPracticeState,
        mistake: OpeningMistakeGroup,
        isCritical: Boolean
    ) {
        val moveSan = moveObj.san
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    openingFixer = it.openingFixer.copy(
                        practiceState = practice.copy(
                            boardFen = board.fen(),
                            lastMoveSquares = moveObj.from to moveObj.to,
                            isEngineEvaluating = true
                        )
                    )
                )
            }
            val evalRes = engineManager.evaluate(
                slotId = "practice_slot",
                fen = board.fen(),
                targetDepth = 10,
                preferredEngine = _uiState.value.settings.engineType
            )
            val score = evalRes.lines.firstOrNull()?.score ?: 0
            val evalLoss = if (practice.playerColor == PieceColor.WHITE) {
                (mistake.evalBeforeWhiteCp - score).coerceAtLeast(0)
            } else {
                (score - mistake.evalBeforeWhiteCp).coerceAtLeast(0)
            }
            val classification = when {
                evalLoss <= 25 -> Classification.EXCELLENT
                evalLoss <= 55 -> Classification.GOOD
                evalLoss <= 130 -> Classification.INACCURACY
                evalLoss <= 250 -> Classification.MISTAKE
                else -> Classification.BLUNDER
            }
            val isBlunderOrMistake = evalLoss >= 80
            val targetExpected = practice.targetMovesSan.getOrNull(practice.currentPlyIndex) ?: mistake.bestMoveSan
            val updated = practice.copy(
                boardFen = board.fen(),
                status = if (isBlunderOrMistake) PracticeStatus.WRONG_MOVE else PracticeStatus.READY_TO_MOVE,
                feedbackClassification = classification,
                lastMoveSquares = moveObj.from to moveObj.to,
                classificationBadge = moveObj.to to classification,
                arrows = emptyList(),
                evalScoreCp = score,
                feedbackTitle = if (isBlunderOrMistake) "${classification.type.replaceFirstChar { it.uppercase() }}!" else "Playable Alternative",
                feedbackMessage = if (isBlunderOrMistake) {
                    "$moveSan drops ${OpeningFixerAnalyzer.formatLossPawns(evalLoss)}. The top move was $targetExpected. Tap Retry or Hint!"
                } else {
                    "$moveSan is playable, but target theory recommends $targetExpected."
                },
                isEngineEvaluating = false
            )
            _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = updated)) }
            applyPracticeToBoard(updated)
        }
    }

    private fun handlePracticeSparringMove(
        board: ChessBoard,
        moveObj: ChessMove,
        practice: OpeningPracticeState,
        mistake: OpeningMistakeGroup
    ) {
        viewModelScope.launch {
            val eval = engineManager.evaluate("practice_slot", board.fen(), 10, _uiState.value.settings.engineType)
            val score = eval.lines.firstOrNull()?.score ?: 0
            val updated = practice.copy(
                boardFen = board.fen(),
                playedMovesSan = practice.playedMovesSan + moveObj.san,
                status = PracticeStatus.OPPONENT_THINKING,
                isOpponentThinking = true,
                evalScoreCp = score,
                lastMoveSquares = moveObj.from to moveObj.to,
                classificationBadge = moveObj.to to Classification.PERFECT,
                arrows = emptyList(),
                feedbackTitle = "Stockfish Calculating...",
                feedbackMessage = "You played ${moveObj.san} (${OpeningFixerAnalyzer.formatCpFromWhite(score)}). Stockfish is choosing its reply..."
            )
            _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = updated)) }
            applyPracticeToBoard(updated)

            delay(480)
            val oppBoard = ChessBoard(board.fen())
            val oppUci = eval.lines.firstOrNull()?.uciMove
            val oppMoveObj = if (oppUci != null) oppBoard.moveUci(oppUci) else oppBoard.legalMoves().firstOrNull()?.let { oppBoard.move(it.from, it.to, it.promotion) }
            if (oppMoveObj != null) {
                soundPlayer.playMoveSound(oppMoveObj, _uiState.value.settings.audioEnabled)
                val oppEval = engineManager.evaluate("practice_slot", oppBoard.fen(), 10, _uiState.value.settings.engineType)
                val oppScore = oppEval.lines.firstOrNull()?.score ?: 0
                val sparState = updated.copy(
                    boardFen = oppBoard.fen(),
                    playedMovesSan = updated.playedMovesSan + oppMoveObj.san,
                    status = PracticeStatus.SPARRING,
                    isOpponentThinking = false,
                    evalScoreCp = oppScore,
                    lastMoveSquares = oppMoveObj.from to oppMoveObj.to,
                    classificationBadge = null,
                    feedbackTitle = "Your Turn",
                    feedbackMessage = "Stockfish played ${oppMoveObj.san}. Continue sparring!"
                )
                _uiState.update { it.copy(openingFixer = it.openingFixer.copy(practiceState = sparState)) }
                applyPracticeToBoard(sparState)
            }
        }
    }

    private fun applyPracticeToBoard(practice: OpeningPracticeState) {
        val board = ChessBoard(practice.boardFen)
        val evalBar = EvalBarUiState(
            evalScore = practice.evalScoreCp,
            evalType = if (kotlin.math.abs(practice.evalScoreCp) >= 9000) "mate" else "cp",
            mateForBlack = practice.evalScoreCp <= -9000
        )
        val fixer = _uiState.value.openingFixer
        val isUserWhite = (practice.playerColor == PieceColor.WHITE)

        val userPlayerInfo = PlayerInfo(
            name = fixer.username.trim().ifBlank { "You" },
            elo = "Practicing",
            avatarUrl = findAvatar(fixer.avatarMap, fixer.username.trim())
        )
        val enginePlayerInfo = PlayerInfo(
            name = "Stockfish 17 Lite",
            elo = "3500",
            avatarUrl = null
        )

        val whitePlayerInfo = if (isUserWhite) userPlayerInfo else enginePlayerInfo
        val blackPlayerInfo = if (isUserWhite) enginePlayerInfo else userPlayerInfo

        val activeTurn = board.turn()
        val practiceClocks = ClockUiState(
            whiteTime = if (activeTurn == PieceColor.WHITE) "Turn" else "--:--",
            blackTime = if (activeTurn == PieceColor.BLACK) "Turn" else "--:--",
            activeTurn = activeTurn
        )

        _uiState.update { state ->
            state.copy(
                boardFen = practice.boardFen,
                turn = board.turn(),
                flipped = practice.playerColor == PieceColor.BLACK,
                lastMoveSquares = practice.lastMoveSquares,
                selectedSquare = null,
                legalDestinations = emptyMap(),
                moveClassificationBadge = practice.classificationBadge,
                markedSquares = emptySet(),
                arrows = practice.arrows,
                whitePlayer = whitePlayerInfo,
                blackPlayer = blackPlayerInfo,
                clocks = practiceClocks,
                evalBar = evalBar
            )
        }
    }

    private fun executeFixerDrillMove(from: String, to: String, promotion: PieceType?) {
        val state = _uiState.value
        val mistake = state.openingFixer.mistakeGroups.firstOrNull { it.id == state.openingFixer.selectedMistakeId } ?: return
        val board = ChessBoard(state.boardFen)
        val moved = board.move(from, to, promotion) ?: return
        soundPlayer.playMoveSound(moved, state.settings.audioEnabled)

        val playedUci = buildString {
            append(moved.from)
            append(moved.to)
            if (moved.promotion != null) append(moved.promotion.code)
        }

        val altLoss = mistake.topMovesLossCp[playedUci]
        val lineText = if (mistake.bestLinePvSan.isNotEmpty()) {
            " Line: ${mistake.bestLinePvSan.joinToString(" ")}"
        } else ""

        val (status, badge, feedback, isFixed) = when {
            playedUci == mistake.bestMoveUci -> Quad(
                DrillFeedbackStatus.FIXED,
                Classification.PERFECT,
                "Fixed! ${moved.san} is the top engine move.${lineText}",
                true
            )
            altLoss != null && altLoss <= 30 -> Quad(
                DrillFeedbackStatus.FIXED,
                Classification.EXCELLENT,
                "Strong fix! ${moved.san} is nearly equal to ${mistake.bestMoveSan}.",
                true
            )
            playedUci == mistake.playedUci -> Quad(
                DrillFeedbackStatus.ORIGINAL_MISTAKE,
                mistake.severity.classification,
                "That's the ${mistake.severity.label.lowercase()} from your game (${OpeningFixerAnalyzer.formatLossPawns(mistake.evalLossCp)}). Tap Retry or Hint!",
                false
            )
            else -> Quad(
                DrillFeedbackStatus.WRONG_MOVE,
                Classification.INACCURACY,
                "${moved.san} isn't the strongest here. Tap Retry or Hint to find the fix!",
                false
            )
        }

        val updatedDrill = OpeningDrillState(
            mistakeId = mistake.id,
            boardFen = board.fen(),
            flipped = mistake.playerColor == PieceColor.BLACK,
            lastMoveSquares = moved.from to moved.to,
            classificationBadge = moved.to to badge,
            arrows = emptyList(),
            status = status,
            feedbackMessage = feedback,
            attemptedMoveSan = moved.san
        )

        _uiState.update { s ->
            val newFixed = if (isFixed) s.openingFixer.fixedIds + mistake.id else s.openingFixer.fixedIds
            s.copy(
                openingFixer = s.openingFixer.copy(
                    drillState = updatedDrill,
                    fixedIds = newFixed
                )
            )
        }
        val evalCp = if (isFixed) mistake.evalBeforeWhiteCp else mistake.evalAfterWhiteCp
        applyDrillToBoard(updatedDrill, mistake, evalWhiteCp = evalCp)
    }

    private fun buildInitialDrillState(mistake: OpeningMistakeGroup): OpeningDrillState {
        return OpeningDrillState(
            mistakeId = mistake.id,
            boardFen = mistake.beforeFen,
            flipped = mistake.playerColor == PieceColor.BLACK,
            lastMoveSquares = mistake.opponentLastMoveSquares,
            classificationBadge = null,
            arrows = emptyList(),
            status = DrillFeedbackStatus.PROMPT,
            feedbackMessage = "Move ${mistake.moveNumber}: You played ${mistake.playedSan} (${OpeningFixerAnalyzer.formatLossPawns(mistake.evalLossCp)}). Play the fix on the board!"
        )
    }

    private fun applyDrillToBoard(
        drill: OpeningDrillState,
        mistake: OpeningMistakeGroup? = _uiState.value.openingFixer.mistakeGroups.firstOrNull { it.id == drill.mistakeId },
        evalWhiteCp: Int = mistake?.evalBeforeWhiteCp ?: 0,
        occurrenceIndex: Int = _uiState.value.openingFixer.selectedOccurrenceIndex
    ) {
        val board = ChessBoard(drill.boardFen)
        val evalBar = EvalBarUiState(
            evalScore = evalWhiteCp,
            evalType = if (kotlin.math.abs(evalWhiteCp) >= 9000) "mate" else "cp",
            mateForBlack = evalWhiteCp <= -9000
        )
        val fixer = _uiState.value.openingFixer
        val occurrence = mistake?.occurrences?.getOrNull(occurrenceIndex)
            ?: mistake?.occurrences?.firstOrNull()

        val whitePlayerInfo = if (occurrence != null) {
            PlayerInfo(
                name = occurrence.whiteName,
                elo = occurrence.whiteRating.takeIf { it > 0 }?.toString() ?: "Unrated",
                avatarUrl = findAvatar(fixer.avatarMap, occurrence.whiteName)
            )
        } else {
            _uiState.value.whitePlayer
        }
        val blackPlayerInfo = if (occurrence != null) {
            PlayerInfo(
                name = occurrence.blackName,
                elo = occurrence.blackRating.takeIf { it > 0 }?.toString() ?: "Unrated",
                avatarUrl = findAvatar(fixer.avatarMap, occurrence.blackName)
            )
        } else {
            _uiState.value.blackPlayer
        }

        val drillClocks = if (occurrence != null) {
            computeDrillClocks(occurrence.pgn, occurrence.plyIndex, board.turn())
        } else {
            ClockUiState(activeTurn = board.turn())
        }

        _uiState.update { state ->
            state.copy(
                boardFen = drill.boardFen,
                turn = board.turn(),
                flipped = drill.flipped,
                lastMoveSquares = drill.lastMoveSquares,
                selectedSquare = null,
                legalDestinations = emptyMap(),
                moveClassificationBadge = drill.classificationBadge,
                markedSquares = emptySet(),
                arrows = drill.arrows,
                whitePlayer = whitePlayerInfo,
                blackPlayer = blackPlayerInfo,
                clocks = drillClocks,
                evalBar = evalBar
            )
        }
    }

    private fun computeDrillClocks(pgn: String, plyIndex: Int, activeTurn: PieceColor): ClockUiState {
        val initialRaw = extractTimeControlBaseClock(pgn)
        val clockMap = ChessBoard.extractClockMap(pgn)
        var whiteRaw: String? = null
        var blackRaw: String? = null
        for (i in (plyIndex - 1) downTo 0) {
            val clk = clockMap[i] ?: continue
            val isWhiteMove = (i % 2 == 0)
            if (isWhiteMove && whiteRaw == null) whiteRaw = clk
            if (!isWhiteMove && blackRaw == null) blackRaw = clk
            if (whiteRaw != null && blackRaw != null) break
        }
        if (whiteRaw == null) whiteRaw = initialRaw
        if (blackRaw == null) blackRaw = initialRaw
        val wSecs = whiteRaw?.let { parseClockSeconds(it) }
        val bSecs = blackRaw?.let { parseClockSeconds(it) }
        return ClockUiState(
            whiteTime = whiteRaw?.let { formatClock(it) } ?: "--:--",
            blackTime = blackRaw?.let { formatClock(it) } ?: "--:--",
            whiteLowTime = wSecs != null && wSecs < 10,
            blackLowTime = bSecs != null && bSecs < 10,
            activeTurn = activeTurn
        )
    }

    private fun findAvatar(avatarMap: Map<String, String>, username: String): String? {
        avatarMap[username]?.let { return it }
        return avatarMap.entries.firstOrNull { it.key.equals(username, ignoreCase = true) }?.value
    }

    private fun fetchAvatarsForFixer(username: String, mistakeGroups: List<OpeningMistakeGroup>) {
        val playersToFetch = buildList {
            add(username)
            for (group in mistakeGroups) {
                for (occ in group.occurrences) {
                    add(occ.whiteName)
                    add(occ.blackName)
                }
            }
        }.distinctBy { it.lowercase() }

        viewModelScope.launch {
            for (player in playersToFetch) {
                if (findAvatar(_uiState.value.openingFixer.avatarMap, player) != null) continue
                val url = repository.getCachedAvatar(player) ?: repository.fetchChessComAvatar(player)
                if (url != null) {
                    _uiState.update { state ->
                        val updatedMap = state.openingFixer.avatarMap + (player to url)
                        state.copy(
                            openingFixer = state.openingFixer.copy(avatarMap = updatedMap)
                        )
                    }
                    val current = _uiState.value
                    if (current.activeTab == AppTab.FIXER && current.openingFixer.drillState != null) {
                        val updatedWhite = current.whitePlayer.copy(
                            avatarUrl = current.whitePlayer.avatarUrl
                                ?: findAvatar(_uiState.value.openingFixer.avatarMap, current.whitePlayer.name)
                        )
                        val updatedBlack = current.blackPlayer.copy(
                            avatarUrl = current.blackPlayer.avatarUrl
                                ?: findAvatar(_uiState.value.openingFixer.avatarMap, current.blackPlayer.name)
                        )
                        _uiState.update { it.copy(whitePlayer = updatedWhite, blackPlayer = updatedBlack) }
                    }
                }
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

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
        fixerCancelled.set(true)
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
