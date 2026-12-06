package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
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

object PropertyMediaEncoder {
  const val VIDEO_LABEL_PREFIX = "firestore:video:"
  private const val MAX_PHOTO_BASE64_CHARS = 135_000
  private const val DEFAULT_MAX_PHOTO_EDGE_PX = 900
  private const val VIDEO_CHUNK_RAW_BYTES = 460_000 // ~614 KB base64 per Firestore chunk (< 1 MiB limit)
  const val MAX_CLOUD_VIDEO_RAW_BYTES = 6L * 1024L * 1024L // 6 MB cap (~14 chunks max)

  /**
   * Encodes a local content:// photo URI into a compact, cloud-shareable JPEG data URI
   * so every user (and the Admin Web Portal) can view uploaded photos reliably.
   */
  suspend fun encodePhotoToDataUri(
    context: Context,
    rawUriOrKey: String,
    maxEdgePx: Int = DEFAULT_MAX_PHOTO_EDGE_PX,
    maxBase64Chars: Int = MAX_PHOTO_BASE64_CHARS,
  ): String? =
    withContext(Dispatchers.IO) {
      val trimmed = rawUriOrKey.trim()
      if (trimmed.isEmpty()) return@withContext null
      if (
        trimmed.startsWith("preset:") ||
          trimmed.startsWith("https://", ignoreCase = true) ||
          trimmed.startsWith("data:image/", ignoreCase = true)
      ) {
        return@withContext trimmed.take(180_000)
      }

      runCatching {
        val uri = Uri.parse(trimmed)
        val resolver = context.contentResolver

        // 1. Decode bounds first to prevent OOM on large camera photos
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return@runCatching null

        var sampleSize = 1
        while ((srcW / sampleSize) > maxEdgePx * 2 || (srcH / sampleSize) > maxEdgePx * 2) {
          sampleSize *= 2
        }

        val decodeOpts =
          BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
          }
        val decoded =
          resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@runCatching null

        // 2. Scale down smoothly to maxEdgePx
        var bitmap = scaleBitmapIfNeeded(decoded, maxEdgePx)
        if (bitmap !== decoded) decoded.recycle()

        // 3. Compress JPEG until data URI fits within Firestore doc budget
        val prefix = "data:image/jpeg;base64,"
        val qualities = intArrayOf(82, 72, 62, 52, 42, 32)
        var bestResult: String? = null

        for (scaleAttempt in 0..1) {
          if (scaleAttempt == 1) {
            val smaller = scaleBitmapIfNeeded(bitmap, 600)
            if (smaller !== bitmap) {
              bitmap.recycle()
              bitmap = smaller
            }
          }
          for (q in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            val encoded = prefix + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            bestResult = encoded
            if (encoded.length <= maxBase64Chars) {
              bitmap.recycle()
              return@runCatching encoded
            }
          }
        }

        bitmap.recycle()
        bestResult?.takeIf { it.length <= 178_000 }
      }.getOrNull()
    }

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
          resolver.getType(uri)?.takeIf { it.startsWith("video/", ignoreCase = true) }
            ?: "video/mp4"

        val chunks = mutableListOf<String>()
        var totalRead = 0L
        val buffer = ByteArray(VIDEO_CHUNK_RAW_BYTES)

        resolver.openInputStream(uri)?.use { input ->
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
            if (chunks.size > 20) return@runCatching null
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
        val ext =
          when {
            mimeType.contains("webm", ignoreCase = true) -> "webm"
            mimeType.contains("3gp", ignoreCase = true) -> "3gp"
            else -> "mp4"
          }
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
        target.takeIf { it.exists() && it.length() > 0L }
      }.getOrNull()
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
