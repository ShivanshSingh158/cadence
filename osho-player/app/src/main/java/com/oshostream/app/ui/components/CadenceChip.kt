package com.oshostream.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceTheme

/**
 * Multi-select or filter chip enforcing 40 dp visual height, 48 dp touch target,
 * semantic selection state, and safe wrapping up to 2 lines at 200% font scale.
 */
@Composable
fun CadenceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tabular: Boolean = false
) {
    val colors = CadenceTheme.colors
    val motion = CadenceTheme.motion
    val bg by animateColorAsState(
        targetValue = if (selected) colors.surfaceInverse else colors.surface2,
        animationSpec = tween(durationMillis = motion.stateMs, easing = CadenceMotion.CrispEase),
        label = "cadence_chip_bg"
    )
    val ink = if (selected) colors.onPrimaryCta else colors.textSecondary
    val textStyle = if (tabular) {
        CadenceTheme.typography.chipLabel.merge(CadenceTheme.typography.numeric)
    } else {
        CadenceTheme.typography.chipLabel
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Checkbox
                this.selected = selected
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = bg,
            shape = CircleShape,
            border = if (selected) null else BorderStroke(0.75.dp, colors.divider),
            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = textStyle,
                    color = ink,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
