package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

sealed interface WeatherUiState {
    object Loading : WeatherUiState
    data class Success(
        val weather: WeatherResponse,
        val isSaved: Boolean,
        val aiBriefing: String? = null,
        val alerts: List<WeatherAlert> = emptyList(),
        val selectedCityName: String,
        val selectedCountry: String?,
        val selectedAdmin1: String?,
        val selectedLat: Double,
        val selectedLng: Double
    ) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

sealed interface SearchState {
    object Idle : SearchState
    object Searching : SearchState
    data class Results(val list: List<GeocodingResult>) : SearchState
    data class Error(val message: String) : SearchState
}

sealed interface HistoryState {
    object Idle : HistoryState
    object Loading : HistoryState
    data class Success(val history: HistoricalResponse, val dateStr: String) : HistoryState
    data class Error(val message: String) : HistoryState
}

data class WeatherAlert(
    val title: String,
    val description: String,
    val level: AlertLevel
)

enum class AlertLevel {
    INFO, WARNING, SEVERE
}

class WeatherViewModel(private val repository: WeatherRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private val _searchState = MutableStateFlow<SearchState>(SearchState.Idle)
    val searchState: StateFlow<SearchState> = _searchState.asStateFlow()

    private val _historyState = MutableStateFlow<HistoryState>(HistoryState.Idle)
    val historyState: StateFlow<HistoryState> = _historyState.asStateFlow()

    // Dynamic, reactive state flow of saved favorites directly from Room DB
    val dbFavorites: StateFlow<List<SavedCity>> = repository.savedCities
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Keep track of current details
    private var currentCityName = "London"
    private var currentCountry: String? = "United Kingdom"
    private var currentAdmin1: String? = "England"
    private var currentLat = 51.50853
    private var currentLng = -0.12574

    private var searchJob: Job? = null
    private var briefingJob: Job? = null

    init {
        // Load default city on launch
        selectCity(currentCityName, currentLat, currentLng, currentCountry, currentAdmin1)
    }

    fun detectLocation(context: android.content.Context) {
        val locationManager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager
        if (locationManager != null) {
            try {
                val isGpsEnabled = locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
                val isNetworkEnabled = locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
                
                var location: android.location.Location? = null
                if (isGpsEnabled) {
                    location = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                }
                if (location == null && isNetworkEnabled) {
                    location = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
                }
                
                if (location != null) {
                    val lat = location.latitude
                    val lng = location.longitude
                    
                    _uiState.value = WeatherUiState.Loading
                    viewModelScope.launch {
                        try {
                            val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
                            var cityName = "Detected Location"
                            var countryName: String? = null
                            var admin1: String? = null
                            
                            val addresses = geocoder.getFromLocation(lat, lng, 1)
                            if (!addresses.isNullOrEmpty()) {
                                val address = addresses[0]
                                cityName = address.locality ?: address.subAdminArea ?: address.adminArea ?: "Detected Location"
                                countryName = address.countryName
                                admin1 = address.adminArea
                            }
                            selectCity(cityName, lat, lng, countryName, admin1)
                        } catch (e: Exception) {
                            selectCity("Detected GPS Location", lat, lng, "Earth", null)
                        }
                    }
                } else {
                    _searchState.value = SearchState.Error("No cached GPS coordinates available. Loading Rotary Way!")
                    selectCity("Hermanus (Rotary Way)", -34.4013, 19.2435, "South Africa", "Western Cape")
                }
            } catch (securityException: SecurityException) {
                _searchState.value = SearchState.Error("Fine GPS tracking permission required.")
            } catch (e: Exception) {
                _searchState.value = SearchState.Error("GPS locator failed: ${e.localizedMessage}")
            }
        } else {
            _searchState.value = SearchState.Error("System location manager offline.")
        }
    }

    fun selectCity(name: String, lat: Double, lng: Double, country: String?, admin1: String?) {
        currentCityName = name
        currentLat = lat
        currentLng = lng
        currentCountry = country
        currentAdmin1 = admin1

        _uiState.value = WeatherUiState.Loading
        _searchState.value = SearchState.Idle // Close search dropdown
        _historyState.value = HistoryState.Idle // Reset historical selection

        viewModelScope.launch {
            try {
                val forecast = repository.getForecast(lat, lng)
                if (forecast != null) {
                    val isSaved = repository.isCitySaved(lat, lng)
                    val alerts = calculateAlerts(forecast)
                    
                    _uiState.value = WeatherUiState.Success(
                        weather = forecast,
                        isSaved = isSaved,
                        aiBriefing = "Generating AI insights...",
                        alerts = alerts,
                        selectedCityName = name,
                        selectedCountry = country,
                        selectedAdmin1 = admin1,
                        selectedLat = lat,
                        selectedLng = lng
                    )

                    // Trigger Gemini briefing in background to avoid blocking
                    triggerAiBriefing(forecast)

                } else {
                    _uiState.value = WeatherUiState.Error("Could not load weather forecast.")
                }
            } catch (e: Exception) {
                _uiState.value = WeatherUiState.Error(e.localizedMessage ?: "Unknown error occurred.")
            }
        }
    }

    private fun triggerAiBriefing(forecast: WeatherResponse) {
        briefingJob?.cancel()
        val currentData = forecast.current ?: return
        val dailyData = forecast.daily ?: return
        val maxToday = dailyData.temperaturesMax.firstOrNull() ?: currentData.temperature
        val minToday = dailyData.temperaturesMin.firstOrNull() ?: currentData.temperature
        val condition = WeatherUtils.getWeatherInfo(currentData.weatherCode).description

        briefingJob = viewModelScope.launch {
            val briefing = repository.getAiBriefing(
                cityName = currentCityName,
                temp = currentData.temperature,
                humidity = currentData.humidity ?: 0.0,
                windSpeed = currentData.windSpeed,
                condition = condition,
                tempMax = maxToday,
                tempMin = minToday
            )
            
            val state = _uiState.value
            if (state is WeatherUiState.Success && state.selectedLat == currentLat && state.selectedLng == currentLng) {
                _uiState.value = state.copy(aiBriefing = briefing)
            }
        }
    }

    fun toggleFavorite() {
        viewModelScope.launch {
            val state = _uiState.value
            if (state is WeatherUiState.Success) {
                if (state.isSaved) {
                    repository.removeCityByCoordinates(state.selectedLat, state.selectedLng)
                    _uiState.value = state.copy(isSaved = false)
                } else {
                    val newCity = SavedCity(
                        name = state.selectedCityName,
                        latitude = state.selectedLat,
                        longitude = state.selectedLng,
                        country = state.selectedCountry ?: "",
                        admin1 = state.selectedAdmin1
                    )
                    repository.saveCity(newCity)
                    _uiState.value = state.copy(isSaved = true)
                }
            }
        }
    }

    fun searchCities(query: String) {
        if (query.trim().length < 2) {
            _searchState.value = SearchState.Idle
            return
        }

        searchJob?.cancel()
        _searchState.value = SearchState.Searching

        searchJob = viewModelScope.launch {
            try {
                val results = repository.searchCity(query)
                _searchState.value = SearchState.Results(results)
            } catch (e: Exception) {
                _searchState.value = SearchState.Error(e.localizedMessage ?: "Geocoding failed.")
            }
        }
    }

    fun fetchHistoricalWeather(dateStr: String) {
        _historyState.value = HistoryState.Loading
        viewModelScope.launch {
            try {
                val response = repository.getHistorical(currentLat, currentLng, dateStr)
                if (response?.daily != null) {
                    _historyState.value = HistoryState.Success(response, dateStr)
                } else {
                    _historyState.value = HistoryState.Error("Historical weather search returned no data for this date.")
                }
            } catch (e: Exception) {
                _historyState.value = HistoryState.Error(e.localizedMessage ?: "Failed to load history.")
            }
        }
    }

    private fun calculateAlerts(forecast: WeatherResponse): List<WeatherAlert> {
        val alerts = mutableListOf<WeatherAlert>()
        val current = forecast.current ?: return alerts
        val daily = forecast.daily ?: return alerts

        // Let's analyze current conditions to trigger severe warnings
        if (current.windSpeed > 30.0) {
            alerts.add(
                WeatherAlert(
                    title = "High Wind Warning",
                    description = "Gale-force gusts of up to ${current.windSpeed} km/h are currently recorded. Secure loose outdoor objects and limit driving.",
                    level = AlertLevel.SEVERE
                )
            )
        } else if (current.windSpeed > 15.0) {
            alerts.add(
                WeatherAlert(
                    title = "Breezy Conditions",
                    description = "Westerly winds of ${current.windSpeed} km/h make it feel cooler. Ideal for sailing but hold onto lightweight accessories.",
                    level = AlertLevel.INFO
                )
            )
        }

        val highTemp = daily.temperaturesMax.firstOrNull() ?: current.temperature
        if (highTemp > 35.0) {
            alerts.add(
                WeatherAlert(
                    title = "Extreme Heat Advisory",
                    description = "Temperatures are reaching extremely hot values of $highTemp°C. Wear loose clothing, sunscreen, and drink plenty of water to avoid heat exhaustion.",
                    level = AlertLevel.SEVERE
                )
            )
        }

        val lowTemp = daily.temperaturesMin.firstOrNull() ?: current.temperature
        if (lowTemp < 0.0) {
            alerts.add(
                WeatherAlert(
                    title = "Freeze Warning",
                    description = "Sub-zero temperatures of $lowTemp°C are expected overnight. Protect household plumbing, cover outdoor vegetation, and look after pets.",
                    level = AlertLevel.WARNING
                )
            )
        }

        val humidity = current.humidity ?: 0.0
        if (humidity > 90.0 && current.temperature > 25.0) {
            alerts.add(
                WeatherAlert(
                    title = "Heavy Humidity Index",
                    description = "High humidity level of $humidity% combined with warm temperature of ${current.temperature}°C increases discomfort index and morning fog risk.",
                    level = AlertLevel.INFO
                )
            )
        }

        // UV Index warning
        val maxUv = daily.uvIndexMax?.firstOrNull() ?: 0.0
        if (maxUv >= 8.0) {
            alerts.add(
                WeatherAlert(
                    title = "Very High UV Alert",
                    description = "Maximum UV Index of $maxUv is very high today. Protective clothing, sunglasses, SPF 30+ sunblock, and limiting midday sun exposure are strongly recommended.",
                    level = AlertLevel.WARNING
                )
            )
        } else if (maxUv >= 6.0) {
            alerts.add(
                WeatherAlert(
                    title = "High UV Exposure Risk",
                    description = "UV index peaks at $maxUv. Wear sunscreen during peak daylight hours.",
                    level = AlertLevel.INFO
                )
            )
        }

        // Precipitation warning
        val tempMaxProb = daily.precipitationProbabilitiesMax?.firstOrNull() ?: 0.0
        if (tempMaxProb > 75.0 && (current.weatherCode in listOf(61, 63, 65, 80, 81, 82, 95, 96, 99))) {
            alerts.add(
                WeatherAlert(
                    title = "High Rain Risk",
                    description = "Maximum precipitation probability is at $tempMaxProb%. Carry and prepare reliable umbrellas, waterproof shoes, and expect potential street ponding.",
                    level = AlertLevel.WARNING
                )
            )
        }

        return alerts
    }
}

class WeatherViewModelFactory(private val repository: WeatherRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WeatherViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WeatherViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
