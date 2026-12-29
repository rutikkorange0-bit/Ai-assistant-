package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AanyaDarkColorScheme = darkColorScheme(
    primary = IgMagenta,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3B1A33),
    onPrimaryContainer = Color(0xFFFFD8E9),
    secondary = IgViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF281B45),
    onSecondaryContainer = SoftLavender,
    tertiary = IgCoral,
    onTertiary = Color.White,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = VelvetSurface,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedPlum,
    onSurfaceVariant = TextSecondary,
    outline = SubtleOutline,
    outlineVariant = Color(0xFF211C2D),
    error = Color(0xFFFF6B6B),
    onError = Color.White
)

val AanyaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

object AanyaGradients {
    val outgoingBubble = Brush.linearGradient(
        colors = listOf(Color(0xFF5B51D8), Color(0xFF833AB4), Color(0xFFC13584))
    )
    val storyRing = Brush.sweepGradient(
        colors = listOf(IgAmber, IgCoral, IgMagenta, Color(0xFF833AB4), IgAmber)
    )
    val reelsBadge = Brush.linearGradient(
        colors = listOf(Color(0xFF833AB4), Color(0xFFFD1D1D), Color(0xFFFCB045))
    )
    val sendButton = Brush.linearGradient(
        colors = listOf(Color(0xFF5B51D8), IgMagenta)
    )
    val moodCard = Brush.linearGradient(
        colors = listOf(Color(0xFF1E1E1E), Color(0xFF121212))
    )
}

@Composable
fun AanyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AanyaDarkColorScheme,
        typography = AanyaTypography,
        shapes = AanyaShapes,
        content = content
    )
}
