package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.SimpleDateFormat
import java.util.*

data class WeatherInfo(
    val description: String,
    val icon: ImageVector
)

object WeatherUtils {

    fun getWeatherInfo(code: Int): WeatherInfo {
        return when (code) {
            0 -> WeatherInfo("Clear Sky", Icons.Filled.WbSunny)
            1 -> WeatherInfo("Mainly Clear", Icons.Filled.WbCloudy)
            2 -> WeatherInfo("Partly Cloudy", Icons.Filled.CloudQueue)
            3 -> WeatherInfo("Overcast", Icons.Filled.Cloud)
            45, 48 -> WeatherInfo("Foggy", Icons.Filled.Waves)
            51, 53, 55 -> WeatherInfo("Drizzle", Icons.Filled.WaterDrop)
            56, 57 -> WeatherInfo("Freezing Drizzle", Icons.Filled.SevereCold)
            61, 63, 65 -> WeatherInfo("Rainy", Icons.Filled.Umbrella)
            66, 67 -> WeatherInfo("Freezing Rain", Icons.Filled.SevereCold)
            71, 73, 75 -> WeatherInfo("Snowfall", Icons.Filled.AcUnit)
            77 -> WeatherInfo("Snow Grains", Icons.Filled.AcUnit)
            80, 81, 82 -> WeatherInfo("Rain Showers", Icons.Filled.Water)
            85, 86 -> WeatherInfo("Snow Showers", Icons.Filled.AcUnit)
            95, 96, 99 -> WeatherInfo("Thunderstorm", Icons.Filled.FlashOn)
            else -> WeatherInfo("Unknown", Icons.Filled.QuestionMark)
        }
    }

    fun getWindDirection(degrees: Double?): String {
        if (degrees == null) return "N"
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW", "N")
        val index = ((degrees % 360) / 45).roundToInt()
        return directions[index]
    }

    private fun Double.roundToInt(): Int {
        return (this + 0.5).toInt()
    }

    fun formatTime(isoTime: String): String {
        return try {
            // ISO format: 2026-05-20T14:00
            val parts = isoTime.split("T")
            if (parts.size >= 2) {
                parts[1] // return "14:00"
            } else {
                isoTime
            }
        } catch (e: Exception) {
            isoTime
        }
    }

    fun formatDateToDayName(dateStr: String): String {
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val date = format.parse(dateStr) ?: return dateStr
            val dayFormat = SimpleDateFormat("EEEE", Locale.getDefault())
            val currentDay = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            
            if (dateStr == currentDay) {
                "Today"
            } else {
                dayFormat.format(date)
            }
        } catch (e: Exception) {
            dateStr
        }
    }

    fun formatDateDisplay(dateStr: String): String {
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val date = format.parse(dateStr) ?: return dateStr
            val displayFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            displayFormat.format(date)
        } catch (e: Exception) {
            dateStr
        }
    }

    fun calculateFeelsLike(temp: Double, humidity: Double, windSpeedKmh: Double): Double {
        val ws = windSpeedKmh / 3.6
        val Math_exp = { x: Double -> Math.exp(x) }
        val e = (humidity / 100.0) * 6.105 * Math_exp((17.27 * temp) / (237.7 + temp))
        return temp + 0.33 * e - 0.70 * ws - 4.0
    }
}
