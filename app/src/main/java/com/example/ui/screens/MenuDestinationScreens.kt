package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PinDrop
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.OfflineCacheManager
import com.example.data.OfflineCacheStats
import com.example.data.PaymentPurpose
import com.example.data.PinCodeLookupService
import com.example.data.PremiumSchedule
import com.example.data.UpiPaymentHelper
import kotlinx.coroutines.launch
import com.example.data.model.ListingType
import com.example.data.model.PremiumMembership
import com.example.data.model.UserRole
import com.example.ui.components.UpiPaymentDialog
import com.example.ui.theme.BrokerAmber
import com.example.ui.theme.BrokerBlue
import com.example.ui.theme.BrokerDeepPurple
import com.example.ui.theme.BrokerGreen
import com.example.ui.theme.BrokerIndigo
import com.example.ui.theme.BrokerPurple
import com.example.ui.theme.BrokerRed
import com.example.ui.theme.BrokerTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal const val PRIVACY_POLICY_URL =
  "https://mdhashim248-sudo.github.io/Property-Broker-Privacy/"

internal fun openPrivacyPolicy(context: Context) {
  runCatching {
    val intent =
      Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(intent)
  }
}

@Composable
fun AppOverflowMenu(
  isPremiumActive: Boolean = false,
  showPremiumOption: Boolean = PremiumSchedule.isPaymentSystemLive(),
  onOpenHome: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenMyProperties: () -> Unit = {},
  onOpenReferrals: () -> Unit = {},
  onOpenPremium: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
  menuButtonTestTag: String = "home_overflow_menu",
) {
  val context = LocalContext.current
  var showMenu by remember { mutableStateOf(false) }

  Box {
    IconButton(
      onClick = { showMenu = true },
      modifier = Modifier.testTag(menuButtonTestTag),
    ) {
      Icon(
        imageVector = Icons.Filled.Menu,
        contentDescription = stringResource(R.string.menu_open_cd),
      )
    }
    DropdownMenu(
      expanded = showMenu,
      onDismissRequest = { showMenu = false },
    ) {
      DropdownMenuItem(
        text = { Text(stringResource(R.string.menu_home), fontWeight = FontWeight.Medium) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Home,
            contentDescription = null,
            tint = BrokerIndigo,
          )
        },
        onClick = {
          showMenu = false
          onOpenHome()
        },
        modifier = Modifier.testTag("menu_home_item"),
      )
      DropdownMenuItem(
        text = { Text(stringResource(R.string.menu_profile), fontWeight = FontWeight.Medium) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = BrokerBlue,
          )
        },
        onClick = {
          showMenu = false
          onOpenProfile()
        },
        modifier = Modifier.testTag("menu_profile_item"),
      )
      // Directly below Profile: My Properties
      DropdownMenuItem(
        text = { Text(stringResource(R.string.menu_my_properties), fontWeight = FontWeight.Medium) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.HomeWork,
            contentDescription = null,
            tint = BrokerIndigo,
          )
        },
        onClick = {
          showMenu = false
          onOpenMyProperties()
        },
        modifier = Modifier.testTag("menu_my_properties_item"),
      )
      // Refer & Earn option
      DropdownMenuItem(
        text = { Text(stringResource(R.string.menu_refer_earn), fontWeight = FontWeight.Medium) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.CardGiftcard,
            contentDescription = null,
            tint = BrokerAmber,
          )
        },
        onClick = {
          showMenu = false
          onOpenReferrals()
        },
        modifier = Modifier.testTag("menu_refer_earn_item"),
      )
      if (showPremiumOption) {
        DropdownMenuItem(
          text = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(stringResource(R.string.menu_premium), fontWeight = FontWeight.Medium)
              if (isPremiumActive) {
                Surface(
                  color = BrokerGreen.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(6.dp),
                ) {
                  Text(
                    text = "ACTIVE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrokerGreen,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.WorkspacePremium,
              contentDescription = null,
              tint = BrokerPurple,
            )
          },
          onClick = {
            showMenu = false
            onOpenPremium()
          },
          modifier = Modifier.testTag("menu_premium_item"),
        )
      }
      DropdownMenuItem(
        text = {
          Text(
            stringResource(R.string.menu_rules_regulations),
            fontWeight = FontWeight.Medium,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Description,
            contentDescription = null,
            tint = BrokerTeal,
          )
        },
        onClick = {
          showMenu = false
          onOpenTerms()
        },
        modifier = Modifier.testTag("menu_terms_item"),
      )
      DropdownMenuItem(
        text = {
          Text(
            stringResource(R.string.menu_privacy_policy),
            fontWeight = FontWeight.Medium,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Policy,
            contentDescription = null,
            tint = BrokerBlue,
          )
        },
        onClick = {
          showMenu = false
          openPrivacyPolicy(context)
        },
        modifier = Modifier.testTag("menu_privacy_policy_item"),
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

      DropdownMenuItem(
        text = { Text("Logout", color = BrokerRed) },
        leadingIcon = {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = null,
            tint = BrokerRed,
          )
        },
        onClick = {
          showMenu = false
          onSignOut()
        },
        modifier = Modifier.testTag("menu_logout_item"),
      )

      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

      Text(
        text = "${stringResource(R.string.app_name)} • v${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("menu_app_version"),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
  displayName: String,
  email: String,
  currentRole: UserRole,
  city: String = "",
  state: String = "",
  pinCode: String = "",
  referralCode: String = "",
  referralInstallCount: Long = 0L,
  isPremiumActive: Boolean,
  showPremiumOption: Boolean = PremiumSchedule.isPaymentSystemLive(),
  myListingsCount: Int,
  favoriteCount: Int,
  unlockedCount: Int,
  activeAlertsCount: Int = 0,
  isDeletingAccount: Boolean = false,
  onSelectRole: (UserRole) -> Unit,
  onUpdateLocation: (city: String, state: String, pinCode: String) -> Unit = { _, _, _ -> },
  onBack: () -> Unit,
  onOpenHome: () -> Unit,
  onOpenMyProperties: () -> Unit = {},
  onOpenReferrals: () -> Unit = {},
  onOpenPremium: () -> Unit,
  onOpenAlerts: (() -> Unit)? = null,
  onOpenTerms: () -> Unit,
  onOpenFavorites: () -> Unit,
  onSignOut: () -> Unit,
  onDeleteAccount: () -> Unit = {},
) {
  val context = LocalContext.current
  var showDeleteDialog by remember { mutableStateOf(false) }
  var editPinCode by remember(pinCode) { mutableStateOf(pinCode) }
  var editCity by remember(city) { mutableStateOf(city) }
  var editState by remember(state) { mutableStateOf(state) }

  LaunchedEffect(editPinCode) {
    val cleanPin = editPinCode.trim()
    if (PinCodeLookupService.isValidIndianPinCode(cleanPin) && cleanPin != pinCode) {
      val result = PinCodeLookupService.lookup(context, cleanPin)
      if (result != null) {
        if (result.city.isNotBlank()) editCity = result.city.take(80)
        if (result.state.isNotBlank()) editState = result.state.take(80)
      }
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { if (!isDeletingAccount) showDeleteDialog = false },
      title = { Text("Delete Account?", fontWeight = FontWeight.Bold, color = BrokerRed) },
      text = {
        Text(
          "This permanently deletes your Property Broker profile, your active listings, saved favorites, and local alerts. This action cannot be undone."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDeleteAccount()
          },
          enabled = !isDeletingAccount,
          colors = ButtonDefaults.buttonColors(containerColor = BrokerRed),
          modifier = Modifier.testTag("confirm_delete_account_button"),
        ) {
          Text("Delete Permanently", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showDeleteDialog = false },
          enabled = !isDeletingAccount,
        ) {
          Text("Cancel")
        }
      },
    )
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.menu_profile), fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          AppOverflowMenu(
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            onOpenHome = onOpenHome,
            onOpenProfile = {},
            onOpenMyProperties = onOpenMyProperties,
            onOpenReferrals = onOpenReferrals,
            onOpenPremium = onOpenPremium,
            onOpenTerms = onOpenTerms,
            onSignOut = onSignOut,
            menuButtonTestTag = "profile_overflow_menu",
          )
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = BrokerIndigo,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
          Modifier.widthIn(max = 560.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
      ) {
        // Hero Profile Header Card
        Card(
          shape = RoundedCornerShape(16.dp),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
          modifier = Modifier.fillMaxWidth().testTag("profile_header_card"),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(BrokerIndigo, BrokerBlue)))
                .padding(20.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(64.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                  )
                }
              }
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = displayName,
                  fontSize = 20.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = email.ifBlank { "Verified Google Account" },
                  fontSize = 13.sp,
                  color = Color.White.copy(alpha = 0.88f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Surface(
                  color =
                    if (showPremiumOption && isPremiumActive) BrokerGreen
                    else Color.White.copy(alpha = 0.18f),
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  ) {
                    Icon(
                      imageVector =
                        if (showPremiumOption && isPremiumActive) Icons.Filled.WorkspacePremium
                        else Icons.Filled.VerifiedUser,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text =
                        when {
                          showPremiumOption && isPremiumActive -> "Premium Active"
                          showPremiumOption -> "Standard Member"
                          else -> "Verified Member"
                        },
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color.White,
                    )
                  }
                }
              }
            }
          }
        }

        // Quick Activity Stats
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          ProfileStatCard(
            label = "My Properties",
            value = myListingsCount.toString(),
            icon = Icons.Filled.HomeWork,
            accent = BrokerBlue,
            onClick = onOpenMyProperties,
            modifier = Modifier.weight(1f).testTag("profile_my_properties_stat"),
          )
          ProfileStatCard(
            label = "Favorites",
            value = favoriteCount.toString(),
            icon = Icons.Filled.Favorite,
            accent = BrokerRed,
            onClick = onOpenFavorites,
            modifier = Modifier.weight(1f).testTag("profile_favorites_stat"),
          )
          if (showPremiumOption) {
            ProfileStatCard(
              label = "Unlocked",
              value = unlockedCount.toString(),
              icon = Icons.Filled.LockOpen,
              accent = BrokerGreen,
              onClick = null,
              modifier = Modifier.weight(1f),
            )
          } else {
            ProfileStatCard(
              label = "Alerts",
              value = activeAlertsCount.toString(),
              icon = Icons.Filled.NotificationsActive,
              accent = BrokerTeal,
              onClick = onOpenAlerts,
              modifier = Modifier.weight(1f).testTag("profile_alerts_stat"),
            )
          }
        }

        // Workspace Role Section
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Text(
              text = "Account Role",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Choose how you primarily use Property Broker.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              UserRole.entries.forEach { role ->
                val selected = role == currentRole
                FilterChip(
                  selected = selected,
                  onClick = { onSelectRole(role) },
                  label = { Text(role.label) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerIndigo,
                      selectedLabelColor = Color.White,
                    ),
                )
              }
            }
          }
        }

        // User City & State Location Card
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("profile_location_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Text(
              text = "Your City & State",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Enter your 6-digit Pin Code to auto-fill City & State, or update manually.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
              value = editPinCode,
              onValueChange = { editPinCode = it.filter(Char::isDigit).take(6) },
              label = { Text("Pin Code (Optional)") },
              placeholder = { Text("e.g. 400001") },
              leadingIcon = {
                Icon(Icons.Filled.PinDrop, contentDescription = null, tint = BrokerIndigo)
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("profile_pincode_input"),
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedTextField(
                value = editCity,
                onValueChange = { editCity = it.take(80) },
                label = { Text("City") },
                placeholder = { Text("Mumbai") },
                leadingIcon = {
                  Icon(Icons.Filled.LocationCity, contentDescription = null, tint = BrokerIndigo)
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("profile_city_input"),
              )
              OutlinedTextField(
                value = editState,
                onValueChange = { editState = it.take(80) },
                label = { Text("State") },
                placeholder = { Text("Maharashtra") },
                leadingIcon = {
                  Icon(Icons.Filled.Map, contentDescription = null, tint = BrokerIndigo)
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("profile_state_input"),
              )
            }
            val hasChanges =
              editCity.trim() != city.trim() ||
                editState.trim() != state.trim() ||
                editPinCode.trim() != pinCode.trim()
            Button(
              onClick = { onUpdateLocation(editCity.trim(), editState.trim(), editPinCode.trim()) },
              enabled = hasChanges && (editCity.isNotBlank() || editState.isNotBlank()),
              colors = ButtonDefaults.buttonColors(containerColor = BrokerIndigo),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_save_location_button"),
            ) {
              Text("Save City & State", fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }

        // Quick Links Card
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            ProfileMenuRow(
              icon = Icons.Filled.HomeWork,
              iconTint = BrokerIndigo,
              title = "My Properties",
              subtitle = "$myListingsCount listed — mark Sold, Rented, or edit status",
              onClick = onOpenMyProperties,
              modifier = Modifier.testTag("profile_open_my_properties_row"),
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            ProfileMenuRow(
              icon = Icons.Filled.CardGiftcard,
              iconTint = BrokerAmber,
              title = "Refer & Earn",
              subtitle =
                if (referralCode.isNotBlank())
                  "Code: $referralCode • $referralInstallCount verified installs"
                else "Share your unique code & win up to ₹5,000",
              onClick = onOpenReferrals,
              modifier = Modifier.testTag("profile_open_referrals_row"),
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            if (showPremiumOption) {
              ProfileMenuRow(
                icon = Icons.Filled.WorkspacePremium,
                iconTint = BrokerPurple,
                title = "Premium Pass & Listing Fees",
                subtitle =
                  if (isPremiumActive) "1-Month Buyer Pass (₹999) is active"
                  else "₹999 Buyer Pass (10 contacts + Map) & Owner Fees",
                onClick = onOpenPremium,
                modifier = Modifier.testTag("profile_open_premium_row"),
              )
              HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            if (onOpenAlerts != null) {
              ProfileMenuRow(
                icon = Icons.Filled.NotificationsActive,
                iconTint = BrokerTeal,
                title = "Alerts & Notifications",
                subtitle = "$activeAlertsCount active saved property alerts",
                onClick = onOpenAlerts,
                modifier = Modifier.testTag("profile_open_alerts_row"),
              )
              HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            ProfileMenuRow(
              icon = Icons.Filled.Favorite,
              iconTint = BrokerRed,
              title = "Saved Favorites",
              subtitle = "$favoriteCount saved properties",
              onClick = onOpenFavorites,
              modifier = Modifier.testTag("profile_open_favorites_row"),
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            ProfileMenuRow(
              icon = Icons.Filled.Description,
              iconTint = BrokerTeal,
              title = "Rules & Regulations",
              subtitle = "Platform rules, referrals, data safety & RERA",
              onClick = onOpenTerms,
              modifier = Modifier.testTag("profile_open_terms_row"),
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            ProfileMenuRow(
              icon = Icons.Filled.Policy,
              iconTint = BrokerBlue,
              title = stringResource(R.string.menu_privacy_policy),
              subtitle = stringResource(R.string.privacy_policy_subtitle),
              onClick = { openPrivacyPolicy(context) },
              modifier = Modifier.testTag("profile_open_privacy_policy_row"),
            )
          }
        }

        // Offline Cache & Storage Card
        var cacheStats by remember { mutableStateOf<OfflineCacheStats?>(null) }
        var isClearingCache by remember { mutableStateOf(false) }
        var cacheStatusMessage by remember { mutableStateOf<String?>(null) }
        val cacheScope = rememberCoroutineScope()
        val cacheClearedText = stringResource(R.string.offline_cache_cleared_message)

        LaunchedEffect(Unit) {
          cacheStats = OfflineCacheManager.getCacheStats(context)
        }

        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("profile_offline_cache_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CloudDone,
                  contentDescription = null,
                  tint = BrokerGreen,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = stringResource(R.string.offline_cache_card_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
              }
              Surface(
                color = BrokerGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "ACTIVE",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = BrokerGreen,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
            Text(
              text = stringResource(R.string.offline_cache_card_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val statsSnapshot = cacheStats
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Text(
                  text =
                    if (statsSnapshot != null) {
                      "Media Cache: ${statsSnapshot.formattedTotalSize()}"
                    } else {
                      "Calculating offline storage…"
                    },
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = BrokerIndigo,
                )
                if (statsSnapshot != null) {
                  Text(
                    text =
                      "${statsSnapshot.cachedVideoCount} cached videos • ${statsSnapshot.cachedPinCodeCount} cached PIN codes • 100 MB listing & chat cache",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            if (!cacheStatusMessage.isNullOrBlank()) {
              Text(
                text = cacheStatusMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = BrokerGreen,
                fontWeight = FontWeight.SemiBold,
              )
            }
            OutlinedButton(
              onClick = {
                if (isClearingCache) return@OutlinedButton
                cacheScope.launch {
                  isClearingCache = true
                  cacheStats = OfflineCacheManager.clearMediaCache(context)
                  cacheStatusMessage = cacheClearedText
                  isClearingCache = false
                }
              },
              enabled = !isClearingCache,
              shape = RoundedCornerShape(10.dp),
              modifier =
                Modifier.fillMaxWidth().height(48.dp).testTag("profile_clear_cache_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                tint = BrokerIndigo,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text =
                  if (isClearingCache) "Clearing Cache…"
                  else stringResource(R.string.offline_cache_clear_button),
                color = BrokerIndigo,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        // Sign Out & Account Deletion Actions (Play Store Data Safety Compliance)
        OutlinedButton(
          onClick = onSignOut,
          enabled = !isDeletingAccount,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("profile_sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = null,
            tint = BrokerRed,
          )
          Spacer(Modifier.width(8.dp))
          Text("Sign Out", color = BrokerRed, fontWeight = FontWeight.Bold)
        }

        TextButton(
          onClick = { showDeleteDialog = true },
          enabled = !isDeletingAccount,
          modifier = Modifier.fillMaxWidth().testTag("profile_delete_account_button"),
        ) {
          if (isDeletingAccount) {
            CircularProgressIndicator(
              color = BrokerRed,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Deleting Account...", color = BrokerRed, fontWeight = FontWeight.SemiBold)
          } else {
            Icon(
              imageVector = Icons.Filled.DeleteForever,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "Delete Account & Data",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.Medium,
            )
          }
        }

        Spacer(Modifier.height(4.dp))

        Text(
          text = stringResource(R.string.app_version_format, BuildConfig.VERSION_NAME),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().testTag("profile_app_version"),
        )

        Text(
          text = stringResource(R.string.copyright_notice),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().testTag("profile_copyright_notice"),
        )

        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun ProfileStatCard(
  label: String,
  value: String,
  icon: ImageVector,
  accent: Color,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = value,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = label,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ProfileMenuRow(
  icon: ImageVector,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
  ) {
    Surface(
      color = iconTint.copy(alpha = 0.12f),
      shape = CircleShape,
      modifier = Modifier.size(40.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumScreen(
  membership: PremiumMembership?,
  isSubmitting: Boolean,
  onBuyBuyerPass999: (referenceCode: String) -> Unit,
  onBuyExtraContacts499: (referenceCode: String) -> Unit,
  onBuyListingCredit: (ListingType, String) -> Unit,
  onBack: () -> Unit,
  onOpenHome: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenMyProperties: () -> Unit = {},
  onOpenReferrals: () -> Unit = {},
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
) {
  val isPremiumActive = membership?.isBuyerPassActive() == true
  val quotaLimit = membership?.effectiveQuotaLimit() ?: 10L
  val contactsUsed = membership?.contactsUsed ?: 0L
  val remainingContacts = membership?.remainingContacts() ?: 0L
  val saleCredits = membership?.saleListingCredits ?: 0L
  val rentCredits = membership?.rentListingCredits ?: 0L
  var activePaymentPurpose by remember { mutableStateOf<PaymentPurpose?>(null) }

  val expiryFormatted =
    remember(membership?.expiresAtMillis) {
      val exp = membership?.expiresAtMillis ?: 0L
      if (exp > 0L) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(exp))
      } else {
        ""
      }
    }

  activePaymentPurpose?.let { purpose ->
    UpiPaymentDialog(
      purpose = purpose,
      isSubmitting = isSubmitting,
      onDismiss = { activePaymentPurpose = null },
      onConfirmPayment = { ref ->
        val selected = activePaymentPurpose
        activePaymentPurpose = null
        when (selected) {
          PaymentPurpose.BUYER_PASS_999 -> onBuyBuyerPass999(ref)
          PaymentPurpose.EXTRA_CONTACTS_499 -> onBuyExtraContacts499(ref)
          PaymentPurpose.SALE_LISTING_999 -> onBuyListingCredit(ListingType.SALE, ref)
          PaymentPurpose.RENT_LISTING_499 -> onBuyListingCredit(ListingType.RENT, ref)
          null -> Unit
        }
      },
    )
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text("Premium Pass & Fees", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          AppOverflowMenu(
            isPremiumActive = isPremiumActive,
            onOpenHome = onOpenHome,
            onOpenProfile = onOpenProfile,
            onOpenMyProperties = onOpenMyProperties,
            onOpenReferrals = onOpenReferrals,
            onOpenPremium = {},
            onOpenTerms = onOpenTerms,
            onSignOut = onSignOut,
            menuButtonTestTag = "premium_overflow_menu",
          )
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = BrokerIndigo,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
          Modifier.widthIn(max = 560.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
      ) {
        // Payment Schedule Notice Banner
        Surface(
          color = BrokerAmber.copy(alpha = 0.14f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, BrokerAmber.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("premium_schedule_banner"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Info,
              contentDescription = null,
              tint = BrokerAmber,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = PremiumSchedule.scheduleSummaryText(),
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              lineHeight = 18.sp,
            )
          }
        }

        // Hero 1-Month Buyer & Renter Pass (₹999)
        Card(
          shape = RoundedCornerShape(18.dp),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
          modifier = Modifier.fillMaxWidth().testTag("premium_hero_card"),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(BrokerIndigo, BrokerDeepPurple, BrokerPurple)))
                .padding(22.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Surface(
                  color = Color.White.copy(alpha = 0.2f),
                  shape = CircleShape,
                  modifier = Modifier.size(48.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.WorkspacePremium,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(28.dp),
                    )
                  }
                }
                Surface(
                  color = if (isPremiumActive) BrokerGreen else Color.White.copy(alpha = 0.2f),
                  shape = RoundedCornerShape(20.dp),
                ) {
                  Text(
                    text = if (isPremiumActive) "PASS ACTIVE" else "1-MONTH BUYER PASS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                  )
                }
              }

              Text(
                text = "1-Month Buyer & Renter Pass",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
              )

              Row(verticalAlignment = Alignment.Bottom) {
                Text(
                  text = "₹999",
                  fontSize = 32.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color.White,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "/ 1 month • Map + 10 Owner Contacts",
                  fontSize = 13.5.sp,
                  color = Color.White.copy(alpha = 0.9f),
                  modifier = Modifier.padding(bottom = 5.dp),
                )
              }

              if (isPremiumActive && membership != null) {
                val progress = (contactsUsed.toFloat() / quotaLimit.toFloat()).coerceIn(0f, 1f)
                Surface(
                  color = Color.White.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth().testTag("premium_active_details"),
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = "Monthly Contacts Used",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                      )
                      Text(
                        text = "$contactsUsed / $quotaLimit ($remainingContacts left)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                      )
                    }
                    LinearProgressIndicator(
                      progress = { progress },
                      color = Color(0xFF69F0AE),
                      trackColor = Color.White.copy(alpha = 0.25f),
                      modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                    )
                    if (expiryFormatted.isNotBlank()) {
                      Text(
                        text = "Valid until: $expiryFormatted",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.9f),
                      )
                    }
                  }
                }
              }

              Button(
                onClick = { activePaymentPurpose = PaymentPurpose.BUYER_PASS_999 },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = BrokerIndigo),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("premium_activate_button"),
              ) {
                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  text =
                    if (isPremiumActive) "Renew 1-Month Buyer Pass (₹999 UPI)"
                    else "Buy 1-Month Buyer Pass (₹999 UPI)",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }

        // Extra 10 Contacts Top-Up Card (₹499)
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("premium_extra_contacts_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(18.dp),
          ) {
            Text(
              text = "Need More Than 10 Owner Contacts?",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BrokerIndigo,
            )
            Text(
              text =
                "Within your active 1-month pass, you can view up to 10 owner contacts. To unlock more owner contacts in the same month, pay ₹499 via UPI for +10 extra contacts.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = { activePaymentPurpose = PaymentPurpose.EXTRA_CONTACTS_499 },
              enabled = isPremiumActive && !isSubmitting,
              colors = ButtonDefaults.buttonColors(containerColor = BrokerBlue),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("premium_topup_499_button"),
            ) {
              Text(
                text =
                  if (isPremiumActive) "Pay ₹499 for +10 Extra Contacts"
                  else "Requires Active ₹999 Buyer Pass First",
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        // Owner Compulsory Listing Fee Cards (₹999 Sale / ₹499 Rent & Heavy Deposit)
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("owner_listing_fees_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(18.dp),
          ) {
            Text(
              text = "Owner Property Listing Fees (Compulsory)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = BrokerIndigo,
            )
            Text(
              text = "Official UPI: ${UpiPaymentHelper.MERCHANT_NAME} (${UpiPaymentHelper.UPI_ID})",
              style = MaterialTheme.typography.labelMedium,
              color = BrokerGreen,
              fontWeight = FontWeight.SemiBold,
            )

            Surface(
              color = BrokerBlue.copy(alpha = 0.08f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Sell Property Listing — ₹999",
                    fontWeight = FontWeight.Bold,
                    color = BrokerIndigo,
                    fontSize = 14.5.sp,
                  )
                  Text(
                    text = "Available Sale credits: $saleCredits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Button(
                  onClick = { activePaymentPurpose = PaymentPurpose.SALE_LISTING_999 },
                  enabled = !isSubmitting,
                  colors = ButtonDefaults.buttonColors(containerColor = BrokerIndigo),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.height(48.dp).testTag("buy_sale_credit_999_button"),
                ) {
                  Text("Pay ₹999", fontWeight = FontWeight.Bold)
                }
              }
            }

            Surface(
              color = BrokerPurple.copy(alpha = 0.08f),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Rent / Heavy Deposit Listing — ₹499",
                    fontWeight = FontWeight.Bold,
                    color = BrokerPurple,
                    fontSize = 14.5.sp,
                  )
                  Text(
                    text = "Available Rent / Deposit credits: $rentCredits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Button(
                  onClick = { activePaymentPurpose = PaymentPurpose.RENT_LISTING_499 },
                  enabled = !isSubmitting,
                  colors = ButtonDefaults.buttonColors(containerColor = BrokerPurple),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.height(48.dp).testTag("buy_rent_credit_499_button"),
                ) {
                  Text("Pay ₹499", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        // Included Benefits
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(18.dp),
          ) {
            Text(
              text = "What Your ₹999 1-Month Pass Includes",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            PremiumBenefitRow(
              icon = Icons.Filled.Map,
              title = "Exact Map Showing Unlocked",
              description = "View property map pins and open turn-by-turn directions for Sale, Rent, and Heavy Deposit listings.",
            )
            PremiumBenefitRow(
              icon = Icons.Filled.LockOpen,
              title = "10 Verified Owner Contacts / Month",
              description = "Unlock direct Call & WhatsApp access for up to 10 owners in 30 days. Need more? Add +10 anytime for ₹499.",
            )
            PremiumBenefitRow(
              icon = Icons.Filled.VerifiedUser,
              title = "Zero-Trust PII Vault Protection",
              description = "Owner phone numbers stay hidden from unverified visitors and unlock securely inside your account.",
            )
          }
        }

        // Link to Rules & Regulations
        OutlinedButton(
          onClick = onOpenTerms,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("premium_view_terms_button"),
        ) {
          Icon(Icons.Filled.Description, contentDescription = null, tint = BrokerTeal)
          Spacer(Modifier.width(8.dp))
          Text("Read Payment Rules & Regulations", color = BrokerIndigo, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun PremiumBenefitRow(
  icon: ImageVector,
  title: String,
  description: String,
) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      color = BrokerPurple.copy(alpha = 0.12f),
      shape = CircleShape,
      modifier = Modifier.size(36.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = BrokerPurple,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Column(
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private data class TermsClause(
  val number: String,
  val heading: String,
  val body: String,
)

private val propertyBrokerTerms =
  listOf(
    TermsClause(
      number = "1",
      heading = "Acceptance of Rules & Regulations",
      body =
        "By registering on or using Property Broker to list, search, map, favorite, refer friends, or inquire about Sale, Buy, Rent, or Heavy Deposit properties, you agree to strictly follow these Rules, Regulations & Terms and all applicable real-estate laws.",
    ),
    TermsClause(
      number = "2",
      heading = "3-Phase Pricing & Verified UPI Payments",
      body =
        "Property Broker follows a transparent server-verified 3-phase schedule (Live Testing → Free Hold through 31 Jan 2027 → Permanent Activation on 1 Feb 2027 UTC). During active payment phases, posting requires a verified UPI payment on Save Property (₹999 for Sale, ₹499 for Rent/Heavy Deposit), and buyer contact/map access requires the ₹999 30-day Buyer Pass (10 owner contacts) with optional ₹499 top-up (+10 contacts). All payments are verified automatically from the NPCI bank callback.",
    ),
    TermsClause(
      number = "3",
      heading = "AI Smart Paste & Listing Accuracy",
      body =
        "Owners and brokers may use the built-in AI Smart Paste tool to copy property details from WhatsApp or other sources and auto-fill listing fields. You remain responsible for reviewing all AI-sorted values (price, area, address, Pin Code, City, State, and contact number) and ensuring media (0–2 photos and optional walkthrough video up to 8 MB total) is genuine before saving.",
    ),
    TermsClause(
      number = "4",
      heading = "Sold, Rented & Closed Status Updates",
      body =
        "Once a property is sold, rented out, or leased on heavy deposit, the owner must promptly update its status to Sold, Rented, Heavy Deposit Done, or Closed from My Properties so buyers and renters always see accurate availability.",
    ),
    TermsClause(
      number = "5",
      heading = "App Referral Program & Fair-Use Tracking",
      body =
        "Every registered user receives a unique referral code. New users may enter a friend's referral code once at installation/Sign Up (self-referrals are blocked). Valid app installs per referral code are verified and tracked by the Admin for promotional reward slabs (starting ₹1 per valid referral up to ₹5,000 mega reward at 500 referrals, subject to Admin verification).",
    ),
    TermsClause(
      number = "6",
      heading = "RERA & Platform Disclaimer",
      body =
        "Property Broker operates solely as an online intermediary and technology listing platform connecting property owners, real estate agents, and prospective buyers/tenants. We do not act as a real estate broker, developer, or agent, nor do we verify, endorse, or guarantee the accuracy, legality, or RERA registration status of any property listed on this platform. Prospective buyers and tenants are strongly advised to independently verify all property titles, approvals, and RERA registration details directly on the official state RERA portal (such as maharera.maharashtra.gov.in) before making any financial commitment or transaction.",
    ),
    TermsClause(
      number = "7",
      heading = "Account Security, PII Vault & Data Control",
      body =
        "Accounts use verified Google Sign-In and Zero-Trust Firestore rules. Owner phone numbers may only be used for genuine property inquiries—spamming, scraping, or reselling owner contacts will result in permanent account suspension.",
    ),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsScreen(
  isPremiumActive: Boolean,
  showPremiumOption: Boolean = PremiumSchedule.isPaymentSystemLive(),
  requireAcceptance: Boolean = false,
  onAcceptTerms: () -> Unit = {},
  onBack: () -> Unit,
  onOpenHome: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenMyProperties: () -> Unit = {},
  onOpenReferrals: () -> Unit = {},
  onOpenPremium: () -> Unit,
  onSignOut: () -> Unit,
) {
  var acceptedChecked by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = {
          Text(
            stringResource(
              if (requireAcceptance) R.string.terms_gate_title else R.string.menu_rules_regulations
            ),
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          if (!requireAcceptance) {
            IconButton(onClick = onBack) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          }
        },
        actions = {
          if (requireAcceptance) {
            TextButton(
              onClick = onSignOut,
              modifier = Modifier.testTag("terms_topbar_signout"),
            ) {
              Text(
                text = stringResource(R.string.logout),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
              )
            }
          } else {
            AppOverflowMenu(
              isPremiumActive = isPremiumActive,
              showPremiumOption = showPremiumOption,
              onOpenHome = onOpenHome,
              onOpenProfile = onOpenProfile,
              onOpenMyProperties = onOpenMyProperties,
              onOpenReferrals = onOpenReferrals,
              onOpenPremium = onOpenPremium,
              onOpenTerms = {},
              onSignOut = onSignOut,
              menuButtonTestTag = "terms_overflow_menu",
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = BrokerIndigo,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
            actionIconContentColor = Color.White,
          ),
      )
    },
    bottomBar = {
      if (requireAcceptance) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 10.dp,
          tonalElevation = 3.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier =
              Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { acceptedChecked = !acceptedChecked }
                  .padding(vertical = 4.dp)
                  .testTag("terms_accept_checkbox_row"),
            ) {
              Checkbox(
                checked = acceptedChecked,
                onCheckedChange = { acceptedChecked = it },
                colors =
                  CheckboxDefaults.colors(
                    checkedColor = BrokerGreen,
                    uncheckedColor = BrokerIndigo,
                  ),
                modifier = Modifier.testTag("terms_accept_checkbox"),
              )
              Text(
                text = stringResource(R.string.terms_accept_checkbox),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                modifier =
                  Modifier.weight(1f)
                    .height(50.dp)
                    .testTag("terms_decline_signout_button"),
              ) {
                Text(
                  text = stringResource(R.string.terms_decline_signout),
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Button(
                onClick = onAcceptTerms,
                enabled = acceptedChecked,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = BrokerGreen,
                    contentColor = Color.White,
                  ),
                shape = RoundedCornerShape(12.dp),
                modifier =
                  Modifier.weight(1.25f)
                    .height(50.dp)
                    .testTag("terms_accept_continue_button"),
              ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.terms_accept_continue),
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier =
          Modifier.widthIn(max = 560.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
      ) {
        // Legal Header Banner
        Card(
          shape = RoundedCornerShape(16.dp),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          modifier = Modifier.fillMaxWidth().testTag("terms_header_card"),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(BrokerIndigo, BrokerTeal)))
                .padding(18.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.Gavel,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Property Broker Terms",
                  fontSize = 19.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
                Text(
                  text = "Marketplace Policies, PII Vault & User Guidelines",
                  fontSize = 12.sp,
                  color = Color.White.copy(alpha = 0.88f),
                )
              }
            }
          }
        }

        // Prominent RERA & Platform Disclaimer Card
        val termsContext = LocalContext.current
        Surface(
          color = BrokerAmber.copy(alpha = 0.12f),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, BrokerAmber.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("terms_rera_disclaimer_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = BrokerAmber,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.rera_disclaimer_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = stringResource(R.string.rera_disclaimer_body),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              lineHeight = 19.sp,
            )
            TextButton(
              onClick = {
                runCatching {
                  termsContext.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://maharera.maharashtra.gov.in"))
                  )
                }
              },
              modifier = Modifier.testTag("terms_maharera_link"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = BrokerIndigo,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.rera_portal_link_label),
                color = BrokerIndigo,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
            }
          }
        }

        // Official Privacy Policy Card
        Surface(
          color = BrokerBlue.copy(alpha = 0.08f),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, BrokerBlue.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("terms_privacy_policy_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Policy,
                contentDescription = null,
                tint = BrokerBlue,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.privacy_policy_card_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = stringResource(R.string.privacy_policy_card_body),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              lineHeight = 19.sp,
            )
            TextButton(
              onClick = { openPrivacyPolicy(termsContext) },
              modifier = Modifier.testTag("terms_privacy_policy_link"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = BrokerBlue,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.privacy_policy_open_label),
                color = BrokerBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
            }
          }
        }

        val visibleTerms = remember { propertyBrokerTerms }

        visibleTerms.forEach { clause ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  color = BrokerIndigo.copy(alpha = 0.12f),
                  shape = CircleShape,
                  modifier = Modifier.size(26.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = clause.number,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrokerIndigo,
                    )
                  }
                }
                Text(
                  text = clause.heading,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text = clause.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp,
              )
            }
          }
        }

        Surface(
          color = BrokerGreen.copy(alpha = 0.1f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = BrokerGreen,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Continued use of Property Broker confirms acceptance of these terms.",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        if (!requireAcceptance) {
          Button(
            onClick = onOpenHome,
            colors = ButtonDefaults.buttonColors(containerColor = BrokerIndigo),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("terms_back_home_button"),
          ) {
            Icon(Icons.Filled.Home, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Back to Home", fontWeight = FontWeight.Bold)
          }
        }

        Spacer(Modifier.height(4.dp))

        Text(
          text = stringResource(R.string.app_version_format, BuildConfig.VERSION_NAME),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().testTag("terms_app_version"),
        )

        Text(
          text = stringResource(R.string.copyright_notice),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().testTag("terms_copyright_notice"),
        )

        Spacer(Modifier.height(16.dp))
      }
    }
  }
}
