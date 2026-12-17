package com.oshostream.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceTheme

/** Borderless 56 dp Cadence navigation rail over the app's floating bottom fade. */
@Composable
fun CadenceBottomBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val motion = CadenceTheme.motion
    val items = remember {
        listOf(
            Triple(0, "Home", Pair(Icons.Filled.Home, Icons.Outlined.Home)),
            Triple(1, "Search", Pair(Icons.Filled.Search, Icons.Outlined.Search)),
            Triple(2, "Your Library", Pair(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic))
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (idx, label, icons) ->
                val isSelected = selectedTab == idx
                val interactionSource = remember { MutableInteractionSource() }
                val tint by animateColorAsState(
                    targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                    animationSpec = tween(durationMillis = motion.stateMs, easing = CadenceMotion.CrispEase),
                    label = "bottom_nav_tint"
                )
                val tabIndication = rememberOshoPressIndication(pressedScale = 0.94f, hapticOnTap = true)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = tabIndication,
                            onClick = { onSelectTab(idx) }
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) icons.first else icons.second,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = CadenceTheme.typography.microLabel,
                        color = tint,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(if (isSelected) 16.dp else 0.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.accent else Color.Transparent)
                    )
                }
            }
        }
    }
}

/**
 * Left vertical navigation rail for tablets (>= 720 dp / landscape >= 600 dp).
 */
@Composable
fun CadenceNavigationRail(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CadenceTheme.colors
    val motion = CadenceTheme.motion
    val items = remember {
        listOf(
            Triple(0, "Home", Pair(Icons.Filled.Home, Icons.Outlined.Home)),
            Triple(1, "Search", Pair(Icons.Filled.Search, Icons.Outlined.Search)),
            Triple(2, "Library", Pair(Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic))
        )
    }

    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(84.dp)
            .background(colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(top = 24.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.Top)
        ) {
            items.forEach { (idx, label, icons) ->
                val isSelected = selectedTab == idx
                val interactionSource = remember { MutableInteractionSource() }
                val tint by animateColorAsState(
                    targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                    animationSpec = tween(durationMillis = motion.stateMs, easing = CadenceMotion.CrispEase),
                    label = "rail_nav_tint"
                )
                val railIndication = rememberOshoPressIndication(pressedScale = 0.94f, hapticOnTap = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .clip(CadenceTheme.shapes.card)
                        .background(if (isSelected) colors.surface2 else Color.Transparent)
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = railIndication,
                            onClick = { onSelectTab(idx) }
                        )
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isSelected) icons.first else icons.second,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = label,
                        style = CadenceTheme.typography.microLabel,
                        color = tint,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .width(if (isSelected) 16.dp else 0.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.accent else Color.Transparent)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .width(0.75.dp)
                .fillMaxHeight()
                .background(colors.divider)
        )
    }
}
