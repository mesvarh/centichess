package com.mtk.centichess.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.IndeterminateCheckBox
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.mtk.centichess.R
import com.mtk.centichess.data.GameFilterState
import com.mtk.centichess.data.GameListItem
import com.mtk.centichess.data.Platform
import com.mtk.centichess.data.RatingFilter
import com.mtk.centichess.data.ResultFilter
import com.mtk.centichess.data.TimeControlFilter
import com.mtk.centichess.ui.GamesTabUiState
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun GamesTab(
    state: GamesTabUiState,
    onSelectPlatform: (Platform) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onApplyFilters: (GameFilterState) -> Unit,
    onPgnTextChange: (String) -> Unit,
    onLoadPgn: (String, String) -> Unit,
    onSelectGame: (GameListItem) -> Unit,
    onLoadMore: () -> Unit,
    onCopyPgn: (GameListItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFilterDialog by remember { mutableStateOf(false) }

    val pgnFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!content.isNullOrBlank()) {
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "game.pgn"
                    onPgnTextChange(content)
                    onLoadPgn(content, fileName)
                }
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("games_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Platform Selector (Chess.com / Lichess / PGN)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(CentichessColors.TurnBg)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Platform.entries.forEach { platform ->
                val selected = state.platform == platform
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) CentichessColors.LightBtn else Color.Transparent)
                        .clickable { onSelectPlatform(platform) }
                        .testTag("platform_tab_${platform.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = platform.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else CentichessColors.TextSecondary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // 2. Search Bar or PGN Input
        if (state.platform == Platform.PGN) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CentichessColors.SidebarInnerBase)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.paste_pgn_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CentichessColors.TextPrimary
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                            if (!clipText.isNullOrBlank()) {
                                onPgnTextChange(clipText)
                            }
                        },
                        modifier = Modifier.testTag("paste_clipboard_pgn_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = CentichessColors.AccentCyan
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Paste", color = CentichessColors.AccentCyan)
                    }
                }
                OutlinedTextField(
                    value = state.pgnInputText,
                    onValueChange = onPgnTextChange,
                    placeholder = { Text(stringResource(R.string.paste_pgn_hint)) },
                    minLines = 3,
                    maxLines = 6,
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
                        .testTag("pgn_input_field")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onLoadPgn(state.pgnInputText, "") },
                        enabled = state.pgnInputText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("load_pgn_button")
                    ) {
                        Text(stringResource(R.string.load_pgn_button))
                    }
                    OutlinedButton(
                        onClick = { pgnFileLauncher.launch(arrayOf("application/x-chess-pgn", "text/plain", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("upload_pgn_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.choose_pgn_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (state.selectedPgnFileName.isNotBlank()) {
                    Text(
                        text = state.selectedPgnFileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = CentichessColors.TextSecondary
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.search_username_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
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
                        .testTag("username_search_field")
                )

                IconButton(
                    onClick = onSearchSubmit,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CentichessColors.LightBtn)
                        .testTag("username_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { showFilterDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CentichessColors.TurnBg)
                        .testTag("games_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.FilterList,
                        contentDescription = stringResource(R.string.cd_filter),
                        tint = CentichessColors.TextPrimary
                    )
                }
            }
        }

        // 3. Games List / Loading / Error
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = CentichessColors.EngineProgress)
                        Text(
                            text = "Loading ${state.platform.label} games...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CentichessColors.TextSecondary
                        )
                    }
                }
                state.errorMessage != null && state.filteredGames.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CentichessColors.SidebarInnerBase)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CentichessColors.TextSecondary
                        )
                    }
                }
                state.filteredGames.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CentichessColors.SidebarInnerBase)
                            .padding(16.dp)
                    ) {
                        Text(
                            text = if (state.platform == Platform.PGN) {
                                "Paste a PGN above or upload a .pgn file to begin analysis."
                            } else {
                                "Search a ${state.platform.label} username above to load recent games."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = CentichessColors.TextSecondary
                        )
                    }
                }
                else -> {
                    val visibleGames = state.filteredGames.take(state.visibleCount)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("games_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = visibleGames,
                            key = { index, it -> "${index}_${it.platform.id}_${it.gameId}_${it.endTimeSeconds}" }
                        ) { _, game ->
                            GameListCard(
                                game = game,
                                avatarUrl = if (game.isWhite) state.avatarMap[game.black] else state.avatarMap[game.white],
                                onClick = { onSelectGame(game) },
                                onCopyPgn = { onCopyPgn(game) }
                            )
                        }

                        if (state.platform == Platform.CHESSCOM) {
                            item {
                                if (visibleGames.size < state.filteredGames.size) {
                                    Button(
                                        onClick = onLoadMore,
                                        colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.TurnBg),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("load_more_games_button")
                                    ) {
                                        Text("Load More Games (${visibleGames.size}/${state.filteredGames.size})")
                                    }
                                } else {
                                    Text(
                                        text = "All ${state.filteredGames.size} games loaded",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CentichessColors.TextSecondary,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        } else if (state.platform == Platform.LICHESS && state.canLoadMoreLichess) {
                            item {
                                Button(
                                    onClick = onLoadMore,
                                    enabled = !state.isLoadingMore,
                                    colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.TurnBg),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("load_more_games_button")
                                ) {
                                    if (state.isLoadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Load More Games")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterDialog) {
        GameFilterDialog(
            initialFilters = state.filters,
            onApply = { updated ->
                onApplyFilters(updated)
                showFilterDialog = false
            },
            onReset = {
                onApplyFilters(GameFilterState())
                showFilterDialog = false
            },
            onDismiss = { showFilterDialog = false }
        )
    }
}

@Composable
private fun GameListCard(
    game: GameListItem,
    avatarUrl: String?,
    onClick: () -> Unit,
    onCopyPgn: () -> Unit
) {
    val opponentName = if (game.isWhite) game.black else game.white
    val opponentRating = if (game.isWhite) game.blackRating else game.whiteRating
    val displayAccuracy = if (game.accuracy != "-") "${game.accuracy}%" else "--"

    val resultColor = when (game.result) {
        "win" -> CentichessColors.WinGreen
        "loss" -> CentichessColors.LossRed
        else -> CentichessColors.DrawGray
    }
    val resultIcon = when (game.result) {
        "win" -> Icons.Filled.AddBox
        "loss" -> Icons.Filled.Cancel
        else -> Icons.Filled.IndeterminateCheckBox
    }
    val timeIcon = when (game.timeControl) {
        TimeControlFilter.BULLET -> Icons.Filled.RocketLaunch
        TimeControlFilter.BLITZ -> Icons.Filled.Bolt
        TimeControlFilter.RAPID -> Icons.Filled.Timer
        else -> Icons.Filled.Schedule
    }
    val timeColor = when (game.timeControl) {
        TimeControlFilter.BULLET -> CentichessColors.BulletColor
        TimeControlFilter.BLITZ -> CentichessColors.BlitzColor
        TimeControlFilter.RAPID -> CentichessColors.RapidColor
        else -> CentichessColors.TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("game_item_${game.gameId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (game.platform == Platform.LICHESS) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CentichessColors.TurnBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = opponentName.take(1).uppercase(),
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(CentichessColors.TurnBg)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = opponentName,
                    style = MaterialTheme.typography.titleSmall,
                    color = CentichessColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (opponentRating > 0) {
                    Text(
                        text = opponentRating.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CentichessColors.TextSecondary
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = displayAccuracy,
                style = MaterialTheme.typography.labelLarge,
                color = CentichessColors.TextSecondary
            )
            Icon(
                imageVector = timeIcon,
                contentDescription = game.timeControl.label,
                tint = timeColor,
                modifier = Modifier.size(20.dp)
            )
            Icon(
                imageVector = resultIcon,
                contentDescription = game.result,
                tint = resultColor,
                modifier = Modifier.size(22.dp)
            )
            IconButton(
                onClick = onCopyPgn,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("copy_pgn_${game.gameId}")
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = stringResource(R.string.copy_pgn),
                    tint = CentichessColors.AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GameFilterDialog(
    initialFilters: GameFilterState,
    onApply: (GameFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var result by remember { mutableStateOf(initialFilters.result) }
    var timeControl by remember { mutableStateOf(initialFilters.timeControl) }
    var rated by remember { mutableStateOf(initialFilters.rated) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CentichessColors.SidebarBase
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Filter Games", style = MaterialTheme.typography.titleMedium, color = CentichessColors.TextPrimary)

                FilterGroup("Result", ResultFilter.entries.map { it to it.label }, result) { result = it }
                FilterGroup(
                    "Time Control",
                    listOf(
                        TimeControlFilter.ALL,
                        TimeControlFilter.BULLET,
                        TimeControlFilter.BLITZ,
                        TimeControlFilter.RAPID
                    ).map { it to it.label },
                    timeControl
                ) { timeControl = it }
                FilterGroup("Game Type", RatingFilter.entries.map { it to it.label }, rated) { rated = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onReset) {
                        Text("Reset", color = CentichessColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onApply(GameFilterState(result, timeControl, rated)) },
                        colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn)
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> FilterGroup(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = CentichessColors.StatsLabel)
        options.forEach { (value, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(value) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = value == selected,
                    onClick = { onSelect(value) }
                )
                Text(label, style = MaterialTheme.typography.bodyMedium, color = CentichessColors.TextPrimary)
            }
        }
    }
}
