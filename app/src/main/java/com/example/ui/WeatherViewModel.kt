package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AmbientMusicPlayer
import com.example.data.DeviceLocationHelper
import com.example.data.FavoritesRepository
import com.example.data.GeminiDioramaRepository
import com.example.data.LocalDelicaciesRepository
import com.example.data.LocationDisabledException
import com.example.data.NetworkMonitor
import com.example.data.WeatherRepository
import com.example.model.GeminiDioramaState
import com.example.model.GeminiWeatherAdvice
import com.example.model.LocalDelicaciesState
import com.example.model.LocationInfo
import com.example.model.MusicTrack
import com.example.model.MusicUiState
import com.example.model.NetworkConnectionType
import com.example.model.SceneRealismMode
import com.example.model.WeatherCondition
import com.example.model.WeatherData
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WeatherUiState(
    val selectedLocation: LocationInfo,
    val currentDeviceLocation: LocationInfo? = null,
    val weatherData: WeatherData? = null,
    val isWeatherLoading: Boolean = false,
    val isLocatingUser: Boolean = false,
    val locationNotice: String? = null,
    val locationSettingsRequired: Boolean = false,
    val networkType: NetworkConnectionType = NetworkConnectionType.WIFI,
    val isRefreshing: Boolean = false,
    val searchQuery: String = "",
    val searchSuggestions: List<LocationInfo> = emptyList(),
    val isSearching: Boolean = false,
    val isCelsius: Boolean = true,
    val selectedAtmosphere: String = "Real-time",
    val sceneRealismMode: SceneRealismMode = SceneRealismMode.HUMANOID_STREETLIFE,
    val isDioramaFullscreen: Boolean = false,
    val showDioramaDetailsDialog: Boolean = false,
    val gyroParallaxEnabled: Boolean = true,
    val favoriteLocations: List<LocationInfo> = emptyList()
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val weatherRepository = WeatherRepository()
    private val geminiRepository = GeminiDioramaRepository()
    private val delicaciesRepository = LocalDelicaciesRepository()
    private val favoritesRepository = FavoritesRepository(application.applicationContext)
    private val deviceLocationHelper = DeviceLocationHelper(application.applicationContext)
    private val networkMonitor = NetworkMonitor(application.applicationContext)
    private val musicPlayer = AmbientMusicPlayer()

    private val _uiState = MutableStateFlow(
        WeatherUiState(
            selectedLocation = weatherRepository.popularLocations[0],
            weatherData = weatherRepository.getCuratedWeather(weatherRepository.popularLocations[0]),
            networkType = networkMonitor.connectionType.value
        )
    )
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private val _dioramaState = MutableStateFlow(
        geminiRepository.buildReadyShowcaseState(
            location = weatherRepository.popularLocations[0],
            condition = WeatherCondition.SUNNY,
            lightingAtmosphere = "Real-time"
        )
    )
    val dioramaState: StateFlow<GeminiDioramaState> = _dioramaState.asStateFlow()

    private val _adviceState = MutableStateFlow(GeminiWeatherAdvice())
    val adviceState: StateFlow<GeminiWeatherAdvice> = _adviceState.asStateFlow()

    private val _delicaciesState = MutableStateFlow(
        delicaciesRepository.getInstantDelicacies(
            location = weatherRepository.popularLocations[0],
            condition = WeatherCondition.SUNNY
        )
    )
    val delicaciesState: StateFlow<LocalDelicaciesState> = _delicaciesState.asStateFlow()

    private val _musicState = MutableStateFlow(MusicUiState())
    val musicState: StateFlow<MusicUiState> = _musicState.asStateFlow()

    val popularPresets: List<LocationInfo> = weatherRepository.popularLocations

    private var searchJob: Job? = null
    private var weatherJob: Job? = null
    private var dioramaJob: Job? = null
    private var adviceJob: Job? = null
    private var delicaciesJob: Job? = null
    private var locationJob: Job? = null
    private var generationCounter = 0

    init {
        networkMonitor.start()
        observeNetworkConnectivity()
        observePreferencesAndBootstrap()
    }

    fun hasLocationPermission(): Boolean = deviceLocationHelper.hasLocationPermission()

    private fun observeNetworkConnectivity() {
        viewModelScope.launch {
            var previousType = networkMonitor.connectionType.value
            networkMonitor.connectionType.collect { currentType ->
                _uiState.update { it.copy(networkType = currentType) }
                val reconnected = previousType == NetworkConnectionType.OFFLINE &&
                    currentType != NetworkConnectionType.OFFLINE
                previousType = currentType
                if (reconnected) {
                    refreshWeather()
                }
            }
        }
    }

    private fun observePreferencesAndBootstrap() {
        viewModelScope.launch {
            favoritesRepository.favoriteLocationsFlow.collect { favs ->
                _uiState.update { it.copy(favoriteLocations = favs) }
            }
        }
        viewModelScope.launch {
            val isCelsius = favoritesRepository.isCelsiusFlow.first()
            val musicPlaying = favoritesRepository.musicPlayingFlow.first()
            val musicTrack = favoritesRepository.musicTrackFlow.first()
            val musicVolume = favoritesRepository.musicVolumeFlow.first()
            val lastLoc = favoritesRepository.lastSelectedLocationFlow.first()

            _uiState.update { state ->
                val targetLoc = if (lastLoc != null && !lastLoc.isCurrentLocation) {
                    lastLoc
                } else {
                    state.selectedLocation
                }
                state.copy(
                    isCelsius = isCelsius,
                    selectedLocation = targetLoc,
                    weatherData = weatherRepository.getCuratedWeather(targetLoc)
                )
            }
            _musicState.update {
                it.copy(
                    isPlaying = musicPlaying,
                    selectedTrack = musicTrack,
                    volume = musicVolume
                )
            }
            musicPlayer.setTrack(musicTrack)
            musicPlayer.setVolume(musicVolume)
            musicPlayer.setPlaying(musicPlaying)

            if (deviceLocationHelper.hasLocationPermission()) {
                fetchCurrentLocationWeather()
            } else {
                loadLocationData(_uiState.value.selectedLocation, forceRefresh = false)
            }
        }
    }

    fun fetchCurrentLocationWeather() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLocatingUser = true,
                    locationNotice = null,
                    locationSettingsRequired = false
                )
            }
            val result = deviceLocationHelper.getCurrentLocationInfo()
            result.onSuccess { currentLoc ->
                _uiState.update {
                    it.copy(
                        currentDeviceLocation = currentLoc,
                        selectedLocation = currentLoc,
                        isLocatingUser = false,
                        locationNotice = null,
                        locationSettingsRequired = false,
                        searchQuery = "",
                        searchSuggestions = emptyList(),
                        weatherData = weatherRepository.getCuratedWeather(currentLoc)
                    )
                }
                favoritesRepository.saveLastSelectedLocation(currentLoc)
                loadLocationData(currentLoc, forceRefresh = true)
            }.onFailure { err ->
                val settingsNeeded = err is LocationDisabledException
                _uiState.update {
                    it.copy(
                        isLocatingUser = false,
                        locationSettingsRequired = settingsNeeded,
                        locationNotice = err.message ?: "Unable to read GPS location. Check device Location settings."
                    )
                }
                if (_uiState.value.currentDeviceLocation == null) {
                    loadLocationData(_uiState.value.selectedLocation, forceRefresh = false)
                }
            }
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                isLocatingUser = false,
                locationSettingsRequired = false,
                locationNotice = "Location permission denied. Tap the GPS icon anytime or search any city."
            )
        }
        if (_uiState.value.weatherData?.isLive != true) {
            loadLocationData(_uiState.value.selectedLocation, forceRefresh = false)
        }
    }

    fun dismissLocationNotice() {
        _uiState.update { it.copy(locationNotice = null, locationSettingsRequired = false) }
    }

    fun selectLocation(location: LocationInfo) {
        _uiState.update {
            it.copy(
                selectedLocation = location,
                searchQuery = "",
                searchSuggestions = emptyList(),
                isSearching = false,
                locationNotice = null,
                locationSettingsRequired = false,
                weatherData = weatherRepository.getCuratedWeather(location)
            )
        }
        viewModelScope.launch {
            favoritesRepository.saveLastSelectedLocation(location)
        }
        loadLocationData(location, forceRefresh = false)
    }

    fun refreshWeather() {
        if (_uiState.value.selectedLocation.isCurrentLocation) {
            fetchCurrentLocationWeather()
        } else {
            loadLocationData(_uiState.value.selectedLocation, forceRefresh = true)
        }
    }

    private fun loadLocationData(location: LocationInfo, forceRefresh: Boolean) {
        weatherJob?.cancel()
        dioramaJob?.cancel()
        adviceJob?.cancel()
        delicaciesJob?.cancel()
        val initialCondition = _uiState.value.weatherData?.condition ?: WeatherCondition.SUNNY
        _delicaciesState.value = delicaciesRepository.getInstantDelicacies(location, initialCondition)

        weatherJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isWeatherLoading = true,
                    isRefreshing = forceRefresh
                )
            }
            val weather = weatherRepository.getWeatherData(location, forceRefresh = forceRefresh)
            val readyShowcase = geminiRepository.buildReadyShowcaseState(
                location = location,
                condition = weather.condition,
                lightingAtmosphere = _uiState.value.selectedAtmosphere
            )
            _uiState.update {
                it.copy(
                    weatherData = weather,
                    isWeatherLoading = false,
                    isRefreshing = false
                )
            }
            _dioramaState.value = readyShowcase
            _delicaciesState.value = delicaciesRepository.getInstantDelicacies(location, weather.condition)
            fetchWeatherAdvice(weather)
            loadLocalDelicacies(weather, forceRefresh = forceRefresh)
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchSuggestions = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(250)
            _uiState.update { it.copy(isSearching = true) }
            val results = weatherRepository.searchLocation(query)
            _uiState.update { it.copy(searchSuggestions = results, isSearching = false) }
        }
    }

    fun toggleTemperatureUnit() {
        val next = !_uiState.value.isCelsius
        _uiState.update { it.copy(isCelsius = next) }
        viewModelScope.launch {
            favoritesRepository.setCelsius(next)
        }
    }

    fun toggleSceneRealismMode() {
        _uiState.update {
            val next = if (it.sceneRealismMode == SceneRealismMode.HUMANOID_STREETLIFE) {
                SceneRealismMode.CITY_LANDMARKS
            } else {
                SceneRealismMode.HUMANOID_STREETLIFE
            }
            it.copy(sceneRealismMode = next)
        }
    }

    fun toggleFavorite(location: LocationInfo = _uiState.value.selectedLocation) {
        viewModelScope.launch {
            favoritesRepository.toggleFavorite(location)
        }
    }

    fun toggleGyroParallax() {
        _uiState.update { it.copy(gyroParallaxEnabled = !it.gyroParallaxEnabled) }
    }

    fun setDioramaFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isDioramaFullscreen = fullscreen) }
    }

    fun setDioramaDetailsDialog(show: Boolean) {
        _uiState.update { it.copy(showDioramaDetailsDialog = show) }
    }

    fun setAtmosphereAndRegenerate(atmosphere: String) {
        val loc = _uiState.value.selectedLocation
        val condition = _uiState.value.weatherData?.condition ?: WeatherCondition.SUNNY
        val instantStyle = geminiRepository.buildPresetStyle(condition, atmosphere)
        _uiState.update { it.copy(selectedAtmosphere = atmosphere) }
        _dioramaState.update {
            it.copy(
                customStyle = instantStyle,
                statusMessage = "Switched atmosphere to $atmosphere. Synthesizing with Gemini..."
            )
        }
        triggerGeminiDiorama(loc, condition, atmosphere)
    }

    fun triggerGeminiDiorama(
        location: LocationInfo = _uiState.value.selectedLocation,
        condition: WeatherCondition = _uiState.value.weatherData?.condition ?: WeatherCondition.SUNNY,
        customAtmosphere: String = _uiState.value.selectedAtmosphere
    ) {
        dioramaJob?.cancel()
        generationCounter += 1
        val variation = generationCounter
        dioramaJob = viewModelScope.launch {
            _dioramaState.update {
                it.copy(
                    isLoading = true,
                    statusMessage = "Synthesizing realistic 3D scene with Gemini..."
                )
            }
            val result = geminiRepository.generate3DLandmarkDiorama(
                location = location,
                condition = condition,
                lightingAtmosphere = customAtmosphere,
                variationIndex = variation
            )
            _dioramaState.value = result
        }
    }

    fun fetchWeatherAdvice(weather: WeatherData? = _uiState.value.weatherData) {
        if (weather == null) return
        adviceJob?.cancel()
        adviceJob = viewModelScope.launch {
            _adviceState.update { it.copy(isLoading = true, error = null) }
            val advice = geminiRepository.generateWeatherAdvice(weather)
            _adviceState.value = advice
        }
    }

    fun refreshLocalDelicacies(weather: WeatherData? = _uiState.value.weatherData) {
        val targetWeather = weather ?: return
        loadLocalDelicacies(targetWeather, forceRefresh = true)
    }

    private fun loadLocalDelicacies(weather: WeatherData, forceRefresh: Boolean) {
        delicaciesJob?.cancel()
        delicaciesJob = viewModelScope.launch {
            _delicaciesState.update { current ->
                val base = if (current.locationName.equals(weather.location.name, ignoreCase = true) &&
                    current.delicacies.isNotEmpty()
                ) {
                    current
                } else {
                    delicaciesRepository.getInstantDelicacies(weather.location, weather.condition)
                }
                base.copy(isLoading = true, error = null)
            }
            val result = delicaciesRepository.fetchLocalDelicacies(
                weather = weather,
                forceRefresh = forceRefresh
            )
            _delicaciesState.value = result
        }
    }

    fun toggleMusicPlayback() {
        val next = !_musicState.value.isPlaying
        _musicState.update { it.copy(isPlaying = next) }
        musicPlayer.setPlaying(next)
        viewModelScope.launch {
            favoritesRepository.setMusicPlaying(next)
        }
    }

    fun selectMusicTrack(track: MusicTrack) {
        _musicState.update { it.copy(selectedTrack = track, isPlaying = true) }
        musicPlayer.setTrack(track)
        musicPlayer.setPlaying(true)
        viewModelScope.launch {
            favoritesRepository.setMusicTrack(track)
            favoritesRepository.setMusicPlaying(true)
        }
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _musicState.update { it.copy(volume = clamped) }
        musicPlayer.setVolume(clamped)
        viewModelScope.launch {
            favoritesRepository.setMusicVolume(clamped)
        }
    }

    fun toggleMusicPanelExpanded() {
        _musicState.update { it.copy(isExpanded = !it.isExpanded) }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        musicPlayer.onForegroundChanged(inForeground)
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.stop()
        musicPlayer.release()
    }
}
