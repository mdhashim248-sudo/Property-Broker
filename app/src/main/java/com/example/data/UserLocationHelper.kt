package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class DetectedUserLocation(
  val city: String,
  val state: String,
  val pinCode: String = "",
)

/**
 * Lightweight, zero-permission HTTPS IP geolocation fallback used ONLY when a user's
 * Firestore profile does not yet have City/State populated. Users can also set or edit
 * their exact City, State & Pin Code anytime during Sign Up or in Profile.
 */
object UserLocationHelper {
  private const val TIMEOUT_MS = 3500

  suspend fun detectApproximateCityState(): DetectedUserLocation? =
    withContext(Dispatchers.IO) {
      fetchFromIpWhoIs() ?: fetchFromIpApi()
    }

  private fun fetchFromIpWhoIs(): DetectedUserLocation? =
    runCatching {
      val conn = (URL("https://ipwho.is/").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("Accept", "application/json")
      }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        if (!json.optBoolean("success", false)) return@runCatching null
        val city = json.optString("city", "").trim().take(80)
        val state = json.optString("region", "").trim().take(80)
        val postal = json.optString("postal", "").trim().filter(Char::isDigit).take(12)
        if (city.isBlank() && state.isBlank()) null
        else DetectedUserLocation(city = city, state = state, pinCode = postal)
      } finally {
        conn.disconnect()
      }
    }.getOrNull()

  private fun fetchFromIpApi(): DetectedUserLocation? =
    runCatching {
      val conn = (URL("https://ipapi.co/json/").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        setRequestProperty("Accept", "application/json")
      }
      try {
        if (conn.responseCode !in 200..299) return@runCatching null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        if (json.optBoolean("error", false)) return@runCatching null
        val city = json.optString("city", "").trim().take(80)
        val state = json.optString("region", "").trim().take(80)
        val postal = json.optString("postal", "").trim().filter(Char::isDigit).take(12)
        if (city.isBlank() && state.isBlank()) null
        else DetectedUserLocation(city = city, state = state, pinCode = postal)
      } finally {
        conn.disconnect()
      }
    }.getOrNull()
}
