package com.mtk.centichess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mtk.centichess.R
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedMove
import com.mtk.centichess.classification.GameAnalysisResult
import com.mtk.centichess.classification.PhaseClassifications
import com.mtk.centichess.evaluation.MoveEvaluator
import com.mtk.centichess.ui.theme.CentichessColors
import kotlin.math.abs

@Composable
fun ReportTab(
    analysis: GameAnalysisResult?,
    currentMoveIndexInMainline: Int, // 0 = root, >=1 = mainline move index
    gameSummaryMessage: String,
    whiteName: String,
    blackName: String,
    onGraphMoveSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("report_tab"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Game Evaluation Graph
        GameGraphView(
            moves = analysis?.moves.orEmpty(),
            currentAnalyzedMoveIndex = if (currentMoveIndexInMainline > 0) currentMoveIndexInMainline - 1 else -1,
            onMoveSelected = onGraphMoveSelected
        )

        // 2. Game Narrative Summary Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CentichessColors.SidebarInnerBase)
                .padding(12.dp)
                .testTag("game_summary_card")
        ) {
            Text(
                text = gameSummaryMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = CentichessColors.TextPrimary
            )
        }

        // 3. Game Stats Comparison Table
        GameStatsCard(
            analysis = analysis,
            whiteName = whiteName,
            blackName = blackName
        )
    }
}

@Composable
private fun GameGraphView(
    moves: List<EvaluatedMove>,
    currentAnalyzedMoveIndex: Int,
    onMoveSelected: (Int) -> Unit
) {
    var hoverIndex by remember { mutableIntStateOf(-1) }
    var isInteracting by remember { mutableStateOf(false) }
    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1A1A1A))
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .testTag("game_analysis_graph")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(moves) {
                    if (moves.isEmpty()) return@pointerInput
                    detectTapGestures { offset ->
                        val increment = size.width.toFloat() / moves.size
                        val idx = (offset.x / increment).toInt().coerceIn(0, moves.size - 1)
                        hoverIndex = idx
                        onMoveSelected(idx)
                    }
                }
                .pointerInput(moves) {
                    if (moves.isEmpty()) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            isInteracting = true
                            val increment = size.width.toFloat() / moves.size
                            val idx = (offset.x / increment).toInt().coerceIn(0, moves.size - 1)
                            hoverIndex = idx
                            onMoveSelected(idx)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val increment = size.width.toFloat() / moves.size
                            val idx = (change.position.x / increment).toInt().coerceIn(0, moves.size - 1)
                            if (idx != hoverIndex) {
                                hoverIndex = idx
                                onMoveSelected(idx)
                            }
                        },
                        onDragEnd = { isInteracting = false },
                        onDragCancel = { isInteracting = false }
                    )
                }
        ) {
            val w = size.width
            val h = size.height

            if (moves.isEmpty()) {
                drawRect(
                    color = Color(0xFFDDDDDD),
                    topLeft = Offset(0f, h / 2f),
                    size = Size(w, h / 2f)
                )
                drawLine(
                    color = Color.Gray,
                    start = Offset(0f, h / 2f),
                    end = Offset(w, h / 2f),
                    strokeWidth = 2f
                )
                return@Canvas
            }

            val increment = w / moves.size.toFloat()
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h / 2f)
                for (i in moves.indices) {
                    val x = (increment * i) + 2f
                    val y = (h / 100f) * moves[i].graph.toFloat().coerceIn(0f, 100f)
                    lineTo(x, y)
                    if (i == moves.lastIndex) {
                        lineTo(w, y)
                    }
                }
                lineTo(w, h)
                close()
            }
            drawPath(path = path, color = Color(0xFFDDDDDD))

            // Center line (0.0 eval)
            drawLine(
                color = Color(0x75808080),
                start = Offset(0f, h / 2f),
                end = Offset(w, h / 2f),
                strokeWidth = 2.5f
            )

            // Draw classification markers for significant moves (Brilliant, Great, Blunder, Mistake)
            for (i in moves.indices) {
                val move = moves[i]
                val c = move.classification
                if (c == Classification.BRILLIANT || c == Classification.GREAT || c == Classification.BLUNDER || c == Classification.MISTAKE) {
                    val cx = (increment * i) + (increment / 2f)
                    val cy = ((h / 100f) * move.graph.toFloat()).coerceIn(8f, h - 8f)
                    drawCircle(
                        color = c.color,
                        radius = if (c == Classification.BRILLIANT || c == Classification.BLUNDER) 5f else 4f,
                        center = Offset(cx, cy)
                    )
                }
            }

            // Active Move Dot
            val activeIdx = if (isInteracting && hoverIndex in moves.indices) {
                hoverIndex
            } else {
                currentAnalyzedMoveIndex
            }
            if (activeIdx in moves.indices) {
                val move = moves[activeIdx]
                val x = (increment * activeIdx).coerceIn(4f, w - 4f)
                val y = ((h / 100f) * move.graph.toFloat()).coerceIn(6f, h - 6f)

                drawLine(
                    color = Color(0x88999999),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 3f
                )
                drawCircle(
                    color = move.classification.color,
                    radius = 8f,
                    center = Offset(x, y)
                )

                val bestLine = move.lines.firstOrNull { it.id == 1 }
                val evalText = if (bestLine != null) {
                    if (bestLine.type == "mate") "M${abs(bestLine.score)}"
                    else {
                        val v = bestLine.score / 100.0
                        if (v > 0) String.format("+%.2f", v) else String.format("%.2f", v)
                    }
                } else "0.00"

                val popupW = 92f
                val popupH = 42f
                val px = (x - popupW / 2f).coerceIn(8f, (w - popupW - 8f).coerceAtLeast(8f))
                val py = (y - popupH - 12f).coerceIn(8f, (h - popupH - 8f).coerceAtLeast(8f))

                drawRoundRect(
                    color = Color(0xF03A3A3A),
                    topLeft = Offset(px, py),
                    size = Size(popupW, popupH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                val measured = textMeasurer.measure(
                    text = evalText,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        px + (popupW - measured.size.width) / 2f,
                        py + (popupH - measured.size.height) / 2f
                    )
                )
            }
        }
    }
}

@Composable
private fun GameStatsCard(
    analysis: GameAnalysisResult?,
    whiteName: String,
    blackName: String
) {
    val safeWhiteAcc = analysis?.white?.accuracy ?: 0.0
    val safeBlackAcc = analysis?.black?.accuracy ?: 0.0
    val safeWhiteCounts = analysis?.white?.counts ?: emptyMap()
    val safeBlackCounts = analysis?.black?.counts ?: emptyMap()
    val whiteElo = if (analysis != null) MoveEvaluator.formatRoundedElo(analysis.white.elo) else 1400
    val blackElo = if (analysis != null) MoveEvaluator.formatRoundedElo(analysis.black.elo) else 1400
    val phases: PhaseClassifications = analysis?.phaseClassifications ?: PhaseClassifications(
        white = com.mtk.centichess.classification.PhaseClassificationSet(
            Classification.GOOD, Classification.GOOD, Classification.GOOD
        ),
        black = com.mtk.centichess.classification.PhaseClassificationSet(
            Classification.GOOD, Classification.GOOD, Classification.GOOD
        )
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(12.dp)
            .testTag("game_stats_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Players Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(1.4f))
            Text(
                text = whiteName,
                style = MaterialTheme.typography.titleSmall,
                color = CentichessColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(28.dp))
            Text(
                text = blackName,
                style = MaterialTheme.typography.titleSmall,
                color = CentichessColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = CentichessColors.StatsDivider)

        // Accuracy Row
        StatsBoxRow(
            label = "Accuracy",
            whiteText = String.format("%.1f", safeWhiteAcc * 100.0),
            blackText = String.format("%.1f", safeBlackAcc * 100.0)
        )

        HorizontalDivider(color = CentichessColors.StatsDivider)

        // Classifications Count Rows
        val displayedClassifications = listOf(
            Classification.BRILLIANT,
            Classification.GREAT,
            Classification.PERFECT,
            Classification.EXCELLENT,
            Classification.GOOD,
            Classification.MISTAKE,
            Classification.BLUNDER
        )
        displayedClassifications.forEach { classif ->
            val wCount = safeWhiteCounts[classif] ?: 0
            val bCount = safeBlackCounts[classif] ?: 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = classif.type.replaceFirstChar { it.uppercaseChar() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CentichessColors.StatsLabel,
                    modifier = Modifier.weight(1.4f)
                )
                Text(
                    text = wCount.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = classif.color,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier.width(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = classif.assetUri,
                        contentDescription = stringResource(R.string.cd_classification_icon),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = bCount.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = classif.color,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalDivider(color = CentichessColors.StatsDivider)

        // Estimated Elo Row
        StatsBoxRow(
            label = "Estimated Elo",
            whiteText = whiteElo.toString(),
            blackText = blackElo.toString()
        )

        // Phase Rows
        PhaseClassificationRow("Opening", phases.white.opening, phases.black.opening)
        PhaseClassificationRow("Middlegame", phases.white.middlegame, phases.black.middlegame)
        PhaseClassificationRow("Endgame", phases.white.endgame, phases.black.endgame)
    }
}

@Composable
private fun StatsBoxRow(
    label: String,
    whiteText: String,
    blackText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CentichessColors.StatsLabel,
            modifier = Modifier.weight(1.4f)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFFEAEAEA))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = whiteText,
                color = Color(0xFF1A1A1A),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(modifier = Modifier.width(28.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1F1F1F))
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(6.dp))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = blackText,
                color = CentichessColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun PhaseClassificationRow(
    label: String,
    whiteClass: Classification?,
    blackClass: Classification?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CentichessColors.StatsLabel,
            modifier = Modifier.weight(1.4f)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (whiteClass != null) {
                AsyncImage(
                    model = whiteClass.assetUri,
                    contentDescription = "$label white ${whiteClass.type}",
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text("-", color = CentichessColors.StatsLabel)
            }
        }
        Spacer(modifier = Modifier.width(28.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (blackClass != null) {
                AsyncImage(
                    model = blackClass.assetUri,
                    contentDescription = "$label black ${blackClass.type}",
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text("-", color = CentichessColors.StatsLabel)
            }
        }
    }
}
