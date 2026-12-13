package com.oshostream.app.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class UserProfile(
    val id: String,
    val name: String,
    val initials: String,
    val createdAtMs: Long,
    val isDefault: Boolean = false
)

/**
 * Portable ~5 KB taste snapshot ready for local backup / export and future Option C cloud sync.
 */
@Serializable
data class UserTasteSnapshot(
    val version: Int = 1,
    val profileId: String,
    val profileName: String,
    val generatedAtMs: Long,
    val hasCompletedOnboarding: Boolean,
    val onboardingLanguage: String,
    val onboardingThemes: List<String>,
    val onboardingAttentionMs: Long,
    val hindiRatio: Float,
    val topThemes: Map<String, Float>,
    val topCreators: Map<String, Float>,
    val attentionGlobalMedianMs: Long,
    val attentionVideoAudioRatio: Float,
    val followedChannels: List<String>,
    val savedSeriesSlugs: List<String>,
    val dislikedKeys: List<String>,
    val engagedPlaysCount: Int
)

/**
 * Manages isolated local user profiles so different listeners start from a clean slate
 * and accumulate their own Room DB, SharedPreferences taste vector, and disk caches.
 *
 * The built-in `"default"` profile preserves existing `"osho_stream.db"` and
 * `"osho_stream_prefs"` files seamlessly.
 */
class ProfileManager(context: Context) {

    private val registryPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(REGISTRY_PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        ensureDefaultProfileExists()
    }

    fun getProfiles(): List<UserProfile> {
        ensureDefaultProfileExists()
        val raw = registryPrefs.getString(KEY_PROFILES_JSON, null) ?: return listOf(defaultProfile())
        val parsed = runCatching { json.decodeFromString<List<UserProfile>>(raw) }.getOrNull()
        if (parsed.isNullOrEmpty()) return listOf(defaultProfile())
        return parsed.sortedWith(compareByDescending<UserProfile> { it.isDefault }.thenBy { it.createdAtMs })
    }

    fun getActiveProfileId(): String {
        val active = registryPrefs.getString(KEY_ACTIVE_PROFILE_ID, DEFAULT_PROFILE_ID)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_PROFILE_ID
        val profiles = getProfiles()
        return if (profiles.any { it.id == active }) active else DEFAULT_PROFILE_ID
    }

    fun getActiveProfile(): UserProfile {
        val activeId = getActiveProfileId()
        return getProfiles().firstOrNull { it.id == activeId } ?: defaultProfile()
    }

    fun setActiveProfile(profileId: String): UserProfile {
        val target = getProfiles().firstOrNull { it.id == profileId } ?: defaultProfile()
        registryPrefs.edit().putString(KEY_ACTIVE_PROFILE_ID, target.id).commit()
        return target
    }

    fun createProfile(rawName: String, activate: Boolean = true): UserProfile {
        val cleanName = rawName.trim().take(28).ifBlank { "Listener" }
        val existing = getProfiles()
        val slugBase = sanitizeProfileId(cleanName)
        var candidateId = "${slugBase}_${UUID.randomUUID().toString().take(6)}"
        while (existing.any { it.id == candidateId }) {
            candidateId = "${slugBase}_${UUID.randomUUID().toString().take(6)}"
        }
        val profile = UserProfile(
            id = candidateId,
            name = cleanName,
            initials = computeInitials(cleanName),
            createdAtMs = System.currentTimeMillis(),
            isDefault = false
        )
        saveProfiles(existing + profile)
        if (activate) {
            registryPrefs.edit().putString(KEY_ACTIVE_PROFILE_ID, profile.id).commit()
        }
        return profile
    }

    fun renameProfile(profileId: String, rawName: String): UserProfile? {
        val cleanName = rawName.trim().take(28)
        if (cleanName.isBlank()) return null
        val updated = getProfiles().map { p ->
            if (p.id == profileId) {
                p.copy(name = cleanName, initials = computeInitials(cleanName))
            } else p
        }
        saveProfiles(updated)
        return updated.firstOrNull { it.id == profileId }
    }

    fun deleteProfile(profileId: String, appContext: Context): Boolean {
        if (profileId == DEFAULT_PROFILE_ID) return false
        val remaining = getProfiles().filterNot { it.id == profileId }
        if (remaining.isEmpty()) return false
        saveProfiles(remaining)
        if (getActiveProfileId() == profileId) {
            registryPrefs.edit().putString(KEY_ACTIVE_PROFILE_ID, DEFAULT_PROFILE_ID).commit()
        }
        // Clean up isolated storage files for removed profile
        OshoDatabase.closeInstance(dbNameForProfile(profileId))
        appContext.deleteDatabase(dbNameForProfile(profileId))
        appContext.deleteSharedPreferences(prefsNameForProfile(profileId))
        appContext.filesDir.resolve(diskCacheFolderForProfile(profileId)).deleteRecursively()
        return true
    }

    private fun ensureDefaultProfileExists() {
        val raw = registryPrefs.getString(KEY_PROFILES_JSON, null)
        if (raw.isNullOrBlank()) {
            saveProfiles(listOf(defaultProfile()))
            if (!registryPrefs.contains(KEY_ACTIVE_PROFILE_ID)) {
                registryPrefs.edit().putString(KEY_ACTIVE_PROFILE_ID, DEFAULT_PROFILE_ID).apply()
            }
        }
    }

    private fun saveProfiles(profiles: List<UserProfile>) {
        registryPrefs.edit()
            .putString(KEY_PROFILES_JSON, json.encodeToString(profiles))
            .commit()
    }

    private fun defaultProfile(): UserProfile = UserProfile(
        id = DEFAULT_PROFILE_ID,
        name = "Personal",
        initials = "P",
        createdAtMs = 0L,
        isDefault = true
    )

    companion object {
        const val DEFAULT_PROFILE_ID = "default"
        private const val REGISTRY_PREFS_NAME = "osho_profiles_registry"
        private const val KEY_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"

        fun dbNameForProfile(profileId: String): String {
            return if (profileId == DEFAULT_PROFILE_ID || profileId.isBlank()) {
                "osho_stream.db"
            } else {
                "osho_stream_${sanitizeProfileId(profileId)}.db"
            }
        }

        fun prefsNameForProfile(profileId: String): String {
            return if (profileId == DEFAULT_PROFILE_ID || profileId.isBlank()) {
                "osho_stream_prefs"
            } else {
                "osho_prefs_${sanitizeProfileId(profileId)}"
            }
        }

        fun diskCacheFolderForProfile(profileId: String): String {
            return if (profileId == DEFAULT_PROFILE_ID || profileId.isBlank()) {
                "osho_disk_lru"
            } else {
                "osho_disk_lru_${sanitizeProfileId(profileId)}"
            }
        }

        fun sanitizeProfileId(raw: String): String {
            val cleaned = raw.lowercase()
                .replace(Regex("[^a-z0-9_]+"), "_")
                .trim('_')
                .take(24)
            return cleaned.ifBlank { "user" }
        }

        fun computeInitials(name: String): String {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "L"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts[0].first()}${parts[1].first()}".uppercase()
            }
        }
    }
}
