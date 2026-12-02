package com.herlauncher.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class WeatherState(
    val city: String,
    val tempCelsius: Int,
    val description: String,
    val isClearOrSunny: Boolean
)

class WeatherRepository {

    suspend fun fetchWeatherByCity(cityQuery: String): WeatherState? = withContext(Dispatchers.IO) {
        val cleanCity = cityQuery.trim()
        if (cleanCity.isEmpty()) return@withContext null

        runCatching {
            val encoded = URLEncoder.encode(cleanCity, "UTF-8")
            val geoJson = getJson("https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=ru&format=json")
            val results = geoJson.optJSONArray("results") ?: return@withContext null
            if (results.length() == 0) return@withContext null
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val resolvedName = first.optString("name", cleanCity)

            val weatherJson = getJson(
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
            )
            val current = weatherJson.getJSONObject("current")
            val temp = current.getDouble("temperature_2m").toInt()
            val code = current.optInt("weather_code", 0)
            val (desc, sunny) = mapWeatherCode(code)

            WeatherState(
                city = resolvedName,
                tempCelsius = temp,
                description = desc,
                isClearOrSunny = sunny
            )
        }.getOrNull()
    }

    private fun getJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
        }
        return conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
    }

    private fun mapWeatherCode(code: Int): Pair<String, Boolean> = when (code) {
        0 -> "Ясно" to true
        1, 2 -> "Малооблачно" to true
        3 -> "Облачно" to false
        45, 48 -> "Туман" to false
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Дождь" to false
        71, 73, 75, 85, 86 -> "Снег" to false
        95, 96, 99 -> "Гроза" to false
        else -> "Переменно" to false
    }
}
