package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WorkspacePremium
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GeoPoint
import com.example.data.LocationResolver
import com.example.data.MediaCompressor
import com.example.data.PaymentPurpose
import com.example.data.PinCodeLookupService
import com.example.data.PremiumSchedule
import com.example.data.PropertyMediaEncoder
import com.example.data.UpiPaymentHelper
import com.example.data.model.ListingType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyFormatters
import com.example.data.model.PropertyMediaLimits
import com.example.ui.components.MapLocationPickerDialog
import com.example.ui.components.PropertyPhotoImage
import com.example.ui.components.UpiPaymentDialog
import com.example.ui.theme.BrokerBlue
import com.example.ui.theme.BrokerDeepPurple
import com.example.ui.theme.BrokerGreen
import com.example.ui.theme.BrokerIndigo
import com.example.ui.theme.BrokerTeal
import com.example.ui.viewmodel.SmartParseUiState
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private data class MediaAttachment(
  val key: String,
  val sizeBytes: Long,
  val originalBytes: Long = sizeBytes,
  val sourceUri: String = key,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddPropertyScreen(
  listingType: ListingType,
  defaultOwnerName: String,
  defaultPhone: String,
  defaultEmail: String,
  isSubmitting: Boolean,
  requiresPremiumGate: Boolean = false,
  membership: com.example.data.model.PremiumMembership? = null,
  expandAiSmartPaste: Boolean = false,
  smartParseState: SmartParseUiState = SmartParseUiState.Idle,
  onParseSmartText: (rawText: String, currentType: ListingType) -> Unit = { _, _ -> },
  onResetSmartParse: () -> Unit = {},
  onPayListingFee: (listingType: ListingType, referenceCode: String, onPaidSuccess: () -> Unit) -> Unit = { _, _, _ -> },
  onOpenPremium: () -> Unit = {},
  onBack: () -> Unit,
  onSubmit: (
    title: String,
    description: String,
    price: Long,
    location: String,
    ownerName: String,
    contactPhone: String,
    contactEmail: String,
    whatsappEnabled: Boolean,
    listingType: ListingType,
    category: PropertyCategory,
    bedrooms: Long,
    areaSqFt: Long,
    photoKeys: List<String>,
    videoLabel: String,
    totalMediaBytes: Long,
    latitude: Double?,
    longitude: Double?,
    floor: String,
    depositAmount: Long?,
    monthlyRent: Long?,
    buildingAge: String,
    hasLift: Boolean,
    pinCode: String,
    city: String,
    state: String,
    videoChunks: List<String>,
    videoMimeType: String,
  ) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isPreparingSubmission by remember { mutableStateOf(false) }

  var activeListingType by remember(listingType) { mutableStateOf(listingType) }
  var aiPanelExpanded by remember(expandAiSmartPaste) { mutableStateOf(expandAiSmartPaste) }
  var rawPasteText by remember { mutableStateOf("") }
  var aiFillSuccessBanner by remember { mutableStateOf<String?>(null) }

  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var priceText by remember { mutableStateOf("") }
  var floorText by remember { mutableStateOf("") }
  var depositText by remember { mutableStateOf("") }
  var monthlyRentText by remember { mutableStateOf("") }
  var areaSqFtText by remember { mutableStateOf("") }
  var bedroomsText by remember { mutableStateOf("") }
  var buildingAgeText by remember { mutableStateOf("") }
  var hasLift by remember { mutableStateOf(false) }
  var selectedCategory by remember { mutableStateOf(PropertyCategory.APARTMENT) }
  var location by remember { mutableStateOf("") }
  var pinCodeText by remember { mutableStateOf("") }
  var cityText by remember { mutableStateOf("") }
  var stateText by remember { mutableStateOf("") }
  var isLookingUpPin by remember { mutableStateOf(false) }
  var pinLookupStatus by remember { mutableStateOf<String?>(null) }
  var pinLookupMatched by remember { mutableStateOf(false) }
  var pickedGeoPoint by remember { mutableStateOf<GeoPoint?>(null) }
  var showMapPicker by remember { mutableStateOf(false) }
  var ownerName by remember { mutableStateOf(defaultOwnerName) }
  var contactPhone by remember { mutableStateOf(defaultPhone) }
  var validationError by remember { mutableStateOf<String?>(null) }
  var mediaNotice by remember { mutableStateOf<String?>(null) }
  var showSavePaymentDialog by remember { mutableStateOf(false) }
  val requiredFeeInr = remember(activeListingType) { PremiumSchedule.requiredListingFeeInr(activeListingType) }
  val listingPaymentPurpose =
    remember(activeListingType) {
      if (activeListingType == ListingType.SALE) PaymentPurpose.SALE_LISTING_999
      else PaymentPurpose.RENT_LISTING_499
    }
  val effectiveRequiresGate =
    remember(activeListingType, membership, requiresPremiumGate) {
      if (membership != null || !PremiumSchedule.isFreeHoldPeriod()) {
        !PremiumSchedule.canAddProperty(activeListingType, membership)
      } else {
        requiresPremiumGate
      }
    }

  DisposableEffect(Unit) {
    onDispose { onResetSmartParse() }
  }

  LaunchedEffect(smartParseState) {
    if (smartParseState is SmartParseUiState.Success) {
      val draft = smartParseState.draft
      activeListingType = draft.listingType
      selectedCategory = draft.category
      if (draft.title.isNotBlank()) title = draft.title
      if (draft.description.isNotBlank()) description = draft.description
      if (draft.price != null) priceText = draft.price.toString()
      if (draft.depositAmount != null) depositText = draft.depositAmount.toString()
      if (draft.monthlyRent != null) monthlyRentText = draft.monthlyRent.toString()
      if (draft.areaSqFt != null) areaSqFtText = draft.areaSqFt.toString()
      if (draft.category.isResidential && draft.bedrooms != null) {
        bedroomsText = draft.bedrooms.toString()
      } else if (!draft.category.isResidential) {
        bedroomsText = ""
      }
      if (draft.floor.isNotBlank()) floorText = draft.floor
      if (draft.buildingAge.isNotBlank()) buildingAgeText = draft.buildingAge
      if (draft.hasLift != null) hasLift = draft.hasLift
      if (draft.location.isNotBlank()) location = draft.location
      if (draft.city.isNotBlank()) cityText = draft.city
      if (draft.state.isNotBlank()) stateText = draft.state
      if (draft.pinCode.length == 6) pinCodeText = draft.pinCode
      if (draft.ownerName.isNotBlank()) ownerName = draft.ownerName
      if (draft.contactPhone.length >= 7) contactPhone = draft.contactPhone
      validationError = null
      aiFillSuccessBanner =
        "AI sorted & filled ${draft.extractedFieldCount} fields (${draft.listingType.label} • ${draft.category.label}). Review below and tap Save Property!"
    }
  }

  val selectedPhotos = remember { mutableStateListOf<MediaAttachment>() }
  var selectedVideo by remember { mutableStateOf<MediaAttachment?>(null) }
  var isCompressingMedia by remember { mutableStateOf(false) }
  var compressionStatusText by remember { mutableStateOf<String?>(null) }
  var videoCompressionProgress by remember { mutableStateOf<Int?>(null) }

  val currentTotalBytes =
    selectedPhotos.sumOf { it.sizeBytes } + (selectedVideo?.sizeBytes ?: 0L)
  val currentOriginalBytes =
    selectedPhotos.sumOf { it.originalBytes } + (selectedVideo?.originalBytes ?: 0L)
  val usedMbText = formatBytesAsMb(currentTotalBytes)
  val usageFraction =
    (currentTotalBytes.toFloat() / PropertyMediaLimits.MAX_TOTAL_BYTES.toFloat()).coerceIn(0f, 1f)

  LaunchedEffect(pinCodeText) {
    val cleanPin = pinCodeText.trim()
    if (cleanPin.length < 6) {
      isLookingUpPin = false
      pinLookupMatched = false
      pinLookupStatus = null
      return@LaunchedEffect
    }
    if (!PinCodeLookupService.isValidIndianPinCode(cleanPin)) {
      isLookingUpPin = false
      pinLookupMatched = false
      pinLookupStatus = "Enter a valid 6-digit Indian Pin Code."
      return@LaunchedEffect
    }
    isLookingUpPin = true
    pinLookupMatched = false
    pinLookupStatus = null
    val result = PinCodeLookupService.lookup(context, cleanPin)
    isLookingUpPin = false
    if (result != null) {
      if (result.city.isNotBlank()) cityText = result.city.take(80)
      if (result.state.isNotBlank()) stateText = result.state.take(80)
      pinLookupMatched = true
      pinLookupStatus =
        listOf(result.locality, result.city, result.state)
          .filter { it.isNotBlank() }
          .distinct()
          .joinToString(", ")
    } else {
      pinLookupMatched = false
      pinLookupStatus = "Pin code not found — you can enter City & State manually."
    }
  }

  // Single Unified Media Picker with Automatic High Compression (Photos + Video together)
  val unifiedMediaPicker =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickMultipleVisualMedia(PropertyMediaLimits.MAX_PHOTOS + 1),
      onResult = { uris ->
        if (uris.isEmpty() || isCompressingMedia) return@rememberLauncherForActivityResult
        scope.launch {
          isCompressingMedia = true
          mediaNotice = null
          var runningBytes =
            selectedPhotos.sumOf { it.sizeBytes } + (selectedVideo?.sizeBytes ?: 0L)
          var skippedSizeCount = 0
          var skippedCapCount = 0
          var failedCount = 0

          val pickedPhotos = mutableListOf<Uri>()
          var pickedVideoUri: Uri? = null
          uris.forEach { uri ->
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            if (mimeType.startsWith("video/", ignoreCase = true)) {
              pickedVideoUri = uri
            } else {
              pickedPhotos.add(uri)
            }
          }

          // 1. Auto High-Compress Photos immediately (EXIF-corrected + compact JPEG)
          pickedPhotos.forEachIndexed { idx, uri ->
            val uriStr = uri.toString()
            if (selectedPhotos.any { it.sourceUri == uriStr }) {
              return@forEachIndexed
            }
            if (selectedPhotos.size >= PropertyMediaLimits.MAX_PHOTOS) {
              skippedCapCount++
              return@forEachIndexed
            }
            videoCompressionProgress = null
            compressionStatusText =
              if (pickedPhotos.size > 1) {
                "High-compressing photo ${idx + 1} of ${pickedPhotos.size}…"
              } else {
                "High-compressing photo…"
              }
            val compressed = MediaCompressor.compressPhoto(context, uriStr)
            if (compressed == null) {
              failedCount++
              return@forEachIndexed
            }
            if (runningBytes + compressed.compressedBytes <= PropertyMediaLimits.MAX_TOTAL_BYTES) {
              selectedPhotos.add(
                MediaAttachment(
                  key = compressed.dataUri,
                  sizeBytes = compressed.compressedBytes,
                  originalBytes = compressed.originalBytes,
                  sourceUri = uriStr,
                )
              )
              runningBytes += compressed.compressedBytes
            } else {
              skippedSizeCount++
            }
          }

          // 2. Auto High-Compress Walkthrough Video using Media3 Transformer (H.264 MP4)
          pickedVideoUri?.let { videoUri ->
            val previousVideoBytes = selectedVideo?.sizeBytes ?: 0L
            val maxAllowedForVideo =
              minOf(
                PropertyMediaEncoder.MAX_CLOUD_VIDEO_RAW_BYTES,
                (PropertyMediaLimits.MAX_TOTAL_BYTES - (runningBytes - previousVideoBytes))
                  .coerceAtLeast(0L),
              )
            videoCompressionProgress = 0
            compressionStatusText = "High-compressing video… 0%"
            val compressedVideo =
              MediaCompressor.compressVideo(
                context = context,
                sourceUri = videoUri,
                maxOutputBytes = maxAllowedForVideo,
                onProgress = { pct ->
                  videoCompressionProgress = pct
                  compressionStatusText = "High-compressing video… $pct%"
                },
              )
            if (compressedVideo != null &&
              compressedVideo.compressedBytes <= maxAllowedForVideo
            ) {
              selectedVideo =
                MediaAttachment(
                  key = compressedVideo.uri.toString(),
                  sizeBytes = compressedVideo.compressedBytes,
                  originalBytes = compressedVideo.originalBytes,
                  sourceUri = videoUri.toString(),
                )
              runningBytes = (runningBytes - previousVideoBytes) + compressedVideo.compressedBytes
            } else {
              skippedSizeCount++
            }
          }

          isCompressingMedia = false
          compressionStatusText = null
          videoCompressionProgress = null

          mediaNotice =
            when {
              skippedSizeCount > 0 && skippedCapCount > 0 ->
                "Skipped $skippedSizeCount file(s) still above the 6 MB video / 8 MB total limit after compression, and $skippedCapCount over the 5-photo cap."
              skippedSizeCount > 0 ->
                "Could not fit $skippedSizeCount file(s) within the 6 MB video / 8.00 MB total limit even after high compression. Try a shorter clip."
              skippedCapCount > 0 ->
                "Maximum 5 photos per property; skipped $skippedCapCount extra photo(s)."
              failedCount > 0 ->
                "Unable to read $failedCount selected photo(s)."
              else -> null
            }
        }
      },
    )

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text =
              when (activeListingType) {
                ListingType.RENT -> "Add Rental Property"
                ListingType.HEAVY_DEPOSIT -> "Add Heavy Deposit Property"
                ListingType.SALE -> "Add New Property"
              },
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = BrokerIndigo,
            titleContentColor = Color.White,
            navigationIconContentColor = Color.White,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
          Modifier.widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
      ) {
        Text(
          text = "Add New Property (${activeListingType.label})",
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          color = BrokerIndigo,
        )

        // AI Smart Paste & Auto-Sort Card (WhatsApp / SMS / Any Text -> Auto-Filled Form)
        val isAiParsing = smartParseState is SmartParseUiState.Parsing
        Card(
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, BrokerTeal.copy(alpha = 0.45f)),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          modifier = Modifier.fillMaxWidth().testTag("ai_smart_paste_card"),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .background(
                    Brush.linearGradient(
                      colors = listOf(BrokerIndigo, BrokerTeal),
                    )
                  )
                  .clickable { aiPanelExpanded = !aiPanelExpanded }
                  .padding(horizontal = 14.dp, vertical = 12.dp)
                  .testTag("ai_smart_paste_header"),
            ) {
              Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(38.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.ai_smart_paste_title),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
                Text(
                  text = stringResource(R.string.ai_smart_paste_subtitle),
                  fontSize = 11.5.sp,
                  color = Color.White.copy(alpha = 0.9f),
                  lineHeight = 15.sp,
                )
              }
              Icon(
                imageVector =
                  if (aiPanelExpanded) Icons.Filled.KeyboardArrowUp
                  else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (aiPanelExpanded) "Collapse AI paste" else "Expand AI paste",
                tint = Color.White,
              )
            }

            AnimatedVisibility(
              visible = aiPanelExpanded,
              enter = expandVertically() + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(14.dp),
              ) {
                OutlinedTextField(
                  value = rawPasteText,
                  onValueChange = {
                    rawPasteText = it.take(3500)
                    if (aiFillSuccessBanner != null) aiFillSuccessBanner = null
                  },
                  placeholder = {
                    Text(
                      text = stringResource(R.string.ai_smart_paste_placeholder),
                      fontSize = 12.5.sp,
                    )
                  },
                  minLines = 3,
                  maxLines = 6,
                  enabled = !isAiParsing,
                  modifier = Modifier.fillMaxWidth().testTag("ai_paste_input"),
                )

                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  OutlinedButton(
                    onClick = {
                      val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                      val clip = clipboard?.primaryClip
                      val clipText =
                        if (clip != null && clip.itemCount > 0) {
                          clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                        } else {
                          ""
                        }
                      if (clipText.isNotBlank()) {
                        rawPasteText = clipText.take(3500)
                        aiFillSuccessBanner = null
                        onResetSmartParse()
                      }
                    },
                    enabled = !isAiParsing,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("ai_paste_clipboard_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ContentPaste,
                      contentDescription = null,
                      tint = BrokerIndigo,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.ai_paste_clipboard),
                      color = BrokerIndigo,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }

                  Button(
                    onClick = {
                      aiFillSuccessBanner = null
                      onParseSmartText(rawPasteText, activeListingType)
                    },
                    enabled = rawPasteText.trim().length >= 5 && !isAiParsing,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = BrokerIndigo,
                        contentColor = Color.White,
                      ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("ai_parse_submit_button"),
                  ) {
                    if (isAiParsing) {
                      CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(Modifier.width(8.dp))
                      Text(
                        text = stringResource(R.string.ai_sorting_progress),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                      )
                    } else {
                      Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(Modifier.width(6.dp))
                      Text(
                        text = stringResource(R.string.ai_sort_fill_button),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                      )
                    }
                  }
                }

                if (rawPasteText.isNotEmpty() && !isAiParsing) {
                  Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    TextButton(
                      onClick = {
                        rawPasteText = ""
                        aiFillSuccessBanner = null
                        onResetSmartParse()
                      },
                      modifier = Modifier.testTag("ai_paste_clear_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                      Spacer(Modifier.width(4.dp))
                      Text("Clear pasted text", fontSize = 12.sp)
                    }
                  }
                }

                aiFillSuccessBanner?.let { summary ->
                  Surface(
                    color = BrokerGreen.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BrokerGreen.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().testTag("ai_parse_success_banner"),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.padding(10.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = BrokerGreen,
                        modifier = Modifier.size(18.dp),
                      )
                      Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BrokerGreen,
                      )
                    }
                  }
                }

                if (smartParseState is SmartParseUiState.Error) {
                  Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("ai_parse_error_banner"),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth().padding(10.dp),
                    ) {
                      Text(
                        text = smartParseState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                      )
                      IconButton(
                        onClick = { onParseSmartText(rawPasteText, activeListingType) },
                        modifier = Modifier.size(48.dp).testTag("ai_parse_retry_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Refresh,
                          contentDescription = "Retry AI sort",
                          tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        // Listing Mode selector (Sale / Rent / Heavy Deposit — auto-sorted by AI or selectable manually)
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          modifier = Modifier.fillMaxWidth().testTag("listing_type_section"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(14.dp),
          ) {
            Text(
              text = "Listing For *",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = BrokerIndigo,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              ListingType.entries.forEach { typeOption ->
                val isSelected = activeListingType == typeOption
                FilterChip(
                  selected = isSelected,
                  onClick = { activeListingType = typeOption },
                  label = { Text(typeOption.label) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerIndigo,
                      selectedLabelColor = Color.White,
                    ),
                  modifier = Modifier.testTag("listing_type_chip_${typeOption.name.lowercase()}"),
                )
              }
            }
          }
        }

        // Property Type selector: Apartment, Villa, Shop, Gala, House, Office, Studio, Commercial, Plot
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          modifier = Modifier.fillMaxWidth().testTag("property_category_section"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(14.dp),
          ) {
            Text(
              text = "Property Type *",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = BrokerIndigo,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              PropertyCategory.entries.forEach { category ->
                val isSelected = selectedCategory == category
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    selectedCategory = category
                    if (!category.isResidential) {
                      bedroomsText = ""
                    }
                  },
                  label = { Text(category.label) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerIndigo,
                      selectedLabelColor = Color.White,
                    ),
                  modifier = Modifier.testTag("category_chip_${category.name.lowercase()}"),
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(100) },
          label = { Text("Title *") },
          placeholder = {
            Text(
              when (selectedCategory) {
                PropertyCategory.SHOP -> "e.g. Main Road Corner Shop"
                PropertyCategory.GALA -> "e.g. Ground Floor Industrial Gala"
                PropertyCategory.VILLA -> "e.g. 4BHK Luxury Villa"
                PropertyCategory.OFFICE -> "e.g. Furnished Commercial Office"
                PropertyCategory.PLOT -> "e.g. NA Corner Residential Plot"
                else -> "e.g. 2BHK Flat in Andheri"
              }
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("input_title"),
        )

        OutlinedTextField(
          value = description,
          onValueChange = { description = it.take(1200) },
          label = { Text("Description") },
          placeholder = { Text("Property details...") },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = priceText,
          onValueChange = { priceText = it.filter(Char::isDigit).take(10) },
          label = {
            Text(
              when (activeListingType) {
                ListingType.RENT -> "Monthly Rent (₹) *"
                ListingType.HEAVY_DEPOSIT -> "Heavy Deposit Amount (₹) *"
                ListingType.SALE -> "Price (₹) *"
              }
            )
          },
          placeholder = {
            Text(
              when (activeListingType) {
                ListingType.RENT -> "e.g. 35000"
                ListingType.HEAVY_DEPOSIT -> "e.g. 1500000"
                ListingType.SALE -> "e.g. 8500000"
              }
            )
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("input_price"),
        )

        // Rental: Floor + Deposit | Heavy Deposit: Floor + Monthly Rent
        if (activeListingType == ListingType.RENT || activeListingType == ListingType.HEAVY_DEPOSIT) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedTextField(
              value = floorText,
              onValueChange = { floorText = it.take(40) },
              label = { Text(stringResource(R.string.field_floor_label)) },
              placeholder = { Text(stringResource(R.string.field_floor_placeholder)) },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("input_floor"),
            )

            if (activeListingType == ListingType.RENT) {
              OutlinedTextField(
                value = depositText,
                onValueChange = { depositText = it.filter(Char::isDigit).take(10) },
                label = { Text(stringResource(R.string.field_deposit_label)) },
                placeholder = { Text(stringResource(R.string.field_deposit_placeholder)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("input_deposit"),
              )
            } else {
              OutlinedTextField(
                value = monthlyRentText,
                onValueChange = { monthlyRentText = it.filter(Char::isDigit).take(10) },
                label = { Text(stringResource(R.string.field_monthly_rent_label)) },
                placeholder = { Text(stringResource(R.string.field_monthly_rent_placeholder)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("input_monthly_rent"),
              )
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedTextField(
            value = areaSqFtText,
            onValueChange = { areaSqFtText = it.filter(Char::isDigit).take(7) },
            label = { Text("Area (sq.ft) *") },
            placeholder = { Text("e.g. 1200") },
            suffix = { Text("sq.ft") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("input_area_sqft"),
          )

          if (selectedCategory.isResidential) {
            OutlinedTextField(
              value = bedroomsText,
              onValueChange = { bedroomsText = it.filter(Char::isDigit).take(2) },
              label = { Text("BHK") },
              placeholder = { Text("e.g. 2") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.width(116.dp).testTag("input_bedrooms"),
            )
          }
        }

        // Building Details (Building Age + Lift Yes/No) — shown for every property
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
          modifier = Modifier.fillMaxWidth().testTag("building_details_section"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(14.dp),
          ) {
            Text(
              text = stringResource(R.string.section_building_details),
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = BrokerIndigo,
            )

            OutlinedTextField(
              value = buildingAgeText,
              onValueChange = { buildingAgeText = it.take(40) },
              label = { Text(stringResource(R.string.field_building_age_label)) },
              placeholder = { Text(stringResource(R.string.field_building_age_placeholder)) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("input_building_age"),
            )

            val agePresets = remember { listOf("New", "1-5 Years", "5-10 Years", "10+ Years") }
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              agePresets.forEach { preset ->
                val isPresetSelected = buildingAgeText.equals(preset, ignoreCase = true)
                FilterChip(
                  selected = isPresetSelected,
                  onClick = { buildingAgeText = preset },
                  label = { Text(preset) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerIndigo,
                      selectedLabelColor = Color.White,
                    ),
                )
              }
            }

            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Elevator,
                  contentDescription = null,
                  tint = BrokerIndigo,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(R.string.field_lift_label),
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                  selected = hasLift,
                  onClick = { hasLift = true },
                  label = { Text(stringResource(R.string.option_yes)) },
                  leadingIcon =
                    if (hasLift) {
                      {
                        Icon(
                          imageVector = Icons.Filled.Check,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    } else null,
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerGreen,
                      selectedLabelColor = Color.White,
                      selectedLeadingIconColor = Color.White,
                    ),
                  modifier = Modifier.testTag("lift_yes_chip"),
                )
                FilterChip(
                  selected = !hasLift,
                  onClick = { hasLift = false },
                  label = { Text(stringResource(R.string.option_no)) },
                  leadingIcon =
                    if (!hasLift) {
                      {
                        Icon(
                          imageVector = Icons.Filled.Check,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    } else null,
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = BrokerIndigo,
                      selectedLabelColor = Color.White,
                      selectedLeadingIconColor = Color.White,
                    ),
                  modifier = Modifier.testTag("lift_no_chip"),
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = location,
          onValueChange = { location = it.take(120) },
          label = { Text(stringResource(R.string.field_address_label)) },
          placeholder = { Text(stringResource(R.string.field_address_placeholder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("input_location"),
        )

        // Pin Code, City & State (Auto-fetched from Indian Pin Code)
        OutlinedTextField(
          value = pinCodeText,
          onValueChange = { raw ->
            pinCodeText = raw.filter(Char::isDigit).take(6)
          },
          label = { Text(stringResource(R.string.field_pincode_label)) },
          placeholder = { Text(stringResource(R.string.field_pincode_placeholder)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          trailingIcon = {
            when {
              isLookingUpPin -> {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = BrokerIndigo,
                  modifier = Modifier.size(18.dp),
                )
              }
              pinLookupMatched -> {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Pin code verified",
                  tint = BrokerGreen,
                  modifier = Modifier.size(20.dp),
                )
              }
              pinCodeText.length == 6 -> {
                IconButton(
                  onClick = {
                    scope.launch {
                      isLookingUpPin = true
                      val result = PinCodeLookupService.lookup(context, pinCodeText)
                      isLookingUpPin = false
                      if (result != null) {
                        if (result.city.isNotBlank()) cityText = result.city.take(80)
                        if (result.state.isNotBlank()) stateText = result.state.take(80)
                        pinLookupMatched = true
                        pinLookupStatus =
                          listOf(result.locality, result.city, result.state)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString(", ")
                      } else {
                        pinLookupMatched = false
                        pinLookupStatus = "Pin code not found — you can enter City & State manually."
                      }
                    }
                  },
                ) {
                  Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.pincode_lookup_cd),
                    tint = BrokerIndigo,
                  )
                }
              }
            }
          },
          supportingText =
            if (isLookingUpPin || pinLookupStatus != null) {
              {
                Text(
                  text =
                    if (isLookingUpPin) stringResource(R.string.pincode_fetching)
                    else pinLookupStatus.orEmpty(),
                  color =
                    when {
                      isLookingUpPin -> BrokerIndigo
                      pinLookupMatched -> BrokerGreen
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
              }
            } else {
              null
            },
          modifier = Modifier.fillMaxWidth().testTag("input_pincode"),
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedTextField(
            value = cityText,
            onValueChange = { cityText = it.take(80) },
            label = { Text(stringResource(R.string.field_city_label)) },
            placeholder = { Text(stringResource(R.string.field_city_placeholder)) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("input_city"),
          )
          OutlinedTextField(
            value = stateText,
            onValueChange = { stateText = it.take(80) },
            label = { Text(stringResource(R.string.field_state_label)) },
            placeholder = { Text(stringResource(R.string.field_state_placeholder)) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("input_state"),
          )
        }

        // Optional Map Location Picker
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedButton(
            onClick = { showMapPicker = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_location_on_map_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Map,
              contentDescription = null,
              tint = BrokerIndigo,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text =
                stringResource(
                  if (pickedGeoPoint == null) R.string.map_picker_button_add
                  else R.string.map_picker_button_change
                ),
              color = BrokerIndigo,
              fontWeight = FontWeight.SemiBold,
            )
          }

          pickedGeoPoint?.let { pinned ->
            Surface(
              color = BrokerGreen.copy(alpha = 0.12f),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("picked_map_pin_badge"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = BrokerGreen,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text =
                      String.format(
                        Locale.US,
                        "Map pin set (%.5f, %.5f)",
                        pinned.latitude,
                        pinned.longitude,
                      ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = BrokerGreen,
                  )
                }
                IconButton(
                  onClick = { pickedGeoPoint = null },
                  modifier = Modifier.size(48.dp).testTag("clear_map_pin_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.map_picker_clear_cd),
                    tint = BrokerGreen,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = ownerName,
          onValueChange = { ownerName = it.take(80) },
          label = { Text("Owner Name *") },
          placeholder = { Text("Your full name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("input_owner_name"),
        )

        OutlinedTextField(
          value = contactPhone,
          onValueChange = { contactPhone = it.take(20) },
          label = { Text("Contact Number *") },
          placeholder = { Text("9876543210") },
          supportingText = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text("Protected in private Firestore Vault until unlocked")
            }
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("input_contact_phone"),
        )

        // Single Unified Media Upload Section (Photos + Video together, 0–5 photos optional, 8 MB limit)
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("unified_media_section"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = "Photos & Video (Optional)",
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                  color = BrokerIndigo,
                )
                Surface(
                  color = BrokerGreen.copy(alpha = 0.13f),
                  shape = RoundedCornerShape(6.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Compress,
                      contentDescription = null,
                      tint = BrokerGreen,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = stringResource(R.string.auto_compressor_badge),
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrokerGreen,
                    )
                  }
                }
              }
              Text(
                text = "$usedMbText / 8.00 MB",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color =
                  if (usageFraction > 0.9f) MaterialTheme.colorScheme.error
                  else BrokerDeepPurple,
              )
            }

            LinearProgressIndicator(
              progress = { usageFraction },
              color =
                if (usageFraction > 0.9f) MaterialTheme.colorScheme.error
                else BrokerDeepPurple,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
            )

            Button(
              onClick = {
                unifiedMediaPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                )
              },
              enabled = !isCompressingMedia && currentTotalBytes < PropertyMediaLimits.MAX_TOTAL_BYTES,
              shape = MaterialTheme.shapes.small,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = BrokerDeepPurple,
                  contentColor = Color.White,
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_media_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.PermMedia,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                if (isCompressingMedia) "Compressing Media…"
                else "Select Photos & Video from Gallery"
              )
            }

            if (isCompressingMedia) {
              Surface(
                color = BrokerDeepPurple.copy(alpha = 0.09f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("media_compression_progress_card"),
              ) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CircularProgressIndicator(
                      color = BrokerDeepPurple,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = compressionStatusText ?: stringResource(R.string.compressing_photos_status),
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = BrokerIndigo,
                    )
                  }
                  val pct = videoCompressionProgress
                  if (pct != null) {
                    LinearProgressIndicator(
                      progress = { (pct / 100f).coerceIn(0f, 1f) },
                      color = BrokerGreen,
                      trackColor = MaterialTheme.colorScheme.surfaceVariant,
                      modifier =
                        Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                    )
                  } else {
                    LinearProgressIndicator(
                      color = BrokerGreen,
                      trackColor = MaterialTheme.colorScheme.surfaceVariant,
                      modifier =
                        Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                    )
                  }
                }
              }
            }

            if (!isCompressingMedia &&
              currentOriginalBytes > currentTotalBytes &&
              currentOriginalBytes > 0L
            ) {
              val savedPct =
                (((currentOriginalBytes - currentTotalBytes) * 100.0) / currentOriginalBytes)
                  .roundToInt()
                  .coerceIn(1, 99)
              Surface(
                color = BrokerGreen.copy(alpha = 0.11f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("media_compression_savings_banner"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = BrokerGreen,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text =
                      "Auto-compressed: ${formatShortSize(currentOriginalBytes)} → ${formatShortSize(currentTotalBytes)} ($savedPct% smaller)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = BrokerGreen,
                  )
                }
              }
            }

            Text(
              text =
                "Photos: ${selectedPhotos.size}/${PropertyMediaLimits.MAX_PHOTOS} • Video: ${if (selectedVideo != null) "1/1" else "0/1"} • ${stringResource(R.string.auto_compressor_hint)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (mediaNotice != null) {
              Text(
                text = mediaNotice ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }

            if (selectedPhotos.isNotEmpty()) {
              LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
              ) {
                itemsIndexed(
                  items = selectedPhotos,
                  key = { _, attachment -> attachment.sourceUri },
                  contentType = { _, _ -> "selected_photo" },
                ) { idx, attachment ->
                  Box(modifier = Modifier.size(96.dp)) {
                    PropertyPhotoImage(
                      photoKey = attachment.key,
                      contentDescription = "Selected property photo ${idx + 1}",
                      modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                    )
                    Surface(
                      color = Color.Black.copy(alpha = 0.65f),
                      shape = CircleShape,
                      modifier =
                        Modifier.align(Alignment.TopEnd)
                          .padding(4.dp)
                          .size(26.dp)
                          .clickable { selectedPhotos.removeAt(idx) },
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Filled.Close,
                          contentDescription = "Remove photo",
                          tint = Color.White,
                          modifier = Modifier.size(14.dp),
                        )
                      }
                    }
                    Surface(
                      color = Color.Black.copy(alpha = 0.65f),
                      shape = RoundedCornerShape(6.dp),
                      modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                    ) {
                      Text(
                        text = formatShortSize(attachment.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
              }
            }

            selectedVideo?.let { video ->
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Videocam,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text =
                        if (video.originalBytes > video.sizeBytes) {
                          "Video compressed: ${formatShortSize(video.originalBytes)} → ${formatShortSize(video.sizeBytes)}"
                        } else {
                          "Video selected (${formatShortSize(video.sizeBytes)})"
                        },
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                  IconButton(
                    onClick = { selectedVideo = null },
                    modifier = Modifier.size(48.dp).testTag("remove_video_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "Remove video",
                      tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                  }
                }
              }
            }
          }
        }

        if (validationError != null) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = validationError ?: "",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        if (requiresPremiumGate) {
          Surface(
            color = BrokerDeepPurple.copy(alpha = 0.09f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BrokerDeepPurple.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth().testTag("save_property_fee_notice"),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth().padding(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  color = BrokerDeepPurple.copy(alpha = 0.16f),
                  shape = CircleShape,
                  modifier = Modifier.size(30.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.WorkspacePremium,
                      contentDescription = null,
                      tint = BrokerDeepPurple,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                Text(
                  text =
                    if (activeListingType == ListingType.SALE)
                      "Compulsory Sale Listing Fee: ₹$requiredFeeInr (UPI)"
                    else
                      "Compulsory ${activeListingType.label} Listing Fee: ₹$requiredFeeInr (UPI)",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = BrokerIndigo,
                )
              }
              Text(
                text =
                  "When you tap Save Property, the live UPI Payment Tracker (${UpiPaymentHelper.MERCHANT_NAME}) will open. Your property will only be saved after UPI confirms payment SUCCESS.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
              )
              OutlinedButton(
                onClick = onOpenPremium,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp),
              ) {
                Text("View Plans & Pricing", color = BrokerIndigo, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }

        Spacer(Modifier.height(4.dp))

        val validateForm: () -> Boolean = {
          val cleanTitle = title.trim()
          val cleanLoc = location.trim()
          val cleanOwner = ownerName.trim()
          val cleanPhone = contactPhone.trim()
          val price = priceText.toLongOrNull() ?: 0L
          val areaSqFt = areaSqFtText.toLongOrNull() ?: 0L
          val cleanPinCode = pinCodeText.trim().filter(Char::isDigit).take(6)
          val photoCount = selectedPhotos.size
          val totalBytes =
            selectedPhotos.sumOf { it.sizeBytes } + (selectedVideo?.sizeBytes ?: 0L)

          validationError =
            when {
              cleanTitle.length < 3 -> "Please enter a title (at least 3 characters)."
              price <= 0L -> "Please enter a valid amount in ₹."
              areaSqFt !in 1L..1_000_000L -> "Please enter a valid area in sq.ft (1 to 10,00,000)."
              cleanLoc.length < 2 -> "Please enter a valid address."
              cleanPinCode.isNotEmpty() && !PinCodeLookupService.isValidIndianPinCode(cleanPinCode) ->
                "Please enter a valid 6-digit Pin Code (or leave blank)."
              cleanOwner.isEmpty() -> "Please enter owner name."
              cleanPhone.length < 7 -> "Please enter a valid contact number."
              photoCount > PropertyMediaLimits.MAX_PHOTOS ->
                "Maximum ${PropertyMediaLimits.MAX_PHOTOS} photos allowed per property."
              (selectedVideo?.sizeBytes ?: 0L) > PropertyMediaEncoder.MAX_CLOUD_VIDEO_RAW_BYTES ->
                "Walkthrough video must be 6.00 MB or smaller."
              totalBytes > PropertyMediaLimits.MAX_TOTAL_BYTES ->
                "Combined photos & video exceed the 8.00 MB limit."
              else -> null
            }
          validationError == null
        }

        val launchPropertySubmission: () -> Unit = {
          if (!isPreparingSubmission) {
            val cleanTitle = title.trim()
            val cleanLoc = location.trim()
            val cleanOwner = ownerName.trim()
            val cleanPhone = contactPhone.trim()
            val price = priceText.toLongOrNull() ?: 0L
            val areaSqFt = areaSqFtText.toLongOrNull() ?: 0L
            val bedrooms =
              if (selectedCategory.isResidential) {
                (bedroomsText.toLongOrNull() ?: 0L).coerceIn(0L, 20L)
              } else {
                0L
              }
            val cleanPinCode = pinCodeText.trim().filter(Char::isDigit).take(6)
            val cleanCity = cityText.trim().take(80)
            val cleanState = stateText.trim().take(80)
            val rawPhotoUris = selectedPhotos.map { it.key }
            val rawVideoUri = selectedVideo?.key ?: ""
            val descSnapshot = description.trim()
            val floorSnapshot =
              if (activeListingType == ListingType.RENT || activeListingType == ListingType.HEAVY_DEPOSIT) {
                floorText.trim().take(40)
              } else {
                ""
              }
            val depositSnapshot =
              if (activeListingType == ListingType.RENT) depositText.toLongOrNull() else null
            val monthlyRentSnapshot =
              if (activeListingType == ListingType.HEAVY_DEPOSIT) monthlyRentText.toLongOrNull() else null
            val buildingAgeSnapshot = buildingAgeText.trim().take(40)
            val hasLiftSnapshot = hasLift
            val pinnedSnapshot = pickedGeoPoint
            val geocodeQuery =
              PropertyFormatters.formatFullLocation(cleanLoc, cleanCity, cleanState, cleanPinCode)
                .ifBlank { cleanLoc }

            scope.launch {
              isPreparingSubmission = true
              val encodedPhotos =
                rawPhotoUris.mapNotNull { rawKey ->
                  PropertyMediaEncoder.encodePhotoToDataUri(context, rawKey)
                }
              val encodedVideo =
                if (rawVideoUri.isNotBlank()) {
                  PropertyMediaEncoder.encodeVideoToChunks(context, rawVideoUri)
                } else {
                  null
                }
              if (rawVideoUri.isNotBlank() && encodedVideo == null) {
                isPreparingSubmission = false
                validationError =
                  "Selected video could not be processed (ensure it is under 6 MB)."
                return@launch
              }
              val geo = pinnedSnapshot ?: LocationResolver.geocodeLocation(context, geocodeQuery)
              val finalBytes =
                (encodedPhotos.sumOf { it.length.toLong() } + (encodedVideo?.totalBytes ?: 0L))
                  .coerceAtMost(PropertyMediaLimits.MAX_TOTAL_BYTES)
              isPreparingSubmission = false
              onSubmit(
                cleanTitle,
                descSnapshot,
                price,
                cleanLoc,
                cleanOwner,
                cleanPhone,
                defaultEmail,
                true,
                activeListingType,
                selectedCategory,
                bedrooms,
                areaSqFt,
                encodedPhotos,
                if (encodedVideo != null) {
                  PropertyMediaEncoder.buildFirestoreVideoLabel(
                    encodedVideo.chunks.size,
                    encodedVideo.mimeType,
                  )
                } else {
                  ""
                },
                finalBytes,
                geo.latitude,
                geo.longitude,
                floorSnapshot,
                depositSnapshot,
                monthlyRentSnapshot,
                buildingAgeSnapshot,
                hasLiftSnapshot,
                cleanPinCode,
                cleanCity,
                cleanState,
                encodedVideo?.chunks ?: emptyList(),
                encodedVideo?.mimeType ?: "video/mp4",
              )
            }
          }
        }

        Button(
          onClick = {
            if (!validateForm() || isPreparingSubmission || isCompressingMedia || isSubmitting) return@Button
            if (effectiveRequiresGate) {
              // Payment required on Save Property: open strict UPI payment tracker; NEVER save unpaid
              showSavePaymentDialog = true
            } else {
              launchPropertySubmission()
            }
          },
          enabled = !isSubmitting && !isPreparingSubmission && !isCompressingMedia,
          shape = MaterialTheme.shapes.small,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (effectiveRequiresGate) BrokerDeepPurple else BrokerBlue,
              contentColor = Color.White,
            ),
          modifier = Modifier.fillMaxWidth().height(56.dp).testTag("save_property_button"),
        ) {
          if (isSubmitting || isPreparingSubmission) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
              if (isPreparingSubmission) "Preparing Media & Location..." else "Saving Property...",
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
          } else {
            Text(
              text =
                if (effectiveRequiresGate) "Pay ₹$requiredFeeInr & Save Property"
                else "Save Property",
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Spacer(Modifier.height(16.dp))

        if (showSavePaymentDialog) {
          UpiPaymentDialog(
            purpose = listingPaymentPurpose,
            isSubmitting = isSubmitting || isPreparingSubmission,
            actionDescription =
              "Complete verified ₹$requiredFeeInr UPI payment to save & publish your ${activeListingType.label} property. Unpaid or cancelled properties are NOT saved.",
            onDismiss = { showSavePaymentDialog = false },
            onConfirmPayment = { verifiedRef ->
              onPayListingFee(activeListingType, verifiedRef) {
                showSavePaymentDialog = false
                launchPropertySubmission()
              }
            },
          )
        }
      }
    }
  }

  if (showMapPicker) {
    MapLocationPickerDialog(
      initialPoint = pickedGeoPoint,
      initialQuery = location,
      onDismiss = { showMapPicker = false },
      onConfirm = { point, resolvedLocality ->
        pickedGeoPoint = point
        if (location.isBlank() && !resolvedLocality.isNullOrBlank()) {
          location = resolvedLocality.take(120)
        }
        showMapPicker = false
      },
    )
  }
}

private fun queryUriSizeBytes(context: Context, uri: Uri, isVideo: Boolean): Long {
  val queriedSize =
    runCatching {
      context.contentResolver
        .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (sizeIdx >= 0 && cursor.moveToFirst() && !cursor.isNull(sizeIdx)) {
            cursor.getLong(sizeIdx)
          } else {
            -1L
          }
        }
        ?: -1L
    }.getOrDefault(-1L)

  if (queriedSize > 0L) return queriedSize

  val descriptorSize =
    runCatching {
      context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }.getOrDefault(-1L)

  if (descriptorSize > 0L) return descriptorSize

  return if (isVideo) 1_500_000L else 250_000L
}

private fun formatBytesAsMb(bytes: Long): String {
  val mb = bytes / (1024.0 * 1024.0)
  return String.format(Locale.US, "%.2f", mb)
}

private fun formatShortSize(bytes: Long): String {
  return if (bytes >= 1024L * 1024L) {
    String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
  } else {
    "${(bytes / 1024L).coerceAtLeast(1L)} KB"
  }
}
