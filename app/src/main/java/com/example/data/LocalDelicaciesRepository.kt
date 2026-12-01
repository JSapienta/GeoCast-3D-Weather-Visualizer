package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.example.model.LocalDelicaciesState
import com.example.model.LocalDelicacy
import com.example.model.LocationInfo
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Provides simple, authentic local delicacies from and within any requested or GPS-detected
 * location, combining instant curated city/country catalogs with live Gemini 2.5 Flash
 * location-specific enrichment.
 */
class LocalDelicaciesRepository {

    private val textModel = "gemini-2.5-flash"
    private val cache = ConcurrentHashMap<String, List<LocalDelicacy>>()

    fun getInstantDelicacies(location: LocationInfo, condition: WeatherCondition): LocalDelicaciesState {
        val cacheKey = buildCacheKey(location, condition)
        val cached = cache[cacheKey]
        if (cached != null) {
            return LocalDelicaciesState(
                isLoading = false,
                locationName = location.name,
                delicacies = cached,
                isAiEnriched = true
            )
        }

        val items = lookupCuratedDelicacies(location, condition)
        return LocalDelicaciesState(
            isLoading = false,
            locationName = location.name,
            delicacies = items,
            isAiEnriched = false
        )
    }

    suspend fun fetchLocalDelicacies(
        weather: WeatherData,
        forceRefresh: Boolean = false
    ): LocalDelicaciesState = withContext(Dispatchers.IO) {
        val location = weather.location
        val condition = weather.condition
        val cacheKey = buildCacheKey(location, condition)

        if (!forceRefresh) {
            cache[cacheKey]?.let { cached ->
                return@withContext LocalDelicaciesState(
                    isLoading = false,
                    locationName = location.name,
                    delicacies = cached,
                    isAiEnriched = true
                )
            }
        }

        val fallback = lookupCuratedDelicacies(location, condition)
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext LocalDelicaciesState(
                isLoading = false,
                locationName = location.name,
                delicacies = fallback,
                isAiEnriched = false
            )
        }

        try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$textModel:generateContent?key=$apiKey"
            val prompt = """
                Recommend 5 simple, authentic, everyday local delicacies (street food, snacks, pastries, comfort dishes, or local drinks)
                specifically from and found within ${location.name}, ${location.country} (coordinates: ${location.latitude}, ${location.longitude}).
                Current weather there: ${weather.temperature}°C, ${weather.conditionDescription}.
                Return JSON ONLY with this exact structure:
                {
                  "delicacies": [
                    {
                      "name": "Authentic local delicacy name",
                      "category": "One of: Street Food, Savory, Sweet, Local Drink",
                      "description": "Short 1-sentence plain description of what it tastes like / is made of",
                      "weatherMatchNote": "Short reason it suits ${weather.conditionDescription} (${weather.temperature.toInt()}°C)",
                      "whereToFind": "Simple local spots inside ${location.name} (e.g., neighborhood markets, bakeries, street stalls)"
                    }
                  ]
                }
                Keep names concise and genuinely tied to ${location.name} / ${location.country}.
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
                    put("temperature", 0.6)
                })
            }

            val request = Request.Builder()
                .url(url)
                .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
                .build()

            HttpClientProvider.geminiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w("LocalDelicacies", "Gemini returned HTTP ${response.code}")
                    return@withContext LocalDelicaciesState(
                        isLoading = false,
                        locationName = location.name,
                        delicacies = fallback,
                        isAiEnriched = false
                    )
                }

                val body = response.body?.string().orEmpty()
                val textOut = extractTextFromResponse(body)
                    ?.trim()
                    ?.removePrefix("```json")
                    ?.removePrefix("```")
                    ?.removeSuffix("```")
                    ?.trim()

                if (textOut.isNullOrBlank()) {
                    return@withContext LocalDelicaciesState(
                        isLoading = false,
                        locationName = location.name,
                        delicacies = fallback,
                        isAiEnriched = false
                    )
                }

                val arr = JSONObject(textOut).optJSONArray("delicacies")
                val parsed = mutableListOf<LocalDelicacy>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        val desc = obj.optString("description", "").trim()
                        if (name.isNotBlank() && desc.isNotBlank()) {
                            parsed.add(
                                LocalDelicacy(
                                    name = name,
                                    category = obj.optString("category", "Savory").ifBlank { "Savory" },
                                    description = desc,
                                    weatherMatchNote = obj.optString(
                                        "weatherMatchNote",
                                        weatherPairLabel(condition)
                                    ),
                                    whereToFind = obj.optString(
                                        "whereToFind",
                                        "Local markets & street stalls in ${location.name}"
                                    )
                                )
                            )
                        }
                    }
                }

                if (parsed.isNotEmpty()) {
                    cache[cacheKey] = parsed
                    return@withContext LocalDelicaciesState(
                        isLoading = false,
                        locationName = location.name,
                        delicacies = parsed,
                        isAiEnriched = true
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("LocalDelicacies", "Failed to fetch AI delicacies: ${e.message}")
        }

        LocalDelicaciesState(
            isLoading = false,
            locationName = location.name,
            delicacies = fallback,
            isAiEnriched = false
        )
    }

    private fun buildCacheKey(location: LocationInfo, condition: WeatherCondition): String {
        return "${location.name.lowercase()}|${location.country.lowercase()}|${condition.name}"
    }

    private fun extractTextFromResponse(responseBody: String): String? {
        return try {
            val responseJson = JSONObject(responseBody)
            val parts = responseJson.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optArrayOrNull("parts") ?: return null
            for (i in 0 until parts.length()) {
                val text = parts.getJSONObject(i).optString("text", "")
                if (text.isNotBlank()) return text
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun JSONObject.optArrayOrNull(key: String): JSONArray? = optJSONArray(key)

    private fun weatherPairLabel(condition: WeatherCondition): String {
        return when (condition) {
            WeatherCondition.SUNNY, WeatherCondition.SUNSET -> "Ideal for sunny outdoor tasting"
            WeatherCondition.RAINY, WeatherCondition.STORMY -> "Cozy comfort pick for rainy weather"
            WeatherCondition.SNOWY, WeatherCondition.FOGGY -> "Warm local treat for crisp air"
            WeatherCondition.CLEAR_NIGHT -> "Popular evening & night market bite"
            WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLOUDY -> "Great anytime stroll snack"
        }
    }

    private fun lookupCuratedDelicacies(
        location: LocationInfo,
        condition: WeatherCondition
    ): List<LocalDelicacy> {
        val city = location.name.trim().lowercase()
        val country = location.country.trim().lowercase()
        val matchNote = weatherPairLabel(condition)

        return when {
            city.contains("paris") -> listOf(
                LocalDelicacy("Butter Croissant", "Sweet", "Flaky golden laminated pastry fresh from neighborhood ovens.", matchNote, "Local boulangeries across Paris"),
                LocalDelicacy("Crêpe Suzette / Nutella Crêpe", "Street Food", "Thin folded griddled pancake eaten warm on the walk.", matchNote, "Street crêperie stands near Quartier Latin"),
                LocalDelicacy("Jambon-Beurre Baguette", "Savory", "Crisp crusty baguette with cultured butter and cured ham.", matchNote, "Corner bakeries & cafés"),
                LocalDelicacy("Café Crème", "Local Drink", "Velvety steamed milk espresso served at sidewalk tables.", matchNote, "Classic Parisian brasseries")
            )
            city.contains("tokyo") -> listOf(
                LocalDelicacy("Takoyaki", "Street Food", "Hot crisp-outside octopus batter balls glazed with savory sauce.", matchNote, "Street stalls in Asakusa & Shibuya"),
                LocalDelicacy("Taiyaki", "Sweet", "Fish-shaped warm waffle cake filled with sweet red bean or custard.", matchNote, "Train station kiosks & shotengai markets"),
                LocalDelicacy("Onigiri", "Savory", "Hand-pressed rice triangles wrapped in crisp nori with salmon or tuna.", matchNote, "Neighborhood konbini & rice shops"),
                LocalDelicacy("Matcha Latte", "Local Drink", "Stone-ground Japanese green tea whisked creamy hot or iced.", matchNote, "Tea houses & local cafés")
            )
            city.contains("new york") -> listOf(
                LocalDelicacy("NY Thin-Slice Pizza", "Street Food", "Foldable crisp-crust slice topped with tangy tomato and mozzarella.", matchNote, "Corner pizzerias citywide"),
                LocalDelicacy("Bacon, Egg & Cheese Bagel", "Savory", "Kettle-boiled chewy bagel layered hot from the deli griddle.", matchNote, "Neighborhood bodegas & bagel shops"),
                LocalDelicacy("Warm Pretzel", "Street Food", "Soft salted pretzel twisted fresh on bustling street corners.", matchNote, "Midtown & park street carts"),
                LocalDelicacy("Cheesecake Slice", "Sweet", "Rich, dense cream-cheese tart with graham cracker crust.", matchNote, "Classic Brooklyn & Manhattan diners")
            )
            city.contains("london") -> listOf(
                LocalDelicacy("Fish & Chips", "Savory", "Crisp beer-battered cod paired with thick-cut salted chips.", matchNote, "Local chippies & Borough Market"),
                LocalDelicacy("Sausage Roll", "Street Food", "Flaky golden puff pastry wrapped around seasoned pork.", matchNote, "High-street bakeries & food stalls"),
                LocalDelicacy("Sticky Toffee Pudding", "Sweet", "Warm date sponge cake drizzled with rich butterscotch sauce.", matchNote, "Neighborhood pubs & cafés"),
                LocalDelicacy("Builder's Tea / Earl Grey", "Local Drink", "Brisk hot black tea with milk or fragrant bergamot.", matchNote, "Tea rooms & corner cafés")
            )
            city.contains("san francisco") -> listOf(
                LocalDelicacy("Sourdough Clam Chowder", "Savory", "Creamy seafood chowder ladled inside a crusty sourdough bowl.", matchNote, "Fisherman's Wharf & Ferry Building"),
                LocalDelicacy("Mission-Style Burrito", "Street Food", "Foil-wrapped grilled meat, rice, beans, and fresh salsa.", matchNote, "Mission District taquerias"),
                LocalDelicacy("Dungeness Crab Roll", "Savory", "Sweet local crab tossed lightly on a toasted buttered roll.", matchNote, "Waterfront stalls & markets"),
                LocalDelicacy("Irish Coffee", "Local Drink", "Hot roast coffee topped with lightly whipped sweet cream.", matchNote, "Historic bayfront cafés")
            )
            city.contains("dubai") -> listOf(
                LocalDelicacy("Chicken Shawarma", "Street Food", "Spiced spit-roasted chicken wrapped warm with garlic sauce and pickles.", matchNote, "Al Karama & Deira street eateries"),
                LocalDelicacy("Luqaimat", "Sweet", "Crisp golden dough dumplings drizzled with sweet date syrup and sesame.", matchNote, "Old Souk & heritage cafés"),
                LocalDelicacy("Manakish Za'atar", "Savory", "Stone-baked flatbread brushed with olive oil, thyme, and sesame.", matchNote, "Neighborhood Levantine bakeries"),
                LocalDelicacy("Karak Chai", "Local Drink", "Fragrant cardamom-spiced sweet milk tea simmered rich.", matchNote, "Roadside chai cafeterias")
            )
            city.contains("sydney") -> listOf(
                LocalDelicacy("Aussie Meat Pie", "Savory", "Hand-held flaky pastry filled with rich slow-simmered beef gravy.", matchNote, "Neighborhood bakeries & kiosks"),
                LocalDelicacy("Lamington", "Sweet", "Soft sponge cake dipped in chocolate and rolled in coconut.", matchNote, "Local cake shops & cafés"),
                LocalDelicacy("Smashed Avo Toast", "Savory", "Rustic sourdough topped with crushed avocado, lemon, and feta.", matchNote, "Harbour & beachside cafés"),
                LocalDelicacy("Flat White", "Local Drink", "Smooth double espresso blended with silky micro-foam milk.", matchNote, "Local coffee roasters")
            )
            city.contains("cairo") -> listOf(
                LocalDelicacy("Koshari", "Savory", "Comforting bowl of rice, lentils, pasta, crispy onions, and spiced tomato sauce.", matchNote, "Downtown Cairo koshari shops"),
                LocalDelicacy("Ta'ameya (Fava Falafel)", "Street Food", "Herb-packed emerald fava bean patties fried crisp and tucked in baladi bread.", matchNote, "Morning street carts & local eateries"),
                LocalDelicacy("Om Ali", "Sweet", "Warm baked puff pastry soaked in sweet milk, nuts, and cinnamon.", matchNote, "Traditional dessert parlors"),
                LocalDelicacy("Mint Tea (Shai bil Na'na)", "Local Drink", "Fragrant black tea steeped with fresh garden mint leaves.", matchNote, "Street ahwa cafés")
            )
            city.contains("rome") -> listOf(
                LocalDelicacy("Supplì al Telefono", "Street Food", "Crisp fried tomato risotto balls with molten mozzarella inside.", matchNote, "Roman friggitorie & corner pizzerias"),
                LocalDelicacy("Pizza al Taglio", "Street Food", "Airy rectangular Roman slab pizza sliced fresh by weight.", matchNote, "Neighborhood bakeries"),
                LocalDelicacy("Artisanal Gelato", "Sweet", "Silky slow-churned pistachio or stracciatella gelato.", matchNote, "Local gelaterias near piazzas"),
                LocalDelicacy("Maritozzo con Panna", "Sweet", "Soft sweet brioche bun generously filled with fresh whipped cream.", matchNote, "Morning espresso bars")
            )
            country.contains("nigeria") -> listOf(
                LocalDelicacy("Suya Skewers", "Street Food", "Smoky peanut-spiced grilled beef strips with sliced onions and pepper.", matchNote, "Evening suya spots in ${location.name}"),
                LocalDelicacy("Jollof Rice & Plantain", "Savory", "Vibrant tomato-pepper party rice served with sweet fried dodo.", matchNote, "Local bukas & kitchens in ${location.name}"),
                LocalDelicacy("Puff-Puff", "Sweet", "Warm, pillowy golden fried dough balls lightly spiced with nutmeg.", matchNote, "Roadside snack stands"),
                LocalDelicacy("Chilled Zobo Drink", "Local Drink", "Refreshing hibiscus-pineapple infusion spiced with ginger and cloves.", matchNote, "Markets & local drink vendors")
            )
            country.contains("ghana") -> listOf(
                LocalDelicacy("Kelewele", "Street Food", "Ginger- and chili-spiced sweet ripe plantain cubes fried crisp.", matchNote, "Evening roadside stalls in ${location.name}"),
                LocalDelicacy("Waakye", "Savory", "Savory rice and black-eyed peas cooked with sorghum leaves.", matchNote, "Neighborhood food vendors"),
                LocalDelicacy("Bofrot", "Sweet", "Warm golden Ghanaian dough puffs soft inside and crisp outside.", matchNote, "Morning street markets"),
                LocalDelicacy("Sobolo", "Local Drink", "Spiced chilled hibiscus drink with pineapple and ginger.", matchNote, "Local juice stalls")
            )
            country.contains("kenya") -> listOf(
                LocalDelicacy("Nyama Choma", "Savory", "Charcoal-roasted tender meat served with fresh kachumbari salad.", matchNote, "Local grill joints in ${location.name}"),
                LocalDelicacy("Mandazi", "Sweet", "Lightly spiced coconut triangular fried dough eaten warm.", matchNote, "Neighborhood tea kiosks"),
                LocalDelicacy("Mutura / Samosas", "Street Food", "Crisp savory street bites spiced with coriander and chili.", matchNote, "Evening street corners"),
                LocalDelicacy("Kenyan Masala Chai", "Local Drink", "Rich milk tea brewed aromatic with ginger and cardamom.", matchNote, "Local cafés & kibandas")
            )
            country.contains("india") -> listOf(
                LocalDelicacy("Hot Samosas", "Street Food", "Crisp spiced potato-and-pea pastry served with mint chutney.", matchNote, "Corner sweet & snack shops in ${location.name}"),
                LocalDelicacy("Masala Dosa", "Savory", "Golden fermented rice crepe folded around spiced potato filling.", matchNote, "Local tiffin centers"),
                LocalDelicacy("Gulab Jamun", "Sweet", "Warm milk dumplings soaked in cardamom rose syrup.", matchNote, "Neighborhood halwai shops"),
                LocalDelicacy("Masala Chai", "Local Drink", "Steaming spiced milk tea simmered with ginger and cardamom.", matchNote, "Street chai stalls")
            )
            country.contains("united kingdom") || country == "uk" -> listOf(
                LocalDelicacy("Cornish Pasty / Meat Pie", "Savory", "Hearty baked pastry filled with seasoned meat and root vegetables.", matchNote, "High-street bakeries in ${location.name}"),
                LocalDelicacy("Fish & Chips", "Street Food", "Golden crispy fish fillet with thick-cut chips and malt vinegar.", matchNote, "Local fish & chip shops"),
                LocalDelicacy("Warm Scone & Jam", "Sweet", "Crumbly buttermilk scone served with clotted cream and berries.", matchNote, "Neighborhood tea rooms"),
                LocalDelicacy("Hot Yorkshire Tea", "Local Drink", "Full-bodied comforting cup of British black tea.", matchNote, "Local cafés")
            )
            country.contains("united states") || country == "usa" -> listOf(
                LocalDelicacy("Smash Burger & Fries", "Savory", "Seared crispy-edge patty on a soft potato bun with house sauce.", matchNote, "Local diners in ${location.name}"),
                LocalDelicacy("Street Tacos", "Street Food", "Warm corn tortillas filled with grilled meat, cilantro, and lime.", matchNote, "Food trucks & taquerias"),
                LocalDelicacy("Warm Apple Pie / Donut", "Sweet", "Classic flaky cinnamon pastry or fresh glazed donut.", matchNote, "Neighborhood bakeries"),
                LocalDelicacy("Craft Iced Coffee", "Local Drink", "Smooth cold-brew or espresso crafted at local roasters.", matchNote, "Independent coffee shops")
            )
            country.contains("canada") -> listOf(
                LocalDelicacy("Classic Poutine", "Savory", "Crisp fries topped with squeaky cheese curds and hot gravy.", matchNote, "Local diners in ${location.name}"),
                LocalDelicacy("Butter Tart", "Sweet", "Flaky pastry shell filled with gooey caramelized brown sugar filling.", matchNote, "Neighborhood bakeries"),
                LocalDelicacy("Montreal-Style Bagel", "Street Food", "Wood-fired honey-boiled bagel with toasted sesame seeds.", matchNote, "Artisan bagel shops"),
                LocalDelicacy("Maple Latte", "Local Drink", "Warm espresso sweetened lightly with pure Canadian maple.", matchNote, "Local coffee houses")
            )
            else -> listOf(
                LocalDelicacy("${location.name} Street Skewers", "Street Food", "Simple freshly grilled local bites seasoned with regional herbs & spices.", matchNote, "Central market & street stalls in ${location.name}"),
                LocalDelicacy("Neighborhood Savory Pastry", "Savory", "Warm baked pocket or flatbread filled with local cheese, herbs, or meats.", matchNote, "Corner bakeries across ${location.name}"),
                LocalDelicacy("Artisan Sweet Treat", "Sweet", "Popular local pastry or confection crafted fresh daily.", matchNote, "Sweet shops near ${location.name} center"),
                LocalDelicacy("Regional Café Drink", "Local Drink", "Classic hot or chilled local beverage served at neighborhood cafés.", matchNote, "Sidewalk cafés in ${location.name}")
            )
        }
    }
}
