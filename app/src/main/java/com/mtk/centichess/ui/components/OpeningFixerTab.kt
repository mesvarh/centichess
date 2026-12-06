package com.mtk.centichess.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.IndeterminateCheckBox
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mtk.centichess.R
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.classification.Classification
import com.mtk.centichess.data.Platform
import com.mtk.centichess.data.TimeControlFilter
import com.mtk.centichess.openingfixer.ColorFilter
import com.mtk.centichess.openingfixer.DEMO_MISTAKE_GROUP
import com.mtk.centichess.openingfixer.DrillFeedbackStatus
import com.mtk.centichess.openingfixer.FixerSort
import com.mtk.centichess.openingfixer.OpeningDrillState
import com.mtk.centichess.openingfixer.OpeningFixerAnalyzer
import com.mtk.centichess.openingfixer.OpeningFixerUiState
import com.mtk.centichess.openingfixer.OpeningMistakeGroup
import com.mtk.centichess.openingfixer.OpeningMistakeOccurrence
import com.mtk.centichess.openingfixer.OpeningPracticeState
import com.mtk.centichess.openingfixer.OpeningSummaryStat
import com.mtk.centichess.openingfixer.PracticeStatus
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun OpeningFixerTab(
    state: OpeningFixerUiState,
    onSelectPlatform: (Platform) -> Unit,
    onUsernameChange: (String) -> Unit,
    onSelectDepth: (Int) -> Unit,
    onScanClick: () -> Unit,
    onCancelScan: () -> Unit,
    onSelectColorFilter: (ColorFilter) -> Unit,
    onSelectSort: (FixerSort) -> Unit,
    onToggleRepertoire: () -> Unit,
    onSelectMistake: (OpeningMistakeGroup) -> Unit,
    onSelectOccurrence: (Int) -> Unit,
    onHintClick: () -> Unit,
    onRevealClick: () -> Unit,
    onRetryClick: () -> Unit,
    onNextClick: () -> Unit,
    onOpenGameClick: (OpeningMistakeGroup) -> Unit,
    onCopyGamePgn: (OpeningMistakeGroup) -> Unit = {},
    onStartPracticeSession: (Boolean) -> Unit = {},
    onStartPracticeLine: (OpeningMistakeGroup, Boolean) -> Unit = { _, _ -> },
    onExitPractice: () -> Unit = {},
    onTogglePracticeMode: () -> Unit = {},
    onRetryPracticeLine: () -> Unit = {},
    onNextPracticeLine: () -> Unit = {},
    onStartSparring: () -> Unit = {},
    onPracticeHint: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (state.isPracticeModeActive && state.practiceState != null) {
        val practiceMistake = state.mistakeGroups.firstOrNull { it.id == state.practiceState.mistakeId } ?: DEMO_MISTAKE_GROUP
        PracticeModeView(
            practice = state.practiceState,
            mistake = practiceMistake,
            onExitPractice = onExitPractice,
            onToggleStartMode = onTogglePracticeMode,
            onRetryLine = onRetryPracticeLine,
            onNextLine = onNextPracticeLine,
            onStartSparring = onStartSparring,
            onHintClick = onPracticeHint,
            modifier = modifier
        )
        return
    }

    val activeMistake = state.mistakeGroups.firstOrNull { it.id == state.selectedMistakeId }
    val filteredMistakes = state.filteredMistakes

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("opening_fixer_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Platform Toggle (Chess.com / Lichess / PGN) + Scan Depth Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CentichessColors.TurnBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(Platform.CHESSCOM, Platform.LICHESS, Platform.PGN).forEach { platform ->
                    val selected = state.platform == platform
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) CentichessColors.LightBtn else Color.Transparent)
                            .clickable(enabled = !state.isScanning) { onSelectPlatform(platform) }
                            .testTag("fixer_platform_${platform.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = platform.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else CentichessColors.TextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Depth selector (8 / 10 / 12)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CentichessColors.TurnBg)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(8, 10, 12).forEach { depth ->
                    val selected = state.scanDepth == depth
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) CentichessColors.SidebarInnerBase else Color.Transparent)
                            .clickable(enabled = !state.isScanning) { onSelectDepth(depth) }
                            .padding(horizontal = 8.dp)
                            .testTag("fixer_depth_$depth"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "D$depth",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) CentichessColors.AccentCyan else CentichessColors.TextSecondary,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 2. Username input or PGN Input + Scan / Analyze CTA
        if (state.platform == Platform.PGN) {
            val ctx = LocalContext.current
            val pgnFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    try {
                        val content = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        if (!content.isNullOrBlank()) {
                            onUsernameChange(content)
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CentichessColors.SidebarInnerBase)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Paste PGN or upload file for Opening Fixer analysis:",
                    style = MaterialTheme.typography.labelMedium,
                    color = CentichessColors.TextPrimary
                )
                OutlinedTextField(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    placeholder = { Text("Paste PGN game(s) here...", maxLines = 1) },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !state.isScanning,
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
                        .testTag("fixer_pgn_input_field")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = if (state.isScanning) onCancelScan else onScanClick,
                        enabled = state.isScanning || state.username.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state.isScanning) CentichessColors.LossRed else CentichessColors.LightBtn
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("fixer_scan_button")
                    ) {
                        if (state.isScanning) {
                            Text(stringResource(R.string.fixer_cancel), fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan PGN Mistakes", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = { pgnFileLauncher.launch(arrayOf("application/x-chess-pgn", "text/plain", "*/*")) },
                        enabled = !state.isScanning,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("fixer_upload_pgn_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Upload PGN")
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.username,
                    onValueChange = onUsernameChange,
                    placeholder = { Text(stringResource(R.string.search_username_hint), maxLines = 1) },
                    singleLine = true,
                    enabled = !state.isScanning,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onScanClick() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CentichessColors.LightBtn,
                        unfocusedBorderColor = CentichessColors.BorderSubtle,
                        focusedTextColor = CentichessColors.TextPrimary,
                        unfocusedTextColor = CentichessColors.TextPrimary,
                        focusedContainerColor = CentichessColors.InputBg,
                        unfocusedContainerColor = CentichessColors.InputBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("fixer_username_field")
                )

                Button(
                    onClick = if (state.isScanning) onCancelScan else onScanClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isScanning) CentichessColors.LossRed else CentichessColors.LightBtn
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("fixer_scan_button")
                ) {
                    if (state.isScanning) {
                        Text(stringResource(R.string.fixer_cancel), fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.fixer_scan_50), fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }

        // 3. Scrollable Content Area
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("fixer_content_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Scanning Progress Card
            if (state.isScanning) {
                item(key = "scanning_progress") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CentichessColors.SidebarInnerBase)
                            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
                            .padding(12.dp)
                            .testTag("fixer_progress_card"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.scanPhaseLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = CentichessColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${state.scanProgressPercent}%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CentichessColors.AccentCyan
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (state.scanProgressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = CentichessColors.EngineProgress,
                            trackColor = CentichessColors.BgSecondary
                        )
                    }
                }
            }

            // Error Card
            if (state.errorMessage != null) {
                item(key = "error_banner") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CentichessColors.LossRed.copy(alpha = 0.16f))
                            .border(1.dp, CentichessColors.LossRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                            .testTag("fixer_error_card")
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = CentichessColors.TextPrimary
                        )
                    }
                }
            }

            // Empty / Onboarding State
            if (!state.hasScanned && !state.isScanning && state.errorMessage == null) {
                item(key = "empty_onboarding") {
                    OpeningFixerIntroCard(
                        onStartDemoPractice = { onStartPracticeSession(true) }
                    )
                }
            }

            // Post-Scan Summary + Active Drill + Filters + Mistakes List
            if (state.hasScanned && !state.isScanning) {
                item(key = "summary_strip") {
                    FixerSummaryCard(
                        username = state.username.trim(),
                        platform = state.platform,
                        avatarUrl = lookupAvatar(state.avatarMap, state.username.trim()),
                        gamesScanned = state.gamesScannedCount,
                        wins = state.scanWins,
                        draws = state.scanDraws,
                        losses = state.scanLosses,
                        totalUniqueMistakes = state.mistakeGroups.size,
                        fixedCount = state.fixedIds.count { id -> state.mistakeGroups.any { it.id == id } },
                        showRepertoire = state.showRepertoireBreakdown,
                        hasOpenings = state.openingStats.isNotEmpty(),
                        onToggleRepertoire = onToggleRepertoire,
                        onStartPracticeSession = { onStartPracticeSession(true) }
                    )
                }

                // Optional Repertoire Breakdown
                if (state.showRepertoireBreakdown && state.openingStats.isNotEmpty()) {
                    item(key = "repertoire_breakdown") {
                        RepertoireBreakdownCard(stats = state.openingStats)
                    }
                }

                // Active Drill Card
                if (activeMistake != null && state.drillState != null) {
                    item(key = "active_drill_card") {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            ActiveDrillCard(
                                mistake = activeMistake,
                                occurrenceIndex = state.selectedOccurrenceIndex,
                                avatarMap = state.avatarMap,
                                drill = state.drillState,
                                isFixed = activeMistake.id in state.fixedIds,
                                onSelectOccurrence = onSelectOccurrence,
                                onHintClick = onHintClick,
                                onRevealClick = onRevealClick,
                                onRetryClick = onRetryClick,
                                onNextClick = onNextClick,
                                onOpenGameClick = { onOpenGameClick(activeMistake) },
                                onCopyGamePgn = { onCopyGamePgn(activeMistake) },
                                onPracticeClick = { onStartPracticeLine(activeMistake, true) }
                            )
                        }
                    }
                }

                if (state.mistakeGroups.isEmpty() && state.errorMessage == null) {
                    item(key = "no_mistakes_found") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(CentichessColors.WinGreen.copy(alpha = 0.14f))
                                .border(1.dp, CentichessColors.WinGreen.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(14.dp)
                                .testTag("fixer_clean_openings_card")
                        ) {
                            Text(
                                text = "Clean repertoire! No opening mistakes (≥ 0.50 pawns) were detected in the first 10 moves of your last ${state.gamesScannedCount} games.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CentichessColors.TextPrimary
                            )
                        }
                    }
                } else if (state.mistakeGroups.isNotEmpty()) {
                    // Filter & Sort Chips
                    item(key = "filter_sort_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ColorFilter.entries.forEach { cf ->
                                    FixerFilterChip(
                                        label = cf.label,
                                        selected = state.colorFilter == cf,
                                        onClick = { onSelectColorFilter(cf) },
                                        testTag = "fixer_color_${cf.name.lowercase()}"
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                FixerSort.entries.forEach { sort ->
                                    FixerFilterChip(
                                        label = sort.label,
                                        selected = state.sortBy == sort,
                                        onClick = { onSelectSort(sort) },
                                        accentCyan = true,
                                        testTag = "fixer_sort_${sort.name.lowercase()}"
                                    )
                                }
                            }
                        }
                    }

                    if (filteredMistakes.isEmpty()) {
                        item(key = "no_filtered_mistakes") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CentichessColors.SidebarInnerBase)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = "No opening mistakes for ${state.colorFilter.label} games.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CentichessColors.TextSecondary
                                )
                            }
                        }
                    } else {
                        items(
                            items = filteredMistakes,
                            key = { it.id }
                        ) { mistake ->
                            val primaryOcc = mistake.occurrences.firstOrNull()
                            MistakeGroupCard(
                                mistake = mistake,
                                avatarUrl = primaryOcc?.let { lookupAvatar(state.avatarMap, it.opponent) },
                                isSelected = mistake.id == state.selectedMistakeId,
                                isFixed = mistake.id in state.fixedIds,
                                onClick = { onSelectMistake(mistake) },
                                onPracticeClick = { onStartPracticeLine(mistake, true) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun lookupAvatar(avatarMap: Map<String, String>, username: String): String? {
    if (username.isBlank()) return null
    avatarMap[username]?.let { return it }
    return avatarMap.entries.firstOrNull { it.key.equals(username, ignoreCase = true) }?.value
}

@Composable
private fun PlayerAvatarBadge(
    name: String,
    platform: Platform,
    avatarUrl: String?,
    sizeDp: Int = 34
) {
    if (platform == Platform.LICHESS) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(CentichessColors.TurnBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name.take(1).uppercase(),
                color = CentichessColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    } else {
        AsyncImage(
            model = avatarUrl ?: "file:///android_asset/placeholders/white_400.png",
            contentDescription = stringResource(R.string.cd_player_avatar),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(CentichessColors.TurnBg)
        )
    }
}

@Composable
private fun OpeningFixerIntroCard(
    onStartDemoPractice: () -> Unit = {}
) {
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
            .padding(14.dp)
            .testTag("fixer_intro_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoFixHigh,
                contentDescription = null,
                tint = CentichessColors.AccentCyan,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.fixer_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.TextPrimary
            )
        }
        Text(
            text = stringResource(R.string.fixer_intro_description),
            style = MaterialTheme.typography.bodySmall,
            color = CentichessColors.TextSecondary
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            IntroBullet("1. Fetches your last 50 standard games from Chess.com or Lichess.")
            IntroBullet("2. Scans moves 1–10 with Stockfish & groups recurring mistakes.")
            IntroBullet("3. Play the corrected move right on the board to lock it in.")
        }
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onStartDemoPractice,
            colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("fixer_intro_practice_button")
        ) {
            Icon(
                imageVector = Icons.Filled.FitnessCenter,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Try Practice Mode (Demo Line)", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun IntroBullet(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = CentichessColors.StatsLabel
    )
}

@Composable
private fun FixerSummaryCard(
    username: String,
    platform: Platform,
    avatarUrl: String?,
    gamesScanned: Int,
    wins: Int,
    draws: Int,
    losses: Int,
    totalUniqueMistakes: Int,
    fixedCount: Int,
    showRepertoire: Boolean,
    hasOpenings: Boolean,
    onToggleRepertoire: () -> Unit,
    onStartPracticeSession: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("fixer_summary_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Player profile header row (matching Games section player clarity)
        if (username.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fixer_player_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayerAvatarBadge(
                        name = username,
                        platform = platform,
                        avatarUrl = avatarUrl,
                        sizeDp = 30
                    )
                    Column {
                        Text(
                            text = username,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CentichessColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${platform.label} · ${wins}W ${draws}D ${losses}L",
                            style = MaterialTheme.typography.labelSmall,
                            color = CentichessColors.TextSecondary
                        )
                    }
                }
                if (hasOpenings) {
                    TextButton(
                        onClick = onToggleRepertoire,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("fixer_repertoire_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = CentichessColors.AccentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showRepertoire) "Hide" else "Openings",
                            style = MaterialTheme.typography.labelMedium,
                            color = CentichessColors.AccentCyan
                        )
                    }
                }
            }
            HorizontalDivider(color = CentichessColors.StatsDivider.copy(alpha = 0.45f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SummaryMetric(
                label = "Games",
                value = gamesScanned.toString(),
                valueColor = CentichessColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            SummaryMetric(
                label = "Mistakes",
                value = totalUniqueMistakes.toString(),
                valueColor = if (totalUniqueMistakes > 0) CentichessColors.LossRed else CentichessColors.WinGreen,
                modifier = Modifier.weight(1f)
            )
            SummaryMetric(
                label = "Fixed",
                value = "$fixedCount/$totalUniqueMistakes",
                valueColor = CentichessColors.AccentCyan,
                modifier = Modifier.weight(1f)
            )
        }

        if (totalUniqueMistakes > 0) {
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = onStartPracticeSession,
                colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("fixer_start_practice_session_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Start Practice Mode ($totalUniqueMistakes Lines)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CentichessColors.TextSecondary
        )
    }
}

@Composable
private fun RepertoireBreakdownCard(stats: List<OpeningSummaryStat>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.TurnBg)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("fixer_repertoire_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Top Openings (Last 50 Games)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = CentichessColors.TextPrimary
        )
        stats.take(6).forEach { stat ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (stat.playerColor == PieceColor.WHITE) Color(0xFFEAEAEA) else Color(0xFF1F1F1F))
                            .border(1.dp, CentichessColors.StatsDivider, CircleShape)
                    )
                    Text(
                        text = stat.openingName,
                        style = MaterialTheme.typography.bodySmall,
                        color = CentichessColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stat.wins}W-${stat.draws}D-${stat.losses}L",
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.TextSecondary
                )
                if (stat.mistakeCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stat.mistakeCount}!",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.LossRed
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveDrillCard(
    mistake: OpeningMistakeGroup,
    occurrenceIndex: Int,
    avatarMap: Map<String, String>,
    drill: OpeningDrillState,
    isFixed: Boolean,
    onSelectOccurrence: (Int) -> Unit,
    onHintClick: () -> Unit,
    onRevealClick: () -> Unit,
    onRetryClick: () -> Unit,
    onNextClick: () -> Unit,
    onOpenGameClick: () -> Unit,
    onCopyGamePgn: () -> Unit = {},
    onPracticeClick: () -> Unit = {}
) {
    val activeOccurrence = mistake.occurrences.getOrNull(occurrenceIndex) ?: mistake.occurrences.firstOrNull()

    val borderColor = when (drill.status) {
        DrillFeedbackStatus.FIXED -> CentichessColors.WinGreen
        DrillFeedbackStatus.WRONG_MOVE,
        DrillFeedbackStatus.ORIGINAL_MISTAKE -> CentichessColors.LossRed
        DrillFeedbackStatus.HINT,
        DrillFeedbackStatus.REVEALED -> CentichessColors.AccentCyan
        DrillFeedbackStatus.PROMPT -> CentichessColors.LightBtn
    }

    val bannerBg = when (drill.status) {
        DrillFeedbackStatus.FIXED -> CentichessColors.WinGreen.copy(alpha = 0.16f)
        DrillFeedbackStatus.WRONG_MOVE,
        DrillFeedbackStatus.ORIGINAL_MISTAKE -> CentichessColors.LossRed.copy(alpha = 0.16f)
        DrillFeedbackStatus.HINT,
        DrillFeedbackStatus.REVEALED -> CentichessColors.AccentCyan.copy(alpha = 0.14f)
        DrillFeedbackStatus.PROMPT -> CentichessColors.TurnBg
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CentichessColors.SidebarInnerBase)
            .border(1.5.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(12.dp)
            .testTag("fixer_drill_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Opening header + color + frequency + practice + inspect game
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AsyncImage(
                    model = mistake.severity.classification.assetUri,
                    contentDescription = mistake.severity.label,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mistake.openingName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "As ${if (mistake.playerColor == PieceColor.WHITE) "White" else "Black"} · Played ${mistake.frequency}×",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.TextSecondary
                    )
                }
            }

            if (isFixed) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Fixed",
                    tint = CentichessColors.WinGreen,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }

            IconButton(
                onClick = onPracticeClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("fixer_drill_practice_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = "Practice Full Line",
                    tint = CentichessColors.AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onCopyGamePgn,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("fixer_copy_pgn_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.copy_pgn),
                    tint = CentichessColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onOpenGameClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("fixer_open_game_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.fixer_open_game),
                    tint = CentichessColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Players / Game Matchup Row (matching Games tab card details)
        if (activeOccurrence != null) {
            DrillGameMatchupRow(
                occurrence = activeOccurrence,
                totalOccurrences = mistake.occurrences.size,
                occurrenceIndex = occurrenceIndex,
                avatarUrl = lookupAvatar(avatarMap, activeOccurrence.opponent),
                onPreviousGame = { onSelectOccurrence(occurrenceIndex - 1) },
                onNextGame = { onSelectOccurrence(occurrenceIndex + 1) }
            )
        }

        // Feedback Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(bannerBg)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("fixer_drill_feedback")
        ) {
            Text(
                text = drill.feedbackMessage,
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextPrimary,
                fontWeight = FontWeight.Medium
            )
        }

        // Action Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val needsRetry = drill.status == DrillFeedbackStatus.WRONG_MOVE ||
                drill.status == DrillFeedbackStatus.ORIGINAL_MISTAKE ||
                drill.status == DrillFeedbackStatus.REVEALED

            if (needsRetry) {
                OutlinedButton(
                    onClick = onRetryClick,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("fixer_retry_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Retry", maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = onHintClick,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("fixer_hint_button")
                ) {
                    Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hint", maxLines = 1)
                }
            }

            if (drill.status != DrillFeedbackStatus.FIXED && drill.status != DrillFeedbackStatus.REVEALED) {
                OutlinedButton(
                    onClick = onRevealClick,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("fixer_reveal_button")
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fix", maxLines = 1)
                }
            }

            Button(
                onClick = onNextClick,
                colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .testTag("fixer_next_button")
            ) {
                Text("Next", maxLines = 1)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun DrillGameMatchupRow(
    occurrence: OpeningMistakeOccurrence,
    totalOccurrences: Int,
    occurrenceIndex: Int,
    avatarUrl: String?,
    onPreviousGame: () -> Unit,
    onNextGame: () -> Unit
) {
    val playerRating = if (occurrence.playerColor == PieceColor.WHITE) {
        occurrence.whiteRating
    } else {
        occurrence.blackRating
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.TurnBg)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("fixer_drill_players_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlayerAvatarBadge(
                name = occurrence.opponent,
                platform = occurrence.platform,
                avatarUrl = avatarUrl,
                sizeDp = 28
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append("vs ${occurrence.opponent}")
                        if (occurrence.opponentRating > 0) append(" (${occurrence.opponentRating})")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = CentichessColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subParts = buildList {
                    if (playerRating > 0) add("You: $playerRating")
                    if (occurrence.accuracy != "-") add("${occurrence.accuracy}%")
                    add(occurrence.gameResult.replaceFirstChar { it.uppercaseChar() })
                }
                Text(
                    text = subParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TimeControlBadgeIcon(occurrence.timeControl)
            ResultBadgeIcon(occurrence.gameResult)

            if (totalOccurrences > 1) {
                IconButton(
                    onClick = onPreviousGame,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous game",
                        tint = CentichessColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "${occurrenceIndex + 1}/$totalOccurrences",
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.TextSecondary
                )
                IconButton(
                    onClick = onNextGame,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next game",
                        tint = CentichessColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FixerFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentCyan: Boolean = false,
    testTag: String
) {
    val activeBg = if (accentCyan) CentichessColors.SelectedBlue else CentichessColors.LightBtn
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (selected) activeBg else CentichessColors.TurnBg)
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
private fun MistakeGroupCard(
    mistake: OpeningMistakeGroup,
    avatarUrl: String?,
    isSelected: Boolean,
    isFixed: Boolean,
    onClick: () -> Unit,
    onPracticeClick: () -> Unit = {}
) {
    val moveLabel = if (mistake.playerColor == PieceColor.WHITE) {
        "${mistake.moveNumber}. ${mistake.playedSan}"
    } else {
        "${mistake.moveNumber}... ${mistake.playedSan}"
    }
    val primaryOcc = mistake.occurrences.firstOrNull()
    val opponentLabel = primaryOcc?.let { occ ->
        buildString {
            append(occ.opponent)
            if (occ.opponentRating > 0) append(" (${occ.opponentRating})")
            if (mistake.frequency > 1) append(" +${mistake.frequency - 1}")
        }
    }.orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) CentichessColors.TurnBg else CentichessColors.SidebarInnerBase)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) CentichessColors.AccentCyan else CentichessColors.BorderSubtle,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("fixer_mistake_card_${mistake.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (primaryOcc != null) {
                PlayerAvatarBadge(
                    name = primaryOcc.opponent,
                    platform = primaryOcc.platform,
                    avatarUrl = avatarUrl,
                    sizeDp = 34
                )
            } else {
                AsyncImage(
                    model = if (isFixed) Classification.PERFECT.assetUri else mistake.severity.classification.assetUri,
                    contentDescription = if (isFixed) "Fixed" else mistake.severity.label,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AsyncImage(
                        model = if (isFixed) Classification.PERFECT.assetUri else mistake.severity.classification.assetUri,
                        contentDescription = if (isFixed) "Fixed" else mistake.severity.label,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = moveLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isFixed) CentichessColors.WinGreen else mistake.severity.color
                    )
                    Text(
                        text = if (isFixed) "→ ${mistake.bestMoveSan}" else "· ${mistake.openingName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CentichessColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (opponentLabel.isNotBlank()) "vs $opponentLabel" else if (mistake.playerColor == PieceColor.WHITE) "As White" else "As Black",
                    style = MaterialTheme.typography.bodySmall,
                    color = CentichessColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onPracticeClick,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("fixer_card_practice_${mistake.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.FitnessCenter,
                    contentDescription = "Practice Line",
                    tint = CentichessColors.AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (primaryOcc != null) {
                TimeControlBadgeIcon(primaryOcc.timeControl)
                ResultBadgeIcon(primaryOcc.gameResult)
            }
            if (mistake.frequency > 1) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CentichessColors.AccentCyan.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${mistake.frequency}×",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.AccentCyan
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(mistake.severity.color.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = OpeningFixerAnalyzer.formatLossPawns(mistake.evalLossCp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = mistake.severity.color
                )
            }
        }
    }
}

@Composable
private fun TimeControlBadgeIcon(timeControl: TimeControlFilter) {
    val timeIcon = when (timeControl) {
        TimeControlFilter.BULLET -> Icons.Filled.RocketLaunch
        TimeControlFilter.BLITZ -> Icons.Filled.Bolt
        TimeControlFilter.RAPID -> Icons.Filled.Timer
        else -> Icons.Filled.Schedule
    }
    val timeColor = when (timeControl) {
        TimeControlFilter.BULLET -> CentichessColors.BulletColor
        TimeControlFilter.BLITZ -> CentichessColors.BlitzColor
        TimeControlFilter.RAPID -> CentichessColors.RapidColor
        else -> CentichessColors.TextSecondary
    }
    Icon(
        imageVector = timeIcon,
        contentDescription = timeControl.label,
        tint = timeColor,
        modifier = Modifier.size(18.dp)
    )
}

@Composable
private fun ResultBadgeIcon(result: String) {
    val resultColor = when (result) {
        "win" -> CentichessColors.WinGreen
        "loss" -> CentichessColors.LossRed
        else -> CentichessColors.DrawGray
    }
    val resultIcon = when (result) {
        "win" -> Icons.Filled.AddBox
        "loss" -> Icons.Filled.Cancel
        else -> Icons.Filled.IndeterminateCheckBox
    }
    Icon(
        imageVector = resultIcon,
        contentDescription = result,
        tint = resultColor,
        modifier = Modifier.size(20.dp)
    )
}

@Composable
fun PracticeModeView(
    practice: OpeningPracticeState,
    mistake: OpeningMistakeGroup,
    onExitPractice: () -> Unit,
    onToggleStartMode: () -> Unit,
    onRetryLine: () -> Unit,
    onNextLine: () -> Unit,
    onStartSparring: () -> Unit,
    onHintClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("fixer_practice_view"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Practice Mode Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onExitPractice,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("practice_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Exit Practice Mode",
                        tint = CentichessColors.TextPrimary
                    )
                }
                Column {
                    Text(
                        text = "Practice Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.TextPrimary
                    )
                    Text(
                        text = "Line ${practice.lineIndex + 1} of ${practice.totalLines}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.AccentCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Streak and Drill Launch Mode toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CentichessColors.SelectedBlue)
                        .border(1.dp, CentichessColors.AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("practice_streak_badge")
                ) {
                    Text(
                        text = "🔥 ${practice.streak}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                OutlinedButton(
                    onClick = onToggleStartMode,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("practice_toggle_mode_button")
                ) {
                    Text(
                        text = if (practice.startFromBeginning) "Move 1" else "Critical",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.AccentCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. Line Details Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CentichessColors.SidebarInnerBase)
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
                .padding(10.dp)
                .testTag("practice_opening_info"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AsyncImage(
                        model = mistake.severity.classification.assetUri,
                        contentDescription = mistake.severity.label,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = mistake.openingName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(CentichessColors.TurnBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (practice.playerColor == PieceColor.WHITE) "You play White" else "You play Black",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.TextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "Target Fix: ${mistake.moveNumber}${if (practice.playerColor == PieceColor.WHITE) "." else "..."} ${mistake.bestMoveSan} (Avoided blunder: ${mistake.playedSan})",
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.AccentCyan
            )
        }

        // 3. Move History Strip
        MoveHistoryStrip(
            targetMoves = practice.targetMovesSan,
            playedMoves = practice.playedMovesSan,
            criticalPly = practice.criticalPlyIndex,
            isSparring = practice.isSparring,
            modifier = Modifier.fillMaxWidth()
        )

        // 4. Stockfish Engine Live Feedback Card
        PracticeFeedbackCard(
            practice = practice,
            blunderSan = mistake.playedSan,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.weight(1f))

        // 5. Action Controls Row
        PracticeActionButtons(
            practice = practice,
            onRetryLine = onRetryLine,
            onHintClick = onHintClick,
            onStartSparring = onStartSparring,
            onNextLine = onNextLine,
            onExitPractice = onExitPractice,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MoveHistoryStrip(
    targetMoves: List<String>,
    playedMoves: List<String>,
    criticalPly: Int,
    isSparring: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val displayMoves = if (isSparring) playedMoves else targetMoves

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.TurnBg)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("practice_move_history"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = if (isSparring) "Sparring Moves" else "Line Sequence",
            style = MaterialTheme.typography.labelSmall,
            color = CentichessColors.TextSecondary,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            displayMoves.forEachIndexed { ply, san ->
                val moveNum = (ply / 2) + 1
                val isWhite = (ply % 2) == 0
                val isPlayed = ply < playedMoves.size
                val isCurrent = ply == playedMoves.size
                val isCritical = ply == criticalPly

                val bg = when {
                    isCurrent -> CentichessColors.LightBtn
                    isPlayed -> CentichessColors.SidebarInnerBase
                    else -> Color.Transparent
                }

                val textColor = when {
                    isCurrent -> Color.White
                    isPlayed -> CentichessColors.TextPrimary
                    else -> CentichessColors.TextSecondary.copy(alpha = 0.5f)
                }

                val borderModifier = if (isCritical) {
                    Modifier.border(1.dp, CentichessColors.AccentCyan, RoundedCornerShape(4.dp))
                } else Modifier

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .then(borderModifier)
                        .background(bg)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isWhite) "$moveNum. $san" else "$san",
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor,
                        fontWeight = if (isCurrent || isCritical) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticeFeedbackCard(
    practice: OpeningPracticeState,
    blunderSan: String = "",
    modifier: Modifier = Modifier
) {
    val borderColor = when (practice.status) {
        PracticeStatus.LINE_MASTERED -> CentichessColors.WinGreen
        PracticeStatus.WRONG_MOVE,
        PracticeStatus.ORIGINAL_MISTAKE -> CentichessColors.LossRed
        PracticeStatus.SPARRING -> CentichessColors.AccentCyan
        PracticeStatus.OPPONENT_THINKING -> CentichessColors.SelectedBlue
        PracticeStatus.SESSION_COMPLETE -> CentichessColors.WinGreen
        PracticeStatus.READY_TO_MOVE -> CentichessColors.BorderSubtle
    }

    val bannerBg = when (practice.status) {
        PracticeStatus.LINE_MASTERED -> CentichessColors.WinGreen.copy(alpha = 0.16f)
        PracticeStatus.WRONG_MOVE,
        PracticeStatus.ORIGINAL_MISTAKE -> CentichessColors.LossRed.copy(alpha = 0.16f)
        PracticeStatus.SPARRING -> CentichessColors.AccentCyan.copy(alpha = 0.14f)
        PracticeStatus.OPPONENT_THINKING -> CentichessColors.SelectedBlue.copy(alpha = 0.14f)
        PracticeStatus.SESSION_COMPLETE -> CentichessColors.WinGreen.copy(alpha = 0.16f)
        PracticeStatus.READY_TO_MOVE -> CentichessColors.SidebarInnerBase
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bannerBg)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(12.dp)
            .testTag("practice_feedback_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Stockfish Live Evaluation & Move Badge Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Eval Pill
                val evalText = formatPracticeEvalCp(practice.evalScoreCp)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CentichessColors.TurnBg)
                        .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Eval: $evalText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (practice.evalScoreCp >= 0) CentichessColors.WinGreen else CentichessColors.LossRed
                    )
                }

                Text(
                    text = "Stockfish Engine",
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.TextSecondary
                )
            }

            if (practice.isOpponentThinking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = CentichessColors.AccentCyan
                    )
                    Text(
                        text = "Thinking...",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.AccentCyan
                    )
                }
            } else if (practice.feedbackClassification != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CentichessColors.TurnBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    AsyncImage(
                        model = practice.feedbackClassification.assetUri,
                        contentDescription = practice.feedbackClassification.name,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = practice.feedbackClassification.name.lowercase().replaceFirstChar { it.uppercaseChar() },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CentichessColors.TextPrimary
                    )
                }
            }
        }

        // Coach Feedback Message
        val message = when (practice.status) {
            PracticeStatus.OPPONENT_THINKING -> "Opponent is making their response move..."
            PracticeStatus.READY_TO_MOVE -> {
                if (practice.playedMovesSan.size == practice.criticalPlyIndex) {
                    "⚠️ Critical Moment! You played $blunderSan in your games. Play the corrected move on the board!"
                } else {
                    "Your turn: Play the target move on the board."
                }
            }
            PracticeStatus.WRONG_MOVE -> {
                if (practice.feedbackMessage.isNotBlank()) practice.feedbackMessage
                else "❌ That's not the target move. Try again or ask for a hint!"
            }
            PracticeStatus.ORIGINAL_MISTAKE -> {
                "⚠️ You repeated the original mistake ($blunderSan)! Play the recommended fix instead."
            }
            PracticeStatus.LINE_MASTERED -> {
                "🎉 Line Mastered! Great job playing through the correct sequence."
            }
            PracticeStatus.SPARRING -> {
                "⚔️ Sparring Mode: Playing freely against Stockfish from this position."
            }
            PracticeStatus.SESSION_COMPLETE -> {
                "🏆 Session Complete! You practiced all ${practice.totalLines} lines in this session."
            }
        }

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = CentichessColors.TextPrimary,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun formatPracticeEvalCp(evalCp: Int): String {
    val pawns = evalCp / 100.0
    return if (pawns > 0) String.format(java.util.Locale.US, "+%.2f", pawns)
    else String.format(java.util.Locale.US, "%.2f", pawns)
}

@Composable
private fun PracticeActionButtons(
    practice: OpeningPracticeState,
    onRetryLine: () -> Unit,
    onHintClick: () -> Unit,
    onStartSparring: () -> Unit,
    onNextLine: () -> Unit,
    onExitPractice: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.testTag("practice_action_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (practice.status) {
            PracticeStatus.WRONG_MOVE,
            PracticeStatus.ORIGINAL_MISTAKE -> {
                OutlinedButton(
                    onClick = onRetryLine,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_retry_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onHintClick,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_hint_button")
                ) {
                    Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hint", fontWeight = FontWeight.Bold)
                }
            }

            PracticeStatus.LINE_MASTERED -> {
                OutlinedButton(
                    onClick = onStartSparring,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_sparring_button")
                ) {
                    Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Spar vs Engine", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onNextLine,
                    colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.WinGreen),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_next_button")
                ) {
                    Text(if (practice.lineIndex + 1 < practice.totalLines) "Next Line" else "Finish", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            PracticeStatus.SPARRING -> {
                OutlinedButton(
                    onClick = onRetryLine,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_reset_sparring_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset Line", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onNextLine,
                    colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_next_button")
                ) {
                    Text(if (practice.lineIndex + 1 < practice.totalLines) "Next Line" else "Finish", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            PracticeStatus.SESSION_COMPLETE -> {
                OutlinedButton(
                    onClick = onRetryLine,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_restart_session_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restart Session", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onExitPractice,
                    colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_finish_button")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }

            else -> { // READY_TO_MOVE or OPPONENT_THINKING
                OutlinedButton(
                    onClick = onHintClick,
                    enabled = !practice.isOpponentThinking,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_hint_button")
                ) {
                    Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hint", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onRetryLine,
                    enabled = !practice.isOpponentThinking,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("practice_restart_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restart", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
