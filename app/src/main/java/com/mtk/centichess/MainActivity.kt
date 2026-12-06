package com.mtk.centichess



import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.ui.AppTab
import com.mtk.centichess.ui.MainUiState
import com.mtk.centichess.ui.MainViewModel
import com.mtk.centichess.ui.components.AnalysisOverlay
import com.mtk.centichess.ui.components.ChessboardView
import com.mtk.centichess.ui.components.ControlsBar
import com.mtk.centichess.ui.components.EndgamesTab
import com.mtk.centichess.ui.components.EvaluationBarView
import com.mtk.centichess.ui.components.GamesTab
import com.mtk.centichess.ui.components.MovesTab
import com.mtk.centichess.ui.components.OpeningFixerTab
import com.mtk.centichess.ui.components.OpeningsTab
import com.mtk.centichess.ui.components.PlayerNameplate
import com.mtk.centichess.ui.components.ReportTab
import com.mtk.centichess.ui.components.SettingsTab
import com.mtk.centichess.ui.theme.CentichessColors
import com.mtk.centichess.ui.theme.CentichessTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            CentichessTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                CentichessApp(
                    uiState = uiState,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
fun CentichessApp(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Close active Endgame drill first, or return to Report tab when pressing system Back from secondary tabs
    BackHandler(enabled = uiState.activeTab == AppTab.ENDGAMES && uiState.endgamesTab.activeDrillState != null) {
        viewModel.closeEndgameDrill()
    }
    BackHandler(enabled = uiState.activeTab != AppTab.REPORT && !(uiState.activeTab == AppTab.ENDGAMES && uiState.endgamesTab.activeDrillState != null)) {
        viewModel.selectTab(AppTab.REPORT)
    }

    Scaffold(
        containerColor = CentichessColors.BgPrimary,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CentichessHeader(
                onOpenGithub = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mesvarh/centichess"))
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        viewModel.showMessage("No browser app found to open link")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Subtle 50dp grid background matching original style.css
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 50.dp.toPx()
                val stroke = 1.5.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(
                        color = CentichessColors.BgAccentGrid,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = stroke
                    )
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(
                        color = CentichessColors.BgAccentGrid,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = stroke
                    )
                    y += step
                }
            }

            // Hidden 1dp WebView hosting Stockfish JS/WASM Web Workers locally
            AndroidView(
                factory = { ctx ->
                    try {
                        WebView(ctx).also { wv ->
                            viewModel.attachEngineWebView(wv)
                        }
                    } catch (_: Throwable) {
                        View(ctx)
                    }
                },
                modifier = Modifier
                    .size(1.dp)
                    .alpha(0f)
            )

            val onShareFen: () -> Unit = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, uiState.boardFen)
                }
                try {
                    context.startActivity(Intent.createChooser(shareIntent, "Share FEN"))
                } catch (_: ActivityNotFoundException) {
                    viewModel.showMessage("No app available to share FEN")
                }
            }

            val onCopyPgn: () -> Unit = {
                val pgn = viewModel.getExportPgn()
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Centichess PGN", pgn))
                viewModel.showMessage("PGN copied to clipboard")
            }

            val onSharePgn: () -> Unit = {
                val pgn = viewModel.getExportPgn()
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, pgn)
                    putExtra(Intent.EXTRA_SUBJECT, "Centichess Game PGN")
                }
                try {
                    context.startActivity(Intent.createChooser(shareIntent, "Export PGN"))
                } catch (_: ActivityNotFoundException) {
                    viewModel.showMessage("No app available to share PGN")
                }
            }

            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val isWideLayout = maxWidth >= 700.dp

                if (isWideLayout) {
                    val boardSide = minOf(
                        (maxHeight - 136.dp).coerceAtLeast(180.dp),
                        ((maxWidth * 0.50f) - 54.dp).coerceAtLeast(180.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        BoardPane(
                            uiState = uiState,
                            viewModel = viewModel,
                            boardSize = boardSide,
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight()
                        )
                        SidebarPane(
                            uiState = uiState,
                            viewModel = viewModel,
                            onShareFen = onShareFen,
                            onCopyPgn = onCopyPgn,
                            onSharePgn = onSharePgn,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    val boardSide = (maxWidth - 24.dp).coerceIn(240.dp, 440.dp)
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 600.dp)
                                .align(Alignment.TopCenter)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .padding(bottom = if (uiState.activeTab == AppTab.REPORT || uiState.activeTab == AppTab.MOVES) 72.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BoardPane(
                                uiState = uiState,
                                viewModel = viewModel,
                                boardSize = boardSide,
                                modifier = Modifier.fillMaxWidth()
                            )
                            SidebarPane(
                                uiState = uiState,
                                viewModel = viewModel,
                                onShareFen = onShareFen,
                                onCopyPgn = onCopyPgn,
                                onSharePgn = onSharePgn,
                                includeControlsBar = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(480.dp)
                            )
                        }

                        if (uiState.activeTab == AppTab.REPORT || uiState.activeTab == AppTab.MOVES) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(CentichessColors.BgPrimary.copy(alpha = 0.96f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                ControlsBar(
                                    onRestart = viewModel::handleRestart,
                                    onPrevious = viewModel::handlePrevious,
                                    onNext = viewModel::handleNext,
                                    onSkipToEnd = viewModel::handleSkipToEnd,
                                    onFlipBoard = viewModel::handleFlipBoard,
                                    onShareFen = onShareFen,
                                    onCopyPgn = onCopyPgn,
                                    onSharePgn = onSharePgn
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CentichessHeader(
    onOpenGithub: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .background(CentichessColors.BgSecondary)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("app_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = R.drawable.ic_launcher_foreground_art_1795811278150,
                contentDescription = stringResource(R.string.cd_app_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.TextPrimary
            )
        }

        IconButton(
            onClick = onOpenGithub,
            modifier = Modifier
                .size(48.dp)
                .testTag("github_link_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Code,
                contentDescription = stringResource(R.string.cd_github),
                tint = CentichessColors.TextSecondary
            )
        }
    }
}

@Composable
private fun BoardPane(
    uiState: MainUiState,
    viewModel: MainViewModel,
    boardSize: Dp,
    modifier: Modifier = Modifier
) {
    val topIsWhite = uiState.flipped
    val topPlayer = if (topIsWhite) uiState.whitePlayer else uiState.blackPlayer
    val bottomPlayer = if (topIsWhite) uiState.blackPlayer else uiState.whitePlayer

    val topTime = if (topIsWhite) uiState.clocks.whiteTime else uiState.clocks.blackTime
    val topLow = if (topIsWhite) uiState.clocks.whiteLowTime else uiState.clocks.blackLowTime
    val topActive = uiState.clocks.activeTurn == (if (topIsWhite) PieceColor.WHITE else PieceColor.BLACK)

    val bottomTime = if (topIsWhite) uiState.clocks.blackTime else uiState.clocks.whiteTime
    val bottomLow = if (topIsWhite) uiState.clocks.blackLowTime else uiState.clocks.whiteLowTime
    val bottomActive = uiState.clocks.activeTurn == (if (topIsWhite) PieceColor.BLACK else PieceColor.WHITE)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlayerNameplate(
            player = topPlayer,
            isWhitePlayer = topIsWhite,
            clockTime = topTime,
            isLowTime = topLow,
            isActiveClock = topActive
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EvaluationBarView(
                state = uiState.evalBar,
                flipped = uiState.flipped,
                modifier = Modifier.height(boardSize)
            )

            ChessboardView(
                fen = uiState.boardFen,
                turn = uiState.turn,
                flipped = uiState.flipped,
                lightSquareColor = uiState.settings.lightSquareColor,
                darkSquareColor = uiState.settings.darkSquareColor,
                pieceTheme = uiState.settings.pieceTheme,
                showBoardLabels = uiState.settings.showBoardLabels,
                lastMoveSquares = uiState.lastMoveSquares,
                selectedSquare = uiState.selectedSquare,
                legalDestinations = uiState.legalDestinations,
                classificationBadge = uiState.moveClassificationBadge,
                markedSquares = uiState.markedSquares,
                arrows = uiState.arrows,
                pendingPromotion = uiState.pendingPromotion,
                onSquareTap = viewModel::onSquareClicked,
                onPieceDragged = viewModel::onPieceDragged,
                onSquareLongPress = viewModel::onSquareLongPressed,
                onArrowDrawn = viewModel::onArrowDrawn,
                onConfirmPromotion = viewModel::confirmPromotion,
                onCancelPromotion = viewModel::cancelPromotion,
                modifier = Modifier.size(boardSize)
            )
        }

        PlayerNameplate(
            player = bottomPlayer,
            isWhitePlayer = !topIsWhite,
            clockTime = bottomTime,
            isLowTime = bottomLow,
            isActiveClock = bottomActive
        )
    }
}

@Composable
private fun SidebarPane(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onShareFen: () -> Unit,
    onCopyPgn: () -> Unit,
    onSharePgn: () -> Unit,
    includeControlsBar: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CentichessColors.SidebarBase)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(10.dp))
            .testTag("sidebar_pane")
    ) {
        // Scrollable Section Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CentichessColors.SidebarBase)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .testTag("section_tab_bar"),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppTab.entries.forEach { tab ->
                val selected = uiState.activeTab == tab
                val icon: ImageVector = when (tab) {
                    AppTab.REPORT -> Icons.Filled.Analytics
                    AppTab.MOVES -> Icons.AutoMirrored.Filled.List
                    AppTab.GAMES -> Icons.Filled.SportsEsports
                    AppTab.FIXER -> Icons.Filled.AutoFixHigh
                    AppTab.OPENINGS -> Icons.Filled.MenuBook
                    AppTab.ENDGAMES -> Icons.Filled.EmojiEvents
                    AppTab.SETTINGS -> Icons.Filled.Settings
                }
                Column(
                    modifier = Modifier
                        .widthIn(min = 68.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) CentichessColors.SidebarInnerBase else CentichessColors.TurnBg)
                        .clickable { viewModel.selectTab(tab) }
                        .padding(horizontal = 10.dp)
                        .testTag("tab_button_${tab.label.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = if (selected) CentichessColors.AccentCyan else CentichessColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CentichessColors.TextPrimary else CentichessColors.TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Tab Content + Analysis Overlay
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val contentModifier = if (uiState.isAnalyzingGame) {
                Modifier.fillMaxSize().blur(6.dp)
            } else {
                Modifier.fillMaxSize()
            }

            Box(modifier = contentModifier) {
                when (uiState.activeTab) {
                    AppTab.REPORT -> {
                        val mainlineIdx = viewModel.moveTree.getNodeIndex(uiState.currentNode)
                        ReportTab(
                            analysis = uiState.analysisResult,
                            currentMoveIndexInMainline = if (mainlineIdx >= 0) mainlineIdx else 0,
                            gameSummaryMessage = uiState.gameSummaryMessage,
                            whiteName = uiState.whitePlayer.name,
                            blackName = uiState.blackPlayer.name,
                            onGraphMoveSelected = viewModel::handleGraphMoveClicked
                        )
                    }
                    AppTab.MOVES -> {
                        MovesTab(
                            currentNode = uiState.currentNode,
                            bestMoveSuggestionSan = uiState.bestMoveSuggestionSan,
                            miniEvalProgress = uiState.miniEvalProgress,
                            isGameOver = uiState.isGameOver,
                            gameOverMessage = uiState.gameOverMessage,
                            moveTree = viewModel.moveTree,
                            moveTreeVersion = uiState.moveTreeVersion,
                            onMoveClick = { node -> viewModel.navigateToNode(node, playSound = true) },
                            onEngineLineClick = viewModel::handleEngineLineClicked
                        )
                    }
                    AppTab.GAMES -> {
                        GamesTab(
                            state = uiState.gamesTab,
                            onSelectPlatform = viewModel::selectPlatform,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSearchSubmit = { viewModel.searchGames() },
                            onApplyFilters = viewModel::applyFilters,
                            onPgnTextChange = viewModel::updatePgnInputText,
                            onLoadPgn = viewModel::loadAndAnalyzePgn,
                            onSelectGame = viewModel::selectAndAnalyzeGame,
                            onLoadMore = viewModel::loadMoreGames,
                            onCopyPgn = viewModel::copyGamePgn
                        )
                    }
                    AppTab.FIXER -> {
                        OpeningFixerTab(
                            state = uiState.openingFixer,
                            onSelectPlatform = viewModel::setFixerPlatform,
                            onUsernameChange = viewModel::setFixerUsername,
                            onSelectDepth = viewModel::setFixerDepth,
                            onScanClick = viewModel::scanOpeningMistakes,
                            onCancelScan = viewModel::cancelOpeningScan,
                            onSelectColorFilter = viewModel::setFixerColorFilter,
                            onSelectSort = viewModel::setFixerSort,
                            onToggleRepertoire = viewModel::toggleFixerRepertoireBreakdown,
                            onSelectMistake = viewModel::selectMistakeForDrill,
                            onSelectOccurrence = viewModel::selectMistakeOccurrence,
                            onHintClick = viewModel::showFixerHint,
                            onRevealClick = viewModel::revealFixerSolution,
                            onRetryClick = viewModel::retryFixerDrill,
                            onNextClick = viewModel::drillNextMistake,
                            onOpenGameClick = viewModel::openMistakeGame,
                            onCopyGamePgn = viewModel::copyMistakeGamePgn,
                            onStartPracticeSession = viewModel::startPracticeSession,
                            onStartPracticeLine = { mistake, fromBeginning -> viewModel.startPracticeLine(mistake = mistake, fromBeginning = fromBeginning) },
                            onExitPractice = viewModel::exitPracticeMode,
                            onTogglePracticeMode = viewModel::togglePracticeStartMode,
                            onRetryPracticeLine = viewModel::retryPracticeLine,
                            onNextPracticeLine = viewModel::nextPracticeLine,
                            onStartSparring = viewModel::startPracticeSparring,
                            onPracticeHint = viewModel::showPracticeHint
                        )
                    }
                    AppTab.OPENINGS -> {
                        OpeningsTab(
                            state = uiState.openingsTab,
                            onSearchQueryChange = viewModel::updateOpeningsSearchQuery,
                            onSelectCategory = viewModel::selectOpeningsCategory,
                            onLoadVariation = viewModel::loadOpeningVariation
                        )
                    }
                    AppTab.ENDGAMES -> {
                        EndgamesTab(
                            state = uiState.endgamesTab,
                            onSearchQueryChange = viewModel::updateEndgamesSearchQuery,
                            onSelectChapter = viewModel::selectEndgameChapter,
                            onSelectStatusFilter = viewModel::selectEndgameStatusFilter,
                            onSelectDrill = viewModel::startEndgameDrill,
                            onCloseDrill = viewModel::closeEndgameDrill,
                            onHintClick = viewModel::showEndgameHint,
                            onRevealClick = viewModel::revealEndgameSolution,
                            onRetryClick = viewModel::retryEndgameDrill,
                            onNextClick = viewModel::nextEndgameDrill,
                            onStartSparring = viewModel::startEndgameSparring
                        )
                    }
                    AppTab.SETTINGS -> {
                        SettingsTab(
                            settings = uiState.settings,
                            onSelectBoardTheme = viewModel::selectBoardTheme,
                            onSetCustomBoardColors = viewModel::setCustomBoardColors,
                            onSelectPieceTheme = viewModel::setPieceTheme,
                            onSelectEngineType = viewModel::setEngineType,
                            onSetEngineDepth = viewModel::setEngineDepth,
                            onSetVariationDepth = viewModel::setVariationEngineDepth,
                            onToggleBoardLabels = viewModel::setShowBoardLabels,
                            onToggleAudio = viewModel::setAudioEnabled
                        )
                    }
                }
            }

            if (uiState.isAnalyzingGame) {
                AnalysisOverlay(
                    progressPercent = uiState.analysisProgress,
                    funFact = uiState.currentFunFact,
                    onCancel = viewModel::cancelAnalysis
                )
            }
        }

        // Bottom Controls Bar (shown on Report & Moves matching Centichess layout)
        if (includeControlsBar && (uiState.activeTab == AppTab.REPORT || uiState.activeTab == AppTab.MOVES)) {
            Box(modifier = Modifier.padding(8.dp)) {
                ControlsBar(
                    onRestart = viewModel::handleRestart,
                    onPrevious = viewModel::handlePrevious,
                    onNext = viewModel::handleNext,
                    onSkipToEnd = viewModel::handleSkipToEnd,
                    onFlipBoard = viewModel::handleFlipBoard,
                    onShareFen = onShareFen,
                    onCopyPgn = onCopyPgn,
                    onSharePgn = onSharePgn
                )
            }
        }
    }
}
