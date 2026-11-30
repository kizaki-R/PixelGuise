package dev.pixelguise.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.pixelguise.app.ui.theme.PixelGuiseThemeTokens

@Composable
fun CrispCard(
    modifier: Modifier = Modifier,
    containerColor: Color = PixelGuiseThemeTokens.extended.cardSurface,
    borderColor: Color = PixelGuiseThemeTokens.extended.hairline,
    cornerRadius: Dp = 16.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun StatusTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = PixelGuiseThemeTokens.extended.subtleSurface,
    contentColor: Color = PixelGuiseThemeTokens.extended.inkPrimary,
    borderColor: Color? = null,
    dotColor: Color? = null,
    monospace: Boolean = false,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, shape) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = if (monospace) {
                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp)
            },
        )
    }
}

@Composable
fun SectionOverline(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
            color = PixelGuiseThemeTokens.extended.inkMuted,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = PixelGuiseThemeTokens.extended.inkMuted,
            )
        }
    }
}

/**
 * Clean slate-cobalt geometric emblem matching the launcher icon.
 */
@Composable
fun PixelGuiseEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val bg = Color(0xFF0F172A)
    val visor = Color(0xFFFFFFFF)
    val pupil = Color(0xFF0F172A)
    val focal = Color(0xFF2563EB)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = bg,
            cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
            size = Size(w, h),
        )
        drawRoundRect(
            color = visor,
            topLeft = Offset(w * 0.16f, h * 0.30f),
            size = Size(w * 0.68f, h * 0.40f),
            cornerRadius = CornerRadius(w * 0.14f, h * 0.14f),
        )
        val r = w * 0.088f
        drawCircle(color = pupil, radius = r, center = Offset(w * 0.36f, h * 0.50f))
        drawCircle(color = focal, radius = r, center = Offset(w * 0.64f, h * 0.50f))
    }
}
