package echo.music.iad1tya.ui.screens.home

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.echomusic.updater.CadenceLinks
import echo.music.iad1tya.models.AccountData
import echo.music.iad1tya.models.isSameAccount
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.ui.utils.safeOpenUri
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

private val ACCOUNT_AVATAR_PALETTE =
  listOf(
    Color(0xFF3E63DD), // Indigo
    Color(0xFF0F766E), // Teal
    Color(0xFFB45309), // Amber
    Color(0xFF9D174D), // Rose
    Color(0xFF6D28D9), // Violet
    Color(0xFF1D4ED8), // Blue
    Color(0xFF15803D), // Emerald
    Color(0xFFC2410C), // Burnt orange
  )

/**
 * Shared circular avatar used in both the Profile Drawer and Account Screen.
 * Renders the profile photo when available, or a deterministic per-account colored
 * initials badge so multiple accounts are always visually distinct.
 */
@Composable
fun AccountAvatar(
  name: String,
  imageUrl: String?,
  size: Dp,
  modifier: Modifier = Modifier,
  showActiveRing: Boolean = false,
  ringColor: Color = CadenceTokens.accent,
  seed: String = name,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val sizePx = with(density) { size.roundToPx().coerceAtLeast(64) }
  var imageFailed by remember(imageUrl) { mutableStateOf(false) }

  val cleanUrl = imageUrl?.takeIf { it.isNotBlank() && !imageFailed }
  val imageRequest =
    remember(cleanUrl, sizePx) {
      cleanUrl?.let {
        ImageRequest.Builder(context)
          .data(it)
          .size(sizePx * 2)
          .crossfade(220)
          .build()
      }
    }

  val initials =
    remember(name) {
      val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
      when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
      }
    }

  val fallbackBg =
    remember(seed) {
      val idx = abs(seed.ifBlank { "guest" }.hashCode()) % ACCOUNT_AVATAR_PALETTE.size
      ACCOUNT_AVATAR_PALETTE[idx]
    }

  val isGuest = name.isBlank() || name.equals("Guest", ignoreCase = true)

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(size)
        .then(
          if (showActiveRing) {
            Modifier.border(width = 2.dp, color = ringColor, shape = CircleShape)
              .padding(2.dp)
          } else {
            Modifier
          },
        )
        .clip(CircleShape)
        .background(
          if (isGuest) MaterialTheme.colorScheme.surfaceContainerHighest else fallbackBg,
        ),
  ) {
    if (imageRequest != null) {
      AsyncImage(
        model = imageRequest,
        contentDescription = name,
        contentScale = ContentScale.Crop,
        onError = { imageFailed = true },
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    } else if (isGuest) {
      Icon(
        imageVector = Icons.Rounded.Person,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(size * 0.52f),
      )
    } else {
      Text(
        text = initials,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = (size.value * 0.36f).sp,
        maxLines = 1,
      )
    }
  }
}

@Stable
class AccountDrawerState {
  var isOpen by mutableStateOf(false)
    private set

  var accountName by mutableStateOf("Guest")
    private set

  var accountImageUrl by mutableStateOf<String?>(null)
    private set

  fun open(name: String, imageUrl: String?) {
    accountName = name.ifBlank { "Guest" }
    accountImageUrl = imageUrl?.takeIf { it.isNotBlank() }
    isOpen = true
  }

  fun close() {
    isOpen = false
  }
}

val LocalAccountDrawer =
  staticCompositionLocalOf<AccountDrawerState> { AccountDrawerState() }

/**
 * Spotify-style left slide-in profile drawer overlaying the entire Scaffold
 * with 60fps graphicsLayer translation, collapsible inline account switcher,
 * staggered item reveals, swipe-left-to-dismiss, and spring physics.
 */
@Composable
fun AccountProfileDrawerOverlay(
  state: AccountDrawerState,
  onProfileClick: () -> Unit,
  onStatsClick: () -> Unit,
  onRecentsClick: () -> Unit,
  onUpdatesClick: () -> Unit = {},
  onSpotifyClick: () -> Unit = {},
  isSpotifyConnected: Boolean = false,
  spotifyAccountName: String = "",
  spotifyAccountAvatarUrl: String = "",
  isYtSignedIn: Boolean = false,
  isYtPremium: Boolean = false,
  ytPlanLabel: String? = null,
  hasAppUpdate: Boolean = false,
  onAppIconClick: () -> Unit = {},
  onSettingsClick: () -> Unit,
  savedAccounts: List<AccountData> = emptyList(),
  activeAccountName: String = "",
  activeDataSyncId: String = "",
  activeEmail: String = "",
  activeCookie: String = "",
  onSwitchAccount: (AccountData) -> Unit = {},
  onAddAccount: () -> Unit = {},
  pureBlack: Boolean = false,
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val haptic = com.music.echo.utils.LocalHapticHelper.current
  val scope = rememberCoroutineScope()
  val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
  val windowLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
  val drawerWidthDp =
    if (windowLayout.isCompactPhone) (screenWidthDp * 0.80f).coerceAtMost(320.dp)
    else (screenWidthDp * 0.34f).coerceIn(300.dp, 360.dp)
  val drawerWidthPx = with(density) { drawerWidthDp.toPx() }

  // 0f = fully closed (off-screen left), 1f = fully open
  val progress = remember { Animatable(0f) }
  var keepMounted by remember { mutableStateOf(false) }
  var isSwitcherExpanded by remember { mutableStateOf(false) }
  val dragChannel = remember { Channel<Float>(Channel.CONFLATED) }

  LaunchedEffect(dragChannel, drawerWidthPx) {
    for (dragAmount in dragChannel) {
      val next = (progress.value + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
      progress.snapTo(next)
    }
  }

  LaunchedEffect(state.isOpen) {
    if (state.isOpen) {
      keepMounted = true
      progress.animateTo(
        targetValue = 1f,
        animationSpec = CadenceMotion.drawerOpenSpring,
      )
    } else if (keepMounted) {
      progress.animateTo(
        targetValue = 0f,
        animationSpec = CadenceMotion.drawerCloseSpring,
      )
      isSwitcherExpanded = false
      keepMounted = false
    }
  }

  if (!keepMounted && !state.isOpen) return

  PredictiveBackHandler(enabled = state.isOpen) { backFlow ->
    try {
      backFlow.collect { event ->
        progress.snapTo((1f - event.progress.coerceIn(0f, 1f)).coerceIn(0f, 1f))
      }
      state.close()
    } catch (_: CancellationException) {
      if (state.isOpen) {
        scope.launch { progress.animateTo(1f, CadenceMotion.drawerOpenSpring) }
      }
    }
  }

  val closeAndRun: (() -> Unit) -> Unit = { action ->
    haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
    state.close()
    action()
  }

  // Theme-matched drawer & card surfaces via CadenceTokens
  val drawerBg = CadenceTokens.surfaceCard
  val cardBg = CadenceTokens.surfaceSheet
  val onSurface = CadenceTokens.textPrimary
  val onSurfaceVariant = CadenceTokens.textSecondary

  val matchedSavedAccount =
    remember(savedAccounts, activeDataSyncId, activeEmail, activeCookie) {
      savedAccounts.firstOrNull { it.isSameAccount(activeDataSyncId, activeEmail, activeCookie) }
    }
  val ytResolvedName =
    remember(state.accountName, activeAccountName, matchedSavedAccount, activeEmail, isYtSignedIn) {
      val stateValid = state.accountName.takeUnless { it.isBlank() || it.equals("Guest", ignoreCase = true) }
      val prefValid = activeAccountName.takeUnless { it.isBlank() || it.equals("Guest", ignoreCase = true) }
      val savedValid = matchedSavedAccount?.name?.takeUnless { it.isBlank() || it.equals("Guest", ignoreCase = true) }
      val emailPrefix = if (isYtSignedIn) activeEmail.substringBefore("@").trim().ifBlank { null } else null
      listOfNotNull(stateValid, prefValid, savedValid, emailPrefix).firstOrNull()?.trim().orEmpty()
    }
  val spotifyResolvedName = spotifyAccountName.trim()
  val hasYtAccount = isYtSignedIn || ytResolvedName.isNotBlank()
  val hasSpotifyAccount = isSpotifyConnected || spotifyResolvedName.isNotBlank()
  val isGuest = !hasYtAccount && !hasSpotifyAccount
  val effectiveName =
    when {
      ytResolvedName.isNotBlank() -> ytResolvedName
      spotifyResolvedName.isNotBlank() -> spotifyResolvedName
      isYtSignedIn -> "YouTube Music"
      isSpotifyConnected -> "Spotify"
      else -> "Cadence Music"
    }
  val effectiveImageUrl =
    state.accountImageUrl?.takeIf { it.isNotBlank() }
      ?: matchedSavedAccount?.avatarUrl?.takeIf { it.isNotBlank() }
      ?: spotifyAccountAvatarUrl.takeIf { it.isNotBlank() }
  val effectiveSubtitle =
    when {
      hasYtAccount && hasSpotifyAccount -> "YouTube Music · Spotify"
      hasYtAccount -> "View profile"
      hasSpotifyAccount -> "Spotify connected"
      else -> "Sign in to sync"
    }
  val otherAccounts =
    remember(savedAccounts, activeDataSyncId, activeEmail, activeCookie) {
      savedAccounts.filterNot { it.isSameAccount(activeDataSyncId, activeEmail, activeCookie) }
    }

  val chevronRotation by
    animateFloatAsState(
      targetValue = if (isSwitcherExpanded) 180f else 0f,
      animationSpec = CadenceMotion.pressScaleSpring,
      label = "switcherChevron",
    )

  val cardInteraction = remember { MutableInteractionSource() }

  val drawerLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
  val isDrawerRtl = drawerLayoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
  Box(
    modifier =
      Modifier.fillMaxSize()
        .pointerInput(drawerWidthPx, isDrawerRtl) {
          var dragAccum = 0f
          var accumAbsX = 0f
          var accumAbsY = 0f
          var axisLocked = false
          var ignoreDrag = false
          val edgePx = with(density) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.DOCK_EDGE_EXCLUSION_DP.dp.toPx() }
          val lockMinPx = with(density) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.AXIS_LOCK_MIN_DP.dp.toPx() }
          val velocityTracker = VelocityTracker()
          detectHorizontalDragGestures(
            onDragStart = { startOffset ->
              dragAccum = 0f
              accumAbsX = 0f
              accumAbsY = 0f
              axisLocked = false
              ignoreDrag = startOffset.x < edgePx || startOffset.x > (size.width - edgePx)
              velocityTracker.resetTracking()
            },
            onHorizontalDrag = { change, dragAmount ->
              if (ignoreDrag) return@detectHorizontalDragGestures
              if (!axisLocked) {
                accumAbsX += abs(dragAmount)
                accumAbsY += abs(change.position.y - change.previousPosition.y)
                if (accumAbsX < lockMinPx && accumAbsY < lockMinPx) return@detectHorizontalDragGestures
                if (accumAbsX >= accumAbsY * echo.music.iad1tya.ui.player.SwipeGesturePolicy.AXIS_LOCK_RATIO) {
                  axisLocked = true
                } else {
                  ignoreDrag = true
                  return@detectHorizontalDragGestures
                }
              }
              val logicalDelta = if (isDrawerRtl) -dragAmount else dragAmount
              velocityTracker.addPointerInputChange(change)
              dragAccum += logicalDelta
              dragChannel.trySend(logicalDelta)
            },
            onDragCancel = {
              ignoreDrag = false
              axisLocked = false
              velocityTracker.resetTracking()
              scope.launch {
                progress.animateTo(
                  if (state.isOpen) 1f else 0f,
                  CadenceMotion.drawerOpenSpring,
                )
              }
            },
            onDragEnd = {
              val wasActive = axisLocked && !ignoreDrag
              ignoreDrag = false
              axisLocked = false
              if (!wasActive) {
                velocityTracker.resetTracking()
                return@detectHorizontalDragGestures
              }
              val rawVelX = velocityTracker.calculateVelocity().x
              val velX = if (isDrawerRtl) -rawVelX else rawVelX
              velocityTracker.resetTracking()
              val velProgress = velX / drawerWidthPx
              val velDpPerSec = with(density) { velX.toDp().value }
              val dragThresholdPx = maxOf(drawerWidthPx * 0.28f, with(density) { 56.dp.toPx() })
              val projectedProgress = (1f + dragAccum / drawerWidthPx).coerceIn(0f, 1f)
              if (velDpPerSec < -850f || projectedProgress < 0.72f || dragAccum < -dragThresholdPx) {
                state.close()
                scope.launch {
                  progress.animateTo(
                    targetValue = 0f,
                    animationSpec = CadenceMotion.drawerCloseSpring,
                    initialVelocity = velProgress,
                  )
                }
              } else {
                scope.launch {
                  progress.animateTo(
                    targetValue = 1f,
                    animationSpec = CadenceMotion.drawerOpenSpring,
                    initialVelocity = velProgress,
                  )
                }
              }
            },
          )
        },
  ) {
    // Scrim behind drawer
    Box(
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer { alpha = (progress.value * 0.62f).coerceIn(0f, 0.62f) }
          .background(Color.Black)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { state.close() },
          ),
    )

    // Sliding panel
    Surface(
      color = drawerBg,
      shadowElevation = 18.dp,
      shape =
        if (windowLayout.isCompactPhone) androidx.compose.ui.graphics.RectangleShape
        else RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
      modifier =
        Modifier.fillMaxHeight()
          .width(drawerWidthDp)
          .widthIn(max = if (windowLayout.isCompactPhone) 320.dp else 360.dp)
          .graphicsLayer {
            translationX = -(1f - progress.value) * drawerWidthPx
          },
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 16.dp),
      ) {
        // Spotify-style expandable Profile Card
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 12.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(cardBg),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .cadencePressScale(cardInteraction, pressedScale = 0.985f)
                .clickable(
                  interactionSource = cardInteraction,
                  indication = null,
                ) {
                  closeAndRun(onProfileClick)
                }
                .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
          ) {
            AnimatedContent(
              targetState = effectiveName to effectiveImageUrl,
              transitionSpec = {
                fadeIn(tween(CadenceMotion.TabFadeInMs)) togetherWith fadeOut(tween(CadenceMotion.TabFadeOutMs))
              },
              label = "drawerActiveAvatar",
            ) { (name, imgUrl) ->
              AccountAvatar(
                name = if (isGuest) "Guest" else name,
                imageUrl = imgUrl,
                size = 44.dp,
                showActiveRing = !isGuest && otherAccounts.isNotEmpty(),
                seed = activeEmail.ifBlank { activeDataSyncId.ifBlank { name } },
              )
            }

            Spacer(Modifier.width(12.dp))

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
              Text(
                text = effectiveName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = effectiveSubtitle,
                fontSize = 12.sp,
                color = if (hasYtAccount && hasSpotifyAccount) CadenceBrandPalette.Mint else onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            if (isGuest) {
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Sign in",
                tint = onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp).size(20.dp),
              )
            } else {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(40.dp)
                    .clip(CircleShape)
                    .clickable {
                      haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
                      isSwitcherExpanded = !isSwitcherExpanded
                    },
              ) {
                Icon(
                  imageVector = Icons.Rounded.KeyboardArrowDown,
                  contentDescription = if (isSwitcherExpanded) "Collapse accounts" else "Switch accounts",
                  tint = onSurfaceVariant,
                  modifier =
                    Modifier.size(22.dp)
                      .graphicsLayer { rotationZ = chevronRotation },
                )
              }
            }
          }

          // Collapsible inline Spotify-style account switcher
          AnimatedVisibility(
            visible = !isGuest && isSwitcherExpanded,
            enter =
              expandVertically(
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 360f),
              ) + fadeIn(tween(CadenceMotion.TabFadeInMs)),
            exit =
              shrinkVertically(
                animationSpec = spring(dampingRatio = 0.94f, stiffness = 420f),
              ) + fadeOut(tween(CadenceMotion.TabFadeOutMs)),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.Top,
              modifier =
                Modifier.fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
            ) {
              otherAccounts.forEach { account ->
                val accountInteraction = remember { MutableInteractionSource() }
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier =
                    Modifier.width(56.dp)
                      .cadencePressScale(accountInteraction, pressedScale = 0.92f)
                      .clickable(
                        interactionSource = accountInteraction,
                        indication = null,
                      ) {
                        haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
                        state.close()
                        onSwitchAccount(account)
                      },
                ) {
                  AccountAvatar(
                    name = account.name,
                    imageUrl = account.avatarUrl,
                    size = 44.dp,
                    seed = account.email.ifBlank { account.dataSyncId.ifBlank { account.name } },
                  )
                  Spacer(Modifier.height(5.dp))
                  Text(
                    text = account.name.substringBefore(" ").ifBlank { account.name },
                    fontSize = 11.sp,
                    color = onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                  )
                }
              }

              // Circular "+ Add" tile (never truncated!)
              val addInteraction = remember { MutableInteractionSource() }
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier =
                  Modifier.width(76.dp)
                    .cadencePressScale(addInteraction, pressedScale = 0.92f)
                    .clickable(
                      interactionSource = addInteraction,
                      indication = null,
                    ) {
                      closeAndRun(onAddAccount)
                    },
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(44.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add account",
                    tint = onSurface,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                  text = "Add account",
                  fontSize = 11.sp,
                  color = onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }

        Spacer(Modifier.height(12.dp))

        // Compact, divider-free navigation items with subtle staggered reveal
        ProfileDrawerItem(
          icon = Icons.Outlined.ShowChart,
          label = "Listening stats",
          progressProvider = { progress.value },
          index = 0,
          onClick = { closeAndRun(onStatsClick) },
        )

        ProfileDrawerItem(
          icon = Icons.Outlined.History,
          label = "Recents",
          progressProvider = { progress.value },
          index = 1,
          onClick = { closeAndRun(onRecentsClick) },
        )

        ProfileDrawerItem(
          icon = Icons.Outlined.Palette,
          label = "App icon & name",
          progressProvider = { progress.value },
          index = 2,
          onClick = { closeAndRun(onAppIconClick) },
        )

        ProfileDrawerItem(
          icon = Icons.Outlined.Settings,
          label = "Settings and privacy",
          progressProvider = { progress.value },
          index = 3,
          onClick = { closeAndRun(onSettingsClick) },
        )

        Spacer(Modifier.weight(1f))

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
          Text(
            text = "Made by Shivansh ❤️",
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
            maxLines = 1,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "cadenceplay.vercel.app",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline,
            color = CadenceBrandPalette.Mint,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier =
              Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable {
                  haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
                  context.safeOpenUri(CadenceLinks.WEBSITE)
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ProfileDrawerItem(
  icon: ImageVector,
  label: String,
  progressProvider: () -> Float,
  index: Int,
  showGreenDot: Boolean = false,
  trailingContent: (@Composable () -> Unit)? = null,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val startThreshold = index * 0.08f

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .height(48.dp)
        .graphicsLayer {
          val raw = ((progressProvider() - startThreshold) / (1f - startThreshold)).coerceIn(0f, 1f)
          alpha = raw
          translationX = -(1f - raw) * 18f
        }
        .cadencePressScale(interactionSource, pressedScale = 0.98f)
        .clickable(
          interactionSource = interactionSource,
          onClick = onClick,
        )
        .padding(horizontal = 20.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint =
        if (showGreenDot) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.width(16.dp))
    Text(
      text = label,
      fontSize = 15.sp,
      fontWeight = FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (trailingContent != null) {
      trailingContent()
    } else if (showGreenDot) {
      Box(
        modifier =
          Modifier.size(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
      )
    }
  }
}
