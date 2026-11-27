package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val DeepSkyNight = Color(0xFF0F172A)
val SkyMidnight = Color(0xFF1E1B4B)
val SkyCyan = Color(0xFF38BDF8)
val SkyCyanLight = Color(0xFF67E8F9)
val SunGold = Color(0xFFFBBF24)
val SunWarm = Color(0xFFF59E0B)
val CloudSlate = Color(0xFF475569)
val SurfaceDark = Color(0xCC0F172A)
val SurfaceCard = Color(0x38000000)

val DarkColorScheme = androidx.compose.material3.darkColorScheme(
    primary = SkyCyan,
    onPrimary = Color(0xFF00354E),
    primaryContainer = Color(0xFF004D6F),
    onPrimaryContainer = Color(0xFFC7E7FF),
    secondary = SunGold,
    onSecondary = Color(0xFF422B00),
    secondaryContainer = Color(0xFF5F3F00),
    onSecondaryContainer = Color(0xFFFFDEA3),
    tertiary = Color(0xFFA78BFA),
    background = DeepSkyNight,
    onBackground = Color(0xFFE2E8F0),
    surface = DeepSkyNight,
    onSurface = Color(0xFFF8FAFC)
)
