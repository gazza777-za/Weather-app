package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class WeatherRepository(private val dao: SavedCityDao) {

    // --- Room Database Operations (Favorites) ---
    val savedCities: Flow<List<SavedCity>> = dao.getAllCities()

    suspend fun saveCity(city: SavedCity) = withContext(Dispatchers.IO) {
        dao.insertCity(city)
    }

    suspend fun removeCity(city: SavedCity) = withContext(Dispatchers.IO) {
        dao.deleteCity(city)
    }

    suspend fun removeCityByCoordinates(lat: Double, lng: Double) = withContext(Dispatchers.IO) {
         dao.deleteCityByCoordinates(lat, lng)
    }

    suspend fun isCitySaved(lat: Double, lng: Double): Boolean = withContext(Dispatchers.IO) {
        dao.isCitySaved(lat, lng) > 0
    }

    // --- Network API Operations ---
    suspend fun searchCity(name: String): List<GeocodingResult> = withContext(Dispatchers.IO) {
        try {
            val response = RetrofitClient.service.searchCity(name)
            response.results ?: emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getForecast(lat: Double, lng: Double): WeatherResponse? = withContext(Dispatchers.IO) {
        try {
            RetrofitClient.service.getForecast(lat, lng)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getHistorical(lat: Double, lng: Double, dateStr: String): HistoricalResponse? = withContext(Dispatchers.IO) {
        try {
            // startDate and endDate are the same for single day lookup
            RetrofitClient.service.getHistorical(lat, lng, dateStr, dateStr)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // --- Gemini AI Weather Summary ---
    suspend fun getAiBriefing(
        cityName: String,
        temp: Double,
        humidity: Double,
        windSpeed: Double,
        condition: String,
        tempMax: Double,
        tempMin: Double
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "API key not configured in AI Studio Secrets panel. Enter your GEMINI_API_KEY to unlock personalized AI health, clothing suggestions, and severe condition briefs."
        }

        val prompt = """
            Analyze the following weather details for the city of $cityName:
            Current Temp: $temp°C (High: ${tempMax}°C, Low: ${tempMin}°C)
            Humidity: $humidity%
            Wind Speed: $windSpeed km/h
            General Sky Description: $condition
            
            Provide a very brief 3-sentence summary:
            1. An overview of how the weather feels (comfortable, biting, sweltering, humid, dry, etc.).
            2. High-value practical recommendations for daily apparel (e.g. layers, rain gear, sunblock, specific shoes).
            3. A fast health/safety bullet (e.g., UV rating, hydration warning, pollen trigger, or dynamic warning if extreme winds/storms are apparent).
            Make the tone professional, comforting, and direct. Keep it short under 80 words. No Markdown headers.
        """.trimIndent()

        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(parts = listOf(GeminiPart(text = prompt)))
            ),
            generationConfig = GeminiGenerationConfig(temperature = 0.5f),
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = "You are a highly precise weather and environmental safety assistant."))
            )
        )

        try {
            val response = GeminiRetrofitClient.service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "Unable to synthesize briefing details."
        } catch (e: Exception) {
            e.printStackTrace()
            "AI Assistant is currently offline. Details: ${e.localizedMessage}"
        }
    }
}
