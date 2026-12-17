package com.oshostream.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oshostream.app.ui.design.CadenceIcons
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceTheme

/**
 * Primary action button (48-52 dp height, white fill, obsidian ink, no border).
 */
@Composable
fun CadencePrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val colors = CadenceTheme.colors
    val active = enabled && !loading
    val bg = if (active) colors.primaryCta else colors.primaryCta.copy(alpha = 0.38f)
    val fg = if (active) colors.onPrimaryCta else colors.onPrimaryCta.copy(alpha = 0.60f)
    Surface(
        color = bg,
        shape = CadenceTheme.shapes.pill,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!active) disabled()
                if (loading) stateDescription = "Loading"
            }
            .clip(CadenceTheme.shapes.pill)
            .oshoPressClickable(
                enabled = active,
                pressedScale = CadenceTheme.motion.pressedScale,
                hapticOnTap = false,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = fg,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(CadenceTheme.spacing.iconToLabel))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(CadenceTheme.spacing.iconToLabel))
            }
            Text(
                text = if (loading) "Working..." else label,
                style = CadenceTheme.typography.buttonLabel,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Secondary action button (40 dp visual height, 48 dp semantic touch target).
 */
@Composable
fun CadenceSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val colors = CadenceTheme.colors
    val active = enabled && !loading
    val fg = if (active) colors.textPrimary else colors.textMuted
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!active) disabled()
                if (loading) stateDescription = "Loading"
            }
            .clip(CadenceTheme.shapes.pill)
            .oshoPressClickable(
                enabled = active,
                pressedScale = CadenceTheme.motion.pressedScale,
                hapticOnTap = false,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = colors.surface2,
            shape = CadenceTheme.shapes.pill,
            border = BorderStroke(0.75.dp, colors.divider),
            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        color = fg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(CadenceTheme.spacing.iconToLabel))
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(CadenceTheme.spacing.iconToLabel))
                }
                Text(
                    text = if (loading) "Working..." else label,
                    style = CadenceTheme.typography.buttonLabel,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Destructive confirmation button (48 dp target, error ink on neutral surface or filled error).
 */
@Composable
fun CadenceDestructiveButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    val colors = CadenceTheme.colors
    val active = enabled && !loading
    Surface(
        color = colors.error.copy(alpha = if (active) 0.16f else 0.08f),
        shape = CadenceTheme.shapes.pill,
        border = BorderStroke(0.75.dp, colors.error.copy(alpha = if (active) 0.50f else 0.25f)),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!active) disabled()
                if (loading) stateDescription = "Working"
            }
            .clip(CadenceTheme.shapes.pill)
            .oshoPressClickable(
                enabled = active,
                pressedScale = CadenceTheme.motion.pressedScale,
                hapticOnTap = false,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = colors.error,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(CadenceTheme.spacing.iconToLabel))
            }
            Text(
                text = label,
                style = CadenceTheme.typography.buttonLabel,
                color = if (active) colors.error else colors.error.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Text action button with a guaranteed 48 dp touch target.
 */
@Composable
fun CadenceTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = CadenceTheme.colors.textPrimary,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp, minWidth = 48.dp)
            .clip(CadenceTheme.shapes.control)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (!enabled) disabled()
            }
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = CadenceTheme.typography.buttonLabel,
            color = if (enabled) color else CadenceTheme.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Standard 48 x 48 dp icon-only button with required accessibility label and optional active state.
 */
@Composable
fun CadenceIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CadenceTheme.colors.textPrimary,
    iconSize: Dp = 22.dp,
    active: Boolean = false,
    enabled: Boolean = true
) {
    val colors = CadenceTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) colors.accentMuted else Color.Transparent)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.contentDescription = contentDescription
                if (!enabled) disabled()
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                !enabled -> colors.textMuted
                active -> colors.accent
                else -> tint
            },
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Canonical 48 x 48 dp trailing MoreVert button with object-specific label and expanded state.
 */
@Composable
fun CadenceOverflowButton(
    itemTitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    contentDescriptionOverride: String? = null,
    flushEnd: Boolean = false
) {
    val colors = CadenceTheme.colors
    val label = contentDescriptionOverride ?: "More options for $itemTitle"
    Box(
        modifier = modifier
            .then(
                if (flushEnd) Modifier.size(width = 32.dp, height = 40.dp)
                else Modifier.size(48.dp)
            )
            .clip(CircleShape)
            .background(if (expanded) colors.surface2 else Color.Transparent)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label
                stateDescription = if (expanded) "Menu open" else "Menu closed"
            }
            .clickable(onClick = onClick),
        contentAlignment = if (flushEnd) Alignment.CenterEnd else Alignment.Center
    ) {
        Icon(
            imageVector = CadenceIcons.More,
            contentDescription = null,
            tint = if (expanded) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.size(if (flushEnd) 18.dp else 22.dp)
        )
    }
}

/**
 * Stable-width Follow / Following toggle button with 48 dp target, 40 dp visual height,
 * quiet color transition, and explicit accessibility state (no width jump or haptic).
 */
@Composable
fun CadenceFollowButton(
    channelName: String,
    isFollowed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    fillWidth: Boolean = false
) {
    val colors = CadenceTheme.colors
    val motion = CadenceTheme.motion
    val bg by animateColorAsState(
        targetValue = if (isFollowed) colors.accentMuted else colors.surface2,
        animationSpec = tween(durationMillis = motion.stateMs, easing = CadenceMotion.CrispEase),
        label = "follow_bg"
    )
    val borderColor = if (isFollowed) colors.accent else colors.divider
    val fgColor = if (isFollowed) colors.accent else colors.textPrimary
    val actionLabel = if (isFollowed) "Unfollow $channelName" else "Follow $channelName"

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                selected = isFollowed
                contentDescription = actionLabel
                stateDescription = when {
                    isLoading -> "Updating"
                    isFollowed -> "Following"
                    else -> "Not following"
                }
            }
            .clickable(enabled = !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = bg,
            shape = CircleShape,
            border = BorderStroke(0.75.dp, borderColor),
            modifier = if (fillWidth) {
                Modifier.fillMaxWidth().height(48.dp)
            } else {
                Modifier.defaultMinSize(minWidth = 96.dp, minHeight = 40.dp)
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = fgColor,
                        strokeWidth = 1.8.dp,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else if (isFollowed) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = if (isFollowed) "Following" else "Follow",
                    style = CadenceTheme.typography.chipLabel,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
