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
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.model.GeminiWeatherAdvice

@Composable
fun GeminiAdvisorCard(
    cityName: String,
    advice: GeminiWeatherAdvice,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("gemini_advisor_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color(0x42000000),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GEMINI WEATHER ADVISOR",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !advice.isLoading,
                    modifier = Modifier.size(32.dp)
                ) {
                    if (advice.isLoading) {
                        CircularProgressIndicator(
                            color = Color(0xFF34D399),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh AI insights",
                            tint = Color(0xFF67E8F9),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when {
                advice.isLoading && advice.summary.isBlank() -> {
                    Text(
                        text = "Analyzing $cityName conditions for outfit & sightseeing tips...",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
                advice.error != null -> {
                    Text(
                        text = advice.error,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp
                    )
                }
                advice.summary.isNotBlank() -> {
                    Text(
                        text = advice.summary,
                        color = Color(0xFFE0F2FE),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (advice.outfitTip.isNotBlank()) {
                            AdviceRow(
                                icon = Icons.Default.Checkroom,
                                iconTint = Color(0xFFFBBF24),
                                label = "Wear & Gear",
                                value = advice.outfitTip
                            )
                        }
                        if (advice.bestWindowTip.isNotBlank()) {
                            AdviceRow(
                                icon = Icons.Default.Schedule,
                                iconTint = Color(0xFF38BDF8),
                                label = "Best Window",
                                value = advice.bestWindowTip
                            )
                        }
                        if (advice.landmarkTip.isNotBlank()) {
                            AdviceRow(
                                icon = Icons.Default.Explore,
                                iconTint = Color(0xFF34D399),
                                label = "Landmark Tip",
                                value = advice.landmarkTip
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        text = "Tap refresh to generate personalized $cityName travel & outfit guidance.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AdviceRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String
) {
    Surface(
        color = Color.Black.copy(alpha = 0.34f),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label.uppercase(),
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
