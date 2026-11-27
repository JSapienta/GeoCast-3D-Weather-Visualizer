package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LocationInfo
import com.example.model.MusicTrack
import com.example.model.MusicUiState

@Composable
fun WeatherHeader(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchSuggestions: List<LocationInfo>,
    isSearching: Boolean,
    isWeatherLoading: Boolean,
    isLocatingUser: Boolean,
    locationNotice: String?,
    onDismissLocationNotice: () -> Unit,
    onUseCurrentLocation: () -> Unit,
    currentDeviceLocation: LocationInfo?,
    popularPresets: List<LocationInfo>,
    favoriteLocations: List<LocationInfo>,
    selectedLocation: LocationInfo,
    onSelectLocation: (LocationInfo) -> Unit,
    isCelsius: Boolean,
    onToggleUnit: () -> Unit,
    musicState: MusicUiState,
    onToggleMusicPlay: () -> Unit,
    onToggleMusicExpand: () -> Unit,
    onSelectMusicTrack: (MusicTrack) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    val quickCities = remember(favoriteLocations, popularPresets) {
        val favNames = favoriteLocations.map { "${it.name}|${it.country}".lowercase() }.toSet()
        favoriteLocations + popularPresets.filterNot {
            "${it.name}|${it.country}".lowercase() in favNames
        }
    }
    val favoriteKeySet = remember(favoriteLocations) {
        favoriteLocations.map { "${it.name}|${it.country}".lowercase() }.toSet()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Search bar + GPS My Location Button + Music Pill + Unit Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                color = Color.Black.copy(alpha = 0.45f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Color.White.copy(alpha = 0.25f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color(0xFF67E8F9),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))

                    TextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                "Search city...",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_location_input")
                    )

                    if (isSearching) {
                        CircularProgressIndicator(
                            color = Color(0xFF67E8F9),
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(7.dp))

            // Instant My Location GPS Button
            Surface(
                onClick = {
                    focusManager.clearFocus()
                    onUseCurrentLocation()
                },
                modifier = Modifier
                    .size(52.dp)
                    .testTag("my_location_button"),
                shape = CircleShape,
                color = if (selectedLocation.isCurrentLocation) Color(0x6610B981) else Color.Black.copy(alpha = 0.45f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selectedLocation.isCurrentLocation) Color(0xFF34D399) else Color.White.copy(alpha = 0.25f)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLocatingUser) {
                        CircularProgressIndicator(
                            color = Color(0xFF34D399),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Use my current location",
                            tint = if (selectedLocation.isCurrentLocation) Color(0xFF6EE7B7) else Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(7.dp))

            MusicHeaderPill(
                musicState = musicState,
                onTogglePlay = onToggleMusicPlay,
                onToggleExpand = onToggleMusicExpand
            )

            Spacer(modifier = Modifier.width(7.dp))

            Surface(
                onClick = onToggleUnit,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("unit_toggle_button"),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Color.White.copy(alpha = 0.25f)
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isCelsius) "°C" else "°F",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }

        // Location permission / GPS notice banner
        AnimatedVisibility(visible = !locationNotice.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xEE1E293B),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = locationNotice.orEmpty(),
                        color = Color.White,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissLocationNotice,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notice",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Expandable Music Soundscape Mixer
        MusicSoundscapeDrawer(
            musicState = musicState,
            onTogglePlay = onToggleMusicPlay,
            onSelectTrack = onSelectMusicTrack,
            onVolumeChange = onMusicVolumeChange
        )

        // Live Search Suggestions Dropdown
        AnimatedVisibility(
            visible = searchSuggestions.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xEE0F172A),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                shadowElevation = 8.dp
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    searchSuggestions.forEach { loc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelectLocation(loc)
                                    focusManager.clearFocus()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${loc.name}, ${loc.country}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Strip: Pinned "My Location" Chip + Favorites + Presets
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item(key = "my_location_chip") {
                val isCurrentSelected = selectedLocation.isCurrentLocation
                Surface(
                    onClick = {
                        focusManager.clearFocus()
                        onUseCurrentLocation()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isCurrentSelected) Color(0xFF059669) else Color(0x550F172A),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = if (isCurrentSelected) Color(0xFF34D399) else Color(0xFF38BDF8).copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.testTag("my_location_chip")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "My current location",
                            tint = if (isCurrentSelected) Color.White else Color(0xFF67E8F9),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (currentDeviceLocation != null) {
                                "My Location • ${currentDeviceLocation.name}"
                            } else {
                                "My Location"
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            items(quickCities, key = { "${it.name}|${it.country}" }) { preset ->
                val isSelected = !selectedLocation.isCurrentLocation &&
                        preset.name.equals(selectedLocation.name, ignoreCase = true) &&
                        preset.country.equals(selectedLocation.country, ignoreCase = true)
                val isFav = "${preset.name}|${preset.country}".lowercase() in favoriteKeySet
                Surface(
                    onClick = {
                        onSelectLocation(preset)
                        focusManager.clearFocus()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Color(0xFF0284C7) else Color.Black.copy(alpha = 0.35f),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        if (isFav) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Favorite city",
                                tint = Color(0xFFF472B6),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = preset.name,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = isWeatherLoading) {
            LinearProgressIndicator(
                color = Color(0xFF38BDF8),
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
            )
        }
    }
}
