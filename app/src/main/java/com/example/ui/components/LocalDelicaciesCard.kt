package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LocalDelicaciesState
import com.example.model.LocalDelicacy
import com.example.model.LocationInfo

@Composable
fun LocalDelicaciesCard(
    location: LocationInfo,
    delicaciesState: LocalDelicaciesState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedCategory by remember(location.name) { mutableStateOf("All") }

    val categories = remember(delicaciesState.delicacies) {
        val distinct = delicaciesState.delicacies.map { it.category }.distinct()
        listOf("All") + distinct
    }

    val effectiveCategory = remember(categories, selectedCategory) {
        if (selectedCategory in categories) selectedCategory else "All"
    }

    val filteredDelicacies = remember(delicaciesState.delicacies, effectiveCategory) {
        if (effectiveCategory == "All") {
            delicaciesState.delicacies
        } else {
            delicaciesState.delicacies.filter { it.category.equals(effectiveCategory, ignoreCase = true) }
        }
    }

    val openNearbySearch = remember(context, location) {
        { delicacy: LocalDelicacy ->
            val query = "${delicacy.name} near ${location.name}"
            val geoUri = Uri.parse("geo:${location.latitude},${location.longitude}?q=${Uri.encode(query)}")
            val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
            val webFallback = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}")
            )
            try {
                context.startActivity(mapIntent)
            } catch (_: Exception) {
                runCatching { context.startActivity(webFallback) }
            }
            Unit
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("local_delicacies_card"),
        shape = RoundedCornerShape(24.dp),
        color = Color(0x42000000),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header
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
                        imageVector = Icons.Default.Restaurant,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "LOCAL DELICACIES",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (delicaciesState.isAiEnriched) {
                                "Curated inside ${location.name} • Weather-matched"
                            } else {
                                "Popular bites inside ${location.name}"
                            },
                            color = Color(0xFFBAE6FD),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !delicaciesState.isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_delicacies_button")
                ) {
                    if (delicaciesState.isLoading) {
                        CircularProgressIndicator(
                            color = Color(0xFFFBBF24),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(17.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh local delicacies",
                            tint = Color(0xFF67E8F9),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (categories.size > 2) {
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories, key = { it }) { cat ->
                        val active = cat == effectiveCategory
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) Color(0xFFD97706) else Color.Black.copy(alpha = 0.36f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (active) Color(0xFFFDE047) else Color.White.copy(alpha = 0.14f)
                            )
                        ) {
                            Text(
                                text = cat,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredDelicacies.isEmpty()) {
                Text(
                    text = "Tap refresh to discover local food & street snacks around ${location.name}.",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(
                        filteredDelicacies,
                        key = { idx, item -> "${item.name}_$idx" }
                    ) { idx, delicacy ->
                        DelicacySpotCard(
                            delicacy = delicacy,
                            index = idx,
                            onLocateNearby = { openNearbySearch(delicacy) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DelicacySpotCard(
    delicacy: LocalDelicacy,
    index: Int,
    onLocateNearby: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(248.dp)
            .testTag("delicacy_item_$index"),
        shape = RoundedCornerShape(18.dp),
        color = Color.Black.copy(alpha = 0.36f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x33FBBF24)
                ) {
                    Text(
                        text = delicacy.category,
                        color = Color(0xFFFDE68A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = delicacy.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = delicacy.description,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WbSunny,
                    contentDescription = null,
                    tint = Color(0xFFFDE047),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = delicacy.weatherMatchNote,
                    color = Color(0xFFBAE6FD),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = delicacy.whereToFind,
                    color = Color(0xFFA7F3D0),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = onLocateNearby,
                shape = RoundedCornerShape(12.dp),
                color = Color(0x3338BDF8),
                border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("locate_delicacy_button_$index")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Locate ${delicacy.name} nearby",
                        tint = Color(0xFF67E8F9),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Locate Nearby",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
