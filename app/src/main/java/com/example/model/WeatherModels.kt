package com.example.model

import android.graphics.Bitmap
import androidx.annotation.DrawableRes

enum class WeatherCondition(
    val title: String,
    val isDay: Boolean = true
) {
    SUNNY("Sunny", true),
    PARTLY_CLOUDY("Partly Cloudy", true),
    CLOUDY("Overcast", true),
    RAINY("Showers & Rain", true),
    STORMY("Thunderstorm", false),
    SNOWY("Snow Flurries", true),
    FOGGY("Misty Fog", true),
    CLEAR_NIGHT("Clear Night", false),
    SUNSET("Golden Sunset", true)
}

enum class NetworkConnectionType(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Mobile Data"),
    OTHER("Online"),
    OFFLINE("Offline")
}

data class LocationInfo(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val landmarkClusterDescription: String,
    val iconicLandmarks: List<String>,
    @param:DrawableRes val fallbackDrawableRes: Int? = null,
    val isCurrentLocation: Boolean = false
)

enum class SceneRealismMode(val label: String) {
    HUMANOID_STREETLIFE("Real Life & People"),
    CITY_LANDMARKS("3D Landmarks")
}

data class HourlyForecast(
    val time: String,
    val temperature: Double,
    val condition: WeatherCondition,
    val precipitationChance: Int
)

data class DailyForecast(
    val dayOfWeek: String,
    val condition: WeatherCondition,
    val minTemp: Double,
    val maxTemp: Double,
    val precipitationChance: Int,
    val uvIndexMax: Double = 0.0,
    val sunrise: String = "",
    val sunset: String = ""
)

data class WeatherData(
    val location: LocationInfo,
    val temperature: Double,
    val condition: WeatherCondition,
    val conditionDescription: String,
    val likelyNextCondition: WeatherCondition,
    val likelyNextSummary: String,
    val highTemp: Double,
    val lowTemp: Double,
    val feelsLike: Double,
    val humidity: Int,
    val windSpeed: Double,
    val windDirection: String,
    val uvIndex: Int,
    val pressure: Int,
    val visibility: Double,
    val airQualityIndex: Int,
    val sunrise: String,
    val sunset: String,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val isLive: Boolean = false,
    val lastUpdatedEpochMs: Long = System.currentTimeMillis(),
    val utcOffsetSeconds: Int = 0,
    val cloudCoverPercent: Int = 0,
    val precipitationMm: Double = 0.0,
    val pm25: Double = 0.0,
    val sunProgressFraction: Float = 0.55f
)

data class GeminiDioramaStyle(
    val skyTopColor: Long = 0xFF0284C7,
    val skyMidColor: Long = 0xFF38BDF8,
    val skyBottomColor: Long = 0xFF0F172A,
    val tintColor: Long = 0x00000000,
    val tintAlpha: Float = 0f,
    val glowColor: Long = 0xFF38BDF8,
    val contrast: Float = 1.0f,
    val brightness: Float = 0.0f,
    val windowGlow: Boolean = false,
    val highlightTag: String = "3D Landmark Showcase",
    val sceneCaption: String = ""
)

data class GeminiDioramaState(
    val isLoading: Boolean = false,
    val statusMessage: String = "Ready",
    val bitmap: Bitmap? = null,
    val promptUsed: String = "",
    val modelName: String = "gemini-2.5-flash-image",
    val landmarkNames: List<String> = emptyList(),
    val isUsingFallback: Boolean = true,
    val customStyle: GeminiDioramaStyle? = null,
    val generationCount: Int = 0,
    val error: String? = null
)

data class GeminiWeatherAdvice(
    val isLoading: Boolean = false,
    val outfitTip: String = "",
    val bestWindowTip: String = "",
    val landmarkTip: String = "",
    val summary: String = "",
    val error: String? = null
)

data class LocalDelicacy(
    val name: String,
    val category: String,
    val description: String,
    val weatherMatchNote: String,
    val whereToFind: String
)

data class LocalDelicaciesState(
    val isLoading: Boolean = false,
    val locationName: String = "",
    val delicacies: List<LocalDelicacy> = emptyList(),
    val isAiEnriched: Boolean = false,
    val error: String? = null
)

enum class MusicTrack(
    val displayName: String,
    val subtitle: String
) {
    LOFI_CHILL("Lo-Fi Chill", "Warm electric piano & soft groove"),
    COSMIC_DRIFT("Cosmic Drift", "Ethereal deep ambient synth pads"),
    SUNSET_GROOVE("Sunset Groove", "Golden Rhodes & mellow bells"),
    RAINY_LOUNGE("Rainy Lounge", "Nocturnal minor chords & mist")
}

data class MusicUiState(
    val isPlaying: Boolean = true,
    val selectedTrack: MusicTrack = MusicTrack.LOFI_CHILL,
    val volume: Float = 0.55f,
    val isExpanded: Boolean = false
)
