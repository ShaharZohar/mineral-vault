package com.mineralvault.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mineralvault.model.AttributeDef
import com.mineralvault.model.AttributeValue
import com.mineralvault.platform.LocalPhotoImage
import com.mineralvault.theme.MineralAccents

@Composable
fun CatalogCodeBadge(
    code: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MetaPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun UvFluorescencePill(
    tag: String,
    modifier: Modifier = Modifier
) {
    val darkTheme = isSystemInDarkTheme()
    val (bg, fg) = MineralAccents.uvPillColors(tag, darkTheme)
    MetaPill(
        text = tag,
        modifier = modifier,
        icon = Icons.Default.AutoAwesome,
        containerColor = bg,
        contentColor = fg
    )
}

@Composable
fun SpecimenThumbnail(
    thumbPath: String?,
    title: String,
    crystalSystem: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    iconSize: Dp = 28.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (thumbPath != null) {
        Box(
            modifier = modifier
                .clip(shape)
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        ) {
            LocalPhotoImage(
                path = thumbPath,
                contentDescription = title,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        val accent = MineralAccents.crystalSystemColor(crystalSystem)
        Box(
            modifier = modifier
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surfaceContainer
                        )
                    )
                )
                .border(0.5.dp, accent.copy(alpha = 0.22f), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Diamond,
                contentDescription = null,
                tint = accent.copy(alpha = 0.7f),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun MohsHardnessBar(
    mohs: Double,
    modifier: Modifier = Modifier
) {
    val clamped = mohs.coerceIn(0.0, 10.0)
    val filledSegments = clamped.toInt()
    val hasHalf = (clamped - filledSegments) >= 0.35

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 1..10) {
            val active = i <= filledSegments
            val partial = !active && i == filledSegments + 1 && hasHalf
            val color = when {
                active -> MaterialTheme.colorScheme.primary
                partial -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun CleanCardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 16.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.5.dp,
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.5.dp,
            content = content
        )
    }
}

fun formatAttributeValue(
    def: AttributeDef,
    value: AttributeValue,
    yesLabel: String = "Yes",
    noLabel: String = "No"
): String = when (value) {
    is AttributeValue.TextVal -> value.value
    is AttributeValue.NumVal -> {
        val formatted = if (value.value % 1.0 == 0.0) value.value.toLong().toString() else value.value.toString()
        val unit = (def as? AttributeDef.Number)?.unit
        if (unit.isNullOrBlank()) formatted else "$formatted $unit"
    }
    is AttributeValue.MultiVal -> value.values.joinToString(", ")
    is AttributeValue.BoolVal -> if (value.value) yesLabel else noLabel
    is AttributeValue.DimVal -> value.formatDisplay((def as? AttributeDef.Dimensions)?.unit ?: "mm")
}
