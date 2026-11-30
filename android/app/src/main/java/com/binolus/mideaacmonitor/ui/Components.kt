package com.binolus.mideaacmonitor.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalAppColors.current.surface,
    cornerRadius: Dp = ExpressiveShape.ExtraLarge,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(ExpressiveShape.Pill)
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        }
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class ConnectedOption(
    val label: String,
    val selected: Boolean,
    val icon: ImageVector? = null
)

/**
 * Material 3 Expressive Connected Button Group:
 * outer edges are pill-rounded (24dp), inner seams are crisp-soft (6dp),
 * and the selected segment morphs smoothly into a full pill (24dp) with spring physics.
 */
@Composable
fun ExpressiveConnectedGroup(
    options: List<ConnectedOption>,
    enabled: Boolean = true,
    compact: Boolean = false,
    onSelect: (Int) -> Unit
) {
    val c = LocalAppColors.current
    val haptic = LocalHapticFeedback.current
    val outer = if (compact) 20.dp else 24.dp
    val inner = 6.dp
    val minH = if (compact) 38.dp else 46.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEachIndexed { idx, opt ->
            val isFirst = idx == 0
            val isLast = idx == options.lastIndex

            val startTarget = if (opt.selected || isFirst) outer else inner
            val endTarget = if (opt.selected || isLast) outer else inner

            val startRadius by animateDpAsState(
                targetValue = startTarget,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "segStart"
            )
            val endRadius by animateDpAsState(
                targetValue = endTarget,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "segEnd"
            )
            val bg by animateColorAsState(
                targetValue = if (opt.selected) c.accent else c.surfaceHigh,
                label = "segBg"
            )
            val fg by animateColorAsState(
                targetValue = if (opt.selected) c.accentInk else c.ink,
                label = "segFg"
            )

            val shape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = minH)
                    .clip(shape)
                    .background(bg)
                    .clickable(enabled = enabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(idx)
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (opt.icon != null) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = opt.label,
                    color = fg,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = if (opt.selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Material 3 Expressive Morphing Toggle Tile:
 * squircle (14dp) when inactive -> full pill (26dp) + primaryContainer tint when active.
 */
@Composable
fun ExpressiveToggleChip(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    active: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = LocalAppColors.current
    val haptic = LocalHapticFeedback.current

    val corner by animateDpAsState(
        targetValue = if (active) 24.dp else 14.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "chipCorner"
    )
    val bg by animateColorAsState(
        targetValue = if (active) c.accentTint else c.surfaceHigh,
        label = "chipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) c.accentTintInk else c.ink,
        label = "chipFg"
    )

    Column(
        modifier = modifier
            .heightIn(min = if (subtitle != null) 62.dp else 48.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                color = fg,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = if (active) fg.copy(alpha = 0.85f) else c.inkMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Android 16 / Material 3 Expressive Grouped Stack Item:
 * top item has 22dp top corners & 6dp bottom, middle has 6dp all around, bottom has 6dp top & 22dp bottom.
 */
fun groupedItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 20.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun SectionLabel(text: String) {
    val c = LocalAppColors.current
    Text(
        text = text.uppercase(),
        color = c.accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp
    )
}
