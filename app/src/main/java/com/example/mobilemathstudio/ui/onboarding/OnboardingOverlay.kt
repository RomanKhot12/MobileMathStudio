package com.example.mobilemathstudio.ui.onboarding

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mobilemathstudio.R
import com.example.mobilemathstudio.settings.DesignStyle
import com.example.mobilemathstudio.ui.theme.LocalAccentColor
import com.example.mobilemathstudio.ui.theme.LocalAnimationsEnabled
import com.example.mobilemathstudio.ui.theme.LocalDesignStyle
import com.example.mobilemathstudio.ui.theme.LocalIsDarkTheme
import com.example.mobilemathstudio.ui.theme.PixelMotion
import com.example.mobilemathstudio.ui.theme.WinLightSurface
import com.example.mobilemathstudio.ui.theme.WinLightTextMuted
import com.example.mobilemathstudio.ui.theme.WinLightTextPrimary
import com.example.mobilemathstudio.ui.theme.WinLightTextSecondary
import com.example.mobilemathstudio.ui.theme.WinTextMuted
import com.example.mobilemathstudio.ui.theme.WinTextPrimary
import com.example.mobilemathstudio.ui.theme.WinTextSecondary

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingOverlay(
    onFinished: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    val accent = LocalAccentColor.current
    val dark = LocalIsDarkTheme.current
    val pixel = LocalDesignStyle.current == DesignStyle.GooglePixel
    val scheme = MaterialTheme.colorScheme
    val animations = LocalAnimationsEnabled.current
    val titles = listOf(
        R.string.onboard_step1_title,
        R.string.onboard_step2_title,
        R.string.onboard_step3_title,
        R.string.onboard_step4_title,
    )
    val bodies = listOf(
        R.string.onboard_step1_body,
        R.string.onboard_step2_body,
        R.string.onboard_step3_body,
        R.string.onboard_step4_body,
    )

    val cardBg = when {
        pixel -> scheme.surfaceContainerHigh
        dark -> Color(0xF01C1C1E)
        else -> WinLightSurface.copy(alpha = 0.98f)
    }
    val titleColor = if (pixel) scheme.onSurface else if (dark) WinTextPrimary else WinLightTextPrimary
    val bodyColor = if (pixel) scheme.onSurfaceVariant else if (dark) WinTextSecondary else WinLightTextSecondary
    val stepColor = if (pixel) scheme.onSurfaceVariant else if (dark) WinTextMuted else WinLightTextMuted

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
    ) {
        TextButton(
            onClick = onFinished,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.onboard_skip),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(20.dp)
                .fillMaxWidth()
                .background(
                    cardBg,
                    RoundedCornerShape(if (pixel) 28.dp else 16.dp),
                )
                .padding(if (pixel) 24.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(titles[step]),
                color = titleColor,
                style = if (pixel) {
                    MaterialTheme.typography.headlineSmallEmphasized
                } else {
                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp)
                },
            )
            Text(
                text = stringResource(bodies[step]),
                color = bodyColor,
                style = if (pixel) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                fontSize = 15.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pixel) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        titles.indices.forEach { i ->
                            val w by animateDpAsState(
                                targetValue = if (i == step) 22.dp else 8.dp,
                                animationSpec = PixelMotion.spatial(animations),
                                label = "onboard-dot",
                            )
                            Box(
                                modifier = Modifier
                                    .width(w)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(if (i == step) scheme.primary else scheme.outlineVariant),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${step + 1}/${titles.size}",
                        color = stepColor,
                    )
                }
                Button(
                    onClick = {
                        if (step >= titles.lastIndex) onFinished()
                        else step++
                    },
                    shape = if (pixel) CircleShape else ButtonDefaults.shape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pixel) scheme.primary else accent,
                        contentColor = if (pixel) scheme.onPrimary else Color.White,
                    ),
                ) {
                    Text(
                        text = stringResource(
                            if (step >= titles.lastIndex) R.string.onboard_done else R.string.onboard_next,
                        ),
                    )
                }
            }
        }
    }
}
