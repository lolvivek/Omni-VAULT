package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.MotionPreference
import com.example.domain.model.OrbState
import com.example.voice.SpeechEnvelope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class OrbPalette(
    val core: Color,
    val mid: Color,
    val edge: Color,
    val blue: Color,
    val violet: Color,
    val rim: Color,
    val halo: Color,
)

private fun paletteFor(state: OrbState): OrbPalette = when (state) {
    OrbState.IDLE -> OrbPalette(
        core = Color(0xFF121A30),
        mid = Color(0xFF080C18),
        edge = Color(0xFF04060E),
        blue = Color(0xFF60A5FA),
        violet = Color(0xFFA78BFA),
        rim = Color(0xFFBED0FF),
        halo = Color(0xFF5878FF),
    )
    OrbState.LISTENING -> OrbPalette(
        core = Color(0xFF16223F),
        mid = Color(0xFF0A1020),
        edge = Color(0xFF05070F),
        blue = Color(0xFF7DBEFA),
        violet = Color(0xFFA794FF),
        rim = Color(0xFFCEE4FF),
        halo = Color(0xFF689CFF),
    )
    OrbState.THINKING -> OrbPalette(
        core = Color(0xFF182046),
        mid = Color(0xFF0A0F22),
        edge = Color(0xFF05070F),
        blue = Color(0xFF6EAAFF),
        violet = Color(0xFF9682FF),
        rim = Color(0xFFC6D6FF),
        halo = Color(0xFF6074FF),
    )
    OrbState.SPEAKING -> OrbPalette(
        core = Color(0xFF1A2352),
        mid = Color(0xFF0B1026),
        edge = Color(0xFF05070F),
        blue = Color(0xFF7DC3FF),
        violet = Color(0xFFBA92FF),
        rim = Color(0xFFE2EEFF),
        halo = Color(0xFF7896FF),
    )
    OrbState.EXECUTING -> OrbPalette(
        core = Color(0xFF152039),
        mid = Color(0xFF080D1B),
        edge = Color(0xFF04060E),
        blue = Color(0xFF78AFFF),
        violet = Color(0xFFA78BFA),
        rim = Color(0xFFC8D8FF),
        halo = Color(0xFF6082FF),
    )
    OrbState.ERROR -> OrbPalette(
        core = Color(0xFF1B1C21),
        mid = Color(0xFF0E0F13),
        edge = Color(0xFF070709),
        blue = Color(0xFF94949E),
        violet = Color(0xFF787682),
        rim = Color(0xFFB0B0BC),
        halo = Color(0xFF786E60),
    )
}

private fun energyFor(state: OrbState): Float = when (state) {
    OrbState.IDLE -> 0.22f
    OrbState.LISTENING -> 0.46f
    OrbState.THINKING -> 0.74f
    OrbState.SPEAKING -> 0.92f
    OrbState.EXECUTING -> 0.42f
    OrbState.ERROR -> 0.10f
}

private fun speedFor(state: OrbState): Float = when (state) {
    OrbState.IDLE -> 0.34f
    OrbState.LISTENING -> 0.60f
    OrbState.THINKING -> 1.05f
    OrbState.SPEAKING -> 1.25f
    OrbState.EXECUTING -> 0.55f
    OrbState.ERROR -> 0.12f
}

private fun wobble(seed: Float, t: Float): Float =
    sin(t + seed) * 0.6f + sin(t * 1.73f + seed * 2.1f) * 0.28f + sin(t * 2.51f + seed * 3.7f) * 0.12f

/**
 * Port of src/components/AssistantOrb.tsx onto Jetpack Compose Canvas:
 * glossy dark sphere, ambient halo, four flowing blue->violet ribbons,
 * lower-right violet bloom, specular crescent, rim, executing ring, and error dot.
 */
@Composable
fun AssistantOrb(
    state: OrbState = OrbState.IDLE,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp,
    progress: Float = 0f,
    amplitude: SpeechEnvelope? = null,
    motionPreference: MotionPreference = MotionPreference.SYSTEM,
) {
    val context = LocalContext.current
    val systemAnimScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
    }
    val motionAllowed = when (motionPreference) {
        MotionPreference.REDUCED -> false
        MotionPreference.FULL -> true
        MotionPreference.SYSTEM -> systemAnimScale > 0f
    }

    var phase by remember { mutableFloatStateOf(0.8f) }
    var clockMs by remember { mutableLongStateOf(1200L) }
    var reactiveLevel by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(motionAllowed, state, amplitude) {
        if (!motionAllowed) {
            reactiveLevel = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.064f)
                lastNanos = frameNanos
                val level = amplitude?.stepAndRead(dt) ?: 0f
                reactiveLevel = if (state == OrbState.SPEAKING || state == OrbState.LISTENING) level else 0f
                phase += dt * speedFor(state) * (0.55f + level)
                clockMs = frameNanos / 1_000_000L
            }
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = state.label },
    ) {
        val w = this.size.width
        val h = this.size.height
        if (w < 2f || h < 2f) return@Canvas

        val palette = paletteFor(state)
        val energy = energyFor(state)
        val reactive = reactiveLevel
        val nowSec = clockMs / 1000f
        val tau = (PI * 2.0).toFloat()

        val breath = if (!motionAllowed) {
            0f
        } else if (state == OrbState.IDLE) {
            sin(nowSec * (tau / 4.6f)) * 0.014f
        } else {
            sin(nowSec * (tau / 2.2f)) * 0.008f * (1f + energy)
        }

        val radius = min(w, h) * 0.34f * (1f + breath + reactive * 0.1f)
        val cx = w / 2f
        val cy = h / 2f + if (motionAllowed) sin(clockMs / 2100f) * radius * 0.02f else 0f
        val glowAlpha = (0.12f + energy * 0.24f + reactive * 0.30f).coerceIn(0f, 0.85f)

        // Ambient halo behind glass
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.halo.copy(alpha = glowAlpha),
                    0.5f to palette.halo.copy(alpha = glowAlpha * 0.4f),
                    1.0f to palette.halo.copy(alpha = 0f),
                ),
                center = Offset(cx, cy),
                radius = radius * 1.72f,
            ),
            radius = radius * 1.72f,
            center = Offset(cx, cy),
        )

        // Glass body lit from upper-left
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.core,
                    0.62f to palette.mid,
                    1.0f to palette.edge,
                ),
                center = Offset(cx - radius * 0.36f, cy - radius * 0.42f),
                radius = radius * 1.25f,
            ),
            radius = radius,
            center = Offset(cx, cy),
        )

        // Clipped interior ribbons, violet bloom, specular crescent
        val spherePath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    cx - radius * 0.995f,
                    cy - radius * 0.995f,
                    cx + radius * 0.995f,
                    cy + radius * 0.995f,
                ),
            )
        }

        clipPath(spherePath) {
            val ribbonBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to palette.blue.copy(alpha = 0f),
                    0.22f to palette.blue.copy(alpha = 0.85f),
                    0.62f to palette.violet.copy(alpha = 0.80f),
                    0.88f to palette.violet.copy(alpha = 0.45f),
                    1.0f to palette.violet.copy(alpha = 0f),
                ),
                start = Offset(cx - radius, cy - radius * 0.5f),
                end = Offset(cx + radius, cy + radius * 0.6f),
            )

            val layers = listOf(
                radius * 0.20f to 0.05f,
                radius * 0.10f to 0.07f,
                radius * 0.045f to 0.13f,
                radius * 0.014f to 0.82f,
            )

            for (band in 0 until 4) {
                val travel = phase * (0.6f + energy) + band * 1.7f
                val baseY = cy + (band - 1.5f) * radius * 0.3f
                val amp = radius * (0.14f + band * 0.035f) * (0.5f + energy)

                val path = Path()
                for (step in 0..26) {
                    val x = cx - radius + (step / 26f) * radius * 2f
                    val wave = (x - cx) / radius
                    val y = baseY +
                        sin(wave * (2.1f + band * 0.42f) + travel) * amp +
                        wobble(band + 1f, travel * 0.55f) * amp * 0.32f +
                        wave * radius * 0.1f
                    if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                for ((strokeWidth, alpha) in layers) {
                    drawPath(
                        path = path,
                        brush = ribbonBrush,
                        alpha = (alpha * (0.7f + energy * 0.6f)).coerceIn(0f, 1f),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                        blendMode = BlendMode.Screen,
                    )
                }
            }

            // Violet bloom lower right
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.violet.copy(alpha = (0.16f + energy * 0.16f + reactive * 0.1f).coerceIn(0f, 0.7f)),
                        palette.violet.copy(alpha = 0f),
                    ),
                    center = Offset(cx + radius * 0.42f, cy + radius * 0.46f),
                    radius = radius * 0.86f,
                ),
                radius = radius * 0.86f,
                center = Offset(cx + radius * 0.42f, cy + radius * 0.46f),
            )

            // Specular crescent along upper-left rim
            val crescentBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0.92f),
                    0.35f to palette.rim.copy(alpha = 0.62f),
                    1.0f to palette.rim.copy(alpha = 0f),
                ),
                start = Offset(cx - radius, cy - radius),
                end = Offset(cx + radius * 0.4f, cy - radius * 0.2f),
            )
            drawArc(
                brush = crescentBrush,
                startAngle = 185f,
                sweepAngle = 88f,
                useCenter = false,
                topLeft = Offset(cx - radius * 0.962f, cy - radius * 0.962f),
                size = Size(radius * 1.924f, radius * 1.924f),
                style = Stroke(width = radius * (0.028f + reactive * 0.016f), cap = StrokeCap.Round),
                blendMode = BlendMode.Plus,
            )
            drawArc(
                brush = crescentBrush,
                startAngle = 202f,
                sweepAngle = 44f,
                useCenter = false,
                topLeft = Offset(cx - radius * 0.90f, cy - radius * 0.90f),
                size = Size(radius * 1.80f, radius * 1.80f),
                style = Stroke(width = radius * 0.012f, cap = StrokeCap.Round),
                blendMode = BlendMode.Plus,
            )

            if (state == OrbState.ERROR) {
                drawCircle(
                    color = Color(0x6B0A0A0C),
                    radius = radius,
                    center = Offset(cx, cy),
                )
            }
        }

        // Glass rim
        drawCircle(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to palette.rim.copy(alpha = 0.42f),
                    0.45f to palette.rim.copy(alpha = 0.12f),
                    1.0f to palette.rim.copy(alpha = 0.20f),
                ),
                start = Offset(cx - radius, cy - radius),
                end = Offset(cx + radius, cy + radius),
            ),
            radius = radius * 0.997f,
            center = Offset(cx, cy),
            style = Stroke(width = maxOf(1.5f, radius * 0.012f)),
        )

        // Executing ring
        if (state == OrbState.EXECUTING) {
            val ratio = progress.coerceIn(0f, 1f)
            val ringR = radius * 1.18f
            drawCircle(
                color = Color.White.copy(alpha = 0.09f),
                radius = ringR,
                center = Offset(cx, cy),
                style = Stroke(width = maxOf(3f, radius * 0.024f)),
            )
            if (ratio > 0f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xF278AFFF), Color(0xF2A78BFA)),
                        start = Offset(cx - ringR, cy - ringR),
                        end = Offset(cx + ringR, cy + ringR),
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * ratio,
                    useCenter = false,
                    topLeft = Offset(cx - ringR, cy - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = maxOf(3f, radius * 0.024f), cap = StrokeCap.Round),
                )
                val angleRad = (-PI / 2.0 + tau * ratio).toFloat()
                val dotCenter = Offset(cx + cos(angleRad) * ringR, cy + sin(angleRad) * ringR)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xF2DCEBFF), Color(0x00A78BFA)),
                        center = dotCenter,
                        radius = radius * 0.12f,
                    ),
                    radius = radius * 0.12f,
                    center = dotCenter,
                )
            }
        }

        // Error amber indicator
        if (state == OrbState.ERROR) {
            val dotCenter = Offset(cx + radius * 0.62f, cy + radius * 0.60f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xE6FBBF24), Color(0x00FB923C)),
                    center = dotCenter,
                    radius = radius * 0.24f,
                ),
                radius = radius * 0.24f,
                center = dotCenter,
            )
            drawCircle(
                color = Color(0xFFFBBF24),
                radius = radius * 0.055f,
                center = dotCenter,
            )
        }
    }
}
