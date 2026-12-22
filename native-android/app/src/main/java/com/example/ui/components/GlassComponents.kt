package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassAuraMint
import com.example.ui.theme.GlassAuraSky
import com.example.ui.theme.GlassAuraTeal
import com.example.ui.theme.GlassBorderDark
import com.example.ui.theme.GlassBorderLight
import com.example.ui.theme.GlassCardFillDark
import com.example.ui.theme.GlassCardFillLight
import com.example.ui.theme.GlassHighlightLight
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Pure white backdrop (in light mode) with ultra-soft radial color washes so
 * frosted glass cards, buttons, and tables read with crisp translucent depth.
 */
@Composable
fun GlassAmbientBackground(
    useDark: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                if (!useDark) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(GlassAuraMint, Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.08f),
                            radius = size.width * 0.85f
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(size.width * 0.92f, size.height * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(GlassAuraSky, Color.Transparent),
                            center = Offset(size.width * 0.05f, size.height * 0.34f),
                            radius = size.width * 0.78f
                        ),
                        radius = size.width * 0.78f,
                        center = Offset(size.width * 0.05f, size.height * 0.34f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(GlassAuraTeal, Color.Transparent),
                            center = Offset(size.width * 0.80f, size.height * 0.78f),
                            radius = size.width * 0.80f
                        ),
                        radius = size.width * 0.80f,
                        center = Offset(size.width * 0.80f, size.height * 0.78f)
                    )
                } else {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x2410B981), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.1f),
                            radius = size.width * 0.8f
                        ),
                        radius = size.width * 0.8f,
                        center = Offset(size.width * 0.9f, size.height * 0.1f)
                    )
                }
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    tintColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val shape = RoundedCornerShape(cornerRadius)
    val fill = tintColor ?: if (isDark) GlassCardFillDark else GlassCardFillLight
    val edge = borderColor ?: if (isDark) GlassBorderDark else GlassBorderLight
    val sheenTop = if (isDark) Color(0x22FFFFFF) else GlassHighlightLight
    val shadowSpot = if (isDark) Color(0x40000000) else Color(0x160F3D2E)
    val shadowAmbient = if (isDark) Color(0x30000000) else Color(0x100F3D2E)

    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 4.dp else 8.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowAmbient,
                spotColor = shadowSpot
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        if (tintColor != null) fill else sheenTop.copy(alpha = if (isDark) 0.12f else 0.88f),
                        fill
                    )
                )
            )
            .border(BorderStroke(1.dp, edge), shape)
            .then(clickMod)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun GlassPillButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val shape = RoundedCornerShape(999.dp)
    val bgColor = when {
        emphasized -> tint.copy(alpha = if (isDark) 0.24f else 0.14f)
        isDark -> Color(0x1AFFFFFF)
        else -> Color(0xCFFFFFFF)
    }
    val border = when {
        emphasized -> tint.copy(alpha = 0.42f)
        isDark -> GlassBorderDark
        else -> GlassBorderLight
    }
    val contentColor = if (emphasized) tint else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onClick,
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (isDark) 0.dp else 3.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

data class GlassTableRow(
    val title: String,
    val subtitle: String = "",
    val amount: Double,
    val share: Float,
    val count: Int = 0,
    val accentColor: Color,
    val icon: ImageVector? = null,
    val onClick: (() -> Unit)? = null
)

@Composable
fun GlassBreakdownTable(
    title: String,
    subtitle: String? = null,
    primaryHeader: String = "Item",
    secondaryHeader: String = "Txns",
    amountHeader: String = "Spend",
    rows: List<GlassTableRow>,
    modifier: Modifier = Modifier,
    emptyText: String = "No spend entries yet",
    maxRows: Int = 10
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val dividerColor = if (isDark) Color(0xFF233530) else Color(0xFFE6EFEC)
    val headerBg = if (isDark) Color(0x18FFFFFF) else Color(0x99EEF5F2)

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (rows.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            } else {
                // Table header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = primaryHeader.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = secondaryHeader.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(46.dp)
                    )
                    Text(
                        text = amountHeader.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(88.dp)
                    )
                }

                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                rows.take(maxRows).forEachIndexed { idx, row ->
                    val clickMod = if (row.onClick != null) Modifier.clickable(onClick = row.onClick) else Modifier
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(clickMod)
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (row.icon != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(row.accentColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = row.icon,
                                            contentDescription = row.title,
                                            tint = row.accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(row.accentColor)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                }
                                Column {
                                    Text(
                                        text = row.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (row.subtitle.isNotBlank()) {
                                        Text(
                                            text = row.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (row.count > 0) "${row.count}" else "—",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(46.dp)
                            )
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.width(88.dp)
                            ) {
                                Text(
                                    text = com.example.util.Formatters.formatInr(row.amount),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${(row.share * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = row.accentColor
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { row.share.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = row.accentColor,
                            trackColor = if (isDark) Color(0xFF1F302B) else Color(0xFFE9F2EE),
                            strokeCap = StrokeCap.Round
                        )
                    }
                    if (idx < rows.take(maxRows).lastIndex) {
                        HorizontalDivider(
                            color = dividerColor,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}
