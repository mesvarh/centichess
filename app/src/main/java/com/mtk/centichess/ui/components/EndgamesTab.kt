package com.mtk.centichess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.endgames.EndgameActiveDrillState
import com.mtk.centichess.endgames.EndgameChapter
import com.mtk.centichess.endgames.EndgameDifficulty
import com.mtk.centichess.endgames.EndgameDrillItem
import com.mtk.centichess.endgames.EndgameDrillStatus
import com.mtk.centichess.endgames.EndgameGoal
import com.mtk.centichess.endgames.EndgameStatusFilter
import com.mtk.centichess.endgames.EndgamesTabUiState
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun EndgamesTab(
    state: EndgamesTabUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectChapter: (EndgameChapter) -> Unit,
    onSelectStatusFilter: (EndgameStatusFilter) -> Unit,
    onSelectDrill: (EndgameDrillItem) -> Unit,
    onCloseDrill: () -> Unit,
    onHintClick: () -> Unit,
    onRevealClick: () -> Unit,
    onRetryClick: () -> Unit,
    onNextClick: () -> Unit,
    onStartSparring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDrillItem = state.drills.firstOrNull { it.id == state.activeDrillId }
    val activeDrillState = state.activeDrillState

    if (activeDrillItem != null && activeDrillState != null) {
        EndgameActiveDrillPane(
            drill = activeDrillItem,
            drillState = activeDrillState,
            isSolved = activeDrillItem.id in state.solvedIds,
            solvedCount = state.solvedIds.size,
            totalCount = state.drills.size,
            onBackToList = onCloseDrill,
            onHintClick = onHintClick,
            onRevealClick = onRevealClick,
            onRetryClick = onRetryClick,
            onNextClick = onNextClick,
            onStartSparring = onStartSparring,
            modifier = modifier
        )
        return
    }

    val filtered = state.filteredDrills
    val solvedCount = state.solvedIds.size
    val totalCount = state.drills.size
    val progress = if (totalCount > 0) solvedCount.toFloat() / totalCount.toFloat() else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("endgames_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Header Card + Progress
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            CentichessColors.SidebarInnerBase,
                            CentichessColors.TurnBg
                        )
                    )
                )
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(10.dp))
                .padding(12.dp)
                .testTag("endgames_header_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = CentichessColors.AccentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "100 Endgames You Must Know",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val nextUnsolved = filtered.firstOrNull { it.id !in state.solvedIds } ?: filtered.firstOrNull()
                if (nextUnsolved != null) {
                    Button(
                        onClick = { onSelectDrill(nextUnsolved) },
                        colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("endgames_quick_train_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Train #${nextUnsolved.number}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "Choose any of the $totalCount classic endgame drills (#1–#100 + Master Bonus) and play the winning or drawing technique on the board.",
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = CentichessColors.WinGreen,
                    trackColor = CentichessColors.InputBg,
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Text(
                    text = "$solvedCount / $totalCount Mastered",
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.AccentCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 2. Search Bar
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search #number, Lucena, Philidor, Opposition...", maxLines = 1) },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = CentichessColors.TextSecondary, modifier = Modifier.size(18.dp))
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CentichessColors.LightBtn,
                unfocusedBorderColor = CentichessColors.BorderSubtle,
                focusedTextColor = CentichessColors.TextPrimary,
                unfocusedTextColor = CentichessColors.TextPrimary,
                focusedContainerColor = CentichessColors.InputBg,
                unfocusedContainerColor = CentichessColors.InputBg
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("endgames_search_field")
        )

        // 3. Chapter Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EndgameChapter.entries.forEach { chapter ->
                val selected = state.selectedChapter == chapter
                EndgameFilterChip(
                    label = chapter.shortLabel,
                    selected = selected,
                    onClick = { onSelectChapter(chapter) },
                    testTag = "endgames_chapter_${chapter.name.lowercase()}"
                )
            }
        }

        // 4. Status Filter Chips + Matching Count
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EndgameStatusFilter.entries.forEach { sf ->
                    EndgameFilterChip(
                        label = sf.label,
                        selected = state.statusFilter == sf,
                        onClick = { onSelectStatusFilter(sf) },
                        testTag = "endgames_status_${sf.name.lowercase()}"
                    )
                }
            }
            Text(
                text = "${filtered.size} drills",
                style = MaterialTheme.typography.labelSmall,
                color = CentichessColors.TextSecondary
            )
        }

        // 5. Scrollable 100+ Endgames List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("endgames_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item(key = "empty_endgames") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CentichessColors.SidebarInnerBase)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No endgames match your filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CentichessColors.TextSecondary
                        )
                    }
                }
            } else {
                items(
                    items = filtered,
                    key = { it.id }
                ) { drill ->
                    EndgameDrillListCard(
                        drill = drill,
                        isSolved = drill.id in state.solvedIds,
                        onClick = { onSelectDrill(drill) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EndgameFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (selected) CentichessColors.LightBtn else CentichessColors.TurnBg)
            .border(
                width = 1.dp,
                color = if (selected) CentichessColors.AccentCyan.copy(alpha = 0.6f) else CentichessColors.BorderSubtle,
                shape = RoundedCornerShape(17.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else CentichessColors.TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun EndgameDrillListCard(
    drill: EndgameDrillItem,
    isSolved: Boolean,
    onClick: () -> Unit
) {
    val goalColor = if (drill.goal == EndgameGoal.WIN) CentichessColors.WinGreen else CentichessColors.AccentCyan
    val diffColor = when (drill.difficulty) {
        EndgameDifficulty.ESSENTIAL -> CentichessColors.WinGreen
        EndgameDifficulty.INTERMEDIATE -> CentichessColors.BlitzColor
        EndgameDifficulty.MASTER -> CentichessColors.LossRed
    }
    val sideIsWhite = drill.playerColor == PieceColor.WHITE

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CentichessColors.SidebarInnerBase)
            .border(
                width = 1.dp,
                color = if (isSolved) CentichessColors.WinGreen.copy(alpha = 0.55f) else CentichessColors.BorderSubtle,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("endgame_card_${drill.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Number Badge
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSolved) CentichessColors.WinGreen.copy(alpha = 0.2f) else CentichessColors.TurnBg)
                .border(1.dp, if (isSolved) CentichessColors.WinGreen else CentichessColors.BorderSubtle, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isSolved) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Mastered",
                    tint = CentichessColors.WinGreen,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = "#${drill.number}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CentichessColors.AccentCyan
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = drill.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (sideIsWhite) Color(0xFFEAEAEA) else Color(0xFF1F1F1F))
                        .border(1.dp, CentichessColors.StatsDivider, CircleShape)
                )
                Text(
                    text = "${if (sideIsWhite) "White" else "Black"} to ${drill.goal.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = goalColor,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "· ${drill.chapter.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.TextSecondary
                )
                Text(
                    text = "· ${drill.difficulty.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = diffColor
                )
            }
        }

        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "Start Drill",
            tint = CentichessColors.AccentCyan,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun EndgameActiveDrillPane(
    drill: EndgameDrillItem,
    drillState: EndgameActiveDrillState,
    isSolved: Boolean,
    solvedCount: Int,
    totalCount: Int,
    onBackToList: () -> Unit,
    onHintClick: () -> Unit,
    onRevealClick: () -> Unit,
    onRetryClick: () -> Unit,
    onNextClick: () -> Unit,
    onStartSparring: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusBg = when (drillState.status) {
        EndgameDrillStatus.SOLVED -> CentichessColors.WinGreen.copy(alpha = 0.16f)
        EndgameDrillStatus.WRONG_MOVE -> CentichessColors.LossRed.copy(alpha = 0.16f)
        EndgameDrillStatus.REVEALED,
        EndgameDrillStatus.SPARRING -> CentichessColors.AccentCyan.copy(alpha = 0.14f)
        EndgameDrillStatus.READY,
        EndgameDrillStatus.OPPONENT_THINKING -> CentichessColors.SidebarInnerBase
    }
    val statusBorder = when (drillState.status) {
        EndgameDrillStatus.SOLVED -> CentichessColors.WinGreen
        EndgameDrillStatus.WRONG_MOVE -> CentichessColors.LossRed
        EndgameDrillStatus.REVEALED,
        EndgameDrillStatus.SPARRING -> CentichessColors.AccentCyan
        EndgameDrillStatus.READY,
        EndgameDrillStatus.OPPONENT_THINKING -> CentichessColors.BorderSubtle
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("endgame_active_drill"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBackToList,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(40.dp)
                    .testTag("endgame_back_to_list_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = CentichessColors.AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "All $totalCount Endgames ($solvedCount/$totalCount)",
                    style = MaterialTheme.typography.labelMedium,
                    color = CentichessColors.AccentCyan,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isSolved) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CentichessColors.WinGreen.copy(alpha = 0.18f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CentichessColors.WinGreen, modifier = Modifier.size(14.dp))
                    Text("Mastered", style = MaterialTheme.typography.labelSmall, color = CentichessColors.WinGreen, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Endgame Title Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CentichessColors.SidebarInnerBase)
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "#${drill.number} · ${drill.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.TextPrimary
            )
            Text(
                text = "${drill.chapter.label} · ${if (drill.playerColor == PieceColor.WHITE) "White" else "Black"} to ${drill.goal.label} (${drill.difficulty.label})",
                style = MaterialTheme.typography.labelSmall,
                color = CentichessColors.AccentCyan,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider(
                color = CentichessColors.BorderSubtle,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            Text(
                text = drill.prompt,
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextPrimary
            )
        }

        // Feedback / Status Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(statusBg)
                .border(1.dp, statusBorder, RoundedCornerShape(10.dp))
                .padding(12.dp)
                .testTag("endgame_feedback_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (drillState.isEngineEvaluating || drillState.status == EndgameDrillStatus.OPPONENT_THINKING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CentichessColors.AccentCyan
                    )
                }
                Text(
                    text = drillState.feedbackTitle.ifBlank { "Play on the Board" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CentichessColors.TextPrimary
                )
            }
            Text(
                text = drillState.feedbackMessage.ifBlank { "Play the best move directly on the chessboard." },
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextSecondary
            )

            if (drillState.playedMovesSan.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(CentichessColors.TurnBg)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Moves played: ${drillState.playedMovesSan.joinToString(" ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Key Principle Card (shown clearly for learning)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CentichessColors.TurnBg)
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Key Principle",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.StatsLabel
            )
            Text(
                text = drill.keyIdea,
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextSecondary
            )
        }

        // Controls Row 1: Hint / Reveal / Retry
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onHintClick,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("endgame_hint_button")
            ) {
                Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Hint", maxLines = 1)
            }

            OutlinedButton(
                onClick = onRevealClick,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("endgame_reveal_button")
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Solution", maxLines = 1)
            }

            OutlinedButton(
                onClick = onRetryClick,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("endgame_retry_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset", maxLines = 1)
            }
        }

        // Controls Row 2: Play vs Stockfish + Next Endgame
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onStartSparring,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (drillState.isSparring) CentichessColors.AccentCyan else CentichessColors.TurnBg,
                    contentColor = if (drillState.isSparring) Color.Black else CentichessColors.TextPrimary
                ),
                modifier = Modifier
                    .weight(1.2f)
                    .height(48.dp)
                    .testTag("endgame_sparring_button")
            ) {
                Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (drillState.isSparring) "Sparring Active" else "Play vs Stockfish",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onNextClick,
                colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                modifier = Modifier
                    .weight(0.8f)
                    .height(48.dp)
                    .testTag("endgame_next_button")
            ) {
                Text("Next", maxLines = 1)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}
