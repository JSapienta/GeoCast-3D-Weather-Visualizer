package com.example.ui.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.WeatherData

@Composable
fun WeatherDetailsGrid(
    weather: WeatherData,
    modifier: Modifier = Modifier
) {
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
                subtitle = if (weather.humidity > 60) "Humid conditions" else "Optimal comfort",
                modifier = Modifier.weight(1f)
            )
            DetailCard(
                icon = Icons.Default.Air,
                iconTint = Color(0xFF34D399),
                title = "WIND",
                value = "${weather.windSpeed} km/h",
                subtitle = "Direction ${weather.windDirection}",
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
                subtitle = if (weather.uvIndex >= 6) "High protection needed" else "Moderate exposure",
                modifier = Modifier.weight(1f)
            )
            DetailCard(
                icon = Icons.Default.Speed,
                iconTint = Color(0xFFA78BFA),
                title = "AIR QUALITY",
                value = "AQI ${weather.airQualityIndex}",
                subtitle = "Clean air status",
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
                subtitle = "Barometric pressure",
                modifier = Modifier.weight(1f)
            )
            DetailCard(
                icon = Icons.Default.Visibility,
                iconTint = Color(0xFF67E8F9),
                title = "VISIBILITY",
                value = "${weather.visibility} km",
                subtitle = "Clear horizon line",
                modifier = Modifier.weight(1f)
            )
        }

        // Sunrise & Sunset Card with Solar Arc Visualizer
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
                androidx.compose.foundation.Canvas(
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
                        start = androidx.compose.ui.geometry.Offset(0f, horizonY),
                        end = androidx.compose.ui.geometry.Offset(w, horizonY),
                        strokeWidth = 2f
                    )
                    drawArc(
                        brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(Color(0xFFFBBF24), Color(0xFFFB923C))
                        ),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, 6f),
                        size = androidx.compose.ui.geometry.Size(w, (horizonY - 6f) * 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 4f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    )
                    val sunProgress = if (weather.condition.isDay) 0.62f else 0.92f
                    val angleRad = Math.toRadians(180.0 - sunProgress * 180.0)
                    val rx = w / 2f
                    val ry = horizonY - 6f
                    val sunX = rx + (rx * kotlin.math.cos(angleRad)).toFloat()
                    val sunY = horizonY - (ry * kotlin.math.sin(angleRad)).toFloat()
                    drawCircle(
                        color = Color(0x55FDE047),
                        radius = 14f,
                        center = androidx.compose.ui.geometry.Offset(sunX, sunY)
                    )
                    drawCircle(
                        color = Color(0xFFFDE047),
                        radius = 7f,
                        center = androidx.compose.ui.geometry.Offset(sunX, sunY)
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
