package com.v2ray.ang.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R

internal val JuniperConnected = Color(0xFF9FF0BE)
internal val JuniperRow = Color(0xFF132B21)
internal val JuniperColors = darkColorScheme(
    primary = Color(0xFFEDD18D),
    onPrimary = Color(0xFF14251D),
    background = Color(0xFF0B2018),
    onBackground = Color(0xFFFAF1DB),
    surface = Color(0xFF0B2018),
    onSurface = Color(0xFFFAF1DB),
    surfaceVariant = Color(0xFF234638),
    surfaceContainer = Color(0xFF162F25),
    surfaceContainerHigh = Color(0xFF1E3A2E),
    surfaceContainerHighest = Color(0xFF234638),
    onSurfaceVariant = Color(0xFFC7D6BF),
    outline = Color(0xFF73927A),
    outlineVariant = Color(0xFF55705D)
)

@Composable
internal fun JuniperPowerButton(
    running: Boolean,
    diameter: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wave = if (running) {
        rememberInfiniteTransition(label = "VPN halo").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
            label = "VPN halo progress"
        )
    } else null

    Box(
        modifier = modifier.size(diameter + 42.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = diameter.toPx() / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF325742), Color.Transparent),
                    radius = radius + 21.dp.toPx()
                )
            )
            drawCircle(Color(0x33D6B977), radius + 6.dp.toPx(), style = Stroke(1.dp.toPx()))
            if (wave != null) {
                val progress = wave.value
                drawCircle(
                    brush = Brush.radialGradient(
                        0.73f to Color.Transparent,
                        0.82f to Color(0x6063E29D),
                        1f to Color.Transparent,
                        radius = radius + 20.dp.toPx()
                    )
                )
                drawCircle(
                    color = JuniperConnected.copy(alpha = 0.60f * (1f - progress)),
                    radius = radius + (9f + progress * 11f).dp.toPx(),
                    style = Stroke(1.dp.toPx())
                )
            }
        }
        Column(
            modifier = Modifier
                .size(diameter)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF315744), Color(0xFF11281F))))
                .border(1.dp, Color(0xFFD6B977), CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_zaizy_power),
                contentDescription = null,
                modifier = Modifier.size(35.dp),
                tint = JuniperColors.primary
            )
            Text(
                text = stringResource(if (running) R.string.zaizy_disconnect else R.string.zaizy_connect),
                color = JuniperColors.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
