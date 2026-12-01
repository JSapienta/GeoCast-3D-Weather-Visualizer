package com.example.data

import com.example.R
import com.example.model.DailyForecast
import com.example.model.HourlyForecast
import com.example.model.LocationInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

class WeatherRepository {

    private data class CachedWeather(
        val data: WeatherData,
        val timestampMs: Long
    )

    private val weatherCache = ConcurrentHashMap<String, CachedWeather>()
    private val cacheTtlMs = 5 * 60 * 1000L

    val popularLocations = listOf(
        LocationInfo(
            name = "Paris",
            country = "France",
            latitude = 48.8566,
            longitude = 2.3522,
            landmarkClusterDescription = "Eiffel Tower, Louvre Pyramid, Arc de Triomphe, and Notre-Dame miniature diorama cluster",
            iconicLandmarks = listOf("Eiffel Tower", "Louvre Pyramid", "Arc de Triomphe", "Notre-Dame"),
            fallbackDrawableRes = R.drawable.diorama_paris_cluster
        ),
        LocationInfo(
            name = "Tokyo",
            country = "Japan",
            latitude = 35.6762,
            longitude = 139.6503,
            landmarkClusterDescription = "Tokyo Tower, Senso-ji Temple Pagoda, Shibuya Sky, and Mount Fuji in backdrop",
            iconicLandmarks = listOf("Tokyo Tower", "Senso-ji Pagoda", "Shibuya Sky", "Mt. Fuji"),
            fallbackDrawableRes = R.drawable.diorama_tokyo_cluster
        ),
        LocationInfo(
            name = "New York",
            country = "USA",
            latitude = 40.7128,
            longitude = -74.0060,
            landmarkClusterDescription = "Empire State Building, Chrysler Building, Statue of Liberty, and Brooklyn Bridge cluster",
            iconicLandmarks = listOf("Empire State", "Statue of Liberty", "Chrysler Building", "Brooklyn Bridge"),
            fallbackDrawableRes = R.drawable.diorama_ny_cluster
        ),
        LocationInfo(
            name = "London",
            country = "UK",
            latitude = 51.5074,
            longitude = -0.1278,
            landmarkClusterDescription = "Big Ben Elizabeth Tower, Tower Bridge, London Eye, and The Shard horizontal cluster",
            iconicLandmarks = listOf("Big Ben", "Tower Bridge", "London Eye", "The Shard"),
            fallbackDrawableRes = R.drawable.diorama_london_cluster
        ),
        LocationInfo(
            name = "San Francisco",
            country = "USA",
            latitude = 37.7749,
            longitude = -122.4194,
            landmarkClusterDescription = "Golden Gate Bridge, Transamerica Pyramid, Coit Tower, and Cable Car miniature skyline",
            iconicLandmarks = listOf("Golden Gate Bridge", "Transamerica Pyramid", "Coit Tower", "Bay Bridge"),
            fallbackDrawableRes = R.drawable.diorama_sf_cluster
        ),
        LocationInfo(
            name = "Dubai",
            country = "UAE",
            latitude = 25.2048,
            longitude = 55.2708,
            landmarkClusterDescription = "Burj Khalifa spire, Burj Al Arab sail, Dubai Frame, and Museum of the Future cluster",
            iconicLandmarks = listOf("Burj Khalifa", "Burj Al Arab", "Dubai Frame", "Museum of Future"),
            fallbackDrawableRes = R.drawable.diorama_dubai_cluster
        ),
        LocationInfo(
            name = "Sydney",
            country = "Australia",
            latitude = -33.8688,
            longitude = 151.2093,
            landmarkClusterDescription = "Sydney Opera House shells, Harbour Bridge arch, and Sydney Tower cluster",
            iconicLandmarks = listOf("Opera House", "Harbour Bridge", "Sydney Tower", "Darling Harbour"),
            fallbackDrawableRes = R.drawable.diorama_sydney_cluster
        ),
        LocationInfo(
            name = "Cairo",
            country = "Egypt",
            latitude = 30.0444,
            longitude = 31.2357,
            landmarkClusterDescription = "Great Pyramids of Giza, Sphinx, Cairo Tower, and Citadel horizontal cluster",
            iconicLandmarks = listOf("Giza Pyramids", "Great Sphinx", "Cairo Tower", "Citadel"),
            fallbackDrawableRes = null
        ),
        LocationInfo(
            name = "Rome",
            country = "Italy",
            latitude = 41.9028,
            longitude = 12.4964,
            landmarkClusterDescription = "Colosseum stone arches, St. Peter's Dome, Pantheon, and Altare della Patria cluster",
            iconicLandmarks = listOf("Colosseum", "St. Peter's Dome", "Pantheon", "Trevi Fountain"),
            fallbackDrawableRes = R.drawable.diorama_rome_cluster
        )
    )

    suspend fun searchLocation(query: String): List<LocationInfo> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext popularLocations

        val presetMatches = popularLocations.filter {
            it.name.contains(trimmed, ignoreCase = true) || it.country.contains(trimmed, ignoreCase = true)
        }

        // Always query Open-Meteo Geocoding for accurate global cities & towns (plus merge presets)
        try {
            val encodedQuery = java.net.URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedQuery&count=6&language=en&format=json"
            val request = Request.Builder().url(url).build()
            HttpClientProvider.weatherClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string() ?: "{}")
                    val results = json.optJSONArray("results")
                    if (results != null && results.length() > 0) {
                        val list = mutableListOf<LocationInfo>()
                        list.addAll(presetMatches)
                        for (i in 0 until results.length()) {
                            val item = results.getJSONObject(i)
                            val name = item.getString("name")
                            val admin1 = item.optString("admin1", "")
                            val countryRaw = item.optString("country", "")
                            val country = if (admin1.isNotBlank() && !admin1.equals(name, ignoreCase = true)) {
                                "$admin1, $countryRaw".trimEnd(',', ' ')
                            } else {
                                countryRaw
                            }
                            val lat = item.getDouble("latitude")
                            val lon = item.getDouble("longitude")
                            val alreadyInPresets = list.any {
                                it.name.equals(name, ignoreCase = true) &&
                                    kotlin.math.abs(it.latitude - lat) < 0.25 &&
                                    kotlin.math.abs(it.longitude - lon) < 0.25
                            }
                            if (!alreadyInPresets) {
                                list.add(
                                    LocationInfo(
                                        name = name,
                                        country = country,
                                        latitude = lat,
                                        longitude = lon,
                                        landmarkClusterDescription = "$name architectural landmarks and vibrant neighborhood skyline",
                                        iconicLandmarks = listOf("$name Center", "Local District", "Skyline View")
                                    )
                                )
                            }
                        }
                        if (list.isNotEmpty()) return@withContext list
                    }
                }
            }
        } catch (_: Exception) {
            // fallback to preset matches
        }

        presetMatches
    }

    suspend fun getWeatherData(
        location: LocationInfo,
        forceRefresh: Boolean = false
    ): WeatherData = withContext(Dispatchers.IO) {
        val cacheKey = "${location.name}_${"%.3f".format(Locale.US, location.latitude)}_${"%.3f".format(Locale.US, location.longitude)}"
        if (!forceRefresh) {
            val cached = weatherCache[cacheKey]
            if (cached != null && (System.currentTimeMillis() - cached.timestampMs) < cacheTtlMs) {
                return@withContext cached.data
            }
        }

        try {
            val (forecastJsonStr, aqiPair) = coroutineScope {
                val forecastDeferred = async { fetchForecastJson(location.latitude, location.longitude) }
                val aqiDeferred = async { fetchLiveAirQuality(location.latitude, location.longitude) }
                forecastDeferred.await() to aqiDeferred.await()
            }

            if (forecastJsonStr != null) {
                val parsed = parseForecastResponse(
                    bodyString = forecastJsonStr,
                    location = location,
                    aqi = aqiPair.first,
                    pm25 = aqiPair.second
                )
                if (parsed != null) {
                    weatherCache[cacheKey] = CachedWeather(parsed, System.currentTimeMillis())
                    return@withContext parsed
                }
            }
        } catch (_: Exception) {
            // Fall through to cache or curated fallback
        }

        weatherCache[cacheKey]?.data ?: getCuratedWeather(location)
    }

    private fun fetchForecastJson(lat: Double, lon: Double): String? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,cloud_cover,surface_pressure,wind_speed_10m,wind_direction_10m,uv_index,visibility,is_day" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,uv_index_max,sunrise,sunset" +
            "&timezone=auto"
        val request = Request.Builder().url(url).build()
        return try {
            HttpClientProvider.weatherClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchLiveAirQuality(lat: Double, lon: Double): Pair<Int, Double> {
        val url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=us_aqi,pm2_5"
        val request = Request.Builder().url(url).build()
        return try {
            HttpClientProvider.weatherClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return 28 to 6.5
                val json = JSONObject(response.body?.string() ?: "{}")
                val cur = json.optJSONObject("current") ?: return 28 to 6.5
                val aqi = cur.optInt("us_aqi", 28).coerceAtLeast(1)
                val pm25 = cur.optDouble("pm2_5", 6.5).coerceAtLeast(0.0)
                aqi to pm25
            }
        } catch (_: Exception) {
            28 to 6.5
        }
    }

    private fun parseForecastResponse(
        bodyString: String,
        location: LocationInfo,
        aqi: Int,
        pm25: Double
    ): WeatherData? {
        val json = JSONObject(bodyString)
        val current = json.optJSONObject("current") ?: return null

        val utcOffsetSeconds = json.optInt("utc_offset_seconds", 0)
        val temp = current.getDouble("temperature_2m")
        val feelsLike = current.optDouble("apparent_temperature", temp)
        val humidity = current.optInt("relative_humidity_2m", 55)
        val precipitationMm = current.optDouble("precipitation", 0.0)
        val weatherCode = current.optInt("weather_code", 0)
        val cloudCover = current.optInt("cloud_cover", 0)
        val windSpeed = current.optDouble("wind_speed_10m", 12.0)
        val windDeg = current.optDouble("wind_direction_10m", 0.0)
        val windDirCompass = degreesToCompass(windDeg)
        val pressure = current.optDouble("surface_pressure", 1013.0).roundToInt()
        val isDay = current.optInt("is_day", 1) == 1
        val uvIndexReal = current.optDouble("uv_index", if (isDay) 4.0 else 0.0).roundToInt()
        val visibilityMeters = current.optDouble("visibility", 10_000.0)
        val visibilityKm = ((visibilityMeters / 1000.0) * 10.0).roundToInt() / 10.0

        val condition = mapWmoCode(weatherCode, isDay)

        // Daily
        val dailyJson = json.optJSONObject("daily")
        val dailyList = mutableListOf<DailyForecast>()
        var maxTempToday = temp + 3.0
        var minTempToday = temp - 4.0
        var sunriseIsoToday = ""
        var sunsetIsoToday = ""
        var sunriseStr = "06:24"
        var sunsetStr = "19:48"

        if (dailyJson != null) {
            val times = dailyJson.optJSONArray("time")
            val maxTemps = dailyJson.optJSONArray("temperature_2m_max")
            val minTemps = dailyJson.optJSONArray("temperature_2m_min")
            val codes = dailyJson.optJSONArray("weather_code")
            val precipMax = dailyJson.optJSONArray("precipitation_probability_max")
            val uvMaxArr = dailyJson.optJSONArray("uv_index_max")
            val sunrises = dailyJson.optJSONArray("sunrise")
            val sunsets = dailyJson.optJSONArray("sunset")

            if (maxTemps != null && maxTemps.length() > 0) {
                maxTempToday = maxTemps.getDouble(0)
            }
            if (minTemps != null && minTemps.length() > 0) {
                minTempToday = minTemps.getDouble(0)
            }
            if (sunrises != null && sunrises.length() > 0) {
                sunriseIsoToday = sunrises.getString(0)
                sunriseStr = formatTime(sunriseIsoToday)
            }
            if (sunsets != null && sunsets.length() > 0) {
                sunsetIsoToday = sunsets.getString(0)
                sunsetStr = formatTime(sunsetIsoToday)
            }

            val count = minOf(times?.length() ?: 0, 7)
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val outDayFormat = SimpleDateFormat("EEE", Locale.US)

            for (i in 0 until count) {
                val timeStr = times?.optString(i, "") ?: ""
                val code = codes?.optInt(i, 0) ?: 0
                val max = maxTemps?.optDouble(i, temp + 2.0) ?: (temp + 2.0)
                val min = minTemps?.optDouble(i, temp - 3.0) ?: (temp - 3.0)
                val rainChance = precipMax?.optInt(i, 0) ?: 0
                val uvMax = uvMaxArr?.optDouble(i, 4.0) ?: 4.0
                val daySunrise = formatTime(sunrises?.optString(i, "") ?: "")
                val daySunset = formatTime(sunsets?.optString(i, "") ?: "")

                val dayName = if (i == 0) {
                    "Today"
                } else {
                    try {
                        val parsedDate = sdf.parse(timeStr)
                        if (parsedDate != null) outDayFormat.format(parsedDate) else "Day ${i + 1}"
                    } catch (_: Exception) {
                        "Day ${i + 1}"
                    }
                }

                dailyList.add(
                    DailyForecast(
                        dayOfWeek = dayName,
                        condition = mapWmoCode(code, true),
                        minTemp = min,
                        maxTemp = max,
                        precipitationChance = rainChance,
                        uvIndexMax = uvMax,
                        sunrise = daySunrise,
                        sunset = daySunset
                    )
                )
            }
        }

        // Hourly (aligned from current local hour forward)
        val hourlyJson = json.optJSONObject("hourly")
        val hourlyList = mutableListOf<HourlyForecast>()
        if (hourlyJson != null) {
            val hTimes = hourlyJson.optJSONArray("time")
            val hTemps = hourlyJson.optJSONArray("temperature_2m")
            val hCodes = hourlyJson.optJSONArray("weather_code")
            val hPrecips = hourlyJson.optJSONArray("precipitation_probability")
            val hIsDayArr = hourlyJson.optJSONArray("is_day")

            val totalHours = hTimes?.length() ?: 0
            val currentHourPrefix = current.optString("time", "").take(13) // YYYY-MM-DDTHH
            var startIdx = 0
            if (currentHourPrefix.isNotBlank() && totalHours > 0) {
                for (idx in 0 until totalHours) {
                    val tStr = hTimes?.optString(idx, "") ?: ""
                    if (tStr.take(13) >= currentHourPrefix) {
                        startIdx = idx
                        break
                    }
                }
            }
            val endIdx = minOf(startIdx + 24, totalHours)
            for (i in startIdx until endIdx step 2) {
                val tString = hTimes?.optString(i, "") ?: ""
                val hTemp = hTemps?.optDouble(i, temp) ?: temp
                val hCode = hCodes?.optInt(i, weatherCode) ?: weatherCode
                val precip = hPrecips?.optInt(i, 0) ?: 0
                val hourPart = if (tString.contains("T")) {
                    tString.substringAfter("T").take(5)
                } else {
                    "${i % 24}:00"
                }
                val hourInt = hourPart.substringBefore(":").toIntOrNull() ?: 12
                val hourIsDay = if (hIsDayArr != null && i < hIsDayArr.length()) {
                    hIsDayArr.optInt(i, 1) == 1
                } else {
                    hourInt in 6..19
                }

                hourlyList.add(
                    HourlyForecast(
                        time = if (i == startIdx) "Now" else hourPart,
                        temperature = hTemp,
                        condition = mapWmoCode(hCode, hourIsDay),
                        precipitationChance = precip
                    )
                )
            }
        }

        val finalHourly = if (hourlyList.isNotEmpty()) hourlyList else getCuratedHourly(temp, condition)
        val (likelyCond, likelyText) = computeLikelyWeather(condition, finalHourly)
        val sunProgress = computeSunProgress(
            currentIso = current.optString("time", ""),
            sunriseIso = sunriseIsoToday,
            sunsetIso = sunsetIsoToday,
            isDay = isDay
        )

        return WeatherData(
            location = location,
            temperature = temp,
            condition = condition,
            conditionDescription = condition.title,
            likelyNextCondition = likelyCond,
            likelyNextSummary = likelyText,
            highTemp = maxTempToday,
            lowTemp = minTempToday,
            feelsLike = feelsLike,
            humidity = humidity,
            windSpeed = windSpeed,
            windDirection = windDirCompass,
            uvIndex = uvIndexReal,
            pressure = pressure,
            visibility = visibilityKm,
            airQualityIndex = aqi,
            sunrise = sunriseStr,
            sunset = sunsetStr,
            hourly = finalHourly,
            daily = if (dailyList.isNotEmpty()) dailyList else getCuratedDaily(temp, condition),
            isLive = true,
            lastUpdatedEpochMs = System.currentTimeMillis(),
            utcOffsetSeconds = utcOffsetSeconds,
            cloudCoverPercent = cloudCover,
            precipitationMm = precipitationMm,
            pm25 = pm25,
            sunProgressFraction = sunProgress
        )
    }

    private fun computeSunProgress(
        currentIso: String,
        sunriseIso: String,
        sunsetIso: String,
        isDay: Boolean
    ): Float {
        val nowMins = parseMinutesOfDay(currentIso)
        val riseMins = parseMinutesOfDay(sunriseIso)
        val setMins = parseMinutesOfDay(sunsetIso)
        if (nowMins == null || riseMins == null || setMins == null || setMins <= riseMins) {
            return if (isDay) 0.55f else 0.96f
        }
        return ((nowMins - riseMins).toFloat() / (setMins - riseMins).toFloat()).coerceIn(0f, 1f)
    }

    private fun parseMinutesOfDay(iso: String): Int? {
        if (!iso.contains("T")) return null
        val hm = iso.substringAfter("T").take(5)
        val parts = hm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun degreesToCompass(deg: Double): String {
        val directions = arrayOf(
            "N", "NNE", "NE", "ENE",
            "E", "ESE", "SE", "SSE",
            "S", "SSW", "SW", "WSW",
            "W", "WNW", "NW", "NNW"
        )
        val normalized = ((deg % 360.0) + 360.0) % 360.0
        val idx = ((normalized / 22.5) + 0.5).toInt() % 16
        return directions[idx]
    }

    private fun formatTime(isoDateTime: String): String {
        return if (isoDateTime.contains("T")) {
            isoDateTime.substringAfter("T").take(5)
        } else isoDateTime
    }

    private fun mapWmoCode(code: Int, isDay: Boolean): WeatherCondition {
        return when (code) {
            0 -> if (isDay) WeatherCondition.SUNNY else WeatherCondition.CLEAR_NIGHT
            1, 2 -> WeatherCondition.PARTLY_CLOUDY
            3 -> WeatherCondition.CLOUDY
            45, 48 -> WeatherCondition.FOGGY
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> WeatherCondition.RAINY
            71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOWY
            95, 96, 99 -> WeatherCondition.STORMY
            else -> if (isDay) WeatherCondition.SUNNY else WeatherCondition.CLEAR_NIGHT
        }
    }

    fun getCuratedWeather(location: LocationInfo): WeatherData {
        val (baseTemp, condition) = when (location.name.lowercase()) {
            "paris" -> 21.5 to WeatherCondition.SUNNY
            "tokyo" -> 24.0 to WeatherCondition.PARTLY_CLOUDY
            "new york" -> 19.0 to WeatherCondition.SUNNY
            "london" -> 16.0 to WeatherCondition.RAINY
            "san francisco" -> 17.5 to WeatherCondition.FOGGY
            "dubai" -> 34.0 to WeatherCondition.SUNNY
            "sydney" -> 22.0 to WeatherCondition.SUNSET
            "cairo" -> 31.0 to WeatherCondition.SUNNY
            "rome" -> 26.0 to WeatherCondition.SUNNY
            else -> 20.0 to WeatherCondition.PARTLY_CLOUDY
        }

        val curatedHourly = getCuratedHourly(baseTemp, condition)
        val (likelyCond, likelyText) = computeLikelyWeather(condition, curatedHourly)

        return WeatherData(
            location = location,
            temperature = baseTemp,
            condition = condition,
            conditionDescription = condition.title,
            likelyNextCondition = likelyCond,
            likelyNextSummary = likelyText,
            highTemp = baseTemp + 4.2,
            lowTemp = baseTemp - 5.1,
            feelsLike = baseTemp + 1.0,
            humidity = 58,
            windSpeed = 14.5,
            windDirection = "ENE",
            uvIndex = 5,
            pressure = 1014,
            visibility = 10.0,
            airQualityIndex = 28,
            sunrise = "06:15",
            sunset = "19:52",
            hourly = curatedHourly,
            daily = getCuratedDaily(baseTemp, condition),
            isLive = false,
            lastUpdatedEpochMs = System.currentTimeMillis(),
            sunProgressFraction = 0.56f
        )
    }

    private fun computeLikelyWeather(
        current: WeatherCondition,
        hourly: List<HourlyForecast>
    ): Pair<WeatherCondition, String> {
        val upcoming = hourly.drop(1).take(5)
        if (upcoming.isEmpty()) {
            return current to "${current.title} expected to continue"
        }

        val rainySoon = upcoming.firstOrNull {
            it.condition == WeatherCondition.RAINY ||
                it.condition == WeatherCondition.STORMY ||
                it.precipitationChance >= 50
        }
        val sunnySoon = upcoming.firstOrNull {
            it.condition == WeatherCondition.SUNNY || it.condition == WeatherCondition.SUNSET
        }
        val snowSoon = upcoming.firstOrNull { it.condition == WeatherCondition.SNOWY }

        return when {
            current == WeatherCondition.SUNNY && rainySoon == null -> {
                WeatherCondition.SUNNY to "Sunny now • Clear sunshine likely ahead"
            }
            current == WeatherCondition.SUNNY && rainySoon != null -> {
                rainySoon.condition to "Sunny now • Showers likely around ${rainySoon.time} (${rainySoon.precipitationChance}%)"
            }
            sunnySoon != null && current != WeatherCondition.SUNNY -> {
                WeatherCondition.SUNNY to "Sun likely to break through around ${sunnySoon.time}"
            }
            snowSoon != null -> {
                WeatherCondition.SNOWY to "Snow flurries likely around ${snowSoon.time}"
            }
            rainySoon != null -> {
                rainySoon.condition to "Rain likely around ${rainySoon.time} (${rainySoon.precipitationChance}% chance)"
            }
            else -> {
                val next = upcoming.first()
                next.condition to "Likely ${next.condition.title.lowercase()} over the next few hours"
            }
        }
    }

    private fun getCuratedHourly(baseTemp: Double, baseCondition: WeatherCondition): List<HourlyForecast> {
        val hours = listOf("Now", "12:00", "14:00", "16:00", "18:00", "20:00", "22:00", "00:00")
        val offsets = listOf(0.0, 1.2, 2.5, 1.8, -0.4, -2.1, -3.5, -4.2)
        return hours.mapIndexed { idx, hour ->
            HourlyForecast(
                time = hour,
                temperature = (baseTemp + offsets[idx] * 10).roundToInt() / 10.0,
                condition = if (idx > 5) WeatherCondition.CLEAR_NIGHT else baseCondition,
                precipitationChance = if (baseCondition == WeatherCondition.RAINY) 65 else 12
            )
        }
    }

    private fun getCuratedDaily(baseTemp: Double, baseCondition: WeatherCondition): List<DailyForecast> {
        val outDayFormat = SimpleDateFormat("EEE", Locale.US)
        val days = (0 until 7).map { offset ->
            if (offset == 0) {
                "Today"
            } else {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, offset)
                outDayFormat.format(cal.time)
            }
        }
        val conditions = listOf(
            baseCondition,
            WeatherCondition.SUNNY,
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.RAINY,
            WeatherCondition.SUNNY,
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.SUNNY
        )
        return days.mapIndexed { idx, day ->
            DailyForecast(
                dayOfWeek = day,
                condition = conditions[idx % conditions.size],
                minTemp = (baseTemp - 3.5 + (idx % 3) * 0.5).roundToInt().toDouble(),
                maxTemp = (baseTemp + 3.2 + (idx % 4) * 0.6).roundToInt().toDouble(),
                precipitationChance = if (conditions[idx % conditions.size] == WeatherCondition.RAINY) 60 else (10 + (idx * 5) % 25),
                uvIndexMax = if (conditions[idx % conditions.size] == WeatherCondition.SUNNY) 6.5 else 3.5,
                sunrise = "06:15",
                sunset = "19:52"
            )
        }
    }
}
