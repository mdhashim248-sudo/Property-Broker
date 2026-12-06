package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PremiumSchedule
import com.example.data.UiState
import com.example.data.model.ListingStatus
import com.example.data.model.ListingType
import com.example.data.model.PropertyFormatters
import com.example.data.model.PropertyListing
import com.example.ui.components.PropertyPhotoImage
import com.example.ui.theme.BrokerAmber
import com.example.ui.theme.BrokerBlue
import com.example.ui.theme.BrokerDeepPurple
import com.example.ui.theme.BrokerGreen
import com.example.ui.theme.BrokerIndigo
import com.example.ui.theme.BrokerPurple
import com.example.ui.theme.BrokerRed
import com.example.ui.theme.BrokerTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPropertiesScreen(
  myPropertiesState: UiState<List<PropertyListing>>,
  isPremiumActive: Boolean,
  showPremiumOption: Boolean = PremiumSchedule.isPaymentSystemLive(),
  onBack: () -> Unit,
  onOpenPropertyDetail: (String) -> Unit,
  onUpdateStatus: (String, ListingStatus) -> Unit,
  onDeleteProperty: (String) -> Unit,
  onAddProperty: (ListingType) -> Unit,
  onOpenHome: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenReferrals: () -> Unit,
  onOpenPremium: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
) {
  var selectedStatusFilter by remember { mutableStateOf<ListingStatus?>(null) }
  var statusTargetProperty by remember { mutableStateOf<PropertyListing?>(null) }
  var deleteTargetProperty by remember { mutableStateOf<PropertyListing?>(null) }

  statusTargetProperty?.let { target ->
    PropertyStatusPickerDialog(
      property = target,
      onDismiss = { statusTargetProperty = null },
      onSelectStatus = { newStatus ->
        statusTargetProperty = null
        onUpdateStatus(target.id, newStatus)
      },
    )
  }

  deleteTargetProperty?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTargetProperty = null },
      title = { Text("Delete Property?", fontWeight = FontWeight.Bold, color = BrokerRed) },
      text = {
        Text("Remove \"${target.title}\" permanently? Buyers will no longer see this listing.")
      },
      confirmButton = {
        Button(
          onClick = {
            deleteTargetProperty = null
            onDeleteProperty(target.id)
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrokerRed),
          modifier = Modifier.testTag("confirm_delete_my_property_button"),
        ) {
          Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTargetProperty = null }) { Text("Cancel") }
      },
    )
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = {
          Text(stringResource(R.string.menu_my_properties), fontWeight = FontWeight.Bold)
        },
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
            onOpenProfile = onOpenProfile,
            onOpenMyProperties = {},
            onOpenReferrals = onOpenReferrals,
            onOpenPremium = onOpenPremium,
            onOpenTerms = onOpenTerms,
            onSignOut = onSignOut,
            menuButtonTestTag = "my_properties_overflow_menu",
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
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
        // Quick Add Bar
        Surface(
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Button(
                onClick = { onAddProperty(ListingType.SALE) },
                colors = ButtonDefaults.buttonColors(containerColor = BrokerBlue),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("my_props_add_sale_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                  text = if (showPremiumOption) "Sale (₹999)" else "Add Sale",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                )
              }
              Button(
                onClick = { onAddProperty(ListingType.RENT) },
                colors = ButtonDefaults.buttonColors(containerColor = BrokerPurple),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("my_props_add_rent_button"),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                  text = if (showPremiumOption) "Rent (₹499)" else "Add Rent",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                )
              }
            }

            // Status Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              item {
                FilterChip(
                  selected = selectedStatusFilter == null,
                  onClick = { selectedStatusFilter = null },
                  label = { Text("All") },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerIndigo,
                      selectedLabelColor = Color.White,
                    ),
                )
              }
              items(ListingStatus.entries) { status ->
                FilterChip(
                  selected = selectedStatusFilter == status,
                  onClick = {
                    selectedStatusFilter = if (selectedStatusFilter == status) null else status
                  },
                  label = { Text(status.label) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = statusAccentColor(status),
                      selectedLabelColor = Color.White,
                    ),
                  modifier = Modifier.testTag("my_props_filter_${status.name.lowercase()}"),
                )
              }
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when (myPropertiesState) {
            is UiState.Loading -> {
              CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
              Text(
                text = myPropertiesState.message,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
              )
            }
            is UiState.Success -> {
              val allOwn = myPropertiesState.data
              val filtered =
                if (selectedStatusFilter == null) allOwn
                else allOwn.filter { it.status == selectedStatusFilter?.name }

              if (filtered.isEmpty()) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                  modifier = Modifier.align(Alignment.Center).padding(28.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.HomeWork,
                    contentDescription = null,
                    tint = BrokerIndigo.copy(alpha = 0.45f),
                    modifier = Modifier.size(54.dp),
                  )
                  Spacer(Modifier.height(10.dp))
                  Text(
                    text =
                      if (allOwn.isEmpty())
                        "You haven't posted any properties yet.\nTap Sale or Rent above to list your property."
                      else "No listings match the selected status filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                }
              } else {
                LazyColumn(
                  contentPadding = PaddingValues(14.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.fillMaxSize(),
                ) {
                  items(filtered, key = { it.id }) { prop ->
                    MyPropertyCard(
                      property = prop,
                      onOpen = { onOpenPropertyDetail(prop.id) },
                      onMarkStatus = { statusTargetProperty = prop },
                      onDelete = { deleteTargetProperty = prop },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MyPropertyCard(
  property: PropertyListing,
  onOpen: () -> Unit,
  onMarkStatus: () -> Unit,
  onDelete: () -> Unit,
) {
  val status = ListingStatus.fromRaw(property.status)
  val statusColor = statusAccentColor(status)

  Card(
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onOpen)
        .testTag("my_property_card_${property.id}"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().padding(14.dp),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (property.photoKeys.isNotEmpty()) {
          PropertyPhotoImage(
            photoKey = property.photoKeys.firstOrNull(),
            contentDescription = property.title,
            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(10.dp)),
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              color = statusColor.copy(alpha = 0.14f),
              shape = RoundedCornerShape(6.dp),
              border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
            ) {
              Text(
                text = status.label.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
            Surface(
              color = BrokerDeepPurple.copy(alpha = 0.10f),
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = ListingType.fromRaw(property.listingType).label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrokerDeepPurple,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }

          Text(
            text = property.title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = BrokerIndigo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = PropertyFormatters.formatInrPrice(property.price, property.listingType),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = BrokerGreen,
          )
          Text(
            text = PropertyFormatters.formatFullLocation(property),
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onMarkStatus,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, BrokerIndigo.copy(alpha = 0.45f)),
          modifier =
            Modifier.weight(1f).height(48.dp).testTag("mark_status_button_${property.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.EditNote,
            contentDescription = null,
            tint = BrokerIndigo,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "Mark Sold / Rented",
            color = BrokerIndigo,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
          )
        }
        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp).testTag("delete_my_property_${property.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Delete property",
            tint = BrokerRed,
          )
        }
      }
    }
  }
}

@Composable
fun PropertyStatusPickerDialog(
  property: PropertyListing,
  onDismiss: () -> Unit,
  onSelectStatus: (ListingStatus) -> Unit,
) {
  val currentStatus = ListingStatus.fromRaw(property.status)
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.mark_status_title),
        fontWeight = FontWeight.Bold,
        color = BrokerIndigo,
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Update status for \"${property.title}\". Marking a property as Sold, Rented, Heavy Deposit Done, or Closed hides it from public search.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ListingStatus.entries.forEach { option ->
          val isSelected = option == currentStatus
          val color = statusAccentColor(option)
          Surface(
            onClick = { onSelectStatus(option) },
            color = if (isSelected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) color else Color.Transparent),
            modifier = Modifier.fillMaxWidth().testTag("status_option_${option.name.lowercase()}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
              Column {
                Text(
                  text = option.label,
                  fontWeight = FontWeight.Bold,
                  color = color,
                  fontSize = 14.sp,
                )
                Text(
                  text =
                    when (option) {
                      ListingStatus.ACTIVE -> "Visible to all buyers & renters"
                      ListingStatus.SOLD -> "Property has been sold"
                      ListingStatus.RENTED -> "Property has been rented out"
                      ListingStatus.LEASED -> "Heavy deposit deal completed"
                      ListingStatus.CLOSED -> "Temporarily unlisted / closed"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isSelected) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "Selected",
                  tint = color,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

fun statusAccentColor(status: ListingStatus): Color =
  when (status) {
    ListingStatus.ACTIVE -> BrokerGreen
    ListingStatus.SOLD -> BrokerRed
    ListingStatus.RENTED -> BrokerBlue
    ListingStatus.LEASED -> BrokerPurple
    ListingStatus.CLOSED -> BrokerAmber
  }
