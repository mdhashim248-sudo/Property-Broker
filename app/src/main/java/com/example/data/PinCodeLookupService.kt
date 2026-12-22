package com.example.data

import android.content.Context
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class PinCodeResult(
  val pinCode: String,
  val city: String,
  val state: String,
  val locality: String = "",
)

object PinCodeLookupService {
  private const val PREFS_NAME = "pincode_offline_cache"
  private val indianPinRegex = Regex("^[1-9][0-9]{5}$")
  private val memoryCache = ConcurrentHashMap<String, PinCodeResult>()

  fun isValidIndianPinCode(raw: String): Boolean = indianPinRegex.matches(raw.trim())

  fun getCachedCount(context: Context): Int =
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .all
        .size
    }.getOrDefault(0)

  fun clearCache(context: Context) {
    memoryCache.clear()
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply()
    }
  }

  private fun readFromDiskCache(context: Context, pin: String): PinCodeResult? {
    memoryCache[pin]?.let { return it }
    return runCatching {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val raw = prefs.getString(pin, null) ?: return@runCatching null
      val json = JSONObject(raw)
      val city = json.optString("city").trim()
      val state = json.optString("state").trim()
      val locality = json.optString("locality").trim()
      if (city.isEmpty() && state.isEmpty()) null
      else PinCodeResult(pinCode = pin, city = city, state = state, locality = locality).also {
        memoryCache[pin] = it
      }
    }.getOrNull()
  }

  private fun saveToDiskCache(context: Context, result: PinCodeResult) {
    memoryCache[result.pinCode] = result
    runCatching {
      val json =
        JSONObject()
          .put("city", result.city)
          .put("state", result.state)
          .put("locality", result.locality)
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(result.pinCode, json.toString())
        .apply()
    }
  }

  suspend fun lookup(context: Context, rawPinCode: String): PinCodeResult? {
    val pin = rawPinCode.trim()
    if (!isValidIndianPinCode(pin)) return null

    // 0. Instant Offline Cache hit (memory + persistent disk)
    val cached = withContext(Dispatchers.IO) { readFromDiskCache(context, pin) }
    if (cached != null) return cached

    // 1. Primary: Official India Post public HTTPS API
    val fromIndiaPost =
      withTimeoutOrNull(6000L) {
        withContext(Dispatchers.IO) { fetchFromPostalApi(pin) }
      }
    if (fromIndiaPost != null) {
      withContext(Dispatchers.IO) { saveToDiskCache(context, fromIndiaPost) }
      return fromIndiaPost
    }

    // 2. Fallback: Android Geocoder lookup for "<pin>, India"
    val fromGeocoder =
      withTimeoutOrNull(4000L) {
        withContext(Dispatchers.IO) { fetchFromGeocoder(context, pin) }
      }
    if (fromGeocoder != null) {
      withContext(Dispatchers.IO) { saveToDiskCache(context, fromGeocoder) }
    }
    return fromGeocoder
  }

  private fun fetchFromPostalApi(pin: String): PinCodeResult? {
    var conn: HttpURLConnection? = null
    return runCatching {
      val url = URL("https://api.postalpincode.in/pincode/$pin")
      val httpConn =
        (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 5000
          readTimeout = 5000
          setRequestProperty("Accept", "application/json")
          setRequestProperty("User-Agent", "PropertyBrokerAndroid/1.1")
        }
      conn = httpConn
      if (httpConn.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
      val body = httpConn.inputStream?.bufferedReader()?.use { it.readText() } ?: return@runCatching null
      val rootArray = JSONArray(body)
      if (rootArray.length() == 0) return@runCatching null
      val entry = rootArray.optJSONObject(0) ?: return@runCatching null
      if (!entry.optString("Status").equals("Success", ignoreCase = true)) {
        return@runCatching null
      }
      val offices = entry.optJSONArray("PostOffice") ?: return@runCatching null
      if (offices.length() == 0) return@runCatching null
      val firstOffice = offices.optJSONObject(0) ?: return@runCatching null

      val district = firstOffice.optString("District").trim()
      val block = firstOffice.optString("Block").trim().takeUnless { it.equals("NA", ignoreCase = true) }.orEmpty()
      val division = firstOffice.optString("Division").trim()
      val state = firstOffice.optString("State").trim()
      val locality = firstOffice.optString("Name").trim()

      val city =
        when {
          district.isNotEmpty() -> district
          block.isNotEmpty() -> block
          division.isNotEmpty() -> division
          else -> locality
        }

      if (city.isEmpty() && state.isEmpty()) null
      else PinCodeResult(pinCode = pin, city = city, state = state, locality = locality)
    }.getOrNull().also {
      runCatching { conn?.disconnect() }
    }
  }

  private suspend fun fetchFromGeocoder(context: Context, pin: String): PinCodeResult? {
    return runCatching {
      if (!Geocoder.isPresent()) return@runCatching null
      val geocoder =
        Geocoder(
          context.applicationContext,
          Locale.Builder().setLanguage("en").setRegion("IN").build(),
        )
      val query = "$pin, India"
      val address =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          suspendCancellableCoroutine<android.location.Address?> { cont ->
            geocoder.getFromLocationName(query, 1) { addresses ->
              if (cont.isActive) cont.resume(addresses.firstOrNull())
            }
          }
        } else {
          @Suppress("DEPRECATION")
          geocoder.getFromLocationName(query, 1)?.firstOrNull()
        }
      if (address == null) return@runCatching null
      val city =
        address.locality?.trim()?.takeIf { it.isNotEmpty() }
          ?: address.subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
          ?: ""
      val state = address.adminArea?.trim().orEmpty()
      val locality = address.subLocality?.trim().orEmpty()
      if (city.isEmpty() && state.isEmpty()) null
      else PinCodeResult(pinCode = pin, city = city, state = state, locality = locality)
    }.getOrNull()
  }
}
