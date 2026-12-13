package com.oshostream.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oshostream.app.data.local.AuthUiState
import com.oshostream.app.data.remote.SupabaseAuthOutcome
import com.oshostream.app.data.remote.SupabaseSimpleOutcome
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoGroupedContainer
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalReducedMotion
import com.oshostream.app.ui.theme.InterBodyFamily
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.theme.PlusJakartaDisplayFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private enum class AuthStep {
    WELCOME,
    SIGN_UP,
    SIGN_IN
}

private data class WelcomeStorySlide(
    val eyebrow: String,
    val title: String,
    val body: String
)

private val WELCOME_STORY_SLIDES = listOf(
    WelcomeStorySlide(
        eyebrow = "CROSS-DEVICE CONTINUITY",
        title = "Pick up at the exact second.",
        body = "Switch from phone to tablet cleanly with your queue, playback speed & resume mark intact."
    ),
    WelcomeStorySlide(
        eyebrow = "CURATED VOICE ARCHIVE",
        title = "Discourses tuned to your ear.",
        body = "Your discourses, long-form podcasts, chapters & books adapt to what you actually finish."
    ),
    WelcomeStorySlide(
        eyebrow = "NOTES & CUSTOM PLAYLISTS",
        title = "Remember every insight.",
        body = "Sync timestamp bookmarks, morning routines & followed creators automatically."
    )
)

@Composable
fun AuthFlowOverlay(
    authState: AuthUiState,
    onSignUpWithPassword: suspend (email: String, password: String, displayName: String) -> SupabaseAuthOutcome,
    onSignInWithPassword: suspend (email: String, password: String) -> SupabaseAuthOutcome,
    onSendPasswordReset: suspend (email: String) -> SupabaseSimpleOutcome,
    onContinueAsGuest: () -> Unit,
    onSaveCloudConfig: (url: String, anonKey: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val reducedMotion = LocalReducedMotion.current
    var step by rememberSaveable { mutableStateOf(AuthStep.WELCOME) }

    var email by rememberSaveable { mutableStateOf(authState.email) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var awaitingEmailConfirm by remember { mutableStateOf(false) }
    var showConfigSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = step != AuthStep.WELCOME) {
        errorMessage = null
        infoMessage = null
        awaitingEmailConfirm = false
        step = AuthStep.WELCOME
    }

    fun isValidEmail(raw: String): Boolean {
        val clean = raw.trim()
        val at = clean.indexOf('@')
        val dot = clean.lastIndexOf('.')
        return at > 0 && dot > at + 1 && dot < clean.lastIndex
    }

    fun friendlyAuthError(raw: String): String {
        val low = raw.lowercase()
        return when {
            "rate limit" in low || "over_email_send_rate_limit" in low ->
                "Email rate limit reached on free tier. Turn off \"Confirm email\" in Supabase Dashboard -> Providers -> Email for instant unlimited signups, or try again in a few minutes."
            "email not confirmed" in low ->
                "Please confirm your email first (click the confirmation link in Gmail), or disable \"Confirm email\" in Supabase Dashboard."
            "invalid login credentials" in low ->
                "Incorrect email or password. Double-check or tap Forgot password?"
            "already registered" in low ->
                "An account with this email already exists. Tap Sign in below."
            else -> raw
        }
    }

    fun triggerPasswordSignUp() {
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) {
            errorMessage = "Enter your name so we can personalize Cadence"
            return
        }
        if (!isValidEmail(cleanEmail)) {
            errorMessage = "Enter a valid email address"
            return
        }
        if (password.length < 6) {
            errorMessage = "Password must be at least 6 characters"
            return
        }
        if (!authState.isConfigured) {
            showConfigSheet = true
            return
        }
        errorMessage = null
        infoMessage = null
        awaitingEmailConfirm = false
        isBusy = true
        scope.launch {
            when (val res = onSignUpWithPassword(cleanEmail, password, cleanName)) {
                is SupabaseAuthOutcome.Authenticated -> infoMessage = null
                is SupabaseAuthOutcome.VerificationSent -> {
                    awaitingEmailConfirm = true
                    infoMessage = "Account created! Click the confirmation link sent to $cleanEmail, then tap Sign in below."
                }
                is SupabaseAuthOutcome.Error -> errorMessage = friendlyAuthError(res.message)
            }
            isBusy = false
        }
    }

    fun triggerPasswordSignIn() {
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            errorMessage = "Enter a valid email address"
            return
        }
        if (password.length < 6) {
            errorMessage = "Enter your password (at least 6 characters)"
            return
        }
        if (!authState.isConfigured) {
            showConfigSheet = true
            return
        }
        errorMessage = null
        infoMessage = null
        isBusy = true
        scope.launch {
            when (val res = onSignInWithPassword(cleanEmail, password)) {
                is SupabaseAuthOutcome.Authenticated -> infoMessage = null
                is SupabaseAuthOutcome.VerificationSent -> infoMessage = res.message
                is SupabaseAuthOutcome.Error -> errorMessage = friendlyAuthError(res.message)
            }
            isBusy = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF15151B), OshoColors.CanvasObsidian, OshoColors.CanvasObsidian)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        val swapMs = if (reducedMotion) 0 else CadenceTheme.motion.tabSwitchMs
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else if (targetState.ordinal >= initialState.ordinal) {
                    (slideInHorizontally { it / 5 } + fadeIn(tween(swapMs))) togetherWith
                        (slideOutHorizontally { -it / 6 } + fadeOut(tween(swapMs)))
                } else {
                    (slideInHorizontally { -it / 5 } + fadeIn(tween(swapMs))) togetherWith
                        (slideOutHorizontally { it / 6 } + fadeOut(tween(swapMs)))
                }
            },
            label = "cadenceAuthStep"
        ) { activeStep ->
            when (activeStep) {
                AuthStep.WELCOME -> {
                    var activeSlide by rememberSaveable { mutableIntStateOf(0) }
                    LaunchedEffect(reducedMotion) {
                        if (!reducedMotion) {
                            while (true) {
                                delay(3400L)
                                activeSlide = (activeSlide + 1) % WELCOME_STORY_SLIDES.size
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = OshoColors.SurfaceCardL1,
                                shape = RoundedCornerShape(11.dp),
                                border = BorderStroke(0.8.dp, OshoColors.TopSpecularRim),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(
                                text = "CADENCE",
                                color = Color.White,
                                fontFamily = PlusJakartaDisplayFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.2.sp
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            CadenceLivingWaveformStage(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp)
                            )

                            AnimatedContent(
                                targetState = WELCOME_STORY_SLIDES[activeSlide],
                                transitionSpec = {
                                    (fadeIn(tween(340)) + slideInVertically(tween(340)) { 14 }) togetherWith
                                        (fadeOut(tween(220)) + slideOutVertically(tween(220)) { -10 })
                                },
                                label = "welcomeStorySlide"
                            ) { slide ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = slide.eyebrow,
                                        color = OshoColors.TextTertiary,
                                        fontFamily = PlusJakartaDisplayFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.6.sp
                                    )
                                    Text(
                                        text = slide.title,
                                        color = Color.White,
                                        fontFamily = PlusJakartaDisplayFamily,
                                        fontSize = 31.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 36.sp,
                                        letterSpacing = (-0.7).sp
                                    )
                                    Text(
                                        text = slide.body,
                                        color = OshoColors.TextSecondary,
                                        fontFamily = InterBodyFamily,
                                        fontSize = 14.5.sp,
                                        lineHeight = 21.sp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WELCOME_STORY_SLIDES.indices.forEach { idx ->
                                    val selected = idx == activeSlide
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (selected) 24.dp else 7.dp,
                                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                                        label = "dotWidth"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) Color.White else OshoColors.SurfaceControlTint
                                            )
                                            .clickable { activeSlide = idx }
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(11.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CadencePrimaryWhiteButton(
                                text = "Create free account",
                                leadingIcon = Icons.AutoMirrored.Filled.ArrowForward,
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    awaitingEmailConfirm = false
                                    step = AuthStep.SIGN_UP
                                }
                            )

                            CadenceSecondaryDarkButton(
                                text = "Sign in to existing account",
                                leadingIcon = Icons.AutoMirrored.Filled.Login,
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    awaitingEmailConfirm = false
                                    step = AuthStep.SIGN_IN
                                }
                            )

                            TextButton(
                                onClick = onContinueAsGuest,
                                modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                            ) {
                                Text(
                                    text = "Continue as guest (Device only)",
                                    color = OshoColors.TextSecondary,
                                    fontFamily = InterBodyFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                AuthStep.SIGN_UP -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuthTopBackRow(
                            title = "CREATE CADENCE ACCOUNT",
                            onBack = {
                                errorMessage = null
                                infoMessage = null
                                awaitingEmailConfirm = false
                                step = AuthStep.WELCOME
                            }
                        )

                        Text(
                            text = "Start your archive",
                            color = Color.White,
                            fontFamily = PlusJakartaDisplayFamily,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "Create your free Cadence account with a password — zero OTP delays.",
                            color = OshoColors.TextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = {
                                displayName = it.take(32)
                                errorMessage = null
                            },
                            label = { Text("Your name") },
                            placeholder = { Text("e.g. Aarav", color = OshoColors.TextTertiary) },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = OshoColors.TextSecondary)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(14.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            label = { Text("Email address") },
                            placeholder = { Text("you@example.com", color = OshoColors.TextTertiary) },
                            leadingIcon = {
                                Icon(Icons.Default.Email, contentDescription = null, tint = OshoColors.TextSecondary)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            label = { Text("Create password") },
                            placeholder = { Text("Minimum 6 characters", color = OshoColors.TextTertiary) },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = OshoColors.TextSecondary)
                            },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = OshoColors.TextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { triggerPasswordSignUp() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        AuthBannerMessages(errorMessage = errorMessage, infoMessage = infoMessage)

                        if (awaitingEmailConfirm) {
                            CadencePrimaryWhiteButton(
                                text = "Confirmed — Sign in now",
                                leadingIcon = Icons.AutoMirrored.Filled.Login,
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    awaitingEmailConfirm = false
                                    step = AuthStep.SIGN_IN
                                }
                            )
                        } else {
                            CadencePrimaryWhiteButton(
                                text = "Create free account",
                                isLoading = isBusy,
                                onClick = { triggerPasswordSignUp() }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Already have an account?",
                                color = OshoColors.TextSecondary,
                                fontSize = 13.5.sp
                            )
                            TextButton(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    awaitingEmailConfirm = false
                                    step = AuthStep.SIGN_IN
                                }
                            ) {
                                Text(
                                    text = "Sign in",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                AuthStep.SIGN_IN -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AuthTopBackRow(
                            title = "SIGN IN TO CADENCE",
                            onBack = {
                                errorMessage = null
                                infoMessage = null
                                step = AuthStep.WELCOME
                            }
                        )

                        Text(
                            text = "Welcome back",
                            color = Color.White,
                            fontFamily = PlusJakartaDisplayFamily,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "Sign in with your email and password to restore your discourses, queue, bookmarks & recommendations.",
                            color = OshoColors.TextSecondary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            label = { Text("Email address") },
                            placeholder = { Text("you@example.com", color = OshoColors.TextTertiary) },
                            leadingIcon = {
                                Icon(Icons.Default.Email, contentDescription = null, tint = OshoColors.TextSecondary)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            label = { Text("Password") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = OshoColors.TextSecondary)
                            },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = OshoColors.TextSecondary
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { triggerPasswordSignIn() }),
                            shape = RoundedCornerShape(14.dp),
                            colors = authTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                enabled = !isBusy,
                                onClick = {
                                    val clean = email.trim()
                                    if (!isValidEmail(clean)) {
                                        errorMessage = "Enter your email first to receive a reset link"
                                        return@TextButton
                                    }
                                    if (!authState.isConfigured) {
                                        showConfigSheet = true
                                        return@TextButton
                                    }
                                    isBusy = true
                                    errorMessage = null
                                    scope.launch {
                                        when (val res = onSendPasswordReset(clean)) {
                                            is SupabaseSimpleOutcome.Success -> infoMessage = res.message
                                            is SupabaseSimpleOutcome.Error -> errorMessage = friendlyAuthError(res.message)
                                        }
                                        isBusy = false
                                    }
                                }
                            ) {
                                Text("Forgot password?", color = OshoColors.TextSecondary, fontSize = 13.sp)
                            }
                        }

                        AuthBannerMessages(errorMessage = errorMessage, infoMessage = infoMessage)

                        CadencePrimaryWhiteButton(
                            text = "Sign in",
                            isLoading = isBusy,
                            onClick = { triggerPasswordSignIn() }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "New to Cadence?",
                                color = OshoColors.TextSecondary,
                                fontSize = 13.5.sp
                            )
                            TextButton(
                                onClick = {
                                    errorMessage = null
                                    infoMessage = null
                                    awaitingEmailConfirm = false
                                    step = AuthStep.SIGN_UP
                                }
                            ) {
                                Text(
                                    text = "Create free account",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfigSheet) {
        CloudBackendConfigSheet(
            initialUrl = authState.configuredUrl,
            onSave = { url, key ->
                onSaveCloudConfig(url, key)
                showConfigSheet = false
            },
            onDismiss = { showConfigSheet = false }
        )
    }
}

@Composable
private fun CadenceLivingWaveformStage(
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val (phase, haloScale) = if (!reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "cadenceWave")
        val p by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
        val hs by infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "haloScale"
        )
        p to hs
    } else {
        0f to 1f
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .scale(haloScale)
                .clip(CircleShape)
                .border(0.8.dp, OshoColors.TopSpecularRim, CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0x16FFFFFF), Color.Transparent)
                    )
                )
        )
        Surface(
            color = OshoColors.SurfaceCardL1,
            shape = CircleShape,
            border = BorderStroke(1.dp, OshoColors.DividerHairline),
            modifier = Modifier.size(116.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val weights = remember { listOf(0.45f, 0.72f, 0.96f, 0.68f, 1.0f, 0.78f, 0.56f, 0.84f, 0.42f) }
                weights.forEachIndexed { idx, base ->
                    val wave = 0.38f + 0.62f * ((sin(phase + idx * 0.72f) + 1f) * 0.5f)
                    val barHeight = (14f + 42f * base * wave).dp
                    val barAlpha = 0.55f + 0.45f * wave
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = barAlpha))
                    )
                }
            }
        }
    }
}

@Composable
private fun CadencePrimaryWhiteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.78f),
        label = "primaryBtnScale"
    )
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = OshoColors.CanvasObsidian,
            disabledContainerColor = OshoColors.SurfaceControlTint,
            disabledContentColor = OshoColors.TextTertiary
        ),
        contentPadding = PaddingValues(vertical = 15.dp, horizontal = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
    ) {
        val inkColor = if (enabled && !isLoading) OshoColors.CanvasObsidian else OshoColors.TextSecondary
        if (isLoading) {
            CircularProgressIndicator(
                color = OshoColors.CanvasObsidian,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = text,
            color = inkColor,
            fontFamily = PlusJakartaDisplayFamily,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold
        )
        if (!isLoading && leadingIcon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = inkColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CadenceSecondaryDarkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.78f),
        label = "secondaryBtnScale"
    )
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        border = BorderStroke(1.dp, OshoColors.DividerHairline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = OshoColors.SurfaceCardL1,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(vertical = 15.dp, horizontal = 20.dp),
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = Color.White,
            fontFamily = PlusJakartaDisplayFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun CloudBackendConfigSheet(
    initialUrl: String,
    onSave: (url: String, anonKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var urlText by remember { mutableStateOf(initialUrl) }
    var keyText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    OshoBottomSheet(
        title = "Connect Cadence Cloud",
        subtitle = "Keep your talks, timestamps & custom playlists backed up everywhere",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OshoGroupedContainer {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Quick setup (Free Tier)",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "1. Create a free Supabase project & run docs/supabase_schema.sql in SQL Editor.\n2. Paste Project URL & Anon Public Key below.",
                        color = OshoColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            OutlinedTextField(
                value = urlText,
                onValueChange = {
                    urlText = it
                    validationError = null
                },
                label = { Text("Supabase Project URL") },
                placeholder = { Text("https://yourproject.supabase.co", color = OshoColors.TextTertiary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = authTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = keyText,
                onValueChange = {
                    keyText = it
                    validationError = null
                },
                label = { Text("Supabase Anon Key") },
                placeholder = { Text("eyJhbGciOiJIUzI1NiIs...", color = OshoColors.TextTertiary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = authTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    color = OshoColors.DestructiveCoral,
                    fontSize = 12.5.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OshoActionPill(
                    label = "Save Cloud Config",
                    filled = true,
                    icon = Icons.Default.CheckCircle,
                    onClick = {
                        val cleanUrl = urlText.trim()
                        val cleanKey = keyText.trim()
                        if (!cleanUrl.startsWith("https://") || cleanKey.length < 20) {
                            validationError = "Enter a valid https:// project URL and anon public key"
                        } else {
                            onSave(cleanUrl, cleanKey)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                OshoActionPill(
                    label = "Cancel",
                    filled = false,
                    onClick = onDismiss
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun MergeLocalDataSheet(
    isPending: Boolean = false,
    onMergeLocalIntoCloud: () -> Unit,
    onReplaceWithCloud: () -> Unit,
    onDeferChoice: () -> Unit = {}
) {
    var confirmReplace by remember { mutableStateOf(false) }
    OshoBottomSheet(
        title = "Sync Your Listening Library",
        subtitle = "This phone already has saved talks, bookmarks, or playlists. Choose what to keep:",
        onDismiss = { if (!isPending) onDeferChoice() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isPending) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = CadenceTheme.colors.accent,
                    trackColor = CadenceTheme.colors.divider
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                CadencePrimaryWhiteButton(
                    text = if (isPending) "Syncing Library..." else "Keep Phone + Cloud Together",
                    onClick = { if (!isPending) onMergeLocalIntoCloud() }
                )
                Text(
                    text = "Recommended — saves everything from this phone into your account so nothing is lost.",
                    color = OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!confirmReplace) {
                    CadenceSecondaryDarkButton(
                        text = "Use Only Cloud Account Data",
                        onClick = { if (!isPending) confirmReplace = true }
                    )
                    Text(
                        text = "Clears this phone's local guest history after verifying your cloud library is reachable.",
                        color = OshoColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                } else {
                    Text(
                        text = "Replace local library with your cloud account? Local phone-only playlists, bookmarks and progress will be removed.",
                        color = OshoColors.DestructiveCoral,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OshoActionPill(
                            label = "Cancel",
                            filled = false,
                            onClick = { if (!isPending) confirmReplace = false }
                        )
                        OshoActionPill(
                            label = if (isPending) "Verifying..." else "Replace Local Library",
                            filled = true,
                            onClick = {
                                if (!isPending) {
                                    confirmReplace = false
                                    onReplaceWithCloud()
                                }
                            }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OshoActionPill(
                    label = "Decide Later",
                    filled = false,
                    onClick = { if (!isPending) onDeferChoice() }
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun AuthTopBackRow(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(OshoColors.SurfaceCardL1),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = title,
            style = OshoTypography.meta,
            color = OshoColors.TextTertiary,
            letterSpacing = 1.4.sp
        )
    }
}

@Composable
private fun AuthBannerMessages(
    errorMessage: String?,
    infoMessage: String?
) {
    if (!errorMessage.isNullOrBlank()) {
        Surface(
            color = OshoColors.DestructiveCoral.copy(alpha = 0.14f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.7.dp, OshoColors.DestructiveCoral.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = errorMessage,
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
    if (!infoMessage.isNullOrBlank()) {
        Surface(
            color = OshoColors.SurfaceCardL1,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = infoMessage,
                color = Color.White,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = Color.White,
    unfocusedBorderColor = OshoColors.DividerHairline,
    focusedLabelColor = Color.White,
    unfocusedLabelColor = OshoColors.TextSecondary,
    cursorColor = Color.White
)
