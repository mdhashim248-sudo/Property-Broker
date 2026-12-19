package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SquareFoot
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.LocationResolver
import com.example.data.PaymentPurpose
import com.example.data.PlayableVideo
import com.example.data.PropertyMediaEncoder
import com.example.data.UiState
import com.example.data.model.ListingStatus
import com.example.data.model.ListingType
import com.example.data.model.PremiumMembership
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyContact
import com.example.data.model.PropertyFormatters
import com.example.data.model.PropertyListing
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import com.example.ui.components.FullScreenPhotoGalleryDialog
import com.example.ui.components.PropertyPhotoImage
import com.example.ui.components.UpiPaymentDialog
import com.example.ui.components.WalkthroughVideoPlayerDialog
import com.example.ui.theme.BrokerAmber
import com.example.ui.theme.BrokerBlue
import com.example.ui.theme.BrokerDeepPurple
import com.example.ui.theme.BrokerGreen
import com.example.ui.theme.BrokerIndigo
import com.example.ui.theme.BrokerPurple
import com.example.ui.theme.BrokerRed
import com.example.ui.theme.BrokerTeal
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.viewmodel.PropertyDetailViewModel

@Composable
fun PropertyDetailScreen(
  viewModel: PropertyDetailViewModel,
  currentUserId: String,
  currentUserName: String,
  isFavorite: Boolean,
  onToggleFavorite: () -> Unit,
  onDeleteProperty: (String) -> Unit,
  onOpenChat: (String) -> Unit,
  onBack: () -> Unit,
) {
  val propertyState by viewModel.propertyState.collectAsStateWithLifecycle()
  val membership by viewModel.membership.collectAsStateWithLifecycle()
  val hasMapAccess by viewModel.hasMapAccess.collectAsStateWithLifecycle()
  val hasContactAccess by viewModel.hasContactAccess.collectAsStateWithLifecycle()
  val protectedContact by viewModel.protectedContact.collectAsStateWithLifecycle()
  val contactLoading by viewModel.contactLoading.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
  val pendingExternalVideo by viewModel.pendingExternalVideo.collectAsStateWithLifecycle()
  val inAppFallbackVideo by viewModel.inAppFallbackVideo.collectAsStateWithLifecycle()
  val videoLoading by viewModel.videoLoading.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val choosePlayerTitle = stringResource(R.string.choose_video_player)

  LaunchedEffect(pendingExternalVideo) {
    val video = pendingExternalVideo ?: return@LaunchedEffect
    viewModel.consumePendingExternalVideo()
    val launched =
      PropertyMediaEncoder.openVideoInExternalPlayer(
        context = context,
        videoUri = video.uri,
        mimeType = video.mimeType,
        title = video.title,
        chooserTitle = choosePlayerTitle,
      )
    if (!launched) {
      viewModel.showInAppFallbackVideo(video)
    }
  }

  PropertyDetailContent(
    propertyState = propertyState,
    membership = membership,
    hasMapAccess = hasMapAccess,
    hasContactAccess = hasContactAccess,
    protectedContact = protectedContact,
    contactLoading = contactLoading,
    statusMessage = statusMessage,
    inAppFallbackVideo = inAppFallbackVideo,
    videoLoading = videoLoading,
    currentUserId = currentUserId,
    isFavorite = isFavorite,
    onToggleFavorite = onToggleFavorite,
    onClearStatusMessage = viewModel::clearStatusMessage,
    onRevealContactWithPass = viewModel::revealContactWithBuyerPass,
    onBuyBuyerPass999 = viewModel::purchaseBuyerPass999,
    onBuyExtraContacts499 = viewModel::purchaseExtraContacts499,
    onUpdateListingStatus = viewModel::updateListingStatus,
    onWatchVideo = { property -> viewModel.loadWalkthroughVideo(context, property) },
    onOpenFallbackVideoExternally = { video ->
      val launched =
        PropertyMediaEncoder.openVideoInExternalPlayer(
          context = context,
          videoUri = video.uri,
          mimeType = video.mimeType,
          title = video.title,
          chooserTitle = choosePlayerTitle,
        )
      if (launched) {
        viewModel.dismissVideoPlayer()
      }
    },
    onDismissVideo = viewModel::dismissVideoPlayer,
    onStartChat = { property ->
      viewModel.openChatWithOwner(
        property = property,
        buyerName = currentUserName,
        onChatReady = onOpenChat,
      )
    },
    onDeleteProperty = onDeleteProperty,
    onBack = onBack,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PropertyDetailContent(
  propertyState: UiState<PropertyListing?>,
  membership: PremiumMembership? = null,
  hasMapAccess: Boolean = false,
  hasContactAccess: Boolean,
  protectedContact: PropertyContact?,
  contactLoading: Boolean,
  statusMessage: String?,
  inAppFallbackVideo: PlayableVideo? = null,
  videoLoading: Boolean = false,
  currentUserId: String,
  isFavorite: Boolean,
  onToggleFavorite: () -> Unit,
  onClearStatusMessage: () -> Unit,
  onRevealContactWithPass: () -> Unit = {},
  onBuyBuyerPass999: (String) -> Unit = {},
  onBuyExtraContacts499: (String) -> Unit = {},
  onUpdateListingStatus: (ListingStatus) -> Unit = {},
  onWatchVideo: (PropertyListing) -> Unit = {},
  onOpenFallbackVideoExternally: (PlayableVideo) -> Unit = {},
  onDismissVideo: () -> Unit = {},
  onStartChat: (PropertyListing) -> Unit,
  onDeleteProperty: (String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  var pendingPaymentPurpose by remember { mutableStateOf<PaymentPurpose?>(null) }
  var showStatusDialog by remember { mutableStateOf(false) }
  var viewerPhotoIndex by remember { mutableStateOf<Int?>(null) }

  LaunchedEffect(statusMessage) {
    statusMessage?.let {
      snackbarHostState.showSnackbar(it)
      onClearStatusMessage()
    }
  }

  pendingPaymentPurpose?.let { purpose ->
    UpiPaymentDialog(
      purpose = purpose,
      isSubmitting = contactLoading,
      onDismiss = { pendingPaymentPurpose = null },
      onConfirmPayment = { ref ->
        val selected = pendingPaymentPurpose
        pendingPaymentPurpose = null
        if (selected == PaymentPurpose.EXTRA_CONTACTS_499) {
          onBuyExtraContacts499(ref)
        } else {
          onBuyBuyerPass999(ref)
        }
      },
    )
  }

  val loadedProperty = (propertyState as? UiState.Success)?.data
  if (showStatusDialog && loadedProperty != null) {
    PropertyStatusPickerDialog(
      property = loadedProperty,
      onDismiss = { showStatusDialog = false },
      onSelectStatus = { newStatus ->
        showStatusDialog = false
        onUpdateListingStatus(newStatus)
      },
    )
  }
  val isOwner = loadedProperty?.ownerId == currentUserId
  val shareChooserTitle = stringResource(R.string.share_listing_chooser_title)
  val shareListing: (PropertyListing) -> Unit = { prop ->
    val shareBody = buildPropertyShareText(prop)
    val sendIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${prop.title} — ${PropertyFormatters.formatInrPrice(prop.price, prop.listingType)}")
        putExtra(Intent.EXTRA_TEXT, shareBody)
      }
    runCatching {
      context.startActivity(Intent.createChooser(sendIntent, shareChooserTitle))
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        title = { Text("Property Details", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          if (loadedProperty != null) {
            IconButton(
              onClick = { shareListing(loadedProperty) },
              modifier = Modifier.testTag("detail_share_icon_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(R.string.share_listing),
              )
            }
          }
          IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("detail_favorite_heart"),
          ) {
            Icon(
              imageVector =
                if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription =
                if (isFavorite) "Remove from Favorites" else "Save to Favorites",
              tint = if (isFavorite) Color(0xFFFF8A80) else Color.White,
            )
          }
          if (isOwner) {
            val ownerPropId = loadedProperty?.id
            if (ownerPropId != null) {
              IconButton(
                onClick = {
                  onDeleteProperty(ownerPropId)
                  onBack()
                }
              ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete property")
              }
            }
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
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
    ) {
      when (val state = propertyState) {
        is UiState.Loading -> {
          CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
        is UiState.Error -> {
          Text(
            text = state.message,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
          )
        }
        is UiState.Success -> {
          val property = state.data
          if (property == null) {
            Text(
              text = "Property not found.",
              modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
          } else {
            val photos = property.photoKeys
            Column(
              verticalArrangement = Arrangement.spacedBy(14.dp),
              modifier =
                Modifier.widthIn(max = 640.dp)
                  .fillMaxSize()
                  .verticalScroll(rememberScrollState())
                  .padding(vertical = 16.dp),
            ) {
              if (photos.isNotEmpty()) {
                LazyRow(
                  contentPadding = PaddingValues(horizontal = 16.dp),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  itemsIndexed(
                    items = photos,
                    key = { index, key -> "${index}_${key.hashCode()}" },
                    contentType = { _, _ -> "detail_photo" },
                  ) { index, key ->
                    Box(
                      modifier =
                        Modifier.width(280.dp)
                          .height(200.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .clickable { viewerPhotoIndex = index }
                          .testTag("detail_photo_item_$index"),
                    ) {
                      PropertyPhotoImage(
                        photoKey = key,
                        contentDescription = "${property.title} photo ${index + 1}",
                        modifier = Modifier.fillMaxSize(),
                      )
                      Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                      ) {
                        Text(
                          text = "${index + 1} / ${photos.size}",
                          color = Color.White,
                          fontSize = 11.sp,
                          fontWeight = FontWeight.SemiBold,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                      }
                    }
                  }
                }
              }

              if (property.hasVideo) {
                Surface(
                  color = BrokerDeepPurple.copy(alpha = 0.10f),
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, BrokerDeepPurple.copy(alpha = 0.3f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .clickable(enabled = !videoLoading) { onWatchVideo(property) }
                      .testTag("detail_watch_video_card"),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.PlayCircleFilled,
                        contentDescription = null,
                        tint = BrokerDeepPurple,
                        modifier = Modifier.size(34.dp),
                      )
                      Column {
                        Text(
                          text = stringResource(R.string.property_walkthrough_title),
                          fontWeight = FontWeight.Bold,
                          fontSize = 14.sp,
                          color = BrokerIndigo,
                        )
                        Text(
                          text =
                            if (videoLoading) stringResource(R.string.loading_video)
                            else stringResource(R.string.watch_walkthrough_video),
                          fontSize = 12.sp,
                          color = BrokerDeepPurple,
                        )
                      }
                    }
                    if (videoLoading) {
                      CircularProgressIndicator(
                        color = BrokerDeepPurple,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp),
                      )
                    } else {
                      Surface(
                        color = BrokerDeepPurple,
                        shape = RoundedCornerShape(999.dp),
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                          )
                          Spacer(Modifier.width(3.dp))
                          Text(
                            text = "Play",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                          )
                        }
                      }
                    }
                  }
                }
              }

              Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
              ) {
                Card(
                  shape = RoundedCornerShape(10.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                  ) {
                    val category = PropertyCategory.fromRaw(property.propertyCategory)
                    Row(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Surface(
                        color = BrokerDeepPurple.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                      ) {
                        Text(
                          text = ListingType.fromRaw(property.listingType).label.uppercase(),
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          color = BrokerDeepPurple,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                      }
                      Surface(
                        color = BrokerBlue.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp),
                      ) {
                        Text(
                          text = category.label.uppercase(),
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          color = BrokerBlue,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                      }
                    }
                    Text(
                      text = property.title,
                      fontSize = 21.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrokerIndigo,
                    )
                    Text(
                      text = PropertyFormatters.formatInrPrice(property.price, property.listingType),
                      fontSize = 20.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrokerGreen,
                    )

                    if (property.listingType == ListingType.RENT.name && property.depositAmount > 0L) {
                      Text(
                        text = "Deposit: ${PropertyFormatters.formatFullInr(property.depositAmount)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrokerDeepPurple,
                        modifier = Modifier.testTag("detail_deposit_text"),
                      )
                    } else if (property.listingType == ListingType.HEAVY_DEPOSIT.name && property.monthlyRent > 0L) {
                      Text(
                        text = "Monthly Rent: ${PropertyFormatters.formatFullInr(property.monthlyRent)}/mo",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrokerDeepPurple,
                        modifier = Modifier.testTag("detail_monthly_rent_text"),
                      )
                    }

                    // Structured Property Type, Area, BHK, Floor, Deposit/Rent, Building Age & Lift details
                    Surface(
                      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                      shape = RoundedCornerShape(8.dp),
                      modifier = Modifier.fillMaxWidth().testTag("detail_specs_box"),
                    ) {
                      FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                      ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Icon(
                            imageVector = Icons.Filled.Apartment,
                            contentDescription = null,
                            tint = BrokerIndigo,
                            modifier = Modifier.size(16.dp),
                          )
                          Spacer(Modifier.width(5.dp))
                          Text(
                            text = category.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                          )
                        }
                        if (property.areaSqFt > 0L) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                              imageVector = Icons.Filled.SquareFoot,
                              contentDescription = null,
                              tint = BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text = PropertyFormatters.formatAreaSqFt(property.areaSqFt),
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                        if (property.bedrooms > 0L) {
                          Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                              imageVector = Icons.Filled.Bed,
                              contentDescription = null,
                              tint = BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text = "${property.bedrooms} BHK",
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                        if (property.floor.isNotBlank()) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("detail_spec_floor"),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.Layers,
                              contentDescription = null,
                              tint = BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text = "Floor: ${property.floor}",
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                        if (property.listingType == ListingType.RENT.name && property.depositAmount > 0L) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("detail_spec_deposit"),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.Payments,
                              contentDescription = null,
                              tint = BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text = "Deposit: ${PropertyFormatters.formatFullInr(property.depositAmount)}",
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                        if (property.listingType == ListingType.HEAVY_DEPOSIT.name && property.monthlyRent > 0L) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("detail_spec_monthly_rent"),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.Payments,
                              contentDescription = null,
                              tint = BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text = "Rent: ${PropertyFormatters.formatFullInr(property.monthlyRent)}/mo",
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                        if (property.buildingAge.isNotBlank()) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("detail_spec_building_age"),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.Schedule,
                              contentDescription = null,
                              tint = BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text = "Age: ${property.buildingAge}",
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                        property.hasLift?.let { liftAvailable ->
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("detail_spec_lift"),
                          ) {
                            Icon(
                              imageVector = Icons.Filled.Elevator,
                              contentDescription = null,
                              tint = if (liftAvailable) BrokerGreen else BrokerIndigo,
                              modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                              text =
                                stringResource(
                                  if (liftAvailable) R.string.detail_lift_yes
                                  else R.string.detail_lift_no
                                ),
                              fontSize = 13.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = MaterialTheme.colorScheme.onSurface,
                            )
                          }
                        }
                      }
                    }

                    val fullAddressText =
                      remember(property.location, property.city, property.state, property.pinCode) {
                        PropertyFormatters.formatFullLocation(property)
                      }
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = "Location: $fullAddressText",
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                      )
                      if (hasMapAccess) {
                        TextButton(
                          onClick = {
                            val protectedGeo =
                              protectedContact?.let { c ->
                                val lat = c.latitude
                                val lng = c.longitude
                                if (lat != null && lng != null) com.example.data.GeoPoint(lat, lng) else null
                              }
                            val geo = protectedGeo ?: LocationResolver.resolveCoordinates(property)
                            val label = Uri.encode("${property.title} ($fullAddressText)")
                            val uri =
                              Uri.parse("geo:${geo.latitude},${geo.longitude}?q=${geo.latitude},${geo.longitude}($label)")
                            runCatching {
                              context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            }
                          },
                          modifier = Modifier.testTag("detail_open_map_button"),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = BrokerBlue,
                            modifier = Modifier.size(16.dp),
                          )
                          Spacer(Modifier.width(4.dp))
                          Text(
                            text = "View Map",
                            color = BrokerBlue,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                          )
                        }
                      } else {
                        TextButton(
                          onClick = { pendingPaymentPurpose = PaymentPurpose.BUYER_PASS_999 },
                          modifier = Modifier.testTag("detail_locked_map_button"),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = BrokerPurple,
                            modifier = Modifier.size(15.dp),
                          )
                          Spacer(Modifier.width(4.dp))
                          Text(
                            text = "Map Locked",
                            color = BrokerPurple,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                          )
                        }
                      }
                    }
                    Text(
                      text = "Owner: ${property.ownerName}",
                      fontSize = 14.sp,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (property.description.isNotBlank()) {
                      Spacer(Modifier.height(4.dp))
                      Text(
                        text = property.description,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }

                // Owner Status Management Card (Mark Sold / Rented / Heavy Deposit Done / Closed)
                if (isOwner) {
                  val currentStatus = ListingStatus.fromRaw(property.status)
                  val statusColor = statusAccentColor(currentStatus)
                  Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth().testTag("detail_owner_status_card"),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                    ) {
                      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = "Your Listing Status",
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                          text = currentStatus.label,
                          fontSize = 16.sp,
                          fontWeight = FontWeight.Bold,
                          color = statusColor,
                        )
                      }
                      OutlinedButton(
                        onClick = { showStatusDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BrokerIndigo.copy(alpha = 0.45f)),
                        modifier = Modifier.height(48.dp).testTag("detail_mark_status_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.EditNote,
                          contentDescription = null,
                          tint = BrokerIndigo,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Mark Sold / Rented", color = BrokerIndigo, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }

                // Protected Contact Card (Split-Collection PII Vault + Monthly 10-Contact Limit)
                ContactSectionCard(
                  unlocked = hasContactAccess,
                  contact = protectedContact,
                  membership = membership,
                  isLoading = contactLoading,
                  onRevealWithPass = onRevealContactWithPass,
                  onBuyBuyerPass999 = { pendingPaymentPurpose = PaymentPurpose.BUYER_PASS_999 },
                  onBuyExtraContacts499 = { pendingPaymentPurpose = PaymentPurpose.EXTRA_CONTACTS_499 },
                  onCall = { phone ->
                    val dialable =
                      phone.trim().filterIndexed { idx, ch -> ch.isDigit() || (ch == '+' && idx == 0) }
                    if (dialable.count { it.isDigit() } >= 7) {
                      runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dialable")))
                      }
                    }
                  },
                  onWhatsApp = { phone ->
                    val digits = phone.filter { it.isDigit() }
                    if (digits.length >= 7) {
                      runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits")))
                      }
                    }
                  },
                )

                Button(
                  onClick = { onStartChat(property) },
                  shape = MaterialTheme.shapes.small,
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = BrokerTeal,
                      contentColor = Color.White,
                    ),
                  modifier =
                    Modifier.fillMaxWidth().height(54.dp).testTag("chat_with_owner_button"),
                ) {
                  Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Chat with Owner", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                  onClick = { shareListing(property) },
                  shape = MaterialTheme.shapes.small,
                  border = BorderStroke(1.2.dp, BrokerIndigo.copy(alpha = 0.45f)),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = BrokerIndigo),
                  modifier =
                    Modifier.fillMaxWidth().height(50.dp).testTag("share_listing_button"),
                ) {
                  Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = stringResource(R.string.share_listing),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }

                // RERA & Platform Disclaimer Card
                Surface(
                  color = BrokerAmber.copy(alpha = 0.10f),
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, BrokerAmber.copy(alpha = 0.4f)),
                  modifier = Modifier.fillMaxWidth().testTag("detail_rera_disclaimer_card"),
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = BrokerAmber,
                        modifier = Modifier.size(18.dp),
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
                      lineHeight = 18.sp,
                    )
                    TextButton(
                      onClick = {
                        runCatching {
                          context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://maharera.maharashtra.gov.in"))
                          )
                        }
                      },
                      modifier = Modifier.testTag("detail_maharera_link"),
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = BrokerIndigo,
                        modifier = Modifier.size(15.dp),
                      )
                      Spacer(Modifier.width(6.dp))
                      Text(
                        text = stringResource(R.string.rera_portal_link_label),
                        color = BrokerIndigo,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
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

  val activePhotoIdx = viewerPhotoIndex
  if (activePhotoIdx != null && loadedProperty != null && loadedProperty.photoKeys.isNotEmpty()) {
    FullScreenPhotoGalleryDialog(
      photoKeys = loadedProperty.photoKeys,
      initialIndex = activePhotoIdx,
      title = loadedProperty.title,
      onDismiss = { viewerPhotoIndex = null },
    )
  }

  if (inAppFallbackVideo != null && loadedProperty != null) {
    WalkthroughVideoPlayerDialog(
      videoUri = inAppFallbackVideo.uri,
      title = inAppFallbackVideo.title.ifBlank { loadedProperty.title },
      onOpenInExternalPlayer = { onOpenFallbackVideoExternally(inAppFallbackVideo) },
      onDismiss = onDismissVideo,
    )
  }
}

@Composable
private fun ContactSectionCard(
  unlocked: Boolean,
  contact: PropertyContact?,
  membership: PremiumMembership?,
  isLoading: Boolean,
  onRevealWithPass: () -> Unit,
  onBuyBuyerPass999: () -> Unit,
  onBuyExtraContacts499: () -> Unit,
  onCall: (String) -> Unit,
  onWhatsApp: (String) -> Unit,
) {
  val hasActiveBuyerPass = membership?.isBuyerPassActive() == true
  val quotaLimit = membership?.effectiveQuotaLimit() ?: 10L
  val contactsUsed = membership?.contactsUsed ?: 0L
  val remainingContacts = membership?.remainingContacts() ?: 0L

  Card(
    shape = RoundedCornerShape(10.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = if (unlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
          contentDescription = null,
          tint = if (unlocked) BrokerGreen else BrokerIndigo,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = if (unlocked) "Owner Contact Unlocked" else "Owner Contact & Map Hidden",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = if (unlocked) BrokerGreen else BrokerIndigo,
        )
      }

      if (isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
      } else if (unlocked && contact != null) {
        Text(
          text = contact.contactPhone,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = BrokerGreen,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
          Button(
            onClick = { onCall(contact.contactPhone) },
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = BrokerGreen),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Call")
          }
          Button(
            onClick = { onWhatsApp(contact.contactPhone) },
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(
              painter = painterResource(id = R.drawable.ic_whatsapp_logo),
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("WhatsApp", color = Color.White)
          }
        }
      } else {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "+91 •••••• •••  (Hidden until unlocked with 1-Month Buyer Pass)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
          )
        }

        when {
          hasActiveBuyerPass && remainingContacts > 0L -> {
            Text(
              text = "Active 1-Month Pass: $contactsUsed / $quotaLimit owner contacts used ($remainingContacts left this month).",
              style = MaterialTheme.typography.bodySmall,
              color = BrokerGreen,
              fontWeight = FontWeight.SemiBold,
            )
            Button(
              onClick = onRevealWithPass,
              shape = MaterialTheme.shapes.small,
              colors = ButtonDefaults.buttonColors(containerColor = BrokerBlue),
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("reveal_contact_with_pass_button"),
            ) {
              Text("Reveal Owner Contact (1 of $remainingContacts left)", fontWeight = FontWeight.Bold)
            }
          }
          hasActiveBuyerPass && remainingContacts <= 0L -> {
            Text(
              text = "Monthly limit reached ($contactsUsed/$quotaLimit owner contacts used this month). Pay ₹499 via UPI to unlock +10 more owner contacts.",
              style = MaterialTheme.typography.bodySmall,
              color = BrokerRed,
              fontWeight = FontWeight.SemiBold,
            )
            Button(
              onClick = onBuyExtraContacts499,
              shape = MaterialTheme.shapes.small,
              colors = ButtonDefaults.buttonColors(containerColor = BrokerPurple),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("buy_extra_contacts_499_button"),
            ) {
              Text("Pay ₹499 for +10 Extra Contacts", fontWeight = FontWeight.Bold)
            }
          }
          else -> {
            Text(
              text = "Buy the ₹999 1-Month Buyer Pass to unlock Map Showing and up to 10 verified owner contacts for 30 days.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = onBuyBuyerPass999,
              shape = MaterialTheme.shapes.small,
              colors = ButtonDefaults.buttonColors(containerColor = BrokerPurple),
              modifier = Modifier.fillMaxWidth().height(52.dp).testTag("activate_pass_button"),
            ) {
              Text("Buy 1-Month Buyer Pass (₹999)", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

private fun buildPropertyShareText(property: PropertyListing): String {
  val listingLabel = ListingType.fromRaw(property.listingType).label
  val categoryLabel = PropertyCategory.fromRaw(property.propertyCategory).label
  val formattedPrice = PropertyFormatters.formatInrPrice(property.price, property.listingType)
  val appUrl = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"

  val specs = buildList {
    add(categoryLabel)
    if (property.bedrooms > 0L) add("${property.bedrooms} BHK")
    if (property.areaSqFt > 0L) add(PropertyFormatters.formatAreaSqFt(property.areaSqFt))
    if (property.floor.isNotBlank()) add("Floor: ${property.floor}")
    if (property.listingType == ListingType.RENT.name && property.depositAmount > 0L) {
      add("Deposit: ${PropertyFormatters.formatFullInr(property.depositAmount)}")
    }
    if (property.listingType == ListingType.HEAVY_DEPOSIT.name && property.monthlyRent > 0L) {
      add("Rent: ${PropertyFormatters.formatFullInr(property.monthlyRent)}/mo")
    }
    if (property.buildingAge.isNotBlank()) add("Age: ${property.buildingAge}")
    property.hasLift?.let { add(if (it) "Lift: Yes" else "Lift: No") }
  }

  val fullLoc = PropertyFormatters.formatFullLocation(property)
  val lines = buildList {
    add("${property.title} ($listingLabel)")
    add("Price: $formattedPrice")
    if (fullLoc.isNotBlank()) add("Location: $fullLoc")
    if (specs.isNotEmpty()) add("Details: ${specs.joinToString(" • ")}")
    val cleanDesc = property.description.trim()
    if (cleanDesc.isNotEmpty()) {
      val excerpt = if (cleanDesc.length > 180) "${cleanDesc.take(177)}..." else cleanDesc
      add("")
      add(excerpt)
    }
    add("")
    add("View on Property Broker App:")
    add(appUrl)
  }

  return lines.joinToString("\n")
}

