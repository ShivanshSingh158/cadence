package com.oshostream.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.defaultMinSize
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceTextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoTypography

private data class SeedTopicOption(
    val id: String,
    val label: String,
    val sub: String
)

private val ONBOARDING_TOPIC_OPTIONS = listOf(
    SeedTopicOption("meditation_zen", "Meditation & Zen", "Zen, stillness & mindfulness"),
    SeedTopicOption("vedanta_gita", "Vedanta & Gita", "Non-duality, inquiry"),
    SeedTopicOption("psychology_mind", "Psychology & Mind", "Depth & behavior"),
    SeedTopicOption("founders_biographies", "Founders & Builders", "Long-form stories"),
    SeedTopicOption("neuroscience_focus", "Neuroscience", "Brain & focus"),
    SeedTopicOption("stoic_philosophy", "Stoicism", "Clarity & resilience"),
    SeedTopicOption("self_mastery_habits", "Habits & Craft", "Daily discipline"),
    SeedTopicOption("mystics_devotion", "Mystics & Kabir", "Poetry & devotion"),
    SeedTopicOption("buddha_dharma", "Buddha Dharma", "Vipassana & sutras"),
    SeedTopicOption("science_cosmos", "Science & Cosmos", "Physics & wonder"),
    SeedTopicOption("india_society_geopolitics", "India & Society", "Culture & ideas"),
    SeedTopicOption("ancient_history_civilization", "History & World", "Civilizations"),
    SeedTopicOption("classic_literature", "Classic Books", "Audiobooks & essays"),
    SeedTopicOption("modern_wisdom_longform", "Deep Podcasts", "Conversations")
)

fun onboardingThemeLabel(themeId: String): String {
    return ONBOARDING_TOPIC_OPTIONS.firstOrNull { it.id == themeId }?.label
        ?: themeId.split('_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
}

@Composable
fun OnboardingScreen(
    profileName: String,
    initialLanguage: String = "all",
    initialThemes: Set<String> = emptySet(),
    initialAttentionMs: Long = 2_400_000L,
    onComplete: (language: String, themes: Set<String>, attentionMs: Long) -> Unit,
    onSkip: () -> Unit
) {
    var selectedLanguage by remember { mutableStateOf(initialLanguage.ifBlank { "all" }) }
    val selectedThemes = remember {
        mutableStateListOf<String>().apply { addAll(initialThemes) }
    }
    var selectedAttentionMs by remember {
        mutableLongStateOf(if (initialAttentionMs > 0L) initialAttentionMs else 2_400_000L)
    }
    val topicRows = remember { ONBOARDING_TOPIC_OPTIONS.chunked(2) }
    androidx.activity.compose.BackHandler(onBack = onSkip)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OshoColors.CanvasObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CadenceIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onSkip
                )
                Surface(
                    color = OshoColors.SurfaceCardL1,
                    shape = CircleShape,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = profileName,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            CadenceTextButton(
                label = "Skip",
                onClick = onSkip,
                color = OshoColors.TextSecondary
            )
        }

        // Scrollable 3-Brick Onboarding Setup
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Build your personal feed",
                    style = OshoTypography.pageTitle,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Start cleanly from your core tastes. Everything adapts brick by brick as you listen, complete, or skip.",
                    color = OshoColors.TextSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                )
            }

            // Brick 1: Spoken Language
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "LANGUAGE",
                    color = OshoColors.TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val langs = listOf("hindi" to "Hindi", "english" to "English", "all" to "Both")
                    langs.forEach { (key, label) ->
                        val active = selectedLanguage == key
                        Surface(
                            color = if (active) Color.White else OshoColors.SurfaceCardL1,
                            shape = RoundedCornerShape(10.dp),
                            border = if (active) null else BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedLanguage = key }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = if (active) OshoColors.CanvasObsidian else Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Brick 2: Starter Topics (Uniform 2-Column Editorial Grid — zero staggered jagged rows)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PICK 3+ SPOKEN TOPICS",
                        color = OshoColors.TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.1.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (selectedThemes.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                color = OshoColors.TextTertiary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { selectedThemes.clear() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = if (selectedThemes.size >= 3) Color.White.copy(alpha = 0.14f) else OshoColors.SurfaceCardL1,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "${selectedThemes.size} selected",
                                color = if (selectedThemes.size >= 3) Color.White else OshoColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    topicRows.forEach { rowPair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            rowPair.forEach { topic ->
                                val picked = topic.id in selectedThemes
                                Surface(
                                    color = if (picked) OshoColors.SurfaceElevatedL2 else OshoColors.SurfaceCardL1,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        width = if (picked) 1.35.dp else 0.75.dp,
                                        color = if (picked) Color.White else OshoColors.DividerHairline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (picked) selectedThemes.remove(topic.id) else selectedThemes.add(topic.id)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = topic.label,
                                                color = Color.White,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (picked) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = topic.sub,
                                                color = if (picked) OshoColors.TextSecondary else OshoColors.TextTertiary,
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(if (picked) Color.White else OshoColors.SurfaceControlTint),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (picked) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = OshoColors.CanvasObsidian,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (rowPair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Brick 3: Attention Pace
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "TYPICAL LISTENING SESSION",
                    color = OshoColors.TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val paces = listOf(
                        Triple(900_000L, "Quick", "10–25 min"),
                        Triple(2_400_000L, "Balanced", "30–60 min"),
                        Triple(4_200_000L, "Deep", "1h+ talks")
                    )
                    paces.forEach { (ms, title, range) ->
                        val active = selectedAttentionMs == ms
                        Surface(
                            color = if (active) Color.White else OshoColors.SurfaceCardL1,
                            shape = RoundedCornerShape(10.dp),
                            border = if (active) null else BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedAttentionMs = ms }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = title,
                                    color = if (active) OshoColors.CanvasObsidian else Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                                )
                                Text(
                                    text = range,
                                    color = if (active) OshoColors.CanvasObsidian.copy(alpha = 0.75f) else OshoColors.TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        // Bottom Action Footer (Explicit dark obsidian ink on white CTA so label is never invisible)
        Surface(
            color = OshoColors.CanvasObsidian,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.75.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    val isEnabled = selectedThemes.isNotEmpty()
                    val ctaLabel = when {
                        selectedThemes.isEmpty() -> "Pick at least 1 topic to continue"
                        selectedThemes.size < 3 -> "Start Feed (${selectedThemes.size}/3 recommended)"
                        else -> "Start Personalized Feed (${selectedThemes.size})"
                    }
                    val ctaInk = if (isEnabled) OshoColors.CanvasObsidian else OshoColors.TextTertiary
                    Button(
                        onClick = {
                            onComplete(selectedLanguage, selectedThemes.toSet(), selectedAttentionMs)
                        },
                        enabled = isEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = OshoColors.CanvasObsidian,
                            disabledContainerColor = OshoColors.SurfaceControlTint,
                            disabledContentColor = OshoColors.TextTertiary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = ctaLabel,
                                color = ctaInk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isEnabled) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = ctaInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
