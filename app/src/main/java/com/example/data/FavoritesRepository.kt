package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.model.LocationInfo
import com.example.model.MusicTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "weather_diorama_prefs")

class FavoritesRepository(private val context: Context) {

    private val favoritesKey = stringPreferencesKey("favorite_cities_json")
    private val lastLocationKey = stringPreferencesKey("last_selected_location_json")
    private val isCelsiusKey = booleanPreferencesKey("is_celsius")
    private val musicPlayingKey = booleanPreferencesKey("music_playing")
    private val musicTrackKey = stringPreferencesKey("music_track")
    private val musicVolumeKey = floatPreferencesKey("music_volume")

    val favoriteLocationsFlow: Flow<List<LocationInfo>> = context.userPrefsDataStore.data.map { prefs ->
        decodeLocations(prefs[favoritesKey] ?: "[]")
    }

    val lastSelectedLocationFlow: Flow<LocationInfo?> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[lastLocationKey] ?: return@map null
        decodeSingleLocation(raw)
    }

    val isCelsiusFlow: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[isCelsiusKey] ?: true
    }

    val musicPlayingFlow: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[musicPlayingKey] ?: true
    }

    val musicTrackFlow: Flow<MusicTrack> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[musicTrackKey] ?: MusicTrack.LOFI_CHILL.name
        runCatching { MusicTrack.valueOf(raw) }.getOrDefault(MusicTrack.LOFI_CHILL)
    }

    val musicVolumeFlow: Flow<Float> = context.userPrefsDataStore.data.map { prefs ->
        prefs[musicVolumeKey] ?: 0.55f
    }

    suspend fun saveLastSelectedLocation(location: LocationInfo) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[lastLocationKey] = encodeLocation(location).toString()
        }
    }

    suspend fun toggleFavorite(location: LocationInfo) {
        context.userPrefsDataStore.edit { prefs ->
            val current = decodeLocations(prefs[favoritesKey] ?: "[]").toMutableList()
            val existingIdx = current.indexOfFirst {
                it.name.equals(location.name, ignoreCase = true) &&
                    it.country.equals(location.country, ignoreCase = true)
            }
            if (existingIdx >= 0) {
                current.removeAt(existingIdx)
            } else {
                current.add(0, location)
            }
            prefs[favoritesKey] = encodeLocations(current)
        }
    }

    suspend fun setCelsius(isCelsius: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[isCelsiusKey] = isCelsius
        }
    }

    suspend fun setMusicPlaying(playing: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[musicPlayingKey] = playing
        }
    }

    suspend fun setMusicTrack(track: MusicTrack) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[musicTrackKey] = track.name
        }
    }

    suspend fun setMusicVolume(volume: Float) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[musicVolumeKey] = volume.coerceIn(0f, 1f)
        }
    }

    private fun encodeLocation(loc: LocationInfo): JSONObject {
        return JSONObject().apply {
            put("name", loc.name)
            put("country", loc.country)
            put("latitude", loc.latitude)
            put("longitude", loc.longitude)
            put("desc", loc.landmarkClusterDescription)
            put("landmarks", JSONArray(loc.iconicLandmarks))
            put("isCurrent", loc.isCurrentLocation)
        }
    }

    private fun encodeLocations(list: List<LocationInfo>): String {
        val array = JSONArray()
        list.forEach { loc -> array.put(encodeLocation(loc)) }
        return array.toString()
    }

    private fun decodeSingleLocation(jsonStr: String): LocationInfo? {
        return try {
            decodeLocationObject(JSONObject(jsonStr))
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeLocations(jsonStr: String): List<LocationInfo> {
        return try {
            val array = JSONArray(jsonStr)
            (0 until array.length()).map { i ->
                decodeLocationObject(array.getJSONObject(i))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun decodeLocationObject(obj: JSONObject): LocationInfo {
        val landmarksJson = obj.optJSONArray("landmarks")
        val landmarks = if (landmarksJson != null) {
            (0 until landmarksJson.length()).map { j -> landmarksJson.getString(j) }
        } else emptyList()
        val name = obj.getString("name")
        return LocationInfo(
            name = name,
            country = obj.optString("country", ""),
            latitude = obj.getDouble("latitude"),
            longitude = obj.getDouble("longitude"),
            landmarkClusterDescription = obj.optString("desc", ""),
            iconicLandmarks = landmarks,
            fallbackDrawableRes = resolvePresetDrawable(name),
            isCurrentLocation = obj.optBoolean("isCurrent", false)
        )
    }

    private fun resolvePresetDrawable(cityName: String): Int? {
        return when (cityName.trim().lowercase()) {
            "paris" -> R.drawable.diorama_paris_cluster
            "tokyo" -> R.drawable.diorama_tokyo_cluster
            "new york" -> R.drawable.diorama_ny_cluster
            "london" -> R.drawable.diorama_london_cluster
            "san francisco" -> R.drawable.diorama_sf_cluster
            "dubai" -> R.drawable.diorama_dubai_cluster
            "sydney" -> R.drawable.diorama_sydney_cluster
            "rome" -> R.drawable.diorama_rome_cluster
            else -> null
        }
    }
}
