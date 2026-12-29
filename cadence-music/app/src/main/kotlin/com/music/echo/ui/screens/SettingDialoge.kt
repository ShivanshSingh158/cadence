package echo.music.iad1tya.ui.screens
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.constants.AudioQualityKey
import echo.music.iad1tya.constants.DismissDesktopReleaseBannerKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.UseLoginForBrowse
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.ui.component.EchoSwitch
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.component.NothingSectionHeader
import echo.music.iad1tya.ui.component.NothingStatusPill
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingDialoge(
  onDismissRequest: () -> Unit,
  onNavigate: (String) -> Unit,
  homeViewModel: HomeViewModel,
) {
  val uriHandler = LocalUriHandler.current
  val (audioQuality) = rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.OPUS)
  val (innerTubeCookie, _) = rememberPreference(InnerTubeCookieKey, "")
  val isLoggedIn =
    remember(innerTubeCookie) {
      innerTubeCookie.isNotEmpty() && "SAPISID" in parseCookieString(innerTubeCookie)
    }

  val (accountEmail, _) = rememberPreference(AccountEmailKey, "")
  val accountName by homeViewModel.accountName.collectAsStateWithLifecycle()
  val accountImageUrl by homeViewModel.accountImageUrl.collectAsStateWithLifecycle()

  val (useLoginForBrowse, onUseLoginForBrowseChange) = rememberPreference(UseLoginForBrowse, true)
  val (ytmSync, onYtmSyncChange) = rememberPreference(YtmSyncKey, true)

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismissRequest,
    sheetState = sheetState,
    dragHandle = {
      if (isNothing) {
        Box(
          modifier =
            Modifier.padding(vertical = 12.dp)
              .size(width = 40.dp, height = 4.dp)
              .clip(CircleShape)
              .background(tokens.textMuted),
        )
      } else {
        BottomSheetDefaults.DragHandle()
      }
    },
    containerColor = if (isNothing) tokens.surface1 else MaterialTheme.colorScheme.surfaceContainer,
  ) {
    val primaryColor = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface
    val onSecondaryColor =
      if (isNothing) tokens.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(bottom = 12.dp, start = 16.dp, end = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Account Group
      Material3SettingsGroup(
        title = "Account",
        compact = true,
        items =
          buildList {
            add(
              Material3SettingsItem(
                title = { Text(if (isLoggedIn) accountName else "Anonymous") },
                description = {
                  Text(if (isLoggedIn) accountEmail.ifEmpty { "Logged In" } else "Not Logged In")
                },
                icon = painterResource(R.drawable.account),
                trailingContent =
                  if (isLoggedIn && !accountImageUrl.isNullOrBlank()) {
                    {
                      AsyncImage(
                        model = accountImageUrl,
                        contentDescription = "Profile Photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(40.dp).clip(CircleShape),
                      )
                    }
                  } else null,
                onClick = {
                  onDismissRequest()
                  if (isLoggedIn) onNavigate("settings/account") else onNavigate("login")
                },
              ),
            )
            add(
              Material3SettingsItem(
                title = {
                  Text(androidx.compose.ui.res.stringResource(R.string.ai_lyrics_translation))
                },
                description = {
                  Text(androidx.compose.ui.res.stringResource(R.string.setting_desc_ai))
                },
                customIcon = {
                  Text(
                    text = "Ai",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                  )
                },
                onClick = {
                  onDismissRequest()
                  onNavigate("settings/ai")
                },
              ),
            )
            add(
              Material3SettingsItem(
                title = { Text("Extensions") },
                description = { Text("Manage third-party content plugins") },
                icon =
                  androidx.compose.ui.res.painterResource(echo.music.iad1tya.R.drawable.extension),
                onClick = {
                  onDismissRequest()
                  onNavigate("settings/extensions")
                },
              ),
            )
          },
      )

      if (isLoggedIn) {
        Material3SettingsGroup(
          title = "Preferences",
          compact = true,
          items =
            listOf(
              Material3SettingsItem(
                title = { Text("Use Account for Browsing") },
                icon = painterResource(R.drawable.add_circle),
                trailingContent = {
                  EchoSwitch(
                    checked = useLoginForBrowse,
                    onCheckedChange = {
                      com.music.innertube.YouTube.useLoginForBrowse = it
                      onUseLoginForBrowseChange(it)
                    },
                  )
                },
                onClick = {
                  val newVal = !useLoginForBrowse
                  com.music.innertube.YouTube.useLoginForBrowse = newVal
                  onUseLoginForBrowseChange(newVal)
                },
              ),
              Material3SettingsItem(
                title = { Text("YouTube Music Sync") },
                icon = painterResource(R.drawable.cached),
                trailingContent = {
                  EchoSwitch(
                    checked = ytmSync,
                    onCheckedChange = onYtmSyncChange,
                  )
                },
                onClick = { onYtmSyncChange(!ytmSync) },
              ),
            ),
        )
      }

      Material3SettingsGroup(
        title = "App",
        compact = true,
        items =
          listOf(
            Material3SettingsItem(
              title = { Text(androidx.compose.ui.res.stringResource(R.string.settings)) },
              description = {
                Text(androidx.compose.ui.res.stringResource(R.string.setting_desc_settings_main))
              },
              icon = painterResource(R.drawable.settings),
              onClick = {
                onDismissRequest()
                onNavigate("settings")
              },
            ),
          ),
      )
    }
  }
}

@Composable
private fun DesktopReleaseBannerCard(
  onClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val staticShine = remember { androidx.compose.runtime.mutableFloatStateOf(-1f) }
  val staticBorder = remember { androidx.compose.runtime.mutableFloatStateOf(0.35f) }
  val shineProgressState: androidx.compose.runtime.State<Float>
  val borderAlphaState: androidx.compose.runtime.State<Float>
  if (budget.allowAnimatedGlow && !budget.isPlayerSheetOpen && budget.isLifecycleStarted && !budget.isReducedMotion) {
    val infiniteTransition = rememberInfiniteTransition(label = "DesktopReleaseShine")
    shineProgressState =
      infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "shineProgress",
      )
    borderAlphaState =
      infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
          ),
        label = "borderAlpha",
      )
  } else {
    shineProgressState = staticShine
    borderAlphaState = staticBorder
  }

  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val primary = MaterialTheme.colorScheme.primary
  val containerBg =
    if (isNothing) tokens.surface2 else MaterialTheme.colorScheme.surfaceContainerHigh
  val unitShineBrush =
    remember(primary) {
      Brush.linearGradient(
        colors =
          listOf(
            Color.Transparent,
            primary.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.14f),
            primary.copy(alpha = 0.14f),
            Color.Transparent,
          ),
        start = Offset(-0.35f, 0f),
        end = Offset(0.35f, 1f),
      )
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = containerBg,
    border =
      BorderStroke(
        1.dp,
        if (isNothing) tokens.border else primary.copy(alpha = 0.35f),
      ),
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .then(
            if (isNothing) {
              Modifier
            } else {
              Modifier.drawWithContent {
                drawContent()
                val w = size.width
                val h = size.height
                val p = shineProgressState.value
                if (p > -0.9f) {
                  val ba = borderAlphaState.value
                  drawRoundRect(
                    color = primary.copy(alpha = (ba - 0.35f).coerceAtLeast(0f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                  )
                  drawContext.canvas.save()
                  drawContext.transform.translate(left = w * p, top = 0f)
                  drawContext.transform.scale(scaleX = w, scaleY = h, pivot = Offset.Zero)
                  drawRect(brush = unitShineBrush, size = androidx.compose.ui.geometry.Size(1f, 1f))
                  drawContext.canvas.restore()
                }
              }
            },
          ),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(40.dp)
              .clip(CircleShape)
              .background(
                if (isNothing) tokens.surface1 else MaterialTheme.colorScheme.primaryContainer,
              )
              .then(
                if (isNothing) Modifier.border(1.dp, tokens.border, CircleShape) else Modifier,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            painter = painterResource(R.drawable.new_release),
            contentDescription = null,
            tint =
              if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "Desktop Client is Out",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(8.dp))
            if (isNothing) {
              NothingStatusPill(
                text = "NEW",
                showRedDot = true,
                containerColor = tokens.surface1,
                borderColor = NothingRed,
                contentColor = tokens.textPrimary,
              )
            } else {
              Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "NEW",
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  style =
                    MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 10.sp,
                    ),
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
          Spacer(Modifier.height(2.dp))
          val brandContext = androidx.compose.ui.platform.LocalContext.current
          Text(
            text = "${echo.music.iad1tya.utils.IconUtils.getActiveAppName(brandContext)} for your desktop",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.width(4.dp))
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(32.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.close),
            contentDescription = "Dismiss",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}
