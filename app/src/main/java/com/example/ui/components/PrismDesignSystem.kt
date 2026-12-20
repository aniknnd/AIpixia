package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismBerry
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismGold
import com.example.ui.theme.PrismIndigo
import com.example.ui.theme.PrismOrchid
import com.example.ui.theme.PrismSky
import com.example.ui.theme.PrismTangerine
import com.example.ui.theme.PrismViolet

object PrismGradients {
    val sunsetCoral = Brush.linearGradient(listOf(PrismCoral, PrismTangerine))
    val velvetViolet = Brush.linearGradient(listOf(PrismViolet, PrismOrchid))
    val aquaPulse = Brush.linearGradient(listOf(PrismAqua, PrismSky))
    val solarGold = Brush.linearGradient(listOf(PrismGold, PrismTangerine))
    val berryRose = Brush.linearGradient(listOf(PrismBerry, PrismCoral))
    val electricSky = Brush.linearGradient(listOf(PrismSky, PrismIndigo))
    val prismSpectrum = Brush.linearGradient(listOf(PrismCoral, PrismViolet, PrismAqua))
    val violetIndigo = Brush.linearGradient(listOf(PrismIndigo, PrismViolet))
    val mintTeal = Brush.linearGradient(listOf(Color(0xFF00D9B5), Color(0xFF0EA5E9)))
}

/**
 * Ambient luminous radial aurora background giving every screen atmospheric depth
 * without ever reducing text or photo legibility.
 */
@Composable
fun PrismAuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val base = MaterialTheme.colorScheme.background
    val coralGlow = if (isDark) PrismCoral.copy(alpha = 0.20f) else PrismCoral.copy(alpha = 0.14f)
    val violetGlow = if (isDark) PrismViolet.copy(alpha = 0.22f) else PrismViolet.copy(alpha = 0.13f)
    val aquaGlow = if (isDark) PrismAqua.copy(alpha = 0.16f) else PrismAqua.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(base)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coralGlow, Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.06f),
                    radius = size.width * 0.85f
                ),
                center = Offset(size.width * 0.92f, size.height * 0.06f),
                radius = size.width * 0.85f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(violetGlow, Color.Transparent),
                    center = Offset(size.width * 0.08f, size.height * 0.28f),
                    radius = size.width * 0.9f
                ),
                center = Offset(size.width * 0.08f, size.height * 0.28f),
                radius = size.width * 0.9f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(aquaGlow, Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.88f),
                    radius = size.width * 0.85f
                ),
                center = Offset(size.width * 0.82f, size.height * 0.88f),
                radius = size.width * 0.85f
            )
        }
        content()
    }
}

/**
 * Translucent glass-like card surface with crisp luminous hairline border.
 */
@Composable
fun PrismGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderColors: List<Color>? = null,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val fill = containerColor ?: if (isDark) {
        Color(0xCC1B1633)
    } else {
        Color(0xE6FFFFFF)
    }
    val stroke = borderColors ?: if (isDark) {
        listOf(Color.White.copy(alpha = 0.20f), PrismViolet.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f))
    } else {
        listOf(Color.White, PrismViolet.copy(alpha = 0.18f), PrismCoral.copy(alpha = 0.12f))
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(1.dp, Brush.linearGradient(stroke), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}

/**
 * Signature editorial wordmark header with vibrant gradient dot accent.
 */
@Composable
fun PrismWordmark(
    title: String,
    accentBrush: Brush = PrismGradients.sunsetCoral,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = buildAnnotatedString {
                append(title)
                withStyle(SpanStyle(brush = accentBrush)) {
                    append(".")
                }
            },
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Crisp circular glass icon button preserving full 48.dp touch target.
 */
@Composable
fun PrismIconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    activeBrush: Brush? = null,
) {
    val isDark = LocalIsDarkTheme.current
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(shape)
                .then(
                    if (activeBrush != null) Modifier.background(activeBrush)
                    else Modifier
                        .background(if (isDark) Color(0x99231D3D) else Color(0xD9FFFFFF))
                        .border(
                            1.dp,
                            if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFDFD5F2),
                            shape
                        )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (activeBrush != null) Color.White else tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Vibrant gradient-filled action pill button with tactile minimum touch height.
 */
@Composable
fun PrismGradientButton(
    text: String,
    brush: Brush,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    height: Dp = 48.dp,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(height / 2))
            .background(brush)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            maxLines = 1,
        )
    }
}
