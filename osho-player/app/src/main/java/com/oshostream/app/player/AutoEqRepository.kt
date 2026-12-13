package com.oshostream.app.player

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AutoEqProfile(
    val name: String,
    val brand: String,
    val type: String,
    val bands10: List<Float>
)

/**
 * Loads bundled open-source AutoEq headphone acoustic target compensation curves from assets
 * and filters them cleanly in-memory for the 10-band Equalizer sheet.
 */
object AutoEqRepository {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedProfiles: List<AutoEqProfile>? = null

    fun parseJson(rawJson: String): List<AutoEqProfile> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<AutoEqProfile>>(rawJson)
                .filter { it.name.isNotBlank() && it.bands10.size == 10 }
        }.getOrDefault(emptyList())
    }

    fun getProfiles(context: Context): List<AutoEqProfile> {
        cachedProfiles?.let { return it }
        val loaded = runCatching {
            context.assets.open("autoeq_popular.json").bufferedReader().use { parseJson(it.readText()) }
        }.getOrDefault(emptyList())
        cachedProfiles = loaded
        return loaded
    }

    fun searchProfiles(profiles: List<AutoEqProfile>, query: String): List<AutoEqProfile> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return profiles
        return profiles.filter {
            it.name.lowercase().contains(q) ||
                it.brand.lowercase().contains(q) ||
                it.type.lowercase().contains(q)
        }
    }
}
