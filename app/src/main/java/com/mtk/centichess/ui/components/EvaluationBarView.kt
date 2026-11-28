package com.mtk.centichess.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mtk.centichess.classification.EvaluationMath
import com.mtk.centichess.ui.EvalBarUiState
import com.mtk.centichess.ui.theme.CentichessColors
import kotlin.math.abs

@Composable
fun EvaluationBarView(
    state: EvalBarUiState,
    flipped: Boolean,
    modifier: Modifier = Modifier
) {
    val isMate = state.evalType == "mate"
    val isWhiteWinning = state.evalScore >= 0 && !state.mateForBlack

    val whitePercent = if (isMate) {
        if (isWhiteWinning) 100f else 0f
    } else {
        EvaluationMath.scoreToPercentage(state.evalScore).toFloat()
    }

    val evalText = if (isMate) {
        "M${abs(state.evalScore)}"
    } else {
        val absScore = abs(state.evalScore)
        if (absScore > 999) {
            String.format("%.0f", absScore / 100.0)
        } else {
            String.format("%.1f", absScore / 100.0)
        }
    }

    // Percentage of white bar from bottom (if not flipped) or top (if flipped)
    val animatedWhiteFraction by animateFloatAsState(
        targetValue = (whitePercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "evalBarFraction"
    )

    Box(
        modifier = modifier
            .width(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(CentichessColors.EvalBarBlack)
            .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(6.dp))
            .semantics {
                contentDescription = "Evaluation ${if (isWhiteWinning) "White" else "Black"} $evalText"
            }
            .testTag("evaluation_bar")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(animatedWhiteFraction)
                .align(if (flipped) Alignment.TopCenter else Alignment.BottomCenter)
                .background(CentichessColors.EvalBarWhite)
        )

        val textAlign = when {
            isWhiteWinning && !flipped -> Alignment.BottomCenter
            isWhiteWinning && flipped -> Alignment.TopCenter
            !isWhiteWinning && !flipped -> Alignment.TopCenter
            else -> Alignment.BottomCenter
        }
        val textColor = if (isWhiteWinning) Color(0xFF070707) else Color.White

        Text(
            text = evalText,
            color = textColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier
                .align(textAlign)
                .padding(vertical = 4.dp)
        )
    }
}
