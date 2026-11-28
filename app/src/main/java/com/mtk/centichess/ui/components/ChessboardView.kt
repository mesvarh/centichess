package com.mtk.centichess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.mtk.centichess.R
import com.mtk.centichess.chess.ChessBoard
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.chess.PieceType
import com.mtk.centichess.chess.SquareUtils
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.ui.PendingPromotion
import com.mtk.centichess.ui.theme.CentichessColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ChessboardView(
    fen: String,
    turn: PieceColor,
    flipped: Boolean,
    lightSquareColor: Color,
    darkSquareColor: Color,
    pieceTheme: String,
    showBoardLabels: Boolean,
    lastMoveSquares: Pair<String, String>?,
    selectedSquare: String?,
    legalDestinations: Map<String, Boolean>,
    classificationBadge: Pair<String, Classification>?,
    markedSquares: Set<String>,
    arrows: List<Pair<String, String>>,
    pendingPromotion: PendingPromotion?,
    onSquareTap: (String) -> Unit,
    onPieceDragged: (String, String) -> Unit,
    onSquareLongPress: (String) -> Unit,
    onArrowDrawn: (String, String) -> Unit,
    onConfirmPromotion: (PieceType) -> Unit,
    onCancelPromotion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val board = remember(fen) { ChessBoard(fen) }
    var dragFromSquare by remember { mutableStateOf<String?>(null) }
    var dragOffsetPx by remember { mutableStateOf(Offset.Zero) }
    var isArrowDrag by remember { mutableStateOf(false) }
    var arrowCurrentSquare by remember { mutableStateOf<String?>(null) }

    var boardSizePx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .onSizeChanged { size ->
                boardSizePx = size.width.toFloat()
            }
            .testTag("chessboard")
    ) {
        val squareSizePx = boardSizePx / 8f
        val squareSizeDp = with(density) { squareSizePx.toDp() }

        fun offsetToSquare(offset: Offset): String? {
            if (squareSizePx <= 0f) return null
            val col = (offset.x / squareSizePx).toInt().coerceIn(0, 7)
            val row = (offset.y / squareSizePx).toInt().coerceIn(0, 7)
            val boardRow = if (flipped) 7 - row else row
            val boardCol = if (flipped) 7 - col else col
            return SquareUtils.rowColToAlgebraic(boardRow, boardCol)
        }

        fun squareToVisualCenter(sq: String): Offset? {
            val (boardRow, boardCol) = SquareUtils.algebraicToRowCol(sq) ?: return null
            val vRow = if (flipped) 7 - boardRow else boardRow
            val vCol = if (flipped) 7 - boardCol else boardCol
            return Offset((vCol + 0.5f) * squareSizePx, (vRow + 0.5f) * squareSizePx)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(fen, flipped, turn) {
                    detectTapGestures(
                        onTap = { offset ->
                            offsetToSquare(offset)?.let(onSquareTap)
                        },
                        onLongPress = { offset ->
                            offsetToSquare(offset)?.let(onSquareLongPress)
                        }
                    )
                }
                .pointerInput(fen, flipped, turn) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val sq = offsetToSquare(startOffset) ?: return@detectDragGestures
                            val piece = board.get(sq)
                            if (piece != null && piece.color == turn) {
                                dragFromSquare = sq
                                dragOffsetPx = startOffset
                                isArrowDrag = false
                                onSquareTap(sq)
                            } else {
                                dragFromSquare = sq
                                arrowCurrentSquare = sq
                                isArrowDrag = true
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            if (isArrowDrag) {
                                arrowCurrentSquare = offsetToSquare(change.position)
                            } else {
                                dragOffsetPx = change.position
                            }
                        },
                        onDragEnd = {
                            val from = dragFromSquare
                            if (from != null) {
                                if (isArrowDrag) {
                                    val target = arrowCurrentSquare ?: from
                                    onArrowDrawn(from, target)
                                } else {
                                    val target = offsetToSquare(dragOffsetPx)
                                    if (target != null && target != from) {
                                        onPieceDragged(from, target)
                                    }
                                }
                            }
                            dragFromSquare = null
                            isArrowDrag = false
                            arrowCurrentSquare = null
                        },
                        onDragCancel = {
                            dragFromSquare = null
                            isArrowDrag = false
                            arrowCurrentSquare = null
                        }
                    )
                }
        ) {
            // 1. Render 8x8 Squares, Pieces, Legal indicators & Classification Tints
            Column(modifier = Modifier.fillMaxSize()) {
                for (visualRow in 0..7) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (visualCol in 0..7) {
                            val boardRow = if (flipped) 7 - visualRow else visualRow
                            val boardCol = if (flipped) 7 - visualCol else visualCol
                            val squareName = SquareUtils.rowColToAlgebraic(boardRow, boardCol)
                            val isLightSquare = (boardRow + boardCol) % 2 == 0
                            val baseColor = if (isLightSquare) lightSquareColor else darkSquareColor
                            val labelColor = if (isLightSquare) darkSquareColor else lightSquareColor

                            val isLastMove = lastMoveSquares != null &&
                                (lastMoveSquares.first == squareName || lastMoveSquares.second == squareName)
                            val isSelected = selectedSquare == squareName
                            val isMarked = squareName in markedSquares
                            val isBadgeSquare = classificationBadge?.first == squareName
                            val isLegalDest = legalDestinations.containsKey(squareName)
                            val isCaptureDest = legalDestinations[squareName] == true

                            val piece = board.get(squareName)
                            val isBeingDragged = !isArrowDrag && dragFromSquare == squareName

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(baseColor)
                            ) {
                                // Classification highlight or Last Move / Selection highlight
                                if (isLastMove && classificationBadge != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(classificationBadge.second.color.copy(alpha = 0.36f))
                                    )
                                } else if (isLastMove || isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(CentichessColors.MoveHighlightYellow)
                                    )
                                }

                                // User-marked square highlight
                                if (isMarked) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x80EB6150))
                                    )
                                }

                                // Coordinates around bottom rank and left file
                                if (showBoardLabels) {
                                    if (visualCol == 0) {
                                        Text(
                                            text = squareName[1].toString(),
                                            color = labelColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(start = 2.dp, top = 1.dp)
                                        )
                                    }
                                    if (visualRow == 7) {
                                        Text(
                                            text = squareName[0].toString(),
                                            color = labelColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 2.dp, bottom = 1.dp)
                                        )
                                    }
                                }

                                // Piece SVG
                                if (piece != null && !isBeingDragged) {
                                    AsyncImage(
                                        model = "file:///android_asset/pieces/$pieceTheme/${piece.assetName()}.svg",
                                        contentDescription = "${piece.color.name.lowercase()} ${piece.type.name.lowercase()} on $squareName",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                    )
                                }

                                // Legal move dot or capture ring
                                if (isLegalDest) {
                                    if (isCaptureDest) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(3.dp)
                                                .border(4.dp, Color(0x45000000), CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(squareSizeDp * 0.32f)
                                                .align(Alignment.Center)
                                                .clip(CircleShape)
                                                .background(Color(0x40000000))
                                        )
                                    }
                                }

                                // Classification icon badge on destination square
                                if (isBadgeSquare) {
                                    val badgeClassif = classificationBadge?.second
                                    if (badgeClassif != null) {
                                        AsyncImage(
                                            model = badgeClassif.assetUri,
                                            contentDescription = badgeClassif.type,
                                            modifier = Modifier
                                                .size((squareSizeDp * 0.42f).coerceAtLeast(16.dp))
                                                .align(Alignment.TopEnd)
                                                .offset(x = 2.dp, y = (-2).dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. User Arrows Overlay
            if (arrows.isNotEmpty() || (isArrowDrag && dragFromSquare != null && arrowCurrentSquare != null && dragFromSquare != arrowCurrentSquare)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val allArrows = if (isArrowDrag && dragFromSquare != null && arrowCurrentSquare != null && dragFromSquare != arrowCurrentSquare) {
                        arrows + (dragFromSquare!! to arrowCurrentSquare!!)
                    } else {
                        arrows
                    }
                    val arrowColor = Color(0xCCFFAA00)
                    val strokeW = size.width / 48f
                    val headLen = size.width / 18f

                    for ((fromSq, toSq) in allArrows) {
                        val start = squareToVisualCenter(fromSq) ?: continue
                        val end = squareToVisualCenter(toSq) ?: continue
                        val angle = atan2(end.y - start.y, end.x - start.x)
                        val adjustedEnd = Offset(
                            end.x - headLen * 0.6f * cos(angle),
                            end.y - headLen * 0.6f * sin(angle)
                        )
                        drawLine(
                            color = arrowColor,
                            start = start,
                            end = adjustedEnd,
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        val p1 = Offset(
                            end.x - headLen * cos(angle - 0.5f),
                            end.y - headLen * sin(angle - 0.5f)
                        )
                        val p2 = Offset(
                            end.x - headLen * cos(angle + 0.5f),
                            end.y - headLen * sin(angle + 0.5f)
                        )
                        val headPath = Path().apply {
                            moveTo(end.x, end.y)
                            lineTo(p1.x, p1.y)
                            lineTo(p2.x, p2.y)
                            close()
                        }
                        drawPath(headPath, color = arrowColor)
                    }
                }
            }

            // 3. Floating Dragged Piece
            val activeDragSq = dragFromSquare
            if (!isArrowDrag && activeDragSq != null) {
                val draggedPiece = board.get(activeDragSq)
                if (draggedPiece != null) {
                    AsyncImage(
                        model = "file:///android_asset/pieces/$pieceTheme/${draggedPiece.assetName()}.svg",
                        contentDescription = null,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (dragOffsetPx.x - squareSizePx / 2f).roundToInt(),
                                    (dragOffsetPx.y - squareSizePx / 2f).roundToInt()
                                )
                            }
                            .size(squareSizeDp * 1.15f)
                    )
                }
            }
        }
    }

    // 4. Promotion Picker Dialog
    if (pendingPromotion != null) {
        val colorPrefix = if (turn == PieceColor.WHITE) "w" else "b"
        Dialog(onDismissRequest = onCancelPromotion) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CentichessColors.SidebarBase,
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Promote Pawn",
                        style = MaterialTheme.typography.titleMedium,
                        color = CentichessColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            PieceType.QUEEN to "Q",
                            PieceType.ROOK to "R",
                            PieceType.BISHOP to "B",
                            PieceType.KNIGHT to "N"
                        ).forEach { (type, code) ->
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CentichessColors.SidebarInnerBase)
                                    .clickable { onConfirmPromotion(type) }
                                    .padding(6.dp)
                                    .testTag("promote_${type.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = "file:///android_asset/pieces/$pieceTheme/$colorPrefix$code.svg",
                                    contentDescription = "Promote to ${type.name.lowercase()}",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(onClick = onCancelPromotion) {
                        Text("Cancel", color = CentichessColors.TextSecondary)
                    }
                }
            }
        }
    }
}
