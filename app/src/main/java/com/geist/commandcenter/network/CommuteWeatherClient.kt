package com.geist.commandcenter.network

import com.geist.commandcenter.data.ClinicGeoRadar
import com.geist.commandcenter.data.GeoCoord
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class PointWeather(
    val locationLabel: String,
    val tempFahrenheit: Int,
    val conditionLabel: String,
    val windMph: Int,
    val weatherCode: Int,
)

data class CommuteWeatherReport(
    val homeWeather: PointWeather,
    val clinicWeather: PointWeather?,
    val recommendedExtraBufferMinutes: Int,
    val advisoryText: String,
    val fetchedAtLabel: String,
)

object CommuteWeatherClient {

    fun decodeWmoWeather(code: Int): Pair<String, Int> = when (code) {
        0 -> "Clear Skies" to 0
        1, 2 -> "Partly Cloudy" to 0
        3 -> "Overcast" to 0
        45, 48 -> "Fog / Low Visibility" to 15
        51, 53, 55 -> "Light Drizzle" to 5
        56, 57 -> "Freezing Drizzle" to 20
        61, 63 -> "Rain" to 10
        65 -> "Heavy Rain" to 15
        66, 67 -> "Freezing Rain / Ice" to 25
        71, 73, 75, 77 -> "Snow" to 20
        80, 81, 82 -> "Rain Showers" to 10
        85, 86 -> "Snow Squalls" to 25
        95, 96, 99 -> "Thunderstorms" to 15
        else -> "Variable" to 0
    }

    private fun fetchPoint(label: String, coord: GeoCoord): PointWeather? {
        val urlStr =
            "https://api.open-meteo.com/v1/forecast?latitude=${coord.lat}&longitude=${coord.lon}" +
                "&current=temperature_2m,weather_code,wind_speed_10m" +
                "&temperature_unit=fahrenheit&wind_speed_unit=mph"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 7_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(body).optJSONObject("current") ?: return null
            val temp = current.optDouble("temperature_2m", 55.0).roundToInt()
            val code = current.optInt("weather_code", 0)
            val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
            val (cond, _) = decodeWmoWeather(code)
            PointWeather(
                locationLabel = label,
                tempFahrenheit = temp,
                conditionLabel = cond,
                windMph = wind,
                weatherCode = code,
            )
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    fun fetchCommuteWeather(
        targetClinicId: String?,
        targetClinicName: String?,
        timeStampLabel: String,
    ): CommuteWeatherReport? {
        val home = fetchPoint("Birdsboro (19508)", ClinicGeoRadar.BIRDSBORO_HOME) ?: return null
        val clinicPoint = if (!targetClinicId.isNullOrBlank() && targetClinicId != "admin") {
            fetchPoint(
                targetClinicName?.ifBlank { targetClinicId } ?: targetClinicId,
                ClinicGeoRadar.coordForClinic(targetClinicId),
            )
        } else {
            null
        }

        val (_, homeBuf) = decodeWmoWeather(home.weatherCode)
        val (_, clinicBuf) = decodeWmoWeather(clinicPoint?.weatherCode ?: 0)
        val windBuf = if (home.windMph >= 25 || (clinicPoint?.windMph ?: 0) >= 25) 5 else 0
        val extraBuffer = maxOf(homeBuf, clinicBuf) + windBuf

        val advisory = when {
            extraBuffer >= 20 -> "Winter / Low-Visibility Alert: Add +${extraBuffer}m buffer on US-422 / PA-100 / US-222."
            extraBuffer >= 10 -> "Wet / Gusty Commute: Add +${extraBuffer}m buffer from Birdsboro (19508)."
            extraBuffer > 0 -> "Light Precip / Breeze: Consider +${extraBuffer}m buffer."
            else -> "Clear PA/DE/MD commute conditions — standard Leave-By buffer looks good."
        }

        return CommuteWeatherReport(
            homeWeather = home,
            clinicWeather = clinicPoint,
            recommendedExtraBufferMinutes = extraBuffer,
            advisoryText = advisory,
            fetchedAtLabel = timeStampLabel,
        )
    }
}
