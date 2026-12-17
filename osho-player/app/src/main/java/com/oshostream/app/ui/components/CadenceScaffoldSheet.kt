package com.oshostream.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.ui.design.CadenceIcons
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics

/**
 * Canonical opaque modal sheet contract from Part 1:
 * - Top corners 24 dp, Surface3 opaque container, opaque dark scrim
 * - 36 x 4 dp centered drag handle 12 dp from top
 * - Fixed left-aligned header with 48 dp Close/Back target and optional 1-line subtitle
 * - 0.75 dp divider
 * - Exactly one vertical scroll owner (without animateContentSize jitter)
 * - Optional sticky footer pinned above IME and navigation bars
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceScaffoldSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    scrollableBody: Boolean = true,
    onBackClick: (() -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val windowMetrics = rememberCadenceWindowMetrics()
    val maxSheetHeight = (screenHeightDp * 0.90f).dp
    val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = modalState,
        sheetMaxWidth = if (windowMetrics.isTablet) 640.dp else 640.dp,
        containerColor = colors.surface3,
        contentColor = colors.textPrimary,
        scrimColor = colors.scrim,
        shape = CadenceTheme.shapes.sheetTop,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = spacing.space12, bottom = spacing.space4)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.textMuted.copy(alpha = 0.55f))
            )
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .cadenceBoundedWidth(windowMetrics.sheetMaxWidth)
                .heightIn(max = maxSheetHeight)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .padding(start = spacing.space20, end = spacing.space8, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBackClick != null) {
                    CadenceIconButton(
                        icon = CadenceIcons.Back,
                        contentDescription = "Back",
                        onClick = onBackClick
                    )
                    Spacer(modifier = Modifier.width(spacing.space4))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = CadenceTheme.typography.sectionTitle,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = CadenceTheme.typography.metadata,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (headerAction != null) {
                    headerAction()
                }
                CadenceIconButton(
                    icon = CadenceIcons.Close,
                    contentDescription = "Close $title",
                    onClick = onDismiss
                )
            }
            HorizontalDivider(color = colors.divider, thickness = 0.75.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .let { if (scrollableBody) it.verticalScroll(rememberScrollState()) else it }
                    .padding(top = spacing.space8, bottom = if (footer == null) spacing.space16 else spacing.space8),
                content = content
            )

            if (footer != null) {
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.space20, vertical = spacing.space12)
                ) {
                    footer()
                }
            }
        }
        }
    }
}

/**
 * Grouped overflow action entry supporting standard, selected, and destructive items.
 */
data class CadenceActionItem(
    val label: String,
    val icon: ImageVector? = null,
    val subtitle: String? = null,
    val group: String? = null,
    val isSelected: Boolean = false,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Canonical menu presenter: anchored DropdownMenu for <= 5 short items,
 * or grouped CadenceScaffoldSheet for larger / grouped / destructive menus.
 */
@Composable
fun CadenceOverflowDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    items: List<CadenceActionItem>,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier.background(colors.surface3)
    ) {
        val standard = items.filterNot { it.destructive }
        val destructive = items.filter { it.destructive }
        standard.forEach { item ->
            DropdownMenuItem(
                text = {
                    Text(
                        text = item.label,
                        style = CadenceTheme.typography.body,
                        color = if (item.isSelected) colors.accent else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = item.icon?.let { vec ->
                    {
                        Icon(
                            imageVector = vec,
                            contentDescription = null,
                            tint = if (item.isSelected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                trailingIcon = if (item.isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else null,
                onClick = {
                    onDismiss()
                    item.onClick()
                }
            )
        }
        if (destructive.isNotEmpty()) {
            if (standard.isNotEmpty()) {
                HorizontalDivider(color = colors.divider, thickness = 0.75.dp)
            }
            destructive.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = item.label,
                            style = CadenceTheme.typography.body,
                            color = colors.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = item.icon?.let { vec ->
                        {
                            Icon(
                                imageVector = vec,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    onClick = {
                        onDismiss()
                        item.onClick()
                    }
                )
            }
        }
    }
}

@Composable
fun CadenceActionRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    isSelected: Boolean = false,
    destructive: Boolean = false
) {
    val colors = CadenceTheme.colors
    val spacing = CadenceTheme.spacing
    val fgColor = when {
        destructive -> colors.error
        isSelected -> colors.accent
        else -> colors.textPrimary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space20, vertical = spacing.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(spacing.space16))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = CadenceTheme.typography.mediaTitle,
                    color = fgColor,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = CadenceTheme.typography.metadata,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (isSelected) {
            Spacer(modifier = Modifier.width(spacing.space12))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
