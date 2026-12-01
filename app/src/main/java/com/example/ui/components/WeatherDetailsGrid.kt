package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WeatherData
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WeatherDetailsGrid(
    weather: WeatherData,
    modifier: Modifier = Modifier
) {
    val uvLabel = when {
        weather.uvIndex <= 2 -> "Low exposure"
        weather.uvIndex <= 5 -> "Moderate UV"
        weather.uvIndex <= 7 -> "High • Protection advised"
        else -> "Very High • Seek shade"
    }

    val aqiLabel = when {
        weather.airQualityIndex <= 50 -> "Good"
        weather.airQualityIndex <= 100 -> "Moderate"
        weather.airQualityIndex <= 150 -> "Sensitive groups"
        else -> "Unhealthy"
    }

    val visibilitySubtitle = when {
        weather.visibility >= 10.0 -> "Crystal-clear horizon"
        weather.visibility >= 5.0 -> "Good visibility"
        else -> "Reduced mist/haze"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weather_details_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailCard(
                icon = Icons.Default.WaterDrop,
                iconTint = Color(0xFF38BDF8),
                title = "HUMIDITY",
                value = "${weather.humidity}%",
                subtitle = if (weather.precipitationMm > 0.0) {
                    "Rain ${weather.precipitationMm} mm"
                } else if (weather.humidity > 65) {
                    "Humid • Clouds ${weather.cloudCoverPercent}%"
                } else {
                    "Comfortable • Clouds ${weather.cloudCoverPercent}%"
                },
                modifier = Modifier.weight(1f)
            )
            DetailCard(
                icon = Icons.Default.Air,
                iconTint = Color(0xFF34D399),
                title = "WIND",
                value = "${weather.windSpeed.roundToInt()} km/h",
                subtitle = "Blowing from ${weather.windDirection}",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailCard(
                icon = Icons.Default.WbSunny,
                iconTint = Color(0xFFFBBF24),
                title = "UV INDEX",
                value = "${weather.uvIndex}",
                subtitle = uvLabel,
                modifier = Modifier.weight(1f)
            )
            DetailCard(
                icon = Icons.Default.Speed,
                iconTint = Color(0xFFA78BFA),
                title = "AIR QUALITY",
                value = "AQI ${weather.airQualityIndex}",
                subtitle = if (weather.pm25 > 0.0) {
                    "$aqiLabel • PM2.5 ${"%.1f".format(weather.pm25)}"
                } else {
                    "$aqiLabel air quality"
                },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailCard(
                icon = Icons.Default.Compress,
                iconTint = Color(0xFFF472B6),
                title = "PRESSURE",
                value = "${weather.pressure} hPa",
                subtitle = if (weather.pressure >= 1016) "High pressure • Stable" else "Barometric pressure",
                modifier = Modifier.weight(1f)
            )
            DetailCard(
                icon = Icons.Default.Visibility,
                iconTint = Color(0xFF67E8F9),
                title = "VISIBILITY",
                value = "${weather.visibility} km",
                subtitle = visibilitySubtitle,
                modifier = Modifier.weight(1f)
            )
        }

        // Sunrise & Sunset Card with Real-Time Solar Arc Position
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0x42000000),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 20.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    if (w <= 1f || h <= 1f) return@Canvas
                    val horizonY = h - 6f
                    drawLine(
                        color = Color.White.copy(alpha = 0.2f),
                        start = Offset(0f, horizonY),
                        end = Offset(w, horizonY),
                        strokeWidth = 2f
                    )
                    drawArc(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFFBBF24), Color(0xFFFB923C))
                        ),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(0f, 6f),
                        size = Size(w, (horizonY - 6f) * 2f),
                        style = Stroke(
                            width = 4f,
                            cap = StrokeCap.Round
                        )
                    )
                    val sunProgress = weather.sunProgressFraction.coerceIn(0f, 1f)
                    val angleRad = Math.toRadians(180.0 - sunProgress * 180.0)
                    val rx = w / 2f
                    val ry = horizonY - 6f
                    val sunX = rx + (rx * cos(angleRad)).toFloat()
                    val sunY = horizonY - (ry * sin(angleRad)).toFloat()
                    drawCircle(
                        color = Color(0x55FDE047),
                        radius = 14f,
                        center = Offset(sunX, sunY)
                    )
                    drawCircle(
                        color = Color(0xFFFDE047),
                        radius = 7f,
                        center = Offset(sunX, sunY)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "SUNRISE",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = weather.sunrise,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WbTwilight,
                            contentDescription = null,
                            tint = Color(0xFFFB923C),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "SUNSET",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = weather.sunset,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = Color(0x38000000),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}
