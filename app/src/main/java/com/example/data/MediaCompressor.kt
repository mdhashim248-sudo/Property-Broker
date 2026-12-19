package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import androidx.annotation.OptIn
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class CompressedPhotoResult(
  val dataUri: String,
  val originalBytes: Long,
  val compressedBytes: Long,
) {
  val savedPercent: Int
    get() =
      if (originalBytes > 0L && compressedBytes < originalBytes) {
        (((originalBytes - compressedBytes) * 100.0) / originalBytes).roundToInt().coerceIn(0, 99)
      } else {
        0
      }
}

data class CompressedVideoResult(
  val uri: Uri,
  val mimeType: String,
  val originalBytes: Long,
  val compressedBytes: Long,
  val wasCompressed: Boolean,
) {
  val savedPercent: Int
    get() =
      if (originalBytes > 0L && compressedBytes < originalBytes) {
        (((originalBytes - compressedBytes) * 100.0) / originalBytes).roundToInt().coerceIn(0, 99)
      } else {
        0
      }
}

/**
 * Automatic high-ratio media compressor for Property Broker:
 * - Photos: EXIF-aware upright decoding + progressive downscaling + adaptive high-compression JPEG
 *   (shrinks multi-megabyte camera photos down to ~50–90 KB while keeping sharp visual clarity).
 * - Videos: Hardware-accelerated Jetpack Media3 Transformer re-encoding to H.264 + AAC MP4
 *   with adaptive bitrate & resolution scaling so large phone videos (10–150+ MB) fit cleanly
 *   under the 6 MB cloud walkthrough budget and play on every Android video player.
 */
object MediaCompressor {
  private const val TAG = "MediaCompressor"
  private const val HIGH_PHOTO_MAX_EDGE_PX = 960
  private const val HIGH_PHOTO_TARGET_RAW_BYTES = 85_000 // ~113 KB base64 (< 135 KB cap)
  private const val TARGET_VIDEO_BUDGET_BYTES = 5_200_000L // Safe headroom under 6 MB limit
  private const val AUDIO_BITRATE_BUDGET_BPS = 64_000L

  fun queryOriginalSizeBytes(context: Context, uri: Uri): Long {
    val resolver = context.contentResolver
    runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (sizeIdx >= 0 && cursor.moveToFirst() && !cursor.isNull(sizeIdx)) {
          val size = cursor.getLong(sizeIdx)
          if (size > 0L) return size
        }
      }
    }
    runCatching {
      resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
        if (afd.length > 0L) return afd.length
      }
    }
    if (uri.scheme.equals("file", ignoreCase = true)) {
      val f = uri.path?.let { File(it) }
      if (f != null && f.exists()) return f.length()
    }
    return 0L
  }

  /**
   * Automatically high-compresses a picked photo URI into a compact, EXIF-corrected JPEG data URI.
   */
  suspend fun compressPhoto(
    context: Context,
    rawUriOrKey: String,
    maxEdgePx: Int = HIGH_PHOTO_MAX_EDGE_PX,
    maxBase64Chars: Int = 128_000,
  ): CompressedPhotoResult? =
    withContext(Dispatchers.IO) {
      val trimmed = rawUriOrKey.trim()
      if (trimmed.isEmpty()) return@withContext null

      if (trimmed.startsWith("data:image/", ignoreCase = true)) {
        val rawSize = (trimmed.length * 3L) / 4L
        return@withContext CompressedPhotoResult(
          dataUri = trimmed.take(180_000),
          originalBytes = rawSize,
          compressedBytes = rawSize,
        )
      }
      if (trimmed.startsWith("preset:") || trimmed.startsWith("https://", ignoreCase = true)) {
        return@withContext CompressedPhotoResult(
          dataUri = trimmed.take(2048),
          originalBytes = 0L,
          compressedBytes = 0L,
        )
      }

      runCatching {
        val appContext = context.applicationContext
        val uri = Uri.parse(trimmed)
        val resolver = appContext.contentResolver
        val originalBytes = queryOriginalSizeBytes(appContext, uri)

        // 1. Read EXIF orientation so portrait/rotated camera shots stay upright
        val exifOrientation: Int =
          runCatching {
            resolver.openInputStream(uri)?.use { stream ->
              ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
              )
            }
          }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        // 2. Decode bounds first to prevent OOM on 50MP+ camera photos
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

        // 3. Apply EXIF orientation & smooth downscale
        val oriented = applyExifOrientation(decoded, exifOrientation)
        if (oriented !== decoded) decoded.recycle()

        var bitmap = scaleBitmapIfNeeded(oriented, maxEdgePx)
        if (bitmap !== oriented) oriented.recycle()

        // 4. Adaptive high-compression JPEG passes until compact budget is reached
        val prefix = "data:image/jpeg;base64,"
        val maxEdges = intArrayOf(maxEdgePx, 780, 620)
        val qualities = intArrayOf(74, 64, 54, 44, 34, 26)
        var bestEncoded: String? = null
        var bestRawBytes = 0L

        for (stepIdx in maxEdges.indices) {
          if (stepIdx > 0) {
            val smaller = scaleBitmapIfNeeded(bitmap, maxEdges[stepIdx])
            if (smaller !== bitmap) {
              bitmap.recycle()
              bitmap = smaller
            }
          }
          for (q in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            val jpegBytes = out.toByteArray()
            val encoded = prefix + Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            bestEncoded = encoded
            bestRawBytes = jpegBytes.size.toLong()
            if (jpegBytes.size <= HIGH_PHOTO_TARGET_RAW_BYTES && encoded.length <= maxBase64Chars) {
              bitmap.recycle()
              return@runCatching CompressedPhotoResult(
                dataUri = encoded,
                originalBytes = originalBytes.coerceAtLeast(bestRawBytes),
                compressedBytes = bestRawBytes,
              )
            }
          }
        }

        bitmap.recycle()
        val finalEncoded = bestEncoded?.takeIf { it.length <= 178_000 } ?: return@runCatching null
        CompressedPhotoResult(
          dataUri = finalEncoded,
          originalBytes = originalBytes.coerceAtLeast(bestRawBytes),
          compressedBytes = bestRawBytes,
        )
      }.getOrNull()
    }

  /**
   * Automatically high-compresses a picked video URI using hardware-accelerated Media3 Transformer
   * into an H.264 + AAC MP4 file sized cleanly under the 6 MB walkthrough cap.
   */
  @OptIn(UnstableApi::class)
  suspend fun compressVideo(
    context: Context,
    sourceUri: Uri,
    maxOutputBytes: Long = PropertyMediaEncoder.MAX_CLOUD_VIDEO_RAW_BYTES,
    onProgress: (Int) -> Unit = {},
  ): CompressedVideoResult? {
    val appContext = context.applicationContext
    val originalBytes = withContext(Dispatchers.IO) { queryOriginalSizeBytes(appContext, sourceUri) }
    val meta = withContext(Dispatchers.IO) { extractVideoMetadata(appContext, sourceUri) }

    val durationSec = (meta.durationMs / 1000.0).coerceAtLeast(1.0)
    val shortSide = minOf(meta.width, meta.height).takeIf { it > 0 } ?: 720

    // Target compact size: aggressive ~45% of original, capped at 5.2 MB for fast cloud upload
    val primaryTargetBytes =
      if (originalBytes > 0L) {
        minOf((originalBytes * 0.48).toLong(), TARGET_VIDEO_BUDGET_BYTES).coerceAtLeast(450_000L)
      } else {
        TARGET_VIDEO_BUDGET_BYTES
      }

    val primaryBitrate = computeTargetVideoBitrate(primaryTargetBytes, durationSec)
    val primaryHeight =
      when {
        primaryBitrate >= 680_000 -> minOf(shortSide, 480)
        primaryBitrate >= 360_000 -> minOf(shortSide, 360)
        else -> minOf(shortSide, 288)
      }.coerceAtLeast(240)

    val outDir = File(appContext.cacheDir, "property_videos").apply { mkdirs() }
    val pass1File = File(outDir, "compressed_${UUID.randomUUID().toString().take(8)}_p1.mp4")

    val pass1Ok =
      runTransformerPass(
        context = appContext,
        sourceUri = sourceUri,
        outputFile = pass1File,
        targetShortSide = primaryHeight,
        targetBitrate = primaryBitrate,
        removeAudio = false,
        onProgress = onProgress,
      )

    var finalFile: File? = pass1File.takeIf { pass1Ok && it.exists() && it.length() > 0L }

    // Second-pass high compression if pass 1 still exceeded the 6 MB cloud cap
    if (finalFile != null && finalFile.length() > maxOutputBytes) {
      val tighterTargetBytes = (TARGET_VIDEO_BUDGET_BYTES * 0.72).toLong()
      val pass2Bitrate =
        computeTargetVideoBitrate(tighterTargetBytes, durationSec).coerceAtMost(340_000)
      val pass2Height = minOf(shortSide, 320).coerceAtLeast(240)
      val pass2File = File(outDir, "compressed_${UUID.randomUUID().toString().take(8)}_p2.mp4")
      val pass2Ok =
        runTransformerPass(
          context = appContext,
          sourceUri = sourceUri,
          outputFile = pass2File,
          targetShortSide = pass2Height,
          targetBitrate = pass2Bitrate,
          removeAudio = durationSec > 90.0,
          onProgress = onProgress,
        )
      if (pass2Ok && pass2File.exists() && pass2File.length() > 0L) {
        runCatching { finalFile?.delete() }
        finalFile = pass2File
      } else {
        runCatching { pass2File.delete() }
      }
    }

    // If compressed output is valid and fits within cap (and actually shrank, or original was too big)
    val chosenFile = finalFile
    if (chosenFile != null && chosenFile.length() <= maxOutputBytes) {
      val keepOriginalInstead =
        originalBytes in 1L..maxOutputBytes && chosenFile.length() >= originalBytes
      if (!keepOriginalInstead) {
        val shareableUri =
          runCatching { PropertyMediaEncoder.getShareableVideoUri(appContext, chosenFile) }
            .getOrElse { Uri.fromFile(chosenFile) }
        onProgress(100)
        return CompressedVideoResult(
          uri = shareableUri,
          mimeType = "video/mp4",
          originalBytes = originalBytes.coerceAtLeast(chosenFile.length()),
          compressedBytes = chosenFile.length(),
          wasCompressed = true,
        )
      } else {
        runCatching { chosenFile.delete() }
      }
    } else {
      runCatching { chosenFile?.delete() }
    }

    // Graceful fallback: if the original video already fits under the 6 MB cap, keep it intact
    if (originalBytes in 1L..maxOutputBytes) {
      val mime =
        PropertyMediaEncoder.normalizeVideoMimeType(
          appContext.contentResolver.getType(sourceUri),
          sourceUri.toString(),
        )
      onProgress(100)
      return CompressedVideoResult(
        uri = sourceUri,
        mimeType = mime,
        originalBytes = originalBytes,
        compressedBytes = originalBytes,
        wasCompressed = false,
      )
    }

    return null
  }

  private fun computeTargetVideoBitrate(targetBytes: Long, durationSec: Double): Int {
    val totalBitsPerSec = ((targetBytes * 8.0) / durationSec).toLong()
    return (totalBitsPerSec - AUDIO_BITRATE_BUDGET_BPS)
      .coerceIn(180_000L, 1_100_000L)
      .toInt()
  }

  @OptIn(UnstableApi::class)
  private suspend fun runTransformerPass(
    context: Context,
    sourceUri: Uri,
    outputFile: File,
    targetShortSide: Int,
    targetBitrate: Int,
    removeAudio: Boolean,
    onProgress: (Int) -> Unit,
  ): Boolean =
    suspendCancellableCoroutine { cont ->
      val mainHandler = Handler(Looper.getMainLooper())
      var transformer: Transformer? = null
      var finished = false
      val progressHolder = ProgressHolder()

      val progressPoller =
        object : Runnable {
          override fun run() {
            if (finished) return
            val t = transformer ?: return
            val state = runCatching { t.getProgress(progressHolder) }.getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
              onProgress(progressHolder.progress.coerceIn(1, 99))
            }
            if (!finished && state != Transformer.PROGRESS_STATE_NOT_STARTED) {
              mainHandler.postDelayed(this, 250L)
            }
          }
        }

      fun complete(success: Boolean) {
        if (finished) return
        finished = true
        mainHandler.removeCallbacks(progressPoller)
        if (cont.isActive) {
          cont.resume(success)
        }
      }

      mainHandler.post {
        try {
          if (outputFile.exists()) outputFile.delete()
          val mediaItem = MediaItem.fromUri(sourceUri)
          val videoEffects = listOf(Presentation.createForHeight(targetShortSide))
          val editedItem =
            EditedMediaItem.Builder(mediaItem)
              .setRemoveAudio(removeAudio)
              .setEffects(Effects(emptyList(), videoEffects))
              .build()

          val encoderFactory =
            DefaultEncoderFactory.Builder(context)
              .setEnableFallback(true)
              .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                  .setBitrate(targetBitrate)
                  .build()
              )
              .build()

          val builtTransformer =
            Transformer.Builder(context)
              .setVideoMimeType(MimeTypes.VIDEO_H264)
              .setAudioMimeType(MimeTypes.AUDIO_AAC)
              .setEncoderFactory(encoderFactory)
              .addListener(
                object : Transformer.Listener {
                  override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    complete(outputFile.exists() && outputFile.length() > 0L)
                  }

                  override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                  ) {
                    Log.w(TAG, "Media3 Transformer pass failed: ${exportException.message}")
                    runCatching { outputFile.delete() }
                    complete(false)
                  }
                }
              )
              .build()

          transformer = builtTransformer
          builtTransformer.start(editedItem, outputFile.absolutePath)
          mainHandler.postDelayed(progressPoller, 250L)
        } catch (err: Exception) {
          Log.w(TAG, "Unable to start Media3 Transformer: ${err.message}")
          runCatching { outputFile.delete() }
          complete(false)
        }
      }

      cont.invokeOnCancellation {
        finished = true
        mainHandler.post {
          mainHandler.removeCallbacks(progressPoller)
          runCatching { transformer?.cancel() }
          runCatching { outputFile.delete() }
        }
      }
    }

  private data class VideoMeta(
    val durationMs: Long,
    val width: Int,
    val height: Int,
  )

  private fun extractVideoMetadata(context: Context, uri: Uri): VideoMeta {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      val duration =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
          ?: 15_000L
      val width =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
          ?: 720
      val height =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
          ?: 1280
      VideoMeta(durationMs = duration.coerceAtLeast(1000L), width = width, height = height)
    } catch (_: Exception) {
      VideoMeta(durationMs = 15_000L, width = 720, height = 1280)
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.postRotate(90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.postRotate(270f)
        matrix.postScale(-1f, 1f)
      }
      else -> return source
    }
    return runCatching {
      Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }.getOrDefault(source)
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
