package com.mtk.centichess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mtk.centichess.R
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun ControlsBar(
    onRestart: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipToEnd: () -> Unit,
    onFlipBoard: () -> Unit,
    onShareFen: () -> Unit,
    onCopyPgn: () -> Unit,
    onSharePgn: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("controls_bar"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val btnColors = IconButtonDefaults.iconButtonColors(
            containerColor = CentichessColors.TurnBg,
            contentColor = CentichessColors.TextPrimary
        )

        IconButton(
            onClick = onRestart,
            colors = btnColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("restart_button")
        ) {
            Icon(
                imageVector = Icons.Filled.FastRewind,
                contentDescription = stringResource(R.string.cd_restart)
            )
        }

        IconButton(
            onClick = onPrevious,
            colors = btnColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("previous_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.cd_backward)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                colors = btnColors,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("quick_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = stringResource(R.string.cd_quick_menu)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = CentichessColors.SidebarBase
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.flip_board), color = MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = CentichessColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onFlipBoard()
                    },
                    modifier = Modifier.testTag("menu_flip_board")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.share_fen), color = MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null, tint = CentichessColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onShareFen()
                    },
                    modifier = Modifier.testTag("menu_share_fen")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_pgn), color = MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = CentichessColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onCopyPgn()
                    },
                    modifier = Modifier.testTag("menu_copy_pgn")
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.export_pgn), color = MaterialTheme.colorScheme.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null, tint = CentichessColors.TextPrimary) },
                    onClick = {
                        menuExpanded = false
                        onSharePgn()
                    },
                    modifier = Modifier.testTag("menu_export_pgn")
                )
            }
        }

        IconButton(
            onClick = onNext,
            colors = btnColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("next_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_forward)
            )
        }

        IconButton(
            onClick = onSkipToEnd,
            colors = btnColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("skip_end_button")
        ) {
            Icon(
                imageVector = Icons.Filled.FastForward,
                contentDescription = stringResource(R.string.cd_skip_to_end)
            )
        }
    }
}
