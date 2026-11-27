package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun formatTemp(celsius: Double, isCelsius: Boolean): String {
    val temp = if (isCelsius) celsius else (celsius * 9 / 5 + 32)
    return "${temp.roundToInt()}°"
}

@Composable
fun CurrentWeatherCard(
    weather: WeatherData,
    isCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    val showSunDisplay = weather.condition == WeatherCondition.SUNNY ||
            weather.condition == WeatherCondition.SUNSET ||
            weather.likelyNextCondition == WeatherCondition.SUNNY

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("current_weather_card"),
        shape = RoundedCornerShape(28.dp),
        color = Color(0x42000000),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.08f)
                )
            )
        ),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Location and Current/Live Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (weather.location.isCurrentLocation) {
                            Icons.Default.MyLocation
                        } else {
                            Icons.Default.LocationOn
                        },
                        contentDescription = null,
                        tint = if (weather.location.isCurrentLocation) Color(0xFF34D399) else Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${weather.location.name}, ${weather.location.country}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = if (weather.location.isCurrentLocation) {
                        Color(0x3334D399)
                    } else {
                        Color.White.copy(alpha = 0.15f)
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (weather.location.isCurrentLocation) "Your Location" else "Live Forecast",
                        color = if (weather.location.isCurrentLocation) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Temperature and Animated Live + Likely Sun/Weather Sky Display
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = formatTemp(weather.temperature, isCelsius),
                        color = Color.White,
                        fontSize = 58.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2).sp
                    )

                    Text(
                        text = weather.conditionDescription,
                        color = Color(0xFFBAE6FD),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                AnimatedWeatherSkyEmblem(
                    condition = weather.condition,
                    likelyNext = weather.likelyNextCondition,
                    modifier = Modifier.size(88.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Likely Weather Outlook Strip (Highlights Sun/Rain/Snow now or expected soon)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("likely_weather_strip"),
                shape = RoundedCornerShape(16.dp),
                color = if (showSunDisplay) Color(0x2EFBBF24) else Color.Black.copy(alpha = 0.35f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (showSunDisplay) Color(0x66FDE047) else Color.White.copy(alpha = 0.16f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = getWeatherIcon(weather.likelyNextCondition),
                        contentDescription = "Likely upcoming weather",
                        tint = getWeatherIconTint(weather.likelyNextCondition),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (showSunDisplay) "SUN & SKY OUTLOOK" else "LIKELY WEATHER AHEAD",
                            color = if (showSunDisplay) Color(0xFFFDE68A) else Color(0xFF93C5FD),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = weather.likelyNextSummary,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // High / Low and Feels Like Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricPill(
                    icon = Icons.Default.ArrowUpward,
                    iconTint = Color(0xFFF87171),
                    label = "High",
                    value = formatTemp(weather.highTemp, isCelsius),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    icon = Icons.Default.ArrowDownward,
                    iconTint = Color(0xFF60A5FA),
                    label = "Low",
                    value = formatTemp(weather.lowTemp, isCelsius),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    icon = Icons.Default.Thermostat,
                    iconTint = Color(0xFFFBBF24),
                    label = "Feels",
                    value = formatTemp(weather.feelsLike, isCelsius),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun AnimatedWeatherSkyEmblem(
    condition: WeatherCondition,
    likelyNext: WeatherCondition,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "sky_emblem")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sun_rays"
    )

    val isSunPrimary = condition == WeatherCondition.SUNNY || condition == WeatherCondition.SUNSET
    val isSunLikely = !isSunPrimary && likelyNext == WeatherCondition.SUNNY

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.12f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isSunPrimary || isSunLikely) Color(0x88FDE047) else Color.White.copy(alpha = 0.22f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isSunPrimary || isSunLikely) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.minDimension <= 1f) return@Canvas
                    val cx = if (isSunPrimary) size.width * 0.5f else size.width * 0.62f
                    val cy = if (isSunPrimary) size.height * 0.5f else size.height * 0.38f
                    val sunRadius = (if (isSunPrimary) size.minDimension * 0.22f else size.minDimension * 0.16f).coerceAtLeast(1f)
                    val center = Offset(cx, cy)

                    // Volumetric golden halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x99FDE047),
                                Color(0x33F59E0B),
                                Color.Transparent
                            ),
                            center = center,
                            radius = sunRadius * 2.3f
                        ),
                        radius = sunRadius * 2.3f,
                        center = center
                    )

                    // Rotating sunbeams
                    val rayCount = 8
                    val baseAngle = pulse * 360f
                    for (i in 0 until rayCount) {
                        val rad = Math.toRadians((baseAngle + i * (360.0 / rayCount)))
                        val start = Offset(
                            cx + (cos(rad) * sunRadius * 1.25f).toFloat(),
                            cy + (sin(rad) * sunRadius * 1.25f).toFloat()
                        )
                        val end = Offset(
                            cx + (cos(rad) * sunRadius * 1.72f).toFloat(),
                            cy + (sin(rad) * sunRadius * 1.72f).toFloat()
                        )
                        drawLine(
                            color = Color(0xFFFDE047),
                            start = start,
                            end = end,
                            strokeWidth = 4f,
                            cap = StrokeCap.Round
                        )
                    }

                    // Radiant 3D sun sphere
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFFBEB), Color(0xFFFACC15), Color(0xFFEA580C)),
                            center = Offset(cx - sunRadius * 0.25f, cy - sunRadius * 0.25f),
                            radius = sunRadius * 1.3f
                        ),
                        radius = sunRadius,
                        center = center
                    )
                }

                if (isSunLikely) {
                    Icon(
                        imageVector = getWeatherIcon(condition),
                        contentDescription = "${condition.title}, sun ahead",
                        tint = getWeatherIconTint(condition),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                            .size(34.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = getWeatherIcon(condition),
                    contentDescription = condition.title,
                    tint = getWeatherIconTint(condition),
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

@Composable
fun MetricPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.Black.copy(alpha = 0.35f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = label,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp
                )
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

fun getWeatherIcon(condition: WeatherCondition): ImageVector {
    return when (condition) {
        WeatherCondition.SUNNY -> Icons.Default.WbSunny
        WeatherCondition.SUNSET -> Icons.Default.WbTwilight
        WeatherCondition.CLEAR_NIGHT -> Icons.Default.NightsStay
        WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLOUDY -> Icons.Default.Cloud
        WeatherCondition.RAINY, WeatherCondition.STORMY -> Icons.Default.Grain
        WeatherCondition.SNOWY -> Icons.Default.Air
        WeatherCondition.FOGGY -> Icons.Default.Cloud
    }
}

fun getWeatherIconTint(condition: WeatherCondition): Color {
    return when (condition) {
        WeatherCondition.SUNNY -> Color(0xFFFBBF24)
        WeatherCondition.SUNSET -> Color(0xFFFB923C)
        WeatherCondition.CLEAR_NIGHT -> Color(0xFF93C5FD)
        WeatherCondition.PARTLY_CLOUDY -> Color(0xFFE2E8F0)
        WeatherCondition.CLOUDY -> Color(0xFF94A3B8)
        WeatherCondition.RAINY -> Color(0xFF60A5FA)
        WeatherCondition.STORMY -> Color(0xFFA78BFA)
        WeatherCondition.SNOWY -> Color(0xFFE0F2FE)
        WeatherCondition.FOGGY -> Color(0xFFCBD5E1)
    }
}
