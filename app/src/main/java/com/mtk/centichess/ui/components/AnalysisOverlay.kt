package com.mtk.centichess.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mtk.centichess.R
import com.mtk.centichess.ui.theme.CentichessColors

@Composable
fun AnalysisOverlay(
    progressPercent: Int,
    funFact: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 250),
        label = "analysisProgress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CentichessColors.AnalysisOverlayBg)
            .padding(24.dp)
            .testTag("analysis_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CentichessColors.SidebarBase)
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(12.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.analyzing_game_title),
                style = MaterialTheme.typography.titleLarge,
                color = CentichessColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = stringResource(R.string.analyzing_game_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = CentichessColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = CentichessColors.EngineProgress,
                trackColor = CentichessColors.BgSecondary
            )

            Text(
                text = "$progressPercent% complete",
                style = MaterialTheme.typography.labelLarge,
                color = CentichessColors.TextPrimary
            )

            Spacer(modifier = Modifier.height(4.dp))

            AnimatedContent(
                targetState = funFact,
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
                label = "funFactAnim"
            ) { fact ->
                Text(
                    text = fact,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFDDDDDD),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_analysis_button")
            ) {
                Text("Cancel", color = CentichessColors.TextSecondary)
            }
        }
    }
}
