package com.mtk.centichess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mtk.centichess.R
import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.classification.EvaluatedLine
import com.mtk.centichess.data.MoveNode
import com.mtk.centichess.data.MoveTree
import com.mtk.centichess.ui.theme.CentichessColors
import kotlin.math.abs
import kotlin.math.ceil

@Composable
fun MovesTab(
    currentNode: MoveNode,
    bestMoveSuggestionSan: String?,
    miniEvalProgress: Int?,
    isGameOver: Boolean,
    gameOverMessage: String,
    moveTree: MoveTree,
    moveTreeVersion: Int,
    onMoveClick: (MoveNode) -> Unit,
    onEngineLineClick: (EvaluatedLine, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("moves_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Mini variation evaluation bar (visible while Stockfish evaluates user variation)
        if (miniEvalProgress != null) {
            LinearProgressIndicator(
                progress = { (miniEvalProgress / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .testTag("mini_eval_progress"),
                color = CentichessColors.EngineProgress,
                trackColor = CentichessColors.BgSecondary
            )
        }

        // 2. Move Information (classification & best alternative)
        MoveInformationCard(
            currentNode = currentNode,
            bestMoveSuggestionSan = bestMoveSuggestionSan
        )

        // 3. Engine Lines (Computer MultiPV)
        EngineLinesCard(
            currentNode = currentNode,
            isGameOver = isGameOver,
            gameOverMessage = gameOverMessage,
            onEngineLineClick = onEngineLineClick
        )

        // 4. Interactive Move Tree (mainline + nested variations)
        MoveTreeCard(
            moveTree = moveTree,
            moveTreeVersion = moveTreeVersion,
            currentNodeId = currentNode.id,
            onMoveClick = onMoveClick
        )
    }
}

@Composable
private fun MoveInformationCard(
    currentNode: MoveNode,
    bestMoveSuggestionSan: String?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(12.dp)
            .testTag("move_info_card")
    ) {
        if (currentNode.id == "root" || currentNode.move == null) {
            Text(
                text = stringResource(R.string.select_move_prompt),
                style = MaterialTheme.typography.bodyMedium,
                color = CentichessColors.TextSecondary
            )
        } else {
            val classif = currentNode.classification
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (classif != null) {
                        AsyncImage(
                            model = classif.assetUri,
                            contentDescription = classif.type,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${currentNode.move.san} ${classif.comment}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = classif.color
                        )
                    } else if (currentNode.evaluationPending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CentichessColors.EngineProgress
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Evaluating ${currentNode.move.san}…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CentichessColors.TextSecondary
                        )
                    } else {
                        Text(
                            text = currentNode.move.san,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CentichessColors.TextPrimary
                        )
                    }
                }

                if (!bestMoveSuggestionSan.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Best was $bestMoveSuggestionSan",
                        style = MaterialTheme.typography.labelMedium,
                        color = Classification.PERFECT.color,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun EngineLinesCard(
    currentNode: MoveNode,
    isGameOver: Boolean,
    gameOverMessage: String,
    onEngineLineClick: (EvaluatedLine, Int) -> Unit
) {
    val lines = currentNode.evaluatedMove?.lines.orEmpty().sortedBy { it.id }.take(3)
    val firstDepth = lines.firstOrNull()?.depth
    val engineName = currentNode.evaluatedMove?.engine.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(12.dp)
            .testTag("engine_lines_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.computer_header),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.TextPrimary
            )
            if (firstDepth != null && !isGameOver) {
                Text(
                    text = "Depth $firstDepth $engineName".trim(),
                    style = MaterialTheme.typography.labelMedium,
                    color = CentichessColors.TextSecondary
                )
            }
        }

        if (isGameOver) {
            val isBlackMate = gameOverMessage.startsWith("Black")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isBlackMate) Color(0xFF333333) else Color(0xFFF0F0F0))
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = gameOverMessage,
                    color = if (isBlackMate) Color(0xFFF0F0F0) else Color(0xFF333333),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else if (lines.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = CentichessColors.EngineProgress
                )
                Text(
                    text = "Analyzing position...",
                    style = MaterialTheme.typography.bodySmall,
                    color = CentichessColors.TextSecondary
                )
            }
        } else {
            lines.forEach { line ->
                EngineLineRow(
                    baseFen = currentNode.fen,
                    baseMoveNumber = currentNode.moveNumber ?: 1.0,
                    line = line,
                    onClickMove = { count -> onEngineLineClick(line, count) }
                )
            }
        }
    }
}

private data class ParsedPvMove(
    val displayText: String,
    val uci: String,
    val index: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EngineLineRow(
    baseFen: String,
    baseMoveNumber: Double,
    line: EvaluatedLine,
    onClickMove: (Int) -> Unit
) {
    var expanded by remember(line.pv, baseFen) { mutableStateOf(false) }

    val parsedMoves = remember(line.pv, baseFen) {
        val tempBoard = ChessBoard(baseFen)
        var moveNum = ceil(baseMoveNumber).toInt().coerceAtLeast(1)
        var whiteTurn = tempBoard.turn() == PieceColor.WHITE
        val list = mutableListOf<ParsedPvMove>()

        for (uci in line.pv) {
            if (uci.length < 4) continue
            val from = uci.substring(0, 2)
            val to = uci.substring(2, 4)
            val promo = if (uci.length > 4) PieceType.fromCode(uci[4]) else null
            val moved = tempBoard.move(from, to, promo) ?: break

            val prefix = when {
                whiteTurn -> "$moveNum. "
                list.isEmpty() -> "$moveNum... "
                else -> ""
            }
            list.add(ParsedPvMove(prefix + moved.san, uci, list.size))
            if (!whiteTurn) moveNum++
            whiteTurn = !whiteTurn
        }
        list
    }

    val scoreText = if (line.type == "mate") {
        "M${abs(line.score)}"
    } else {
        val v = line.score / 100.0
        if (v > 0) String.format("+%.2f", v) else String.format("%.2f", v)
    }
    val isWhiteScore = line.score >= 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(CentichessColors.TurnBg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isWhiteScore) Color(0xFFE9E9E9) else Color(0xFF444444))
                .padding(vertical = 3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = scoreText,
                color = if (isWhiteScore) Color(0xFF333333) else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        val visibleMoves = if (expanded || parsedMoves.size <= 3) parsedMoves else parsedMoves.take(3)
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            visibleMoves.forEach { mv ->
                Text(
                    text = mv.displayText,
                    style = MaterialTheme.typography.bodySmall,
                    color = CentichessColors.TextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onClickMove(mv.index + 1) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        if (parsedMoves.size > 3) {
            IconButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse variation" else "Expand variation",
                    tint = CentichessColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MoveTreeCard(
    moveTree: MoveTree,
    moveTreeVersion: Int,
    currentNodeId: String,
    onMoveClick: (MoveNode) -> Unit
) {
    // Re-read mainline whenever moveTreeVersion updates
    val mainlineSnapshot = remember(moveTreeVersion) { moveTree.mainline.toList() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(10.dp)
            .testTag("move_tree_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (mainlineSnapshot.size <= 1 && mainlineSnapshot.firstOrNull()?.children.isNullOrEmpty()) {
            Text(
                text = "Make moves on the board or load a game to inspect the move tree.",
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextSecondary
            )
            return@Column
        }

        val root = mainlineSnapshot.firstOrNull()
        var i = 1
        while (i < mainlineSnapshot.size) {
            val whiteNode = mainlineSnapshot[i]
            val isWhiteMove = whiteNode.move?.color == PieceColor.WHITE
            val blackNode = if (isWhiteMove && i + 1 < mainlineSnapshot.size &&
                mainlineSnapshot[i + 1].move?.color == PieceColor.BLACK &&
                whiteNode.children.isEmpty()
            ) {
                mainlineSnapshot[i + 1]
            } else {
                null
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(CentichessColors.TurnBg)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val moveNum = whiteNode.moveNumber?.toInt() ?: ((i + 1) / 2)
                Text(
                    text = if (isWhiteMove) "$moveNum." else "$moveNum...",
                    style = MaterialTheme.typography.bodySmall,
                    color = CentichessColors.TextSecondary,
                    modifier = Modifier.width(34.dp)
                )

                MovePill(
                    node = whiteNode,
                    isCurrent = whiteNode.id == currentNodeId,
                    onClick = { onMoveClick(whiteNode) },
                    modifier = Modifier.weight(1f)
                )

                if (blackNode != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    MovePill(
                        node = blackNode,
                        isCurrent = blackNode.id == currentNodeId,
                        onClick = { onMoveClick(blackNode) },
                        modifier = Modifier.weight(1f)
                    )
                    i += 2
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                    i += 1
                }
            }

            if (i == 2 && root != null && root.children.isNotEmpty()) {
                root.children.forEach { child ->
                    VariationBranchView(
                        startNode = child,
                        moveTree = moveTree,
                        currentNodeId = currentNodeId,
                        onMoveClick = onMoveClick,
                        indentLevel = 1
                    )
                }
            }
            if (whiteNode.children.isNotEmpty()) {
                whiteNode.children.forEach { child ->
                    VariationBranchView(
                        startNode = child,
                        moveTree = moveTree,
                        currentNodeId = currentNodeId,
                        onMoveClick = onMoveClick,
                        indentLevel = 1
                    )
                }
            }
            if (blackNode != null && blackNode.children.isNotEmpty()) {
                blackNode.children.forEach { child ->
                    VariationBranchView(
                        startNode = child,
                        moveTree = moveTree,
                        currentNodeId = currentNodeId,
                        onMoveClick = onMoveClick,
                        indentLevel = 1
                    )
                }
            }
        }

        if (mainlineSnapshot.size == 1 && root != null && root.children.isNotEmpty()) {
            root.children.forEach { child ->
                VariationBranchView(
                    startNode = child,
                    moveTree = moveTree,
                    currentNodeId = currentNodeId,
                    onMoveClick = onMoveClick,
                    indentLevel = 0
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VariationBranchView(
    startNode: MoveNode,
    moveTree: MoveTree,
    currentNodeId: String,
    onMoveClick: (MoveNode) -> Unit,
    indentLevel: Int
) {
    val chain = moveTree.buildVariationChain(startNode)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (indentLevel * 12).dp, top = 2.dp, bottom = 2.dp)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(4.dp))
            .background(Color(0xFF282828), RoundedCornerShape(4.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            chain.forEachIndexed { idx, node ->
                val isWhite = node.move?.color == PieceColor.WHITE
                val num = node.moveNumber?.toInt() ?: 1
                val prefix = when {
                    isWhite -> "$num."
                    idx == 0 -> "$num..."
                    else -> ""
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (prefix.isNotEmpty()) {
                        Text(
                            text = prefix,
                            style = MaterialTheme.typography.labelSmall,
                            color = CentichessColors.TextSecondary,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }
                    MovePill(
                        node = node,
                        isCurrent = node.id == currentNodeId,
                        onClick = { onMoveClick(node) }
                    )
                }
            }
        }

        chain.forEach { node ->
            if (node.children.size > 1) {
                for (j in 1 until node.children.size) {
                    VariationBranchView(
                        startNode = node.children[j],
                        moveTree = moveTree,
                        currentNodeId = currentNodeId,
                        onMoveClick = onMoveClick,
                        indentLevel = indentLevel + 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MovePill(
    node: MoveNode,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isCurrent) CentichessColors.SelectedBlue else Color.Transparent
    val classif = node.classification
    val textColor = classif?.color ?: CentichessColors.TextPrimary

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("move_node_${node.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.evaluationPending) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.5.dp,
                color = CentichessColors.TextSecondary
            )
            Spacer(modifier = Modifier.width(4.dp))
        } else if (classif != null) {
            AsyncImage(
                model = classif.assetUri,
                contentDescription = classif.type,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = node.san.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
    }
}
