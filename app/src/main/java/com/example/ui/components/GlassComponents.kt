package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOmniColors

/**
 * Deep graphite / light backdrop with OmniVault's ambient dual radial glow.
 */
@Composable
fun OmniVaultBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalOmniColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.glowA, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.18f, size.height * 0.08f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.glowB, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.02f),
                        radius = size.maxDimension * 0.50f,
                    ),
                    radius = size.maxDimension * 0.50f,
                    center = Offset(size.width * 0.85f, size.height * 0.02f),
                )
            },
        content = content,
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalOmniColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) colors.accentLine else colors.line,
        ),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun EyebrowText(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOmniColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = colors.muted,
        modifier = modifier,
    )
}

enum class StatusPillTone {
    NEUTRAL,
    OK,
    WARN,
    DANGER,
    ACCENT,
}

@Composable
fun StatusPill(
    text: String,
    tone: StatusPillTone = StatusPillTone.NEUTRAL,
    modifier: Modifier = Modifier,
) {
    val colors = LocalOmniColors.current
    val (bg, fg, border) = when (tone) {
        StatusPillTone.OK -> Triple(
            colors.ok.copy(alpha = 0.14f),
            colors.ok,
            colors.ok.copy(alpha = 0.35f),
        )
        StatusPillTone.WARN -> Triple(
            colors.warn.copy(alpha = 0.15f),
            colors.warn,
            colors.warn.copy(alpha = 0.35f),
        )
        StatusPillTone.DANGER -> Triple(
            colors.danger.copy(alpha = 0.15f),
            colors.danger,
            colors.danger.copy(alpha = 0.35f),
        )
        StatusPillTone.ACCENT -> Triple(
            colors.accentSoft,
            colors.accent,
            colors.accentLine,
        )
        StatusPillTone.NEUTRAL -> Triple(
            colors.surface2,
            colors.muted,
            colors.line,
        )
    }

    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(999.dp))
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
fun omniTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = LocalOmniColors.current.surfaceInput,
    unfocusedContainerColor = LocalOmniColors.current.surfaceInput,
    focusedBorderColor = LocalOmniColors.current.accent,
    unfocusedBorderColor = LocalOmniColors.current.lineStrong,
    focusedTextColor = LocalOmniColors.current.text,
    unfocusedTextColor = LocalOmniColors.current.text,
    focusedPlaceholderColor = LocalOmniColors.current.muted,
    unfocusedPlaceholderColor = LocalOmniColors.current.muted,
    focusedLabelColor = LocalOmniColors.current.textSoft,
    unfocusedLabelColor = LocalOmniColors.current.muted,
)

@Composable
fun OmniTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String? = null,
    placeholder: String = "",
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation =
        androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = label?.let { { Text(it) } },
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(12.dp),
        colors = omniTextFieldColors(),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun primaryButtonColors() = ButtonDefaults.buttonColors(
    containerColor = LocalOmniColors.current.accent,
    contentColor = Color.White,
    disabledContainerColor = LocalOmniColors.current.surface3,
    disabledContentColor = LocalOmniColors.current.muted,
)

@Composable
fun secondaryButtonColors() = ButtonDefaults.outlinedButtonColors(
    containerColor = LocalOmniColors.current.surface2,
    contentColor = LocalOmniColors.current.text,
)
