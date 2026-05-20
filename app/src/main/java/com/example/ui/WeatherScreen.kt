package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.CurrentWeather
import com.example.data.DailyForecast
import com.example.data.GeocodingResult
import com.example.data.HourlyForecast
import com.example.data.SavedCity
import com.example.data.WeatherResponse
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest

// --- THEME UTILS & EXPLICIT DESIGN SYSTEM COLORS FOR "GEOMETRIC BALANCE" ---
object DesignTheme {
    val BgColor = Color(0xFFFDFCFF)
    val DarkTextColor = Color(0xFF1A1C1E)
    val MutedTextColor = Color(0xFF44474E)
    val BrandPurple = Color(0xFF6750A4)
    val ContainerPurpleLight = Color(0xFFEADDFF)
    val DeepPurpleText = Color(0xFF21005D)
    val MediumPurpleAccent = Color(0xFFD0BCFF)
    val ContainerPinkLight = Color(0xFFFFD8E4)
    val DeepPinkText = Color(0xFF31111D)
    val BaseSlateBg = Color(0xFFF3F3FA)
    val BorderSlateLine = Color(0xFFE1E2EC)
    val AlertPeachBg = Color(0xFFFFDAD6)
    val AlertRedText = Color(0xFF410002)
    val AlertRedBorder = Color(0xFFF9DEDC)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    viewModel: WeatherViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchState by viewModel.searchState.collectAsState()
    val historyState by viewModel.historyState.collectAsState()
    val favorites by viewModel.dbFavorites.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var selectedHistoryDate by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current

    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            viewModel.detectLocation(context)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DesignTheme.BgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // --- HEADER SEARCH & LOCATION BLOCK ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Search Input Field styled with Geometric Balance aesthetic
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        viewModel.searchCities(it)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input"),
                    placeholder = { 
                        Text(
                            "Search local archives or current cities...", 
                            color = DesignTheme.MutedTextColor.copy(alpha = 0.65f),
                            fontSize = 14.sp
                        ) 
                    },
                    leadingIcon = { 
                        Icon(
                            Icons.Default.Search, 
                            contentDescription = "Search", 
                            tint = DesignTheme.BrandPurple
                        ) 
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                viewModel.searchCities("")
                                focusManager.clearFocus()
                            }) {
                                Icon(
                                    Icons.Default.Clear, 
                                    contentDescription = "Clear", 
                                    tint = DesignTheme.DarkTextColor
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DesignTheme.BaseSlateBg,
                        unfocusedContainerColor = DesignTheme.BaseSlateBg,
                        focusedBorderColor = DesignTheme.BrandPurple,
                        unfocusedBorderColor = DesignTheme.BorderSlateLine,
                        cursorColor = DesignTheme.BrandPurple,
                        focusedTextColor = DesignTheme.DarkTextColor,
                        unfocusedTextColor = DesignTheme.DarkTextColor
                    ),
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = DesignTheme.DarkTextColor)
                )

                // Suggestion Dropout popup with solid borders and modern drop-shadows
                AnimatedVisibility(
                    visible = searchState is SearchState.Results && searchQuery.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .heightIn(max = 240.dp)
                            .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(20.dp))
                            .testTag("search_results"),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        val results = (searchState as? SearchState.Results)?.list ?: emptyList()
                        if (results.isEmpty()) {
                            Text(
                                "No location options found.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(color = DesignTheme.MutedTextColor)
                            )
                        } else {
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                results.forEach { result ->
                                    val region = if (!result.admin1.isNullOrEmpty()) "${result.admin1}, " else ""
                                    val subtitle = "$region${result.country ?: ""}"
                                    ListItem(
                                        headlineContent = { 
                                            Text(
                                                result.name, 
                                                fontWeight = FontWeight.Bold,
                                                color = DesignTheme.DarkTextColor
                                            ) 
                                        },
                                        supportingContent = { 
                                            Text(
                                                subtitle,
                                                color = DesignTheme.MutedTextColor
                                            ) 
                                        },
                                        leadingContent = { 
                                            Icon(
                                                Icons.Default.LocationOn, 
                                                contentDescription = "Pin Location",
                                                tint = DesignTheme.BrandPurple
                                            ) 
                                        },
                                        colors = ListItemDefaults.colors(containerColor = Color.White),
                                        modifier = Modifier
                                            .clickable {
                                                viewModel.selectCity(
                                                    name = result.name,
                                                    lat = result.latitude,
                                                    lng = result.longitude,
                                                    country = result.country,
                                                    admin1 = result.admin1
                                                )
                                                searchQuery = ""
                                                focusManager.clearFocus()
                                            }
                                            .testTag("location_result_${result.name}")
                                    )
                                    HorizontalDivider(color = DesignTheme.BorderSlateLine.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElevatedButton(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        colors = ButtonDefaults.elevatedButtonColors(
                            containerColor = DesignTheme.BrandPurple,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("detect_gps_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Find coordinates near me via GPS satellite",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Detect GPS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    ElevatedButton(
                        onClick = {
                            viewModel.selectCity(
                                name = "Hermanus (Rotary Way)",
                                lat = -34.4013,
                                lng = 19.2435,
                                country = "South Africa",
                                admin1 = "Western Cape"
                            )
                            focusManager.clearFocus()
                        },
                        colors = ButtonDefaults.elevatedButtonColors(
                            containerColor = Color(0xFFE91E63),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(40.dp)
                            .testTag("hermanus_station_btn"),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Air,
                            contentDescription = "Go to weather station at Rotary Way",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rotary Way Wind", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Saved/Favorites capsule chips
                if (favorites.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(favorites) { favorite ->
                            AssistChip(
                                onClick = {
                                    viewModel.selectCity(
                                        name = favorite.name,
                                        lat = favorite.latitude,
                                        lng = favorite.longitude,
                                        country = favorite.country,
                                        admin1 = favorite.admin1
                                    )
                                    focusManager.clearFocus()
                                },
                                label = { 
                                    Text(
                                        favorite.name, 
                                        color = DesignTheme.DeepPurpleText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ) 
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = "Starred Location Indicator",
                                        tint = Color(0xFFFFC107),
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = DesignTheme.ContainerPurpleLight,
                                    leadingIconContentColor = DesignTheme.DeepPurpleText
                                ),
                                border = AssistChipDefaults.assistChipBorder(
                                    enabled = true, 
                                    borderColor = DesignTheme.MediumPurpleAccent
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("fav_chip_${favorite.name}")
                            )
                        }
                    }
                }
            }

            // --- MAIN PAGE LAYOUT PANEL ---
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val state = uiState) {
                    is WeatherUiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = DesignTheme.BrandPurple)
                        }
                    }
                    is WeatherUiState.Success -> {
                        val current = state.weather.current
                        val daily = state.weather.daily
                        val hourly = state.weather.hourly

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Current Temperature Block
                            LocationAndTempBlock(
                                state = state,
                                onFavoriteToggle = { viewModel.toggleFavorite() }
                            )

                            // Hermanus Rotary Way Special Paraglider Wind Cockpit
                            if (current != null) {
                                HermanusParaglidingCockpit(
                                    current = current,
                                    cityName = state.selectedCityName
                                )
                            }

                            // AI Briefing Card
                            AiBriefingCard(
                                aiBriefing = state.aiBriefing
                            )

                            // Static Weather Alerts Block
                            if (state.alerts.isNotEmpty()) {
                                WeatherAlertsBlock(
                                    alerts = state.alerts
                                )
                            }

                            // Dynamic Grid (Wind, Humidity, Pressure, UV)
                            if (current != null) {
                                CurrentStatsGrid(
                                    current = current,
                                    maxTemp = daily?.temperaturesMax?.firstOrNull() ?: current.temperature,
                                    minTemp = daily?.temperaturesMin?.firstOrNull() ?: current.temperature,
                                    maxUv = daily?.uvIndexMax?.firstOrNull() ?: 0.0
                                )
                            }

                            // Interactive Analytics Canvas Charts Block (Temp, Precip, Wind)
                            InteractiveForecastCharts(
                                daily = daily,
                                historyState = historyState
                            )

                            // Historical Archives Trigger Panel
                            HistoricalLookupBlock(
                                historyState = historyState,
                                onHistoryPick = {
                                    selectedHistoryDate = it
                                    viewModel.fetchHistoricalWeather(it)
                                    showHistoryDialog = true
                                }
                            )

                            // Hourly Forecast Panel
                            if (hourly != null) {
                                HourlyForecastBlock(
                                    hourly = hourly
                                )
                            }

                            // 10 Day Forecast panel
                            if (daily != null) {
                                DailyForecastBlock(
                                    daily = daily
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                    is WeatherUiState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.CloudOff, 
                                contentDescription = "Offline Error", 
                                modifier = Modifier.size(64.dp), 
                                tint = DesignTheme.BrandPurple.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                state.message,
                                color = DesignTheme.DarkTextColor,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                            Button(
                                onClick = { viewModel.selectCity("London", 51.50853, -0.12574, "United Kingdom", "England") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = DesignTheme.BrandPurple, 
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Load London Default")
                            }
                        }
                    }
                }
            }
        }
    }

    // Historical comparative details dialog
    if (showHistoryDialog) {
        Dialog(onDismissRequest = { showHistoryDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Historical Archive Data",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.BrandPurple
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${WeatherUtils.formatDateDisplay(selectedHistoryDate)} Archive Lookup",
                        style = MaterialTheme.typography.bodySmall,
                        color = DesignTheme.MutedTextColor
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    when (val hs = historyState) {
                        is HistoryState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DesignTheme.BrandPurple)
                            }
                        }
                        is HistoryState.Success -> {
                            val historicalDaily = hs.history.daily
                            if (historicalDaily != null && historicalDaily.time.isNotEmpty()) {
                                val weatherCode = historicalDaily.weatherCodes?.firstOrNull() ?: 0
                                val tempMax = historicalDaily.temperaturesMax.firstOrNull() ?: 0.0
                                val tempMin = historicalDaily.temperaturesMin.firstOrNull() ?: 0.0
                                val rainSum = historicalDaily.precipitationSum?.firstOrNull() ?: 0.0
                                val windMax = historicalDaily.windSpeedMax?.firstOrNull() ?: 0.0

                                val info = WeatherUtils.getWeatherInfo(weatherCode)

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // Condition Highlight block
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                color = DesignTheme.ContainerPurpleLight,
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .padding(12.dp)
                                    ) {
                                        Icon(
                                            info.icon,
                                            contentDescription = info.description,
                                            tint = DesignTheme.DeepPurpleText,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                info.description,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = DesignTheme.DeepPurpleText
                                            )
                                            Text(
                                                "Archive Conditions recorded",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DesignTheme.DeepPurpleText.copy(alpha = 0.8f)
                                            )
                                        }
                                    }

                                    // Temperature stats
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Max Temp", style = MaterialTheme.typography.bodyMedium, color = DesignTheme.MutedTextColor)
                                            Text("${tempMax}°C", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesignTheme.DarkTextColor)
                                        }
                                        Column {
                                            Text("Min Temp", style = MaterialTheme.typography.bodyMedium, color = DesignTheme.MutedTextColor)
                                            Text("${tempMin}°C", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesignTheme.DarkTextColor)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(1.dp))
                                    HorizontalDivider(color = DesignTheme.BorderSlateLine)

                                    // Rainfall / Wind info
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Precipitation Sum", style = MaterialTheme.typography.bodyMedium, color = DesignTheme.MutedTextColor)
                                            Text("${rainSum} mm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesignTheme.DarkTextColor)
                                        }
                                        Column {
                                            Text("Max Wind Speed", style = MaterialTheme.typography.bodyMedium, color = DesignTheme.MutedTextColor)
                                            Text("${windMax} km/h", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DesignTheme.DarkTextColor)
                                        }
                                    }
                                }
                            } else {
                                Text("No historical records available for this date.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = DesignTheme.DarkTextColor)
                            }
                        }
                        is HistoryState.Error -> {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(hs.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                            }
                        }
                        else -> {}
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = { showHistoryDialog = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DesignTheme.BrandPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Close Archive Details")
                    }
                }
            }
        }
    }
}

// --- SUB-COMPOSABLES ---

@Composable
fun LocationAndTempBlock(
    state: WeatherUiState.Success,
    onFavoriteToggle: () -> Unit
) {
    val current = state.weather.current ?: return
    val condition = WeatherUtils.getWeatherInfo(current.weatherCode)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        // Location Tag and Title Frame in Geometric Balance style
        Text(
            text = "CURRENT LOCATION",
            color = DesignTheme.BrandPurple,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            ),
            modifier = Modifier.padding(bottom = 2.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = state.selectedCityName,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = DesignTheme.DarkTextColor
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    Icons.Default.NearMe,
                    contentDescription = "Device GPS Active",
                    tint = DesignTheme.BrandPurple.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onFavoriteToggle,
                modifier = Modifier.testTag("favorite_toggle")
            ) {
                Icon(
                    imageVector = if (state.isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Save Target Archive",
                    tint = if (state.isSaved) Color(0xFFFF5252) else DesignTheme.MutedTextColor,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        val subtitleText = if (!state.selectedAdmin1.isNullOrEmpty()) {
            "${state.selectedAdmin1}, ${state.selectedCountry ?: ""}"
        } else {
            state.selectedCountry ?: ""
        }
        if (subtitleText.isNotEmpty()) {
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium,
                color = DesignTheme.MutedTextColor
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Large Temperature and Condition Indicator Block
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${current.temperature.roundToInt()}°",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 88.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-4).sp
                ),
                color = DesignTheme.DarkTextColor
            )

            Spacer(modifier = Modifier.width(16.dp))

            // Condition badge displaying state details geometrically
            Box(
                modifier = Modifier
                    .background(DesignTheme.ContainerPurpleLight, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = condition.icon,
                        contentDescription = condition.description,
                        tint = DesignTheme.DeepPurpleText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = condition.description,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = DesignTheme.DeepPurpleText
                        )
                    )
                }
            }
        }

        val humidityVal = current.humidity ?: 50.0
        val windSpeedVal = current.windSpeed
        val calculatedFeelsLike = WeatherUtils.calculateFeelsLike(
            current.temperature,
            humidityVal,
            windSpeedVal
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(DesignTheme.ContainerPinkLight, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    Icons.Default.Thermostat,
                    contentDescription = "Calculated Temperature",
                    tint = DesignTheme.DeepPinkText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Feels Like: ${calculatedFeelsLike.roundToInt()}°C",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = DesignTheme.DeepPinkText
                )
            }

            Text(
                text = "Calculated from ${humidityVal.roundToInt()}% hum & ${windSpeedVal.roundToInt()} km/h wind",
                fontSize = 11.sp,
                color = DesignTheme.MutedTextColor,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun AiBriefingCard(
    aiBriefing: String?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(32.dp))
            .testTag("ai_brief_card"),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.BaseSlateBg)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = "Gemini Intelligent Assistant Icon",
                    tint = DesignTheme.BrandPurple,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "AI Daily Weather Brief",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DesignTheme.DarkTextColor
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (aiBriefing == null || aiBriefing == "Generating AI insights...") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = DesignTheme.BrandPurple,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        "Analyzing details with Gemini...",
                        color = DesignTheme.MutedTextColor,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                Text(
                    text = aiBriefing,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = DesignTheme.MutedTextColor
                )
            }
        }
    }
}

@Composable
fun WeatherAlertsBlock(
    alerts: List<WeatherAlert>
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DesignTheme.AlertRedBorder, RoundedCornerShape(24.dp))
            .testTag("alerts_block"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.AlertPeachBg)
    ) {
        Column(
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Alert Symbol",
                    tint = DesignTheme.AlertRedText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Safety Advisory: ${alerts.firstOrNull()?.title ?: "Active Alerts"}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.AlertRedText
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = "Expand Advisories",
                    tint = DesignTheme.AlertRedText
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    alerts.forEach { alert ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                alert.title,
                                fontWeight = FontWeight.Bold,
                                color = DesignTheme.AlertRedText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                alert.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = DesignTheme.AlertRedText.copy(alpha = 0.8f),
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CurrentStatsGrid(
    current: CurrentWeather,
    maxTemp: Double,
    minTemp: Double,
    maxUv: Double
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_grid_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Current Weather Metrics",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = DesignTheme.DarkTextColor,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Wind Speed (Medium Purple Accent)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(DesignTheme.MediumPurpleAccent, RoundedCornerShape(24.dp))
                    .padding(16.dp)
                    .height(115.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        Icons.Default.Air, 
                        contentDescription = "Wind Speed", 
                        tint = DesignTheme.DeepPurpleText,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            "Wind Speed", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPurpleText.copy(alpha = 0.62f)
                        )
                        Text(
                            "${current.windSpeed.roundToInt()} km/h", 
                            fontSize = 18.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPurpleText
                        )
                    }
                }
            }

            // Humidity (Pink Container)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(DesignTheme.ContainerPinkLight, RoundedCornerShape(24.dp))
                    .padding(16.dp)
                    .height(115.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        Icons.Default.WaterDrop, 
                        contentDescription = "Humidity", 
                        tint = DesignTheme.DeepPinkText,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            "Humidity", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPinkText.copy(alpha = 0.62f)
                        )
                        Text(
                            "${(current.humidity ?: 0.0).roundToInt()}%", 
                            fontSize = 18.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPinkText
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // UV Index (Lavender Purple Container)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(DesignTheme.ContainerPurpleLight, RoundedCornerShape(24.dp))
                    .padding(16.dp)
                    .height(115.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        Icons.Default.WbSunny, 
                        contentDescription = "UV", 
                        tint = DesignTheme.DeepPurpleText,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            "Solar UV Index", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPurpleText.copy(alpha = 0.62f)
                        )
                        Text(
                            "${maxUv.roundToInt()}", 
                            fontSize = 18.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPurpleText
                        )
                    }
                }
            }

            // Air Pressure (Light Slate Container)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(DesignTheme.BaseSlateBg, RoundedCornerShape(24.dp))
                    .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(24.dp))
                    .padding(16.dp)
                    .height(115.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        Icons.Default.FormatLineSpacing, 
                        contentDescription = "Pressure", 
                        tint = DesignTheme.DarkTextColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            "Air Pressure", 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.MutedTextColor.copy(alpha = 0.75f)
                        )
                        Text(
                            "${(current.pressureMsl ?: 1013.25).roundToInt()} hPa", 
                            fontSize = 18.sp, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DarkTextColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HistoricalLookupBlock(
    historyState: HistoryState,
    onHistoryPick: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(24.dp))
            .testTag("historical_nav_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.BaseSlateBg)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = "Archives Indicator Icon",
                    tint = DesignTheme.BrandPurple,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        "On This Day Archives",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.DarkTextColor
                    )
                    Text(
                        "Explore historical details for solar cycles",
                        style = MaterialTheme.typography.bodySmall,
                        color = DesignTheme.MutedTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val calendar = Calendar.getInstance()
                val currentYear = calendar.get(Calendar.YEAR)
                val month = calendar.get(Calendar.MONTH) + 1
                val day = calendar.get(Calendar.DAY_OF_MONTH)

                // 1, 2, and 5 years ago comparative calculations
                val quickYears = listOf(1, 2, 5)
                quickYears.forEach { diff ->
                    val year = currentYear - diff
                    val dateFormatted = String.format("%04d-%02d-%02d", year, month, day)

                    OutlinedButton(
                        onClick = { onHistoryPick(dateFormatted) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("history_btn_${diff}_yr"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, DesignTheme.BorderSlateLine),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = DesignTheme.BrandPurple
                        )
                    ) {
                        Text("${year}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun HourlyForecastBlock(
    hourly: HourlyForecast
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(32.dp))
            .testTag("hourly_forecast_card"),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.BaseSlateBg)
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                "Hourly Forecast",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = DesignTheme.DarkTextColor
            )

            Spacer(modifier = Modifier.height(14.dp))

            val size = minOf(hourly.time.size, 24)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items((0 until size).toList()) { index ->
                    val rawTime = hourly.time[index]
                    val localizedTime = WeatherUtils.formatTime(rawTime)
                    val temp = hourly.temperatures[index].roundToInt()
                    val weatherCode = hourly.weatherCodes[index]
                    val detail = WeatherUtils.getWeatherInfo(weatherCode)

                    val prob = hourly.precipitationProbabilities?.getOrNull(index)?.roundToInt() ?: 0

                    // Highlight the first item as the active hour
                    val isFirstHour = index == 0

                    val containerColor = if (isFirstHour) DesignTheme.BrandPurple else Color.White
                    val textColor = if (isFirstHour) Color.White else DesignTheme.DarkTextColor
                    val subTextColor = if (isFirstHour) Color.White.copy(alpha = 0.8f) else DesignTheme.MutedTextColor

                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .background(containerColor, RoundedCornerShape(20.dp))
                            .then(
                                if (!isFirstHour) Modifier.border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(20.dp))
                                else Modifier
                            )
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = localizedTime,
                            style = MaterialTheme.typography.bodySmall,
                            color = subTextColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Icon(
                            detail.icon,
                            contentDescription = detail.description,
                            tint = if (isFirstHour) Color.White else DesignTheme.BrandPurple,
                            modifier = Modifier.size(24.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "${temp}°",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )

                        // Rain probability indicator
                        if (prob > 10) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.WaterDrop, 
                                    contentDescription = "Precipitation", 
                                    tint = if (isFirstHour) Color.White else Color(0xFF2196F3), 
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    "${prob}%", 
                                    fontSize = 9.sp, 
                                    fontWeight = FontWeight.Bold, 
                                    color = if (isFirstHour) Color.White else Color(0xFF2196F3)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyForecastBlock(
    daily: DailyForecast
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("forecast_10day_card"),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.ContainerPurpleLight)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "10-Day Forecast",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = DesignTheme.DeepPurpleText
            )

            Spacer(modifier = Modifier.height(4.dp))

            val size = daily.time.size
            for (i in 0 until size) {
                val dateStr = daily.time[i]
                val dayName = WeatherUtils.formatDateToDayName(dateStr)
                val code = daily.weatherCodes[i]
                val info = WeatherUtils.getWeatherInfo(code)
                val tempMax = daily.temperaturesMax[i].roundToInt()
                val tempMin = daily.temperaturesMin[i].roundToInt()
                val rainProbMax = daily.precipitationProbabilitiesMax?.getOrNull(i)?.roundToInt() ?: 0

                val calendarDateStr = try {
                    val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val d = format.parse(dateStr)
                    val s = SimpleDateFormat("MMM d", Locale.getDefault())
                    s.format(d ?: Date())
                } catch (e: Exception) {
                    dateStr
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1.8f)) {
                        Text(
                            dayName, 
                            fontWeight = FontWeight.Bold, 
                            color = DesignTheme.DeepPurpleText, 
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            calendarDateStr, 
                            fontSize = 11.sp, 
                            color = DesignTheme.DeepPurpleText.copy(alpha = 0.65f)
                        )
                    }

                    Row(
                        modifier = Modifier.weight(1.5f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            info.icon, 
                            contentDescription = info.description, 
                            tint = DesignTheme.DeepPurpleText, 
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (rainProbMax > 20) {
                            Text(
                                "☔ ${rainProbMax}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2196F3)
                            )
                        } else {
                            Text(
                                info.description,
                                fontSize = 11.sp,
                                color = DesignTheme.DeepPurpleText.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1.5f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${tempMin}°",
                            color = DesignTheme.DeepPurpleText.copy(alpha = 0.62f),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(36.dp)
                        )

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(DesignTheme.DeepPurpleText.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.6f)
                                    .fillMaxHeight()
                                    .align(Alignment.Center)
                                    .background(DesignTheme.BrandPurple)
                            )
                        }

                        Text(
                            text = "${tempMax}°",
                            color = DesignTheme.DeepPurpleText,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(36.dp)
                        )
                    }
                }

                if (i < size - 1) {
                    HorizontalDivider(color = DesignTheme.DeepPurpleText.copy(alpha = 0.1f))
                }
            }
        }
    }
}

@Composable
fun HermanusParaglidingCockpit(
    current: CurrentWeather,
    cityName: String
) {
    if (!cityName.contains("Hermanus", ignoreCase = true)) return
    
    val maxGustVal = current.windGusts?.roundToInt() ?: (current.windSpeed * 1.35).roundToInt()
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, DesignTheme.BrandPurple, RoundedCornerShape(28.dp))
            .testTag("paragliding_cockpit"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.ContainerPurpleLight)
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.Air,
                    contentDescription = "Paragliding Station Indicator",
                    tint = DesignTheme.DeepPurpleText,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Rotary Way Station Cockpit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.DeepPurpleText
                    )
                    Text(
                        "Live Paraglider Wind Feeds (Hermanus)",
                        fontSize = 11.sp,
                        color = DesignTheme.DeepPurpleText.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Box(
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        "LIVE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = DesignTheme.BrandPurple
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(14.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "AVE WIND SPEED",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.DeepPurpleText.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${current.windSpeed.roundToInt()} km/h",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = DesignTheme.DeepPurpleText
                    )
                }
                
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "MAX GUST SPEED",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.DeepPurpleText.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "${maxGustVal} km/h",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = DesignTheme.DeepPurpleText
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            val isSafe = current.windSpeed in 8.0..22.0 && maxGustVal < 28
            val isCaution = current.windSpeed in 5.0..25.0 && maxGustVal < 32
            
            val statusColor = if (isSafe) Color(0xFF4CAF50) else if (isCaution) Color(0xFFFF9800) else Color(0xFFF44336)
            val statusText = if (isSafe) "LAUNCH PRE-FLIGHT SAFE" else if (isCaution) "EXERCISE SIGNIFICANT CAUTION" else "WARNING: LAUNCH DANGEROUS"
            val statusDesc = if (isSafe) {
                "Steady shore breeze. Wind speed is within the safe 8-22 km/h flyer window."
            } else if (isCaution) {
                "Marginal window. Watch out for shears and thermals near local cliffs."
            } else {
                "High wind warning. Wind speed or gusts exceed strict safety limits."
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(statusColor, androidx.compose.foundation.shape.CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = statusColor
                    )
                    Text(
                        statusDesc,
                        fontSize = 10.sp,
                        color = DesignTheme.MutedTextColor,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun InteractiveForecastCharts(
    daily: DailyForecast?,
    historyState: HistoryState
) {
    var selectedMetric by remember { mutableStateOf("temp") }
    var selectedTab by remember { mutableStateOf("forecast") }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(32.dp))
            .testTag("interactive_charts_block"),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(containerColor = DesignTheme.BaseSlateBg)
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.TrendingUp,
                    contentDescription = "Forecast Analysis Graphs Mode",
                    tint = DesignTheme.BrandPurple,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Adaptive Forecast Analytics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DesignTheme.DarkTextColor
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(2.dp)
            ) {
                val tabs = listOf("forecast" to "10-Day Trend", "history" to "Historical Arc")
                tabs.forEach { (tabId, tabName) ->
                    val isSelected = selectedTab == tabId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                color = if (isSelected) DesignTheme.BrandPurple else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedTab = tabId }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tabName,
                            color = if (isSelected) Color.White else DesignTheme.MutedTextColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val metrics = listOf(
                    "temp" to "Temperature",
                    "precip" to "Precipitation",
                    "wind" to "Wind Speed"
                )
                metrics.forEach { (metricId, label) ->
                    val isSelected = selectedMetric == metricId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                color = if (isSelected) DesignTheme.ContainerPurpleLight else Color.White,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                1.dp,
                                if (isSelected) DesignTheme.BrandPurple else DesignTheme.BorderSlateLine,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedMetric = metricId }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) DesignTheme.DeepPurpleText else DesignTheme.MutedTextColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(14.dp))
            
            when (selectedTab) {
                "forecast" -> {
                    if (daily != null) {
                        val labels = daily.time.map { dateStr ->
                            try {
                                val split = dateStr.split("-")
                                if (split.size >= 3) "${split[1]}/${split[2]}" else dateStr
                            } catch (e: Exception) {
                                dateStr
                            }
                        }
                        when (selectedMetric) {
                            "temp" -> {
                                val tempsMax = daily.temperaturesMax
                                val tempsMin = daily.temperaturesMin
                                val avgTemps = tempsMax.zip(tempsMin) { max, min -> (max + min) / 2.0 }
                                InteractiveCanvasChart(
                                    data = avgTemps,
                                    labels = labels,
                                    metricType = "temp",
                                    unit = "°C",
                                    primaryColor = DesignTheme.BrandPurple,
                                    secondaryColor = DesignTheme.MediumPurpleAccent
                                )
                            }
                            "precip" -> {
                                val precip = daily.precipitationSum ?: List(daily.time.size) { 0.0 }
                                InteractiveCanvasChart(
                                    data = precip,
                                    labels = labels,
                                    metricType = "precip",
                                    unit = "mm",
                                    primaryColor = Color(0xFF2196F3),
                                    secondaryColor = Color(0xFF90CAF9)
                                )
                            }
                            "wind" -> {
                                val winds = daily.windSpeedMax ?: List(daily.time.size) { 0.0 }
                                InteractiveCanvasChart(
                                    data = winds,
                                    labels = labels,
                                    metricType = "wind",
                                    unit = "km/h",
                                    primaryColor = Color(0xFFE91E63),
                                    secondaryColor = Color(0xFFF48FB1)
                                )
                            }
                        }
                    } else {
                        Text("No forecast analytics available.")
                    }
                }
                "history" -> {
                    when (val hs = historyState) {
                        is HistoryState.Idle -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White, RoundedCornerShape(24.dp))
                                    .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(24.dp))
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.History, "Click Archive Date", tint = DesignTheme.BrandPurple, modifier = Modifier.size(36.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        "Select an archive date below to populate comparative timeline charts here!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = DesignTheme.MutedTextColor,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        is HistoryState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White, RoundedCornerShape(24.dp))
                                    .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(24.dp))
                                    .height(180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DesignTheme.BrandPurple)
                            }
                        }
                        is HistoryState.Success -> {
                            val historicalDaily = hs.history.daily
                            if (historicalDaily != null && historicalDaily.time.isNotEmpty()) {
                                val labels = historicalDaily.time.map { dateStr ->
                                    try {
                                        val split = dateStr.split("-")
                                        if (split.size >= 3) "${split[1]}/${split[2]}" else dateStr
                                    } catch (e: Exception) {
                                        dateStr
                                    }
                                }
                                when (selectedMetric) {
                                    "temp" -> {
                                        val avgTemps = historicalDaily.temperaturesMax.zip(historicalDaily.temperaturesMin) { max, min -> (max + min) / 2.0 }
                                        InteractiveCanvasChart(
                                            data = avgTemps,
                                            labels = labels,
                                            metricType = "temp",
                                            unit = "°C",
                                            primaryColor = DesignTheme.BrandPurple,
                                            secondaryColor = DesignTheme.MediumPurpleAccent
                                        )
                                    }
                                    "precip" -> {
                                        val precip = historicalDaily.precipitationSum ?: List(historicalDaily.time.size) { 0.0 }
                                        InteractiveCanvasChart(
                                            data = precip,
                                            labels = labels,
                                            metricType = "precip",
                                            unit = "mm",
                                            primaryColor = Color(0xFF2196F3),
                                            secondaryColor = Color(0xFF90CAF9)
                                        )
                                    }
                                    "wind" -> {
                                        val winds = historicalDaily.windSpeedMax ?: List(historicalDaily.time.size) { 0.0 }
                                        InteractiveCanvasChart(
                                            data = winds,
                                            labels = labels,
                                            metricType = "wind",
                                            unit = "km/h",
                                            primaryColor = Color(0xFFE91E63),
                                            secondaryColor = Color(0xFFF48FB1)
                                        )
                                    }
                                }
                            } else {
                                Text("No daily records available for historical analytics.")
                            }
                        }
                        is HistoryState.Error -> {
                            Text("Error loading data: ${hs.message}", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveCanvasChart(
    data: List<Double>,
    labels: List<String>,
    metricType: String,
    unit: String,
    primaryColor: Color,
    secondaryColor: Color
) {
    var selectedIndex by remember(data) { mutableStateOf<Int?>(null) }
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(24.dp))
            .border(1.dp, DesignTheme.BorderSlateLine, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when(metricType) {
                    "temp" -> "Temperature Fluctuations"
                    "precip" -> "Precipitation Levels"
                    else -> "Wind Speed Trends"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = DesignTheme.DarkTextColor
            )
            
            if (selectedIndex != null && selectedIndex!! < data.size) {
                val valFormatted = String.format("%.1f", data[selectedIndex!!])
                Text(
                    text = "${labels[selectedIndex!!]}: ${valFormatted}$unit",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = primaryColor,
                    modifier = Modifier
                        .background(primaryColor.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            } else {
                Text(
                    text = "Tap points to inspect details",
                    style = MaterialTheme.typography.bodySmall,
                    color = DesignTheme.MutedTextColor
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(data) {
                        detectTapGestures { offset ->
                            val sizeHorizontal = size.width
                            val pointsCount = data.size
                            if (pointsCount > 0) {
                                val colWidth = sizeHorizontal / (pointsCount - 1).coerceAtLeast(1)
                                val index = (offset.x / colWidth + 0.5f).toInt().coerceIn(0, pointsCount - 1)
                                selectedIndex = index
                            }
                        }
                    }
            ) {
                val width = size.width
                val height = size.height
                val paddingBottom = 20.dp.toPx()
                val paddingTop = 15.dp.toPx()
                val paddingLeft = 10.dp.toPx()
                val paddingRight = 10.dp.toPx()
                
                val chartHeight = height - paddingTop - paddingBottom
                val chartWidth = width - paddingLeft - paddingRight
                
                val minVal = data.minOrNull() ?: 0.0
                val maxVal = data.maxOrNull() ?: 1.0
                val delta = (maxVal - minVal).coerceAtLeast(1.0)
                
                val pointsCount = data.size
                if (pointsCount < 1) return@Canvas
                
                val colWidth = chartWidth / (pointsCount - 1).coerceAtLeast(1)
                
                fun getY(value: Double): Float {
                    val ratio = (value - minVal) / delta
                    return (height - paddingBottom - ratio * chartHeight).toFloat()
                }
                
                fun getX(index: Int): Float {
                    return (paddingLeft + index * colWidth).toFloat()
                }
                
                val gridLines = 4
                for (i in 0 until gridLines) {
                    val gridY = paddingTop + (chartHeight * i / (gridLines - 1))
                    drawLine(
                        color = DesignTheme.BorderSlateLine,
                        start = androidx.compose.ui.geometry.Offset(paddingLeft, gridY),
                        end = androidx.compose.ui.geometry.Offset(width - paddingRight, gridY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    )
                }
                
                val curvePath = androidx.compose.ui.graphics.Path()
                val fillPath = androidx.compose.ui.graphics.Path()
                
                for (i in 0 until pointsCount) {
                    val currentX = getX(i)
                    val currentY = getY(data[i])
                    
                    if (i == 0) {
                        curvePath.moveTo(currentX, currentY)
                        fillPath.moveTo(currentX, height - paddingBottom)
                        fillPath.lineTo(currentX, currentY)
                    } else {
                        curvePath.lineTo(currentX, currentY)
                        fillPath.lineTo(currentX, currentY)
                    }
                }
                
                fillPath.lineTo(getX(pointsCount - 1), height - paddingBottom)
                fillPath.lineTo(getX(0), height - paddingBottom)
                fillPath.close()
                
                drawPath(
                    path = fillPath,
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.35f), Color.Transparent),
                        startY = paddingTop,
                        endY = height - paddingBottom
                    )
                )
                
                drawPath(
                    path = curvePath,
                    color = primaryColor,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 3.dp.toPx(),
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
                
                for (i in 0 until pointsCount) {
                    val ptX = getX(i)
                    val ptY = getY(data[i])
                    
                    val isSelected = (i == selectedIndex)
                    
                    drawCircle(
                        color = if (isSelected) primaryColor else secondaryColor,
                        radius = (if (isSelected) 6.dp else 3.dp).toPx(),
                        center = androidx.compose.ui.geometry.Offset(ptX, ptY)
                    )
                    
                    if (isSelected) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.2f),
                            radius = 12.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(ptX, ptY)
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(10.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val step = (labels.size / 5).coerceAtLeast(1)
            labels.forEachIndexed { index, label ->
                if (index % step == 0 || index == labels.size - 1) {
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DesignTheme.MutedTextColor
                    )
                }
            }
        }
    }
}

private fun Double.roundToInt(): Int {
    return (this + 0.5).toInt()
}
