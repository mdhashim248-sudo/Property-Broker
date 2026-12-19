package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R

@Composable
fun FullScreenPhotoGalleryDialog(
  photoKeys: List<String>,
  initialIndex: Int,
  title: String,
  onDismiss: () -> Unit,
) {
  if (photoKeys.isEmpty()) return
  var currentIndex by remember(photoKeys, initialIndex) {
    mutableIntStateOf(initialIndex.coerceIn(0, photoKeys.lastIndex))
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(Color.Black.copy(alpha = 0.96f))
          .testTag("fullscreen_photo_dialog"),
    ) {
      // Main photo stage
      PropertyPhotoImage(
        photoKey = photoKeys[currentIndex],
        contentDescription = "$title photo ${currentIndex + 1} of ${photoKeys.size}",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().padding(vertical = 76.dp, horizontal = 8.dp),
      )

      // Top bar with counter & close button
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.TopCenter)
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${currentIndex + 1} / ${photoKeys.size}",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 12.sp,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp).testTag("close_photo_viewer_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.close_viewer_cd),
            tint = Color.White,
          )
        }
      }

      // Prev / Next controls when multiple photos exist
      if (photoKeys.size > 1) {
        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          shape = CircleShape,
          modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
        ) {
          IconButton(
            onClick = {
              currentIndex = if (currentIndex == 0) photoKeys.lastIndex else currentIndex - 1
            },
            modifier = Modifier.size(48.dp).testTag("photo_viewer_prev_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
              contentDescription = stringResource(R.string.prev_photo_cd),
              tint = Color.White,
              modifier = Modifier.size(28.dp),
            )
          }
        }
        Surface(
          color = Color.Black.copy(alpha = 0.55f),
          shape = CircleShape,
          modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp),
        ) {
          IconButton(
            onClick = {
              currentIndex = if (currentIndex == photoKeys.lastIndex) 0 else currentIndex + 1
            },
            modifier = Modifier.size(48.dp).testTag("photo_viewer_next_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = stringResource(R.string.next_photo_cd),
              tint = Color.White,
              modifier = Modifier.size(28.dp),
            )
          }
        }

        // Bottom thumbnail strip
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.fillMaxWidth()
              .align(Alignment.BottomCenter)
              .background(Color.Black.copy(alpha = 0.55f)),
        ) {
          itemsIndexed(
            items = photoKeys,
            key = { index, key -> "thumb_${index}_${key.hashCode()}" },
          ) { idx, key ->
            val isSelected = idx == currentIndex
            PropertyPhotoImage(
              photoKey = key,
              contentDescription = "Thumbnail ${idx + 1}",
              modifier =
                Modifier.size(56.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(8.dp),
                  )
                  .clickable { currentIndex = idx },
            )
          }
        }
      }
    }
  }
}

@Composable
fun WalkthroughVideoPlayerDialog(
  videoUri: Uri,
  title: String,
  onOpenInExternalPlayer: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  var isBuffering by remember(videoUri) { mutableStateOf(true) }
  var playbackError by remember(videoUri) { mutableStateOf<String?>(null) }
  val unavailableText = stringResource(R.string.video_unavailable)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      color = Color.Black,
      shape = RoundedCornerShape(16.dp),
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 24.dp)
          .testTag("walkthrough_video_dialog"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFF141824))
              .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Filled.Videocam,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = title.ifBlank { stringResource(R.string.property_walkthrough_title) },
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("close_video_player_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.close_viewer_cd),
              tint = Color.White,
            )
          }
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(Color.Black),
        ) {
          if (playbackError != null) {
            Text(
              text = playbackError ?: unavailableText,
              color = Color.White.copy(alpha = 0.85f),
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(20.dp),
            )
          } else {
            AndroidView(
              factory = { ctx ->
                VideoView(ctx).apply {
                  val controller = MediaController(ctx)
                  controller.setAnchorView(this)
                  setMediaController(controller)
                  setOnPreparedListener { mp ->
                    isBuffering = false
                    mp.isLooping = false
                    start()
                  }
                  setOnErrorListener { _, _, _ ->
                    isBuffering = false
                    playbackError = unavailableText
                    true
                  }
                  setVideoURI(videoUri)
                }
              },
              onRelease = { view ->
                runCatching { view.stopPlayback() }
              },
              modifier = Modifier.fillMaxSize(),
            )
            if (isBuffering) {
              CircularProgressIndicator(color = Color.White)
            }
          }
        }
        if (onOpenInExternalPlayer != null) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.fillMaxWidth()
                .background(Color(0xFF141824))
                .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Button(
              onClick = onOpenInExternalPlayer,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = Color.White.copy(alpha = 0.16f),
                  contentColor = Color.White,
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_external_video_player_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.open_in_video_player),
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        } else {
          Spacer(Modifier.height(8.dp))
        }
      }
    }
  }
}
