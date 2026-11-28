package com.mtk.centichess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mtk.centichess.R
import com.mtk.centichess.data.PlayerInfo
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun PlayerNameplate(
    player: PlayerInfo,
    isWhitePlayer: Boolean,
    clockTime: String,
    isLowTime: Boolean,
    isActiveClock: Boolean,
    modifier: Modifier = Modifier
) {
    val placeholderAsset = if (isWhitePlayer) {
        "file:///android_asset/placeholders/white_400.png"
    } else {
        "file:///android_asset/placeholders/black_400.png"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(if (isWhitePlayer) "white_nameplate" else "black_nameplate"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = player.avatarUrl ?: placeholderAsset,
                contentDescription = stringResource(R.string.cd_player_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(CentichessColors.TurnBg)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = player.name,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (isWhitePlayer) Color.White else Color(0xFF1A1A1A))
                    .border(1.dp, Color(0x55FFFFFF), CircleShape)
            )
            if (player.elo.isNotBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "(${player.elo})",
                    color = CentichessColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        val clockBg = when {
            isLowTime -> CentichessColors.LowTimeRed.copy(alpha = 0.25f)
            isActiveClock -> CentichessColors.TurnBg
            else -> CentichessColors.BgSecondary
        }
        val clockBorder = when {
            isLowTime -> CentichessColors.LowTimeRed
            isActiveClock -> CentichessColors.AccentCyan
            else -> CentichessColors.BorderSubtle
        }
        val clockTextColor = if (isLowTime) Color(0xFFFF8888) else CentichessColors.TextPrimary

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(clockBg)
                .border(1.dp, clockBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag(if (isWhitePlayer) "white_clock" else "black_clock"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = clockTime,
                color = clockTextColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
