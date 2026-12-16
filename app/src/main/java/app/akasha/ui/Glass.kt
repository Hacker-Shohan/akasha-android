package app.akasha.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Ak {
    val bg = Color(0xFF070A18)
    val bgTop = Color(0xFF0A0E24)
    val ink = Color(0xFFF4F6FF)
    val muted = Color(0xFFB9C1E8)
    val faint = Color(0xFF8F9AD6)
    val spend = Color(0xFFFF5A73)
    val earn = Color(0xFF2EE6A8)
    val accent = Color(0xFF96AAFF)
    val accentDeep = Color(0xFF5F73FF)
    val card = Color(0xFF141A38)
}

@Composable
fun AkashaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Ak.accent,
            background = Ak.bg,
            surface = Ak.card,
            onBackground = Ak.ink,
            onSurface = Ak.ink,
            error = Ak.spend,
        ),
        content = content,
    )
}

/** Aurora background matching the PWA: deep navy + blue/teal/violet glows. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Ak.bgTop, Ak.bg))
    )) {
        fun glow(center: Offset, radius: Float, color: Color) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.55f), Color.Transparent),
                    center = center, radius = radius,
                ),
                radius = radius, center = center,
            )
        }
        glow(Offset(size.width * 0.12f, -size.height * 0.05f), size.width * 0.85f, Color(0xFF2B3A8F))
        glow(Offset(size.width * 0.95f, size.height * 0.10f), size.width * 0.75f, Color(0xFF0E5F63))
        glow(Offset(size.width * 0.45f, size.height * 1.05f), size.width * 0.95f, Color(0xFF5B2A86))
    }
}

/** Liquid-glass chrome: translucent gradient, bright edge, specular top line. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp)): Modifier = this
    .shadow(18.dp, shape, clip = false)
    .clip(shape)
    .background(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))
        )
    )
    .border(1.dp, Color.White.copy(alpha = 0.22f), shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.glass(shape)) { content() }
}

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (primary) Brush.linearGradient(
                    listOf(Ak.accent.copy(alpha = 0.85f), Ak.accentDeep.copy(alpha = 0.65f))
                ) else Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.06f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CircleButton(glyph: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(glyph, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}
