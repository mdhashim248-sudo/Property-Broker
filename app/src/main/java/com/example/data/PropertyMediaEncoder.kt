package com.example.data

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class EncodedVideoPayload(
  val chunks: List<String>,
  val mimeType: String,
  val totalBytes: Long,
)

data class PlayableVideo(
  val uri: Uri,
  val mimeType: String,
  val title: String,
)

object PropertyMediaEncoder {
  const val VIDEO_LABEL_PREFIX = "firestore:video:"
  private const val MAX_PHOTO_BASE64_CHARS = 135_000
  private const val DEFAULT_MAX_PHOTO_EDGE_PX = 900
  private const val VIDEO_CHUNK_RAW_BYTES = 460_000 // ~614 KB base64 per Firestore chunk (< 1 MiB limit)
  const val MAX_CLOUD_VIDEO_RAW_BYTES = 6L * 1024L * 1024L // 6 MB cap (~14 chunks max)

  /**
   * High-compresses and encodes a local content:// photo URI into a compact, EXIF-corrected JPEG
   * data URI so every user (and the Admin Web Portal) can view uploaded photos reliably.
   */
  suspend fun encodePhotoToDataUri(
    context: Context,
    rawUriOrKey: String,
    maxEdgePx: Int = DEFAULT_MAX_PHOTO_EDGE_PX,
    maxBase64Chars: Int = MAX_PHOTO_BASE64_CHARS,
  ): String? =
    MediaCompressor.compressPhoto(
      context = context,
      rawUriOrKey = rawUriOrKey,
      maxEdgePx = maxEdgePx,
      maxBase64Chars = maxBase64Chars,
    )?.dataUri

  /**
   * Reads a local picked video URI and splits it into Firestore-safe Base64 chunks
   * so any user viewing the listing can stream/play the walkthrough video.
   */
  suspend fun encodeVideoToChunks(
    context: Context,
    rawUri: String,
    maxRawBytes: Long = MAX_CLOUD_VIDEO_RAW_BYTES,
  ): EncodedVideoPayload? =
    withContext(Dispatchers.IO) {
      val trimmed = rawUri.trim()
      if (trimmed.isEmpty()) return@withContext null

      runCatching {
        val uri = Uri.parse(trimmed)
        val resolver = context.contentResolver
        val mimeType =
          if (uri.scheme.equals("file", ignoreCase = true)) {
            normalizeVideoMimeType(null, uri.path.orEmpty())
          } else {
            normalizeVideoMimeType(resolver.getType(uri), trimmed)
          }

        val chunks = mutableListOf<String>()
        var totalRead = 0L
        val buffer = ByteArray(VIDEO_CHUNK_RAW_BYTES)

        val inputStream =
          if (uri.scheme.equals("file", ignoreCase = true)) {
            uri.path?.let { File(it) }?.takeIf { it.exists() }?.inputStream()
          } else {
            resolver.openInputStream(uri)
          }

        inputStream?.use { input ->
          while (true) {
            var filled = 0
            while (filled < buffer.size) {
              val n = input.read(buffer, filled, buffer.size - filled)
              if (n <= 0) break
              filled += n
            }
            if (filled <= 0) break
            totalRead += filled
            if (totalRead > maxRawBytes) {
              return@runCatching null
            }
            val slice = if (filled == buffer.size) buffer else buffer.copyOf(filled)
            chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
            if (chunks.size > 14) return@runCatching null
          }
        } ?: return@runCatching null

        if (chunks.isEmpty() || totalRead <= 0L) return@runCatching null
        EncodedVideoPayload(chunks = chunks, mimeType = mimeType, totalBytes = totalRead)
      }.getOrNull()
    }

  fun buildFirestoreVideoLabel(totalChunks: Int, mimeType: String): String {
    val safeMime = mimeType.trim().ifEmpty { "video/mp4" }.take(64)
    return "$VIDEO_LABEL_PREFIX$totalChunks:$safeMime"
  }

  fun isFirestoreChunkedVideo(videoLabel: String): Boolean =
    videoLabel.trim().startsWith(VIDEO_LABEL_PREFIX)

  fun parseFirestoreVideoMimeType(videoLabel: String): String {
    val trimmed = videoLabel.trim()
    if (!trimmed.startsWith(VIDEO_LABEL_PREFIX)) return "video/mp4"
    val remainder = trimmed.removePrefix(VIDEO_LABEL_PREFIX)
    val firstColon = remainder.indexOf(':')
    val rawMime = if (firstColon in 0 until remainder.lastIndex) remainder.substring(firstColon + 1) else ""
    return normalizeVideoMimeType(rawMime)
  }

  /**
   * Returns a previously cached video file on disk for instant offline playback if available.
   */
  fun findCachedVideoFile(
    context: Context,
    propertyId: String,
    mimeType: String? = null,
  ): File? {
    val safeId = propertyId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "video" }
    val dir = File(context.cacheDir, "property_videos")
    if (!dir.exists() || !dir.isDirectory) return null

    if (!mimeType.isNullOrBlank()) {
      val ext = extensionForMimeType(mimeType)
      val exact = File(dir, "$safeId.$ext")
      if (exact.exists() && exact.length() > 0L) {
        exact.setLastModified(System.currentTimeMillis())
        return exact
      }
    }

    val fallbackMatch =
      dir.listFiles()?.firstOrNull { file ->
        file.isFile &&
          !file.name.endsWith(".tmp") &&
          file.length() > 0L &&
          (file.name.startsWith("$safeId.") || file.name.startsWith("${safeId}_local."))
      }
    fallbackMatch?.setLastModified(System.currentTimeMillis())
    return fallbackMatch
  }

  private fun trimVideoCacheIfNeeded(dir: File, maxBytes: Long = 80L * 1024L * 1024L) {
    runCatching {
      val files =
        dir.listFiles()
          ?.filter { it.isFile && !it.name.endsWith(".tmp") }
          ?.sortedBy { it.lastModified() }
          ?: return
      var total = files.sumOf { it.length() }
      for (file in files) {
        if (total <= maxBytes) break
        val size = file.length()
        if (file.delete()) {
          total -= size
        }
      }
    }
  }

  fun normalizeVideoMimeType(rawMimeType: String?, fileNameOrUri: String = ""): String {
    val cleaned = rawMimeType?.trim()?.lowercase().orEmpty()
    if (cleaned.startsWith("video/") && cleaned != "video/*") {
      return cleaned
    }
    val lowerPath = fileNameOrUri.trim().lowercase()
    return when {
      lowerPath.endsWith(".webm") -> "video/webm"
      lowerPath.endsWith(".3gp") || lowerPath.endsWith(".3gpp") -> "video/3gpp"
      lowerPath.endsWith(".mkv") -> "video/x-matroska"
      lowerPath.endsWith(".mov") -> "video/quicktime"
      lowerPath.endsWith(".avi") -> "video/x-msvideo"
      lowerPath.endsWith(".m4v") -> "video/x-m4v"
      else -> "video/mp4"
    }
  }

  private fun extensionForMimeType(mimeType: String): String =
    when {
      mimeType.contains("webm", ignoreCase = true) -> "webm"
      mimeType.contains("3gp", ignoreCase = true) -> "3gp"
      mimeType.contains("matroska", ignoreCase = true) || mimeType.contains("mkv", ignoreCase = true) -> "mkv"
      mimeType.contains("quicktime", ignoreCase = true) || mimeType.contains("mov", ignoreCase = true) -> "mov"
      mimeType.contains("avi", ignoreCase = true) -> "avi"
      mimeType.contains("m4v", ignoreCase = true) -> "m4v"
      else -> "mp4"
    }

  /**
   * Decodes ordered Base64 chunks from Firestore into a cached playable video file.
   */
  suspend fun decodeVideoChunksToCacheFile(
    context: Context,
    propertyId: String,
    chunks: List<String>,
    mimeType: String = "video/mp4",
  ): File? =
    withContext(Dispatchers.IO) {
      if (chunks.isEmpty()) return@withContext null
      runCatching {
        val safeId = propertyId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "video" }
        val ext = extensionForMimeType(mimeType)
        val dir = File(context.cacheDir, "property_videos").apply { mkdirs() }
        val target = File(dir, "$safeId.$ext")
        val tmp = File(dir, "$safeId.$ext.tmp")
        FileOutputStream(tmp).use { out ->
          for (chunk in chunks) {
            if (chunk.isBlank()) continue
            val bytes = Base64.decode(chunk, Base64.DEFAULT)
            out.write(bytes)
          }
          out.flush()
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
          tmp.copyTo(target, overwrite = true)
          tmp.delete()
        }
        target.setLastModified(System.currentTimeMillis())
        trimVideoCacheIfNeeded(dir)
        target.takeIf { it.exists() && it.length() > 0L }
      }.getOrNull()
    }

  /**
   * Copies a readable content:// video URI into the app's FileProvider cache directory
   * so any external video player can receive read permissions reliably.
   */
  suspend fun copyContentUriToCacheFile(
    context: Context,
    propertyId: String,
    sourceUri: Uri,
    mimeType: String,
  ): File? =
    withContext(Dispatchers.IO) {
      runCatching {
        val safeId = propertyId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "video" }
        val ext = extensionForMimeType(mimeType)
        val dir = File(context.cacheDir, "property_videos").apply { mkdirs() }
        val target = File(dir, "${safeId}_local.$ext")
        val tmp = File(dir, "${safeId}_local.$ext.tmp")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
          FileOutputStream(tmp).use { output ->
            input.copyTo(output, bufferSize = 32 * 1024)
            output.flush()
          }
        } ?: return@runCatching null
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
          tmp.copyTo(target, overwrite = true)
          tmp.delete()
        }
        target.setLastModified(System.currentTimeMillis())
        trimVideoCacheIfNeeded(dir)
        target.takeIf { it.exists() && it.length() > 0L }
      }.getOrNull()
    }

  /**
   * Converts a cached video file into a FileProvider content:// URI safe for sharing
   * with third-party video players on Android 7.0+ without FileUriExposedException.
   */
  fun getShareableVideoUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  /**
   * Launches an Android system chooser so the user can play the video in any installed
   * video player on their phone (MX Player, VLC, Google Photos, Gallery, system player, etc.).
   * Returns true if an external player chooser was launched, or false if no player is available.
   */
  fun openVideoInExternalPlayer(
    context: Context,
    videoUri: Uri,
    mimeType: String,
    title: String,
    chooserTitle: String,
  ): Boolean {
    val safeTitle = title.trim().ifEmpty { "Property Walkthrough Video" }
    val primaryMime = normalizeVideoMimeType(mimeType, videoUri.toString())

    fun buildViewIntent(targetMime: String): Intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(videoUri, targetMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is Activity) {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        clipData = ClipData.newRawUri(safeTitle, videoUri)
        putExtra(Intent.EXTRA_TITLE, safeTitle)
        putExtra("title", safeTitle)
      }

    val pm = context.packageManager
    var viewIntent = buildViewIntent(primaryMime)
    var resolvedActivities =
      pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        .filter { it.activityInfo?.packageName != context.packageName }

    // Fallback to wildcard video/* so players that only register generic video/* are included
    if (resolvedActivities.isEmpty() && primaryMime != "video/*") {
      viewIntent = buildViewIntent("video/*")
      resolvedActivities =
        pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
          .filter { it.activityInfo?.packageName != context.packageName }
    }

    if (resolvedActivities.isEmpty()) {
      return false
    }

    // Explicitly grant temporary read permission to every eligible video player package
    if (videoUri.scheme.equals("content", ignoreCase = true)) {
      resolvedActivities.forEach { info ->
        val pkg = info.activityInfo?.packageName
        if (!pkg.isNullOrBlank()) {
          runCatching {
            context.grantUriPermission(pkg, videoUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
        }
      }
    }

    val chooser =
      Intent.createChooser(viewIntent, chooserTitle).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is Activity) {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        clipData = ClipData.newRawUri(safeTitle, videoUri)
      }

    return runCatching {
      context.startActivity(chooser)
      true
    }.getOrDefault(false)
  }

  fun decodeBase64DataUriToBytes(dataUri: String): ByteArray? {
    val commaIdx = dataUri.indexOf(',')
    if (commaIdx <= 0 || commaIdx >= dataUri.lastIndex) return null
    val base64Part = dataUri.substring(commaIdx + 1)
    return runCatching { Base64.decode(base64Part, Base64.DEFAULT) }.getOrNull()
  }

  private fun scaleBitmapIfNeeded(source: Bitmap, maxEdge: Int): Bitmap {
    val w = source.width
    val h = source.height
    val longest = maxOf(w, h)
    if (longest <= maxEdge) return source
    val ratio = maxEdge.toFloat() / longest.toFloat()
    val newW = (w * ratio).toInt().coerceAtLeast(1)
    val newH = (h * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, newW, newH, true)
  }
}
