/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.EnableLastFMScrobblingKey
import echo.music.iad1tya.constants.LastFMSessionKey
import echo.music.iad1tya.constants.LastFMUseNowPlaying
import echo.music.iad1tya.constants.LastFMUseSendLikes
import echo.music.iad1tya.constants.LastFMUsernameKey
import echo.music.iad1tya.constants.ListenBrainzEnabledKey
import echo.music.iad1tya.constants.ListenBrainzTokenKey
import echo.music.iad1tya.constants.ScrobbleDelayPercentKey
import echo.music.iad1tya.constants.ScrobbleDelaySecondsKey
import echo.music.iad1tya.constants.ScrobbleMinSongDurationKey
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.utils.lastfm.LastFM
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.utils.reportException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFMSettingsScreen(navController: NavController) {
  val coroutineScope = rememberCoroutineScope()

  var lastfmUsername by rememberPreference(LastFMUsernameKey, "")
  var lastfmSession by rememberPreference(LastFMSessionKey, "")

  val isLoggedIn = remember(lastfmSession) { lastfmSession != "" }

  val (useNowPlaying, onUseNowPlayingChange) =
    rememberPreference(key = LastFMUseNowPlaying, defaultValue = false)

  val (useSendLikes, onUseSendLikes) =
    rememberPreference(key = LastFMUseSendLikes, defaultValue = false)

  val (lastfmScrobbling, onlastfmScrobblingChange) =
    rememberPreference(key = EnableLastFMScrobblingKey, defaultValue = false)

  val (scrobbleDelayPercent, onScrobbleDelayPercentChange) =
    rememberPreference(
      ScrobbleDelayPercentKey,
      defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
    )

  val (minTrackDuration, onMinTrackDurationChange) =
    rememberPreference(
      ScrobbleMinSongDurationKey,
      defaultValue = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
    )

  val (scrobbleDelaySeconds, onScrobbleDelaySecondsChange) =
    rememberPreference(
      ScrobbleDelaySecondsKey,
      defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS,
    )

  val (listenBrainzEnabled, onListenBrainzEnabledChange) =
    rememberPreference(ListenBrainzEnabledKey, defaultValue = false)
  val (listenBrainzToken, onListenBrainzTokenChange) =
    rememberPreference(ListenBrainzTokenKey, defaultValue = "")
  var showListenBrainzTokenDialog by rememberSaveable { mutableStateOf(false) }

  var showLoginDialog by rememberSaveable { mutableStateOf(false) }
  var isLoggingIn by rememberSaveable { mutableStateOf(false) }
  var loginError by rememberSaveable { mutableStateOf<String?>(null) }

  if (showLoginDialog) {
    var tempUsername by rememberSaveable { mutableStateOf("") }
    var tempPassword by remember { mutableStateOf("") }

    echo.music.iad1tya.ui.component.DefaultDialog(
      onDismiss = {
        if (!isLoggingIn) {
          showLoginDialog = false
          loginError = null
        }
      },
      title = { Text(stringResource(R.string.login)) },
      buttons = {
        TextButton(
          onClick = {
            if (!isLoggingIn) {
              showLoginDialog = false
              loginError = null
            }
          },
          enabled = !isLoggingIn,
        ) {
          Text(stringResource(R.string.cancel))
        }
        TextButton(
          onClick = {
            if (tempUsername.isBlank() || tempPassword.isBlank()) {
              loginError = "Please enter both username and password"
              return@TextButton
            }

            isLoggingIn = true
            loginError = null

            coroutineScope.launch(Dispatchers.IO) {
              try {
                LastFM.getMobileSession(tempUsername, tempPassword)
                  .onSuccess { auth ->
                    lastfmUsername = auth.session.name
                    lastfmSession = auth.session.key
                    LastFM.sessionKey = auth.session.key

                    // Switch back to main thread to update UI
                    coroutineScope.launch(Dispatchers.Main) {
                      isLoggingIn = false
                      showLoginDialog = false
                      loginError = null
                    }
                  }
                  .onFailure { exception ->
                    coroutineScope.launch(Dispatchers.Main) {
                      isLoggingIn = false
                      loginError =
                        when (exception) {
                          is LastFM.LastFmException -> {
                            when (exception.code) {
                              4 -> "Invalid username or password"
                              6 -> "Invalid parameters"
                              9 -> "Invalid session key"
                              10 -> "Invalid API key"
                              13 -> "Invalid method signature"
                              14 -> "Unauthorized token"
                              15 -> "Service temporarily unavailable"
                              else -> "Login failed: ${exception.message}"
                            }
                          }
                          else -> "Network error. Please check your connection."
                        }
                    }
                    reportException(exception)
                  }
              } catch (e: Exception) {
                coroutineScope.launch(Dispatchers.Main) {
                  isLoggingIn = false
                  loginError = "Unexpected error occurred"
                }
                reportException(e)
              }
            }
          },
          enabled = !isLoggingIn,
        ) {
          Text(stringResource(R.string.login))
        }
      },
    ) {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedTextField(
            value = tempUsername,
            onValueChange = {
              tempUsername = it
              loginError = null
            },
            label = { Text(stringResource(R.string.username)) },
            singleLine = true,
            enabled = !isLoggingIn,
          )
          OutlinedTextField(
            value = tempPassword,
            onValueChange = {
              tempPassword = it
              loginError = null
            },
            label = { Text(stringResource(R.string.password)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            enabled = !isLoggingIn,
          )

          // Show error message if login failed
          loginError?.let { error ->
            Text(
              text = error,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(top = 8.dp),
            )
          }

          // Show loading indicator
          if (isLoggingIn) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = stringResource(R.string.logging_in),
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
    }
  }

  var showMinTrackDurationDialog by rememberSaveable { mutableStateOf(false) }
  var showScrobbleDelayPercentDialog by rememberSaveable { mutableStateOf(false) }
  var showScrobbleDelaySecondsDialog by rememberSaveable { mutableStateOf(false) }

  CadenceSettingsScaffold(
    title = "Scrobbling",
    navController = navController,
  ) {
    item(key = "account_card") {
      SettingsGroupCard(title = stringResource(R.string.account)) {
        SettingsNavRow(
          icon = Icons.Outlined.AccountCircle,
          title = if (isLoggedIn) lastfmUsername else stringResource(R.string.not_logged_in),
          subtitle = if (isLoggedIn) "Last.fm connected" else "Sign in to scrobble your plays",
          showChevron = false,
          onClick = { if (!isLoggedIn) showLoginDialog = true },
          trailingContent = {
            if (isLoggedIn) {
              OutlinedButton(
                onClick = {
                  lastfmSession = ""
                  lastfmUsername = ""
                  LastFM.sessionKey = null
                },
              ) {
                Text(stringResource(R.string.action_logout))
              }
            } else {
              OutlinedButton(onClick = { showLoginDialog = true }) {
                Text(stringResource(R.string.action_login))
              }
            }
          },
        )
      }
    }

    item(key = "lastfm_card") {
      SettingsGroupCard(title = "Last.fm") {
        SettingsSwitchRow(
          title = stringResource(R.string.enable_scrobbling),
          description = "Send finished songs to your Last.fm profile",
          checked = lastfmScrobbling,
          onCheckedChange = onlastfmScrobblingChange,
          enabled = isLoggedIn,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = stringResource(R.string.lastfm_now_playing),
          description = "Show the song you're currently playing on Last.fm",
          checked = useNowPlaying,
          onCheckedChange = onUseNowPlayingChange,
          enabled = isLoggedIn && lastfmScrobbling,
        )
        SettingsGroupDivider()
        SettingsSwitchRow(
          title = stringResource(R.string.last_fm_send_likes),
          description = stringResource(R.string.last_fm_send_likes_description),
          checked = useSendLikes,
          onCheckedChange = onUseSendLikes,
          enabled = isLoggedIn,
        )
      }
    }

    item(key = "thresholds_wrapper") {
      if (showMinTrackDurationDialog) {
        var tempMinTrackDuration by remember { mutableIntStateOf(minTrackDuration) }

        DefaultDialog(
          onDismiss = {
            tempMinTrackDuration = minTrackDuration
            showMinTrackDurationDialog = false
          },
          buttons = {
            TextButton(
              onClick = { tempMinTrackDuration = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION },
            ) {
              Text(stringResource(R.string.reset))
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
              onClick = {
                tempMinTrackDuration = minTrackDuration
                showMinTrackDurationDialog = false
              },
            ) {
              Text(stringResource(android.R.string.cancel))
            }
            TextButton(
              onClick = {
                onMinTrackDurationChange(tempMinTrackDuration)
                showMinTrackDurationDialog = false
              },
            ) {
              Text(stringResource(android.R.string.ok))
            }
          },
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
          ) {
            Text(
              text = stringResource(R.string.scrobble_min_track_duration),
              style = MaterialTheme.typography.headlineSmall,
              modifier = Modifier.padding(bottom = 16.dp),
            )

            Text(
              text = makeTimeString((tempMinTrackDuration * 1000).toLong()),
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.padding(bottom = 16.dp),
            )

            Slider(
              value = tempMinTrackDuration.toFloat(),
              onValueChange = { tempMinTrackDuration = it.toInt() },
              valueRange = 10f..60f,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      if (showScrobbleDelayPercentDialog) {
        var tempScrobbleDelayPercent by remember { mutableFloatStateOf(scrobbleDelayPercent) }

        DefaultDialog(
          onDismiss = {
            tempScrobbleDelayPercent = scrobbleDelayPercent
            showScrobbleDelayPercentDialog = false
          },
          buttons = {
            TextButton(
              onClick = { tempScrobbleDelayPercent = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT },
            ) {
              Text(stringResource(R.string.reset))
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
              onClick = {
                tempScrobbleDelayPercent = scrobbleDelayPercent
                showScrobbleDelayPercentDialog = false
              },
            ) {
              Text(stringResource(android.R.string.cancel))
            }
            TextButton(
              onClick = {
                onScrobbleDelayPercentChange(tempScrobbleDelayPercent)
                showScrobbleDelayPercentDialog = false
              },
            ) {
              Text(stringResource(android.R.string.ok))
            }
          },
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
          ) {
            Text(
              text = stringResource(R.string.scrobble_delay_percent),
              style = MaterialTheme.typography.headlineSmall,
              modifier = Modifier.padding(bottom = 16.dp),
            )

            Text(
              text =
                stringResource(
                  R.string.sensitivity_percentage,
                  (tempScrobbleDelayPercent * 100).roundToInt(),
                ),
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.padding(bottom = 16.dp),
            )

            Slider(
              value = tempScrobbleDelayPercent,
              onValueChange = { tempScrobbleDelayPercent = it },
              valueRange = 0.3f..0.95f,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      if (showScrobbleDelaySecondsDialog) {
        var tempScrobbleDelaySeconds by remember { mutableIntStateOf(scrobbleDelaySeconds) }

        DefaultDialog(
          onDismiss = {
            tempScrobbleDelaySeconds = scrobbleDelaySeconds
            showScrobbleDelaySecondsDialog = false
          },
          buttons = {
            TextButton(
              onClick = { tempScrobbleDelaySeconds = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS },
            ) {
              Text(stringResource(R.string.reset))
            }

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
              onClick = {
                tempScrobbleDelaySeconds = scrobbleDelaySeconds
                showScrobbleDelaySecondsDialog = false
              },
            ) {
              Text(stringResource(android.R.string.cancel))
            }
            TextButton(
              onClick = {
                onScrobbleDelaySecondsChange(tempScrobbleDelaySeconds)
                showScrobbleDelaySecondsDialog = false
              },
            ) {
              Text(stringResource(android.R.string.ok))
            }
          },
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
          ) {
            Text(
              text = "Minimum listening time",
              style = MaterialTheme.typography.headlineSmall,
              modifier = Modifier.padding(bottom = 16.dp),
            )

            Text(
              text = makeTimeString((tempScrobbleDelaySeconds * 1000).toLong()),
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.padding(bottom = 16.dp),
            )

            Slider(
              value = tempScrobbleDelaySeconds.toFloat(),
              onValueChange = { tempScrobbleDelaySeconds = it.toInt() },
              valueRange = 30f..360f,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      SettingsGroupCard(title = stringResource(R.string.scrobbling_configuration)) {
        SettingsNavRow(
          icon = Icons.Outlined.Timer,
          title = stringResource(R.string.scrobble_min_track_duration),
          subtitle = makeTimeString((minTrackDuration * 1000).toLong()),
          onClick = { showMinTrackDurationDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Timer,
          title = stringResource(R.string.scrobble_delay_percent),
          subtitle =
            stringResource(
              R.string.sensitivity_percentage,
              (scrobbleDelayPercent * 100).roundToInt(),
            ),
          onClick = { showScrobbleDelayPercentDialog = true },
        )
        SettingsGroupDivider(insetStartDp = 52)
        SettingsNavRow(
          icon = Icons.Outlined.Timer,
          title = "Minimum listening time",
          subtitle = makeTimeString((scrobbleDelaySeconds * 1000).toLong()),
          onClick = { showScrobbleDelaySecondsDialog = true },
        )
      }
    }

    item(key = "listenbrainz_card") {
      if (showListenBrainzTokenDialog) {
      var tempToken by remember { mutableStateOf(listenBrainzToken) }
      DefaultDialog(
        onDismiss = { showListenBrainzTokenDialog = false },
        title = { Text("ListenBrainz user token") },
        buttons = {
          if (listenBrainzToken.isNotBlank()) {
            TextButton(
              onClick = {
                onListenBrainzTokenChange("")
                showListenBrainzTokenDialog = false
              },
            ) {
              Text("Clear")
            }
          }
          Spacer(modifier = Modifier.weight(1f))
          TextButton(onClick = { showListenBrainzTokenDialog = false }) {
            Text(stringResource(android.R.string.cancel))
          }
          TextButton(
            onClick = {
              onListenBrainzTokenChange(tempToken.trim())
              showListenBrainzTokenDialog = false
            },
          ) {
            Text(stringResource(android.R.string.ok))
          }
        },
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = tempToken,
            onValueChange = { tempToken = it },
            label = { Text("User token") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            text = "Paste your token from listenbrainz.org/settings. Pauses automatically when Pause history or Data saver is on.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

      SettingsGroupCard(title = "ListenBrainz") {
        SettingsSwitchRow(
          title = "Enable ListenBrainz",
          description = "Submit now playing and finished tracks (pauses with Pause history & Data saver)",
          checked = listenBrainzEnabled,
          onCheckedChange = { enabled ->
            if (listenBrainzToken.isNotBlank() || !enabled) {
              onListenBrainzEnabledChange(enabled)
            } else {
              showListenBrainzTokenDialog = true
            }
          },
          enabled = true,
        )
        SettingsGroupDivider()
        SettingsNavRow(
          icon = Icons.Outlined.Key,
          title = "User token",
          subtitle = if (listenBrainzToken.isNotBlank()) "Token configured" else "Not set — tap to enter token",
          onClick = { showListenBrainzTokenDialog = true },
        )
      }
    }
  }
}
