package com.example

import com.example.data.WeatherRepository
import com.example.ui.components.formatTemp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testTemperatureConversion() {
        val celsius = 20.0
        val formattedC = formatTemp(celsius, true)
        assertEquals("20°", formattedC)

        val formattedF = formatTemp(celsius, false)
        assertEquals("68°", formattedF)
    }

    @Test
    fun testPopularLocationsContainLandmarks() {
        val repo = WeatherRepository()
        assertTrue(repo.popularLocations.isNotEmpty())

        val paris = repo.popularLocations.first { it.name == "Paris" }
        assertTrue(paris.iconicLandmarks.contains("Eiffel Tower"))

        val tokyo = repo.popularLocations.first { it.name == "Tokyo" }
        assertTrue(tokyo.iconicLandmarks.contains("Tokyo Tower"))
    }

    @Test
    fun testCuratedWeatherFallback() = runBlocking {
        val repo = WeatherRepository()
        val tokyo = repo.popularLocations.first { it.name == "Tokyo" }
        val weather = repo.getCuratedWeather(tokyo)

        assertNotNull(weather)
        assertEquals("Tokyo", weather.location.name)
        assertTrue(weather.hourly.isNotEmpty())
        assertTrue(weather.daily.isNotEmpty())
    }

    @Test
    fun testDioramaAtmospherePresets() {
        val repo = com.example.data.GeminiDioramaRepository()
        val neon = repo.buildPresetStyle(com.example.model.WeatherCondition.SUNNY, "Night Neon")
        assertTrue(neon.windowGlow)
        assertEquals("Cyber Neon 3D", neon.highlightTag)

        val frost = repo.buildPresetStyle(com.example.model.WeatherCondition.SNOWY, "Snowy Frost")
        assertEquals("Arctic Frost 3D", frost.highlightTag)
        assertTrue(com.example.model.MusicTrack.entries.size == 4)
    }

    @Test
    fun testLikelyWeatherAndRealismDrawables() {
        val repo = WeatherRepository()
        val paris = repo.popularLocations.first { it.name == "Paris" }
        val weather = repo.getCuratedWeather(paris)
        assertTrue(weather.likelyNextSummary.isNotBlank())
        assertEquals(
            R.drawable.img_weather_sunny_people,
            com.example.ui.components.selectWeatherPeopleDrawable(com.example.model.WeatherCondition.SUNNY)
        )
        assertEquals(
            R.drawable.img_weather_rainy_people,
            com.example.ui.components.selectWeatherPeopleDrawable(com.example.model.WeatherCondition.RAINY)
        )
    }
}
