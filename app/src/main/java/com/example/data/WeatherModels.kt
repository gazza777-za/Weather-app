package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WeatherResponse(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "current") val current: CurrentWeather? = null,
    @Json(name = "hourly") val hourly: HourlyForecast? = null,
    @Json(name = "daily") val daily: DailyForecast? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeather(
    @Json(name = "time") val time: String,
    @Json(name = "temperature_2m") val temperature: Double,
    @Json(name = "relative_humidity_2m") val humidity: Double? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "is_day") val isDay: Int? = null,
    @Json(name = "precipitation") val precipitation: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int,
    @Json(name = "pressure_msl") val pressureMsl: Double? = null,
    @Json(name = "wind_speed_10m") val windSpeed: Double,
    @Json(name = "wind_direction_10m") val windDirection: Double? = null,
    @Json(name = "wind_gusts_10m") val windGusts: Double? = null
)

@JsonClass(generateAdapter = true)
data class HourlyForecast(
    @Json(name = "time") val time: List<String>,
    @Json(name = "temperature_2m") val temperatures: List<Double>,
    @Json(name = "relative_humidity_2m") val humidities: List<Double>? = null,
    @Json(name = "precipitation_probability") val precipitationProbabilities: List<Double>? = null,
    @Json(name = "weather_code") val weatherCodes: List<Int>,
    @Json(name = "wind_speed_10m") val windSpeeds: List<Double>? = null
)

@JsonClass(generateAdapter = true)
data class DailyForecast(
    @Json(name = "time") val time: List<String>,
    @Json(name = "weather_code") val weatherCodes: List<Int>,
    @Json(name = "temperature_2m_max") val temperaturesMax: List<Double>,
    @Json(name = "temperature_2m_min") val temperaturesMin: List<Double>,
    @Json(name = "apparent_temperature_max") val apparentTemperaturesMax: List<Double>? = null,
    @Json(name = "apparent_temperature_min") val apparentTemperaturesMin: List<Double>? = null,
    @Json(name = "sunrise") val sunrise: List<String>? = null,
    @Json(name = "sunset") val sunset: List<String>? = null,
    @Json(name = "uv_index_max") val uvIndexMax: List<Double>? = null,
    @Json(name = "precipitation_sum") val precipitationSum: List<Double>? = null,
    @Json(name = "precipitation_probability_max") val precipitationProbabilitiesMax: List<Double>? = null,
    @Json(name = "wind_speed_10m_max") val windSpeedMax: List<Double>? = null
)

@JsonClass(generateAdapter = true)
data class HistoricalResponse(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "daily") val daily: HistoricalDaily? = null
)

@JsonClass(generateAdapter = true)
data class HistoricalDaily(
    @Json(name = "time") val time: List<String>,
    @Json(name = "weather_code") val weatherCodes: List<Int>? = null,
    @Json(name = "temperature_2m_max") val temperaturesMax: List<Double>,
    @Json(name = "temperature_2m_min") val temperaturesMin: List<Double>,
    @Json(name = "precipitation_sum") val precipitationSum: List<Double>? = null,
    @Json(name = "wind_speed_10m_max") val windSpeedMax: List<Double>? = null
)
