package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppUpdateRequirement

@Composable
fun ForceUpdateScreen(
  requirement: AppUpdateRequirement,
  isChecking: Boolean,
  onUpdateNow: () -> Unit,
  onCheckAgain: () -> Unit,
) {
  // Block back button so users must update first (or wait for maintenance to finish)
  BackHandler(enabled = true) {}

  val isMaintenanceOnly = !requirement.isUpdateRequired && requirement.isMaintenanceMode

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 24.dp, vertical = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Card(
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 460.dp)
            .verticalScroll(rememberScrollState())
            .testTag("force_update_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (isMaintenanceOnly) {
            Box(
              modifier =
                Modifier.size(84.dp)
                  .background(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(22.dp),
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Build,
                contentDescription = stringResource(R.string.maintenance_mode_title),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(42.dp),
              )
            }
          } else {
            Image(
              painter = painterResource(id = R.drawable.ic_property_broker_fg),
              contentDescription = stringResource(R.string.force_update_logo_cd),
              contentScale = ContentScale.Fit,
              modifier =
                Modifier.size(92.dp)
                  .clip(RoundedCornerShape(20.dp)),
            )
          }

          Text(
            text =
              stringResource(
                if (isMaintenanceOnly) R.string.maintenance_mode_title
                else R.string.force_update_title
              ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )

          if (!isMaintenanceOnly) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text =
                  stringResource(
                    R.string.force_update_version_badge,
                    requirement.currentVersion,
                    requirement.latestVersion,
                  ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              )
            }
          }

          Text(
            text =
              requirement.message.takeIf { isMaintenanceOnly && it.isNotBlank() }
                ?: stringResource(
                  if (isMaintenanceOnly) R.string.maintenance_mode_message
                  else R.string.force_update_message
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          Spacer(modifier = Modifier.height(4.dp))

          if (!isMaintenanceOnly) {
            Button(
              onClick = onUpdateNow,
              modifier =
                Modifier.fillMaxWidth()
                  .height(52.dp)
                  .testTag("force_update_button"),
              shape = RoundedCornerShape(14.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.force_update_button),
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          OutlinedButton(
            onClick = onCheckAgain,
            enabled = !isChecking,
            modifier =
              Modifier.fillMaxWidth()
                .height(48.dp)
                .testTag("force_update_recheck_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            if (isChecking) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.force_update_check_again))
          }
        }
      }
    }
  }
}
