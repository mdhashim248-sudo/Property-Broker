package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class AppUpdateRequirement(
  val isUpdateRequired: Boolean = false,
  val isMaintenanceMode: Boolean = false,
  val currentVersion: String = BuildConfig.VERSION_NAME,
  val latestVersion: String = BuildConfig.VERSION_NAME,
  val message: String = "",
  val playStoreUrl: String = defaultPlayStoreUrl(),
) {
  companion object {
    fun defaultPlayStoreUrl(packageName: String = BuildConfig.APPLICATION_ID): String =
      "https://play.google.com/store/apps/details?id=$packageName"
  }
}

object AppUpdateChecker {
  private const val CONFIG_COLLECTION = "app_config"
  private const val SETTINGS_DOC = "settings"

  /**
   * Compares dotted numeric versions safely (e.g. "9.1" < "9.10" < "10.0").
   * Returns true only when [remoteVersion] is strictly newer than [currentVersion].
   */
  fun isRemoteVersionNewer(currentVersion: String, remoteVersion: String): Boolean {
    val currentParts = parseNumericParts(currentVersion)
    val remoteParts = parseNumericParts(remoteVersion)
    if (remoteParts.isEmpty()) return false
    val maxLen = maxOf(currentParts.size, remoteParts.size)
    for (i in 0 until maxLen) {
      val cur = currentParts.getOrElse(i) { 0 }
      val rem = remoteParts.getOrElse(i) { 0 }
      if (rem > cur) return true
      if (rem < cur) return false
    }
    return false
  }

  private fun parseNumericParts(raw: String): List<Int> {
    val cleaned = raw.trim().removePrefix("v").removePrefix("V")
    if (cleaned.isEmpty()) return emptyList()
    return cleaned.split(".")
      .mapNotNull { segment -> segment.takeWhile { it.isDigit() }.toIntOrNull() }
  }

  /**
   * Restricts external update links strictly to Google Play HTTPS or market:// links
   * so compromised/mistyped URLs can never redirect users to arbitrary destinations.
   */
  fun resolveSafePlayStoreUrl(
    rawUrl: String?,
    packageName: String = BuildConfig.APPLICATION_ID,
  ): String {
    val fallback = AppUpdateRequirement.defaultPlayStoreUrl(packageName)
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isEmpty()) return fallback
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return fallback
    val scheme = uri.scheme?.lowercase().orEmpty()
    val host = uri.host?.lowercase().orEmpty()
    val isSafeHttps = scheme == "https" && host == "play.google.com"
    val isSafeMarket = scheme == "market" && host == "details"
    return if (isSafeHttps || isSafeMarket) trimmed else fallback
  }

  suspend fun fetchUpdateRequirement(db: FirebaseFirestore): AppUpdateRequirement {
    val defaultUrl = AppUpdateRequirement.defaultPlayStoreUrl()
    return try {
      val docRef = db.collection(CONFIG_COLLECTION).document(SETTINGS_DOC)
      val snap =
        try {
          docRef.get(Source.SERVER).await()
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          docRef.get(Source.CACHE).await()
        }
      if (!snap.exists()) {
        return AppUpdateRequirement(playStoreUrl = defaultUrl)
      }
      val currentVer = BuildConfig.VERSION_NAME
      val currentCode = BuildConfig.VERSION_CODE.toLong()
      val latestCode = snap.getLong("latestVersionCode") ?: 0L
      val minSupportedCode = snap.getLong("minSupportedVersionCode") ?: 0L
      val latestVer = snap.getString("latestVersion")?.trim().orEmpty()
      val minSupportedVer = snap.getString("minSupportedVersion")?.trim().orEmpty()
      val maintenance = snap.getBoolean("maintenanceMode") == true
      val banner = snap.getString("announcementBanner")?.trim().orEmpty()
      val safeUrl = resolveSafePlayStoreUrl(snap.getString("playStoreUrl"))

      val hasCodeConfig = latestCode > 0L || minSupportedCode > 0L
      val needsLatest: Boolean
      val belowMin: Boolean
      if (hasCodeConfig) {
        needsLatest = latestCode > currentCode
        belowMin = minSupportedCode > currentCode
      } else {
        // Guard against false lockout after versionName reset (9.1 -> 1.0 with versionCode 10)
        // when an older Admin doc only stored legacy versionName strings like "5.0" or "9.1".
        val isPreResetLegacy = { remote: String ->
          val remoteMajor = parseNumericParts(remote).firstOrNull() ?: 0
          val currentMajor = parseNumericParts(currentVer).firstOrNull() ?: 0
          currentCode >= 10L && currentMajor == 1 && remoteMajor >= 2
        }
        needsLatest =
          latestVer.isNotEmpty() && !isPreResetLegacy(latestVer) && isRemoteVersionNewer(currentVer, latestVer)
        belowMin =
          minSupportedVer.isNotEmpty() && !isPreResetLegacy(minSupportedVer) && isRemoteVersionNewer(currentVer, minSupportedVer)
      }

      val displayTarget =
        when {
          needsLatest && latestVer.isNotBlank() && !hasCodeConfig -> latestVer
          belowMin && minSupportedVer.isNotBlank() && !hasCodeConfig -> minSupportedVer
          needsLatest && latestVer.isNotBlank() && latestVer != currentVer -> latestVer
          needsLatest && latestCode > currentCode -> "build $latestCode"
          belowMin && minSupportedCode > currentCode -> "build $minSupportedCode"
          else -> latestVer.ifBlank { currentVer }
        }

      AppUpdateRequirement(
        isUpdateRequired = needsLatest || belowMin,
        isMaintenanceMode = maintenance,
        currentVersion = currentVer,
        latestVersion = displayTarget,
        message = banner,
        playStoreUrl = safeUrl,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      AppUpdateRequirement(playStoreUrl = defaultUrl)
    }
  }

  fun openPlayStoreUpdate(context: Context, playStoreUrl: String) {
    val safeUrl = resolveSafePlayStoreUrl(playStoreUrl)
    val uri = Uri.parse(safeUrl)
    val marketIntent =
      if (uri.scheme.equals("https", ignoreCase = true)) {
        val pkgId = uri.getQueryParameter("id")?.takeIf { it.isNotBlank() } ?: BuildConfig.APPLICATION_ID
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkgId")).apply {
          setPackage("com.android.vending")
        }
      } else {
        Intent(Intent.ACTION_VIEW, uri)
      }
    val launchedMarket =
      runCatching {
        marketIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(marketIntent)
        true
      }.getOrDefault(false)
    if (!launchedMarket) {
      runCatching {
        val fallbackUri = Uri.parse(AppUpdateRequirement.defaultPlayStoreUrl())
        context.startActivity(
          Intent(Intent.ACTION_VIEW, fallbackUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
      }
    }
  }
}
