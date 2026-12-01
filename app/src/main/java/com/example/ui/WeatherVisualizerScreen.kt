package com.example.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.WeatherCondition
import com.example.ui.components.AtmosphericSkyBackdrop
import com.example.ui.components.CurrentWeatherCard
import com.example.ui.components.DailyForecastView
import com.example.ui.components.DioramaHeroCard
import com.example.ui.components.FullscreenDioramaDialog
import com.example.ui.components.GeminiAdvisorCard
import com.example.ui.components.GeminiDioramaControls
import com.example.ui.components.HourlyForecastView
import com.example.ui.components.LocalDelicaciesCard
import com.example.ui.components.WeatherDetailsGrid
import com.example.ui.components.WeatherHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherVisualizerScreen(
    viewModel: WeatherViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dioramaState by viewModel.dioramaState.collectAsStateWithLifecycle()
    val adviceState by viewModel.adviceState.collectAsStateWithLifecycle()
    val delicaciesState by viewModel.delicaciesState.collectAsStateWithLifecycle()
    val musicState by viewModel.musicState.collectAsStateWithLifecycle()

    var hasRequestedStartupPermission by rememberSaveable { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.fetchCurrentLocationWeather()
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    val locationSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (viewModel.hasLocationPermission()) {
            viewModel.fetchCurrentLocationWeather()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasRequestedStartupPermission && !viewModel.hasLocationPermission()) {
            hasRequestedStartupPermission = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    val requestOrFetchMyLocation = remember(viewModel, locationPermissionLauncher) {
        {
            if (viewModel.hasLocationPermission()) {
                viewModel.fetchCurrentLocationWeather()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    )
                )
            }
        }
    }

    val openLocationSettings = remember(locationSettingsLauncher) {
        {
            runCatching {
                locationSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            Unit
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppForegroundChanged(false)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (uiState.isDioramaFullscreen) {
        BackHandler {
            viewModel.setDioramaFullscreen(false)
        }
    }

    val condition = uiState.weatherData?.condition ?: WeatherCondition.SUNNY
    val likelyNextCondition = uiState.weatherData?.likelyNextCondition ?: condition
    val isFavorite = remember(uiState.favoriteLocations, uiState.selectedLocation) {
        uiState.favoriteLocations.any {
            it.name.equals(uiState.selectedLocation.name, ignoreCase = true) &&
                it.country.equals(uiState.selectedLocation.country, ignoreCase = true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AtmosphericSkyBackdrop(
                condition = condition,
                customStyle = dioramaState.customStyle,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WeatherHeader(
                    searchQuery = uiState.searchQuery,
                    onSearchQueryChange = viewModel::onSearchQueryChanged,
                    searchSuggestions = uiState.searchSuggestions,
                    isSearching = uiState.isSearching,
                    isWeatherLoading = uiState.isWeatherLoading,
                    isLocatingUser = uiState.isLocatingUser,
                    locationNotice = uiState.locationNotice,
                    locationSettingsRequired = uiState.locationSettingsRequired,
                    onOpenLocationSettings = openLocationSettings,
                    onDismissLocationNotice = viewModel::dismissLocationNotice,
                    onUseCurrentLocation = requestOrFetchMyLocation,
                    currentDeviceLocation = uiState.currentDeviceLocation,
                    popularPresets = viewModel.popularPresets,
                    favoriteLocations = uiState.favoriteLocations,
                    selectedLocation = uiState.selectedLocation,
                    onSelectLocation = viewModel::selectLocation,
                    isCelsius = uiState.isCelsius,
                    onToggleUnit = viewModel::toggleTemperatureUnit,
                    networkType = uiState.networkType,
                    isLiveWeather = uiState.weatherData?.isLive == true,
                    lastUpdatedEpochMs = uiState.weatherData?.lastUpdatedEpochMs,
                    musicState = musicState,
                    onToggleMusicPlay = viewModel::toggleMusicPlayback,
                    onToggleMusicExpand = viewModel::toggleMusicPanelExpanded,
                    onSelectMusicTrack = viewModel::selectMusicTrack,
                    onMusicVolumeChange = viewModel::setMusicVolume,
                    modifier = Modifier.widthIn(max = 720.dp)
                )

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refreshWeather,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("weather_scrollable_content"),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 32.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "diorama_hero") {
                            DioramaHeroCard(
                                location = uiState.selectedLocation,
                                condition = condition,
                                likelyNextCondition = likelyNextCondition,
                                dioramaState = dioramaState,
                                realismMode = uiState.sceneRealismMode,
                                isFavorite = isFavorite,
                                gyroEnabled = uiState.gyroParallaxEnabled,
                                onToggleRealismMode = viewModel::toggleSceneRealismMode,
                                onToggleFavorite = { viewModel.toggleFavorite(uiState.selectedLocation) },
                                onToggleGyro = viewModel::toggleGyroParallax,
                                onExpandFullscreen = { viewModel.setDioramaFullscreen(true) },
                                onInfoClick = { viewModel.setDioramaDetailsDialog(true) }
                            )
                        }

                        val weather = uiState.weatherData
                        if (weather != null) {
                            item(key = "current_weather") {
                                CurrentWeatherCard(
                                    weather = weather,
                                    isCelsius = uiState.isCelsius
                                )
                            }

                            item(key = "gemini_studio") {
                                GeminiDioramaControls(
                                    location = uiState.selectedLocation,
                                    condition = weather.condition,
                                    dioramaState = dioramaState,
                                    realismMode = uiState.sceneRealismMode,
                                    selectedAtmosphere = uiState.selectedAtmosphere,
                                    onSelectAtmosphere = viewModel::setAtmosphereAndRegenerate,
                                    onRegenerate = {
                                        viewModel.triggerGeminiDiorama(
                                            location = uiState.selectedLocation,
                                            condition = weather.condition
                                        )
                                    },
                                    onOpenFullscreen = { viewModel.setDioramaFullscreen(true) },
                                    showDetailsDialog = uiState.showDioramaDetailsDialog,
                                    onSetShowDetailsDialog = viewModel::setDioramaDetailsDialog
                                )
                            }

                            item(key = "gemini_advisor") {
                                GeminiAdvisorCard(
                                    cityName = weather.location.name,
                                    advice = adviceState,
                                    onRefresh = { viewModel.fetchWeatherAdvice(weather) }
                                )
                            }

                            item(key = "local_delicacies") {
                                LocalDelicaciesCard(
                                    location = uiState.selectedLocation,
                                    delicaciesState = delicaciesState,
                                    onRefresh = { viewModel.refreshLocalDelicacies(weather) }
                                )
                            }

                            item(key = "hourly_forecast") {
                                HourlyForecastView(
                                    hourly = weather.hourly,
                                    isCelsius = uiState.isCelsius
                                )
                            }

                            item(key = "daily_forecast") {
                                DailyForecastView(
                                    daily = weather.daily,
                                    isCelsius = uiState.isCelsius
                                )
                            }

                            item(key = "weather_details") {
                                WeatherDetailsGrid(weather = weather)
                            }

                            item(key = "nav_inset_spacer") {
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                        } else {
                            item(key = "weather_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = Color(0xFF67E8F9))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.isDioramaFullscreen) {
        FullscreenDioramaDialog(
            location = uiState.selectedLocation,
            condition = condition,
            dioramaState = dioramaState,
            realismMode = uiState.sceneRealismMode,
            onDismiss = { viewModel.setDioramaFullscreen(false) }
        )
    }
}
