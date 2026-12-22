package com.example.data

import android.content.Context
import android.util.Log
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class OfflineCacheStats(
  val imageCacheBytes: Long,
  val videoCacheBytes: Long,
  val cachedVideoCount: Int,
  val cachedPinCodeCount: Int,
) {
  val totalMediaBytes: Long
    get() = imageCacheBytes + videoCacheBytes

  fun formattedTotalSize(): String = formatByteSize(totalMediaBytes)

  companion object {
    fun formatByteSize(bytes: Long): String {
      if (bytes <= 0L) return "0 KB"
      val kb = bytes / 1024.0
      if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
      val mb = kb / 1024.0
      return String.format(Locale.US, "%.1f MB", mb)
    }
  }
}

/**
 * Centralizes offline persistence across the app:
 * 1. Firebase Firestore persistent disk cache (100 MB LRU) on the named database.
 * 2. Coil persistent disk & memory image cache (100 MB, ignoring restrictive HTTP cache headers).
 * 3. Local video cache inspection & cleanup helpers.
 */
object OfflineCacheManager {
  private const val TAG = "OfflineCacheManager"
  private const val FIRESTORE_CACHE_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB
  private const val IMAGE_DISK_CACHE_BYTES = 100L * 1024L * 1024L // 100 MB
  private const val IMAGE_CACHE_DIR_NAME = "property_image_cache"
  private const val VIDEO_CACHE_DIR_NAME = "property_videos"

  @Volatile private var firestoreConfigured = false
  @Volatile private var coilConfigured = false

  /**
   * Initializes both Firestore persistent offline cache and Coil disk cache.
   * Safe to invoke multiple times; executes configuration once per process.
   */
  fun initialize(context: Context) {
    val appContext = context.applicationContext
    configureCoilImageLoader(appContext)
    runCatching { getConfiguredFirestore(appContext) }
      .onFailure { Log.w(TAG, "Deferred Firestore cache setup: ${it.message}") }
  }

  /**
   * Returns the named Firestore instance configured with persistent disk caching enabled.
   */
  fun getConfiguredFirestore(context: Context): FirebaseFirestore {
    val appContext = context.applicationContext
    if (FirebaseApp.getApps(appContext).isEmpty()) {
      FirebaseApp.initializeApp(appContext)
    }
    val databaseId = appContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(databaseId)
    if (!firestoreConfigured) {
      synchronized(this) {
        if (!firestoreConfigured) {
          runCatching {
            val settings = firestoreSettings {
              setLocalCacheSettings(
                persistentCacheSettings {
                  setSizeBytes(FIRESTORE_CACHE_SIZE_BYTES)
                }
              )
            }
            db.firestoreSettings = settings
          }.onFailure { err ->
            // Firestore settings can only be set before the first query; safe to ignore if already active.
            Log.d(TAG, "Firestore persistent cache already active: ${err.message}")
          }
          firestoreConfigured = true
        }
      }
    }
    return db
  }

  /**
   * Configures Coil's global ImageLoader with a dedicated 100 MB disk cache and 25% memory cache,
   * ignoring remote no-cache headers so viewed property photos always display offline.
   */
  fun configureCoilImageLoader(context: Context) {
    if (coilConfigured) return
    synchronized(this) {
      if (coilConfigured) return
      val appContext = context.applicationContext
      runCatching {
        val imageCacheDir = File(appContext.cacheDir, IMAGE_CACHE_DIR_NAME).apply { mkdirs() }
        val loader =
          ImageLoader.Builder(appContext)
            .memoryCache {
              MemoryCache.Builder(appContext)
                .maxSizePercent(0.25)
                .build()
            }
            .diskCache {
              DiskCache.Builder()
                .directory(imageCacheDir)
                .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
        Coil.setImageLoader(loader)
        coilConfigured = true
      }.onFailure { err ->
        Log.w(TAG, "Unable to configure Coil disk cache: ${err.message}")
      }
    }
  }

  suspend fun getCacheStats(context: Context): OfflineCacheStats =
    withContext(Dispatchers.IO) {
      val appContext = context.applicationContext
      val imageDir = File(appContext.cacheDir, IMAGE_CACHE_DIR_NAME)
      val defaultCoilDir = File(appContext.cacheDir, "image_cache")
      val videoDir = File(appContext.cacheDir, VIDEO_CACHE_DIR_NAME)

      val imageBytes = directorySizeBytes(imageDir) + directorySizeBytes(defaultCoilDir)
      val videoFiles =
        videoDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }.orEmpty()
      val videoBytes = videoFiles.sumOf { it.length() }
      val pinCount = PinCodeLookupService.getCachedCount(appContext)

      OfflineCacheStats(
        imageCacheBytes = imageBytes,
        videoCacheBytes = videoBytes,
        cachedVideoCount = videoFiles.size,
        cachedPinCodeCount = pinCount,
      )
    }

  @OptIn(coil.annotation.ExperimentalCoilApi::class)
  suspend fun clearMediaCache(context: Context): OfflineCacheStats =
    withContext(Dispatchers.IO) {
      val appContext = context.applicationContext
      runCatching {
        val loader = Coil.imageLoader(appContext)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
      }
      deleteDirectoryContents(File(appContext.cacheDir, IMAGE_CACHE_DIR_NAME))
      deleteDirectoryContents(File(appContext.cacheDir, "image_cache"))
      deleteDirectoryContents(File(appContext.cacheDir, VIDEO_CACHE_DIR_NAME))
      PinCodeLookupService.clearCache(appContext)
      getCacheStats(appContext)
    }

  private fun directorySizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }

  private fun deleteDirectoryContents(dir: File) {
    if (!dir.exists() || !dir.isDirectory) return
    dir.listFiles()?.forEach { child ->
      runCatching { child.deleteRecursively() }
    }
  }
}
