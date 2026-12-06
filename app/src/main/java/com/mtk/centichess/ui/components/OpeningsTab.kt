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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mtk.centichess.R
import com.mtk.centichess.chess.PieceColor
import com.mtk.centichess.openings.OpeningBookGroup
import com.mtk.centichess.openings.OpeningVariation
import com.mtk.centichess.openings.OpeningsTabUiState
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun OpeningsTab(
    state: OpeningsTabUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onLoadVariation: (OpeningVariation) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedGroupId by remember { mutableStateOf<String?>(state.groups.firstOrNull()?.id) }
    val categories = listOf("All", "1.e4 Open", "1.e4 Semi-Open", "1.d4 Closed", "Flank")
    val filtered = state.filteredGroups

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("openings_tab"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Header Card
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
                .testTag("openings_header_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.School,
                    contentDescription = null,
                    tint = CentichessColors.AccentCyan,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Opening Library & Variations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CentichessColors.TextPrimary
                )
            }
            Text(
                text = "Explore master-vetted opening systems and master several line variations (Main Lines, Gambits, and Positional Systems) with interactive board loading.",
                style = MaterialTheme.typography.bodySmall,
                color = CentichessColors.TextSecondary
            )
        }

        // 2. Search Field
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search openings, ECO codes, or moves...", maxLines = 1) },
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
                .testTag("openings_search_field")
        )

        // 3. Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val selected = state.selectedCategory == cat
                OpeningCategoryChip(
                    label = cat,
                    selected = selected,
                    onClick = { onSelectCategory(cat) },
                    testTag = "openings_cat_${cat.lowercase().replace('.', '_').replace(' ', '_')}"
                )
            }
        }

        // 4. Openings List with Variations
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("openings_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item(key = "empty_openings") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CentichessColors.SidebarInnerBase)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No openings found matching \"${state.searchQuery}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = CentichessColors.TextSecondary
                        )
                    }
                }
            } else {
                items(
                    items = filtered,
                    key = { it.id }
                ) { group ->
                    val isExpanded = expandedGroupId == group.id
                    OpeningGroupCard(
                        group = group,
                        isExpanded = isExpanded,
                        onToggleExpand = { expandedGroupId = if (isExpanded) null else group.id },
                        onLoadVariation = onLoadVariation
                    )
                }
            }
        }
    }
}

@Composable
private fun OpeningCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val activeBg = CentichessColors.LightBtn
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
private fun OpeningGroupCard(
    group: OpeningBookGroup,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onLoadVariation: (OpeningVariation) -> Unit
) {
    val isWhite = group.side == PieceColor.WHITE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CentichessColors.SidebarInnerBase)
            .border(
                width = if (isExpanded) 1.5.dp else 1.dp,
                color = if (isExpanded) CentichessColors.AccentCyan.copy(alpha = 0.7f) else CentichessColors.BorderSubtle,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onToggleExpand)
            .padding(12.dp)
            .testTag("opening_group_${group.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (isWhite) Color(0xFFEAEAEA) else Color(0xFF1F1F1F))
                        .border(1.dp, CentichessColors.StatsDivider, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = group.eco,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CentichessColors.AccentCyan
                        )
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CentichessColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${group.category} · ${group.variations.size} Line Variations",
                        style = MaterialTheme.typography.labelSmall,
                        color = CentichessColors.TextSecondary
                    )
                }
            }

            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = CentichessColors.TextSecondary
                )
            }
        }

        Text(
            text = group.description,
            style = MaterialTheme.typography.bodySmall,
            color = CentichessColors.TextSecondary,
            maxLines = if (isExpanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis
        )

        // Expanded Variations List
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = CentichessColors.StatsDivider.copy(alpha = 0.4f))

                Text(
                    text = "Line Variations:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CentichessColors.TextPrimary
                )

                group.variations.forEach { variation ->
                    VariationItemCard(
                        variation = variation,
                        onLoadVariation = { onLoadVariation(variation) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VariationItemCard(
    variation: OpeningVariation,
    onLoadVariation: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.TurnBg)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("opening_variation_${variation.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = variation.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = CentichessColors.TextPrimary
                )
                Text(
                    text = "ECO: ${variation.eco}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CentichessColors.AccentCyan
                )
            }

            Button(
                onClick = onLoadVariation,
                colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("load_variation_${variation.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Load Line", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        Text(
            text = variation.description,
            style = MaterialTheme.typography.bodySmall,
            color = CentichessColors.TextSecondary
        )

        // Move sequence preview
        val movesPreview = variation.movesSan.joinToString(" ") { it }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(CentichessColors.SidebarInnerBase)
                .padding(8.dp)
        ) {
            Text(
                text = "Moves: $movesPreview",
                style = MaterialTheme.typography.labelSmall,
                color = CentichessColors.TextPrimary,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            text = "Key Idea: ${variation.keyIdea}",
            style = MaterialTheme.typography.labelSmall,
            color = CentichessColors.StatsLabel
        )
    }
}
