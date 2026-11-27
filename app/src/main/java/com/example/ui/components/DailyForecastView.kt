package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DailyForecast

@Composable
fun DailyForecastView(
    daily: List<DailyForecast>,
    isCelsius: Boolean,
    modifier: Modifier = Modifier
) {
    val overallMin = daily.minOfOrNull { it.minTemp } ?: 0.0
    val overallMax = daily.maxOfOrNull { it.maxTemp } ?: 30.0

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_forecast_view"),
        shape = RoundedCornerShape(24.dp),
        color = Color(0x38000000),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = Color(0xFF67E8F9),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "7-DAY OUTLOOK",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                daily.forEach { item ->
                    DailyForecastRow(
                        item = item,
                        isCelsius = isCelsius,
                        overallMin = overallMin,
                        overallMax = overallMax
                    )
                }
            }
        }
    }
}

@Composable
fun DailyForecastRow(
    item: DailyForecast,
    isCelsius: Boolean,
    overallMin: Double,
    overallMax: Double
) {
    val tempRange = (overallMax - overallMin).coerceAtLeast(1.0)
    val leftFraction = ((item.minTemp - overallMin) / tempRange).coerceIn(0.0, 1.0).toFloat()
    val rightFraction = ((item.maxTemp - overallMin) / tempRange).coerceIn(0.0, 1.0).toFloat()
    val barWidthFraction = (rightFraction - leftFraction).coerceAtLeast(0.12f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Day name
        Text(
            text = item.dayOfWeek,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(58.dp)
        )

        // Rain chance
        if (item.precipitationChance > 15) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.width(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WaterDrop,
                    contentDescription = null,
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "${item.precipitationChance}%",
                    color = Color(0xFF93C5FD),
                    fontSize = 10.sp
                )
            }
        } else {
            Spacer(modifier = Modifier.width(44.dp))
        }

        // Weather Icon
        Icon(
            imageVector = getWeatherIcon(item.condition),
            contentDescription = null,
            tint = getWeatherIconTint(item.condition),
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(14.dp))

        // Low Temp
        Text(
            text = formatTemp(item.minTemp, isCelsius),
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(36.dp)
        )

        // Accurate Temperature Range Bar Slider positioned between min and max
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.15f))
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                if (leftFraction > 0.02f) {
                    Spacer(modifier = Modifier.weight(leftFraction))
                }
                Box(
                    modifier = Modifier
                        .weight(barWidthFraction)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF38BDF8),
                                    Color(0xFFFBBF24),
                                    Color(0xFFFB923C)
                                )
                            )
                        )
                )
                val remainingFraction = (1.0f - (leftFraction + barWidthFraction)).coerceAtLeast(0f)
                if (remainingFraction > 0.02f) {
                    Spacer(modifier = Modifier.weight(remainingFraction))
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // High Temp
        Text(
            text = formatTemp(item.maxTemp, isCelsius),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(36.dp)
        )
    }
}
