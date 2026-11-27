package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.model.GeminiDioramaState
import com.example.model.GeminiDioramaStyle
import com.example.model.GeminiWeatherAdvice
import com.example.model.LocationInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiDioramaRepository {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val imageModelCandidates = listOf(
        "gemini-2.5-flash-image",
        "gemini-3.1-flash-image-preview"
    )
    private val textModel = "gemini-2.5-flash"

    suspend fun generate3DLandmarkDiorama(
        location: LocationInfo,
        condition: WeatherCondition,
        lightingAtmosphere: String = "Real-time",
        variationIndex: Int = 1
    ): GeminiDioramaState = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY

        val landmarksList = location.iconicLandmarks.joinToString(", ")
        val weatherAtmosphereDesc = when (condition) {
            WeatherCondition.SUNNY -> "radiant golden daylight with crisp soft shadows"
            WeatherCondition.SUNSET -> "dramatic orange-pink sunset twilight glow and warm architectural rim lights"
            WeatherCondition.RAINY -> "atmospheric rain mist, wet reflections on mini rooftops, soft moody overcast sky"
            WeatherCondition.STORMY -> "dramatic thunderstorm skies with moody cinematic contrast and cool ambient lightning"
            WeatherCondition.SNOWY -> "gentle dusted snow caps on buildings, frosty winter atmosphere, soft pale blue light"
            WeatherCondition.CLOUDY, WeatherCondition.PARTLY_CLOUDY -> "diffused daytime sky with gentle ambient cloud shadows"
            WeatherCondition.FOGGY -> "mysterious morning mist curling around miniature towers with soft dreamlike lighting"
            WeatherCondition.CLEAR_NIGHT -> "deep midnight blue sky with sparkling city night lights illuminated from miniature windows"
        }

        val prompt = "A hyper-realistic cinematic 3D photographic street and skyline scene of " +
                "${location.name}, ${location.country}. Featuring: $landmarksList. " +
                "Population & Realism: Realistic diverse people and pedestrians with lifelike humanoid facial features, natural expressions, " +
                "and weather-appropriate clothing strolling, conversing, or enjoying the outdoors naturally in the foreground and midground. " +
                "Lighting: $weatherAtmosphereDesc, $lightingAtmosphere atmosphere (variation #$variationIndex). " +
                "Aesthetic: Photorealistic 3D depth of field, natural sunlight/sky reflections, realistic stone and glass architecture, crisp detail."

        val presetStyle = buildPresetStyle(condition, lightingAtmosphere)

        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w("GeminiDiorama", "Gemini API key is not configured.")
            return@withContext GeminiDioramaState(
                isLoading = false,
                statusMessage = "Configure GEMINI_API_KEY in Secrets for live Gemini rendering. Showing stylized 3D showcase.",
                bitmap = null,
                promptUsed = prompt,
                modelName = textModel,
                landmarkNames = location.iconicLandmarks,
                isUsingFallback = true,
                customStyle = presetStyle,
                generationCount = variationIndex,
                error = null
            )
        }

        // 1. Try native Gemini Image generation first
        var lastImageErrorCode = 0
        var lastImageErrorBody = ""
        for (imageModel in imageModelCandidates) {
            try {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$imageModel:generateContent?key=$apiKey"
                val jsonBody = JSONObject().apply {
                    put("contents", JSONArray().apply {
                        put(JSONObject().apply {
                            put("parts", JSONArray().apply {
                                put(JSONObject().apply { put("text", prompt) })
                            })
                        })
                    })
                    put("generationConfig", JSONObject().apply {
                        put("imageConfig", JSONObject().apply {
                            put("aspectRatio", "16:9")
                            put("imageSize", "1K")
                        })
                        put("responseModalities", JSONArray().apply {
                            put("TEXT")
                            put("IMAGE")
                        })
                    })
                }

                val request = Request.Builder()
                    .url(url)
                    .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        val extractedBitmap = extractBitmapFromResponse(responseBody)
                        if (extractedBitmap != null) {
                            return@withContext GeminiDioramaState(
                                isLoading = false,
                                statusMessage = "Live 3D diorama generated by $imageModel",
                                bitmap = extractedBitmap,
                                promptUsed = prompt,
                                modelName = imageModel,
                                landmarkNames = location.iconicLandmarks,
                                isUsingFallback = false,
                                customStyle = presetStyle,
                                generationCount = variationIndex,
                                error = null
                            )
                        }
                    } else {
                        lastImageErrorCode = response.code
                        lastImageErrorBody = responseBody
                        Log.w("GeminiDiorama", "Image model $imageModel returned HTTP ${response.code}")
                        // On 429 quota/rate limit or 401/403 auth, no need to spam another image model
                        if (response.code == 429 || response.code == 401 || response.code == 403) {
                            return@use
                        }
                    }
                }
                if (lastImageErrorCode == 429 || lastImageErrorCode == 401 || lastImageErrorCode == 403) {
                    break
                }
            } catch (e: Exception) {
                Log.w("GeminiDiorama", "Image generation request failed on $imageModel: ${e.message}")
                lastImageErrorBody = e.localizedMessage ?: "Network error"
            }
        }

        // 2. Fallback to Gemini 2.5 Flash structured 3D atmosphere & lighting synthesis
        // Works on Gemini Free Tier when image-generation endpoints enforce limit: 0
        val synthesized = synthesizeDioramaStyleWithGemini(
            apiKey = apiKey,
            location = location,
            condition = condition,
            lightingAtmosphere = lightingAtmosphere,
            variationIndex = variationIndex
        )

        if (synthesized != null) {
            val quotaNote = if (lastImageErrorCode == 429) {
                " (image model free-tier quota is 0; using $textModel 3D lighting synthesis)"
            } else ""
            return@withContext GeminiDioramaState(
                isLoading = false,
                statusMessage = "Gemini $textModel synthesized \"${synthesized.highlightTag}\"$quotaNote",
                bitmap = null,
                promptUsed = prompt,
                modelName = textModel,
                landmarkNames = location.iconicLandmarks,
                isUsingFallback = false,
                customStyle = synthesized,
                generationCount = variationIndex,
                error = null
            )
        }

        // 3. Final graceful fallback if offline or both APIs failed
        val friendlyStatus = parseApiErrorMessage(lastImageErrorCode, lastImageErrorBody)
        return@withContext GeminiDioramaState(
            isLoading = false,
            statusMessage = friendlyStatus,
            bitmap = null,
            promptUsed = prompt,
            modelName = imageModelCandidates.first(),
            landmarkNames = location.iconicLandmarks,
            isUsingFallback = true,
            customStyle = presetStyle,
            generationCount = variationIndex,
            error = if (lastImageErrorCode > 0) "HTTP $lastImageErrorCode" else "Network error"
        )
    }

    private fun synthesizeDioramaStyleWithGemini(
        apiKey: String,
        location: LocationInfo,
        condition: WeatherCondition,
        lightingAtmosphere: String,
        variationIndex: Int
    ): GeminiDioramaStyle? {
        return try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$textModel:generateContent?key=$apiKey"
            val stylePrompt = """
                Design a distinct 3D miniature diorama lighting & color-grading palette for ${location.name}, ${location.country}
                (Landmarks: ${location.iconicLandmarks.joinToString(", ")}).
                Weather: ${condition.title}. Requested Atmosphere: $lightingAtmosphere. Creative Variation #$variationIndex.
                Return JSON ONLY with these exact keys:
                {
                  "skyTopHex": "#RRGGBB",
                  "skyMidHex": "#RRGGBB",
                  "skyBottomHex": "#RRGGBB",
                  "tintHex": "#RRGGBB",
                  "tintAlpha": 0.28,
                  "glowHex": "#RRGGBB",
                  "contrast": 1.12,
                  "brightness": 0.02,
                  "windowGlow": true,
                  "highlightTag": "Short 2-3 word style label",
                  "sceneCaption": "One vivid sentence describing the 3D miniature lighting and landmarks."
                }
                Make tintAlpha between 0.15 and 0.42, contrast between 0.95 and 1.28, brightness between -0.15 and 0.15.
                Make sure variation #$variationIndex feels visually distinct and faithful to "$lightingAtmosphere".
            """.trimIndent()

            val jsonBody = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", stylePrompt) })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.9)
                })
            }

            val request = Request.Builder()
                .url(url)
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w("GeminiDiorama", "Gemini text style synthesis returned HTTP ${response.code}")
                    return null
                }
                val body = response.body?.string() ?: return null
                val textOut = extractTextFromResponse(body) ?: return null
                val cleanJson = textOut
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val obj = JSONObject(cleanJson)
                GeminiDioramaStyle(
                    skyTopColor = parseHexColor(obj.optString("skyTopHex"), 0xFF0F172A),
                    skyMidColor = parseHexColor(obj.optString("skyMidHex"), 0xFF0284C7),
                    skyBottomColor = parseHexColor(obj.optString("skyBottomHex"), 0xFF1E293B),
                    tintColor = parseHexColor(obj.optString("tintHex"), 0xFF38BDF8),
                    tintAlpha = obj.optDouble("tintAlpha", 0.25).toFloat().coerceIn(0.12f, 0.45f),
                    glowColor = parseHexColor(obj.optString("glowHex"), 0xFFFBBF24),
                    contrast = obj.optDouble("contrast", 1.1).toFloat().coerceIn(0.9f, 1.3f),
                    brightness = obj.optDouble("brightness", 0.0).toFloat().coerceIn(-0.18f, 0.18f),
                    windowGlow = obj.optBoolean("windowGlow", false),
                    highlightTag = obj.optString("highlightTag", "$lightingAtmosphere 3D").take(28),
                    sceneCaption = obj.optString("sceneCaption", "")
                )
            }
        } catch (e: Exception) {
            Log.w("GeminiDiorama", "Style synthesis failed: ${e.message}")
            null
        }
    }

    suspend fun generateWeatherAdvice(weather: WeatherData): GeminiWeatherAdvice = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext GeminiWeatherAdvice(
                isLoading = false,
                error = "Configure GEMINI_API_KEY in Secrets to enable AI travel & outfit guidance."
            )
        }

        try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$textModel:generateContent?key=$apiKey"
            val prompt = """
                You are a concise travel & weather advisor for ${weather.location.name}, ${weather.location.country}.
                Current weather: ${weather.temperature}°C (feels like ${weather.feelsLike}°C), ${weather.conditionDescription},
                High ${weather.highTemp}°C / Low ${weather.lowTemp}°C, Humidity ${weather.humidity}%, Wind ${weather.windSpeed} km/h, UV ${weather.uvIndex}.
                Landmarks: ${weather.location.iconicLandmarks.joinToString(", ")}.
                Return JSON ONLY with keys:
                {
                  "summary": "1 crisp sentence summarizing today's vibe",
                  "outfitTip": "Concise clothing & gear recommendation",
                  "bestWindowTip": "Best time of day to explore outdoors",
                  "landmarkTip": "1 practical sightseeing tip for one of the local landmarks in this weather"
                }
            """.trimIndent()

            val jsonBody = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply { put("text", prompt) })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.5)
                })
            }

            val request = Request.Builder()
                .url(url)
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    return@withContext GeminiWeatherAdvice(
                        isLoading = false,
                        error = "AI advisor unavailable (HTTP ${response.code})."
                    )
                }
                val textOut = extractTextFromResponse(body)
                    ?.removePrefix("```json")
                    ?.removePrefix("```")
                    ?.removeSuffix("```")
                    ?.trim()
                    ?: return@withContext GeminiWeatherAdvice(error = "Empty response from Gemini.")

                val obj = JSONObject(textOut)
                GeminiWeatherAdvice(
                    isLoading = false,
                    summary = obj.optString("summary", ""),
                    outfitTip = obj.optString("outfitTip", ""),
                    bestWindowTip = obj.optString("bestWindowTip", ""),
                    landmarkTip = obj.optString("landmarkTip", ""),
                    error = null
                )
            }
        } catch (e: Exception) {
            Log.w("GeminiDiorama", "Weather advice error: ${e.message}")
            GeminiWeatherAdvice(
                isLoading = false,
                error = "Could not load AI advisor (${e.localizedMessage ?: "Network error"})."
            )
        }
    }

    fun buildReadyShowcaseState(
        location: LocationInfo,
        condition: WeatherCondition,
        lightingAtmosphere: String = "Real-time"
    ): GeminiDioramaState {
        val landmarksList = location.iconicLandmarks.joinToString(", ")
        val prompt = "A highly detailed 3D miniature horizontal cluster diorama of iconic landmarks and architectural buildings of " +
                "${location.name}, ${location.country}. Featuring: $landmarksList. " +
                "Lighting: ${condition.title}, $lightingAtmosphere."
        return GeminiDioramaState(
            isLoading = false,
            statusMessage = "3D landmark showcase ready. Tap Generate to synthesize a fresh Gemini lighting render.",
            bitmap = null,
            promptUsed = prompt,
            modelName = textModel,
            landmarkNames = location.iconicLandmarks,
            isUsingFallback = true,
            customStyle = buildPresetStyle(condition, lightingAtmosphere),
            generationCount = 0,
            error = null
        )
    }

    fun buildPresetStyle(condition: WeatherCondition, atmosphere: String): GeminiDioramaStyle {
        return when (atmosphere) {
            "Golden Sunset" -> GeminiDioramaStyle(
                skyTopColor = 0xFF431407,
                skyMidColor = 0xFFEA580C,
                skyBottomColor = 0xFFFACC15,
                tintColor = 0xFFF97316,
                tintAlpha = 0.28f,
                glowColor = 0xFFFDE047,
                contrast = 1.12f,
                brightness = 0.03f,
                windowGlow = true,
                highlightTag = "Golden Hour 3D"
            )
            "Night Neon" -> GeminiDioramaStyle(
                skyTopColor = 0xFF020617,
                skyMidColor = 0xFF311042,
                skyBottomColor = 0xFF0E7490,
                tintColor = 0xFFA855F7,
                tintAlpha = 0.32f,
                glowColor = 0xFF22D3EE,
                contrast = 1.22f,
                brightness = -0.10f,
                windowGlow = true,
                highlightTag = "Cyber Neon 3D"
            )
            "Rainy Mist" -> GeminiDioramaStyle(
                skyTopColor = 0xFF0F172A,
                skyMidColor = 0xFF334155,
                skyBottomColor = 0xFF475569,
                tintColor = 0xFF38BDF8,
                tintAlpha = 0.24f,
                glowColor = 0xFF7DD3FC,
                contrast = 1.05f,
                brightness = -0.05f,
                windowGlow = true,
                highlightTag = "Rainy Mist 3D"
            )
            "Snowy Frost" -> GeminiDioramaStyle(
                skyTopColor = 0xFF1E293B,
                skyMidColor = 0xFF64748B,
                skyBottomColor = 0xFFE2E8F0,
                tintColor = 0xFFBAE6FD,
                tintAlpha = 0.30f,
                glowColor = 0xFFE0F2FE,
                contrast = 1.06f,
                brightness = 0.08f,
                windowGlow = false,
                highlightTag = "Arctic Frost 3D"
            )
            else -> when (condition) {
                WeatherCondition.CLEAR_NIGHT, WeatherCondition.STORMY -> GeminiDioramaStyle(
                    skyTopColor = 0xFF030712,
                    skyMidColor = 0xFF1E1B4B,
                    skyBottomColor = 0xFF312E81,
                    tintColor = 0xFF6366F1,
                    tintAlpha = 0.22f,
                    glowColor = 0xFF818CF8,
                    contrast = 1.15f,
                    brightness = -0.06f,
                    windowGlow = true,
                    highlightTag = "Midnight 3D"
                )
                WeatherCondition.SUNSET -> GeminiDioramaStyle(
                    skyTopColor = 0xFF431407,
                    skyMidColor = 0xFF9A3412,
                    skyBottomColor = 0xFFF97316,
                    tintColor = 0xFFFB923C,
                    tintAlpha = 0.22f,
                    glowColor = 0xFFFDE047,
                    contrast = 1.10f,
                    brightness = 0.02f,
                    windowGlow = true,
                    highlightTag = "Twilight 3D"
                )
                else -> GeminiDioramaStyle(
                    skyTopColor = 0xFF0284C7,
                    skyMidColor = 0xFF38BDF8,
                    skyBottomColor = 0xFF0F172A,
                    tintColor = 0xFF0EA5E9,
                    tintAlpha = 0.08f,
                    glowColor = 0xFF38BDF8,
                    contrast = 1.04f,
                    brightness = 0.0f,
                    windowGlow = false,
                    highlightTag = "3D Landmark Showcase"
                )
            }
        }
    }

    private fun extractBitmapFromResponse(responseBody: String): Bitmap? {
        return try {
            val responseJson = JSONObject(responseBody)
            val candidates = responseJson.optJSONArray("candidates")
            val parts = candidates?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return null
            for (i in 0 until parts.length()) {
                val inlineData = parts.getJSONObject(i).optJSONObject("inlineData")
                if (inlineData != null) {
                    val base64Data = inlineData.optString("data", "")
                    if (base64Data.isNotEmpty()) {
                        val imageBytes = Base64.decode(base64Data, Base64.DEFAULT)
                        return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun extractTextFromResponse(responseBody: String): String? {
        return try {
            val responseJson = JSONObject(responseBody)
            val parts = responseJson.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return null
            for (i in 0 until parts.length()) {
                val text = parts.getJSONObject(i).optString("text", "")
                if (text.isNotBlank()) return text
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun parseHexColor(hex: String, fallback: Long): Long {
        val cleaned = hex.trim().removePrefix("#")
        return try {
            when (cleaned.length) {
                6 -> 0xFF000000L or cleaned.toLong(16)
                8 -> cleaned.toLong(16)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun parseApiErrorMessage(code: Int, responseBody: String): String {
        val rawMessage = try {
            JSONObject(responseBody).optJSONObject("error")?.optString("message", "") ?: ""
        } catch (_: Exception) {
            ""
        }

        return when (code) {
            429 -> {
                if (rawMessage.contains("limit: 0", ignoreCase = true) ||
                    rawMessage.contains("free_tier", ignoreCase = true)
                ) {
                    "Image model Free Tier quota is 0; displaying stylized 3D showcase."
                } else {
                    "Gemini rate limit reached. Try again in a few moments."
                }
            }
            401, 403 -> "Invalid or unauthorized GEMINI_API_KEY in Secrets."
            0 -> "Offline or connection timed out; displaying stylized 3D showcase."
            else -> "Gemini service unavailable (HTTP $code); displaying 3D showcase."
        }
    }
}
