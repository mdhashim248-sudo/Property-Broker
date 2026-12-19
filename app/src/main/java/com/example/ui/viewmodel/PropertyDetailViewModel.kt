package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.PlayableVideo
import com.example.data.PremiumSchedule
import com.example.data.PropertyMediaEncoder
import com.example.data.PropertyRepository
import com.example.data.UiState
import com.example.data.extractFirestoreErrorMessage
import com.example.data.model.ListingStatus
import com.example.data.model.PremiumMembership
import com.example.data.model.PropertyContact
import com.example.data.model.PropertyListing
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PropertyDetailViewModel(
  private val propertyRepository: PropertyRepository,
  private val chatRepository: ChatRepository,
  private val currentUserId: String,
  private val propertyId: String,
) : ViewModel() {

  val propertyState: StateFlow<UiState<PropertyListing?>> =
    propertyRepository
      .observeProperty(propertyId)
      .map<PropertyListing?, UiState<PropertyListing?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing property $propertyId", root)
        emit(UiState.Error(extractFirestoreErrorMessage(root, "Failed to load property.")))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val membership: StateFlow<PremiumMembership?> =
    propertyRepository
      .observeMembership(currentUserId)
      .catch { emit(null) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  private val unlockedIds: StateFlow<Set<String>> =
    propertyRepository
      .observeUnlockedPropertyIds(currentUserId)
      .catch { emit(emptySet()) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val hasMapAccess: StateFlow<Boolean> =
    combine(propertyState, membership) { propState, pass ->
        val prop = (propState as? UiState.Success)?.data
        val isOwner = prop?.ownerId == currentUserId
        PremiumSchedule.canViewMap(isOwner = isOwner, membership = pass)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = PremiumSchedule.isFreeHoldPeriod(),
      )

  val hasContactAccess: StateFlow<Boolean> =
    combine(propertyState, unlockedIds) { propState, unlocks ->
        val prop = (propState as? UiState.Success)?.data
        val isOwner = prop?.ownerId == currentUserId
        val isUnlocked = propertyId in unlocks
        PremiumSchedule.canViewContact(isOwner = isOwner, isUnlocked = isUnlocked)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = false,
      )

  private val _protectedContact = MutableStateFlow<PropertyContact?>(null)
  val protectedContact: StateFlow<PropertyContact?> = _protectedContact.asStateFlow()

  private val _contactLoading = MutableStateFlow(false)
  val contactLoading: StateFlow<Boolean> = _contactLoading.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _previewBuyerMode = MutableStateFlow(false)
  val previewBuyerMode: StateFlow<Boolean> = _previewBuyerMode.asStateFlow()

  private val _pendingExternalVideo = MutableStateFlow<PlayableVideo?>(null)
  val pendingExternalVideo: StateFlow<PlayableVideo?> = _pendingExternalVideo.asStateFlow()

  private val _inAppFallbackVideo = MutableStateFlow<PlayableVideo?>(null)
  val inAppFallbackVideo: StateFlow<PlayableVideo?> = _inAppFallbackVideo.asStateFlow()

  private val _videoLoading = MutableStateFlow(false)
  val videoLoading: StateFlow<Boolean> = _videoLoading.asStateFlow()

  init {
    viewModelScope.launch {
      hasContactAccess.collect { unlocked ->
        if (unlocked) {
          fetchProtectedContact()
        } else {
          _protectedContact.value = null
        }
      }
    }
  }

  fun toggleBuyerPreview() {
    _previewBuyerMode.value = !_previewBuyerMode.value
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun fetchProtectedContact() {
    viewModelScope.launch {
      _contactLoading.value = true
      propertyRepository
        .getProtectedContact(propertyId)
        .onSuccess { contact -> _protectedContact.value = contact }
        .onFailure { err ->
          _statusMessage.value =
            extractFirestoreErrorMessage(err, "Contact locked in security vault.")
        }
      _contactLoading.value = false
    }
  }

  fun revealContactWithBuyerPass() {
    viewModelScope.launch {
      _contactLoading.value = true
      propertyRepository
        .revealContactUsingBuyerPass(currentUserId, propertyId)
        .onSuccess { ref ->
          _statusMessage.value = "Owner contact unlocked ($ref)."
          fetchProtectedContact()
        }
        .onFailure { err ->
          _statusMessage.value =
            extractFirestoreErrorMessage(err, "Unable to unlock owner contact.")
        }
      _contactLoading.value = false
    }
  }

  fun purchaseBuyerPass999(referenceCode: String) {
    viewModelScope.launch {
      _contactLoading.value = true
      propertyRepository
        .purchaseBuyerPass999(currentUserId, referenceCode)
        .onSuccess { ref ->
          _statusMessage.value =
            "₹999 1-Month Buyer Pass activated ($ref)! Map unlocked — tap Reveal Contact to view owner phone."
        }
        .onFailure { err ->
          _statusMessage.value = extractFirestoreErrorMessage(err, "Pass activation failed.")
        }
      _contactLoading.value = false
    }
  }

  fun purchaseExtraContacts499(referenceCode: String) {
    viewModelScope.launch {
      _contactLoading.value = true
      propertyRepository
        .purchaseExtraContacts499(currentUserId, referenceCode)
        .onSuccess { ref ->
          _statusMessage.value =
            "₹499 top-up confirmed ($ref)! +10 extra owner contacts added to your monthly pass."
        }
        .onFailure { err ->
          _statusMessage.value = extractFirestoreErrorMessage(err, "Top-up failed.")
        }
      _contactLoading.value = false
    }
  }

  fun updateListingStatus(status: ListingStatus) {
    viewModelScope.launch {
      propertyRepository
        .updatePropertyStatus(propertyId, status)
        .onSuccess { _statusMessage.value = "Property marked as ${status.label}." }
        .onFailure { err ->
          _statusMessage.value = extractFirestoreErrorMessage(err, "Failed to update status.")
        }
    }
  }

  fun openChatWithOwner(
    property: PropertyListing,
    buyerName: String,
    onChatReady: (String) -> Unit,
  ) {
    viewModelScope.launch {
      chatRepository
        .getOrCreateChat(property, currentUserId, buyerName)
        .onSuccess { chatId -> onChatReady(chatId) }
        .onFailure { err ->
          _statusMessage.value = extractFirestoreErrorMessage(err, "Unable to start chat.")
        }
    }
  }

  fun loadWalkthroughVideo(context: Context, property: PropertyListing) {
    if (_videoLoading.value) return
    val label = property.videoLabel.trim()
    if (!property.hasVideo || label.isEmpty()) {
      _statusMessage.value = "No walkthrough video attached to this property."
      return
    }

    val appContext = context.applicationContext

    if (label.startsWith("https://", ignoreCase = true)) {
      _pendingExternalVideo.value =
        PlayableVideo(
          uri = Uri.parse(label),
          mimeType = PropertyMediaEncoder.normalizeVideoMimeType(null, label),
          title = property.title,
        )
      return
    }

    if (label.startsWith("content://", ignoreCase = true)) {
      viewModelScope.launch {
        _videoLoading.value = true
        val parsed = Uri.parse(label)
        val readable =
          runCatching {
            appContext.contentResolver.openAssetFileDescriptor(parsed, "r")?.use { true } ?: false
          }.getOrDefault(false)
        if (readable) {
          val mimeType =
            PropertyMediaEncoder.normalizeVideoMimeType(
              appContext.contentResolver.getType(parsed),
              label,
            )
          val cachedFile =
            PropertyMediaEncoder.copyContentUriToCacheFile(
              context = appContext,
              propertyId = property.id,
              sourceUri = parsed,
              mimeType = mimeType,
            )
          val shareableUri =
            if (cachedFile != null) {
              runCatching { PropertyMediaEncoder.getShareableVideoUri(appContext, cachedFile) }
                .getOrElse { parsed }
            } else {
              parsed
            }
          _pendingExternalVideo.value =
            PlayableVideo(
              uri = shareableUri,
              mimeType = mimeType,
              title = property.title,
            )
        } else {
          _statusMessage.value =
            "This older video was stored locally on the uploader's device and is unavailable here."
        }
        _videoLoading.value = false
      }
      return
    }

    if (PropertyMediaEncoder.isFirestoreChunkedVideo(label)) {
      viewModelScope.launch {
        _videoLoading.value = true
        val expectedMime = PropertyMediaEncoder.parseFirestoreVideoMimeType(label)
        val cachedFile =
          PropertyMediaEncoder.findCachedVideoFile(
            context = appContext,
            propertyId = property.id,
            mimeType = expectedMime,
          )
        if (cachedFile != null) {
          val shareableUri =
            runCatching { PropertyMediaEncoder.getShareableVideoUri(appContext, cachedFile) }
              .getOrNull()
          if (shareableUri != null) {
            _pendingExternalVideo.value =
              PlayableVideo(
                uri = shareableUri,
                mimeType = PropertyMediaEncoder.normalizeVideoMimeType(expectedMime, cachedFile.name),
                title = property.title,
              )
            _videoLoading.value = false
            return@launch
          }
        }

        propertyRepository
          .fetchPropertyVideoChunks(property.id)
          .onSuccess { (rawMimeType, chunks) ->
            if (chunks.isEmpty()) {
              _statusMessage.value = "Walkthrough video could not be found."
            } else {
              val mimeType = PropertyMediaEncoder.normalizeVideoMimeType(rawMimeType)
              val file =
                PropertyMediaEncoder.decodeVideoChunksToCacheFile(
                  context = appContext,
                  propertyId = property.id,
                  chunks = chunks,
                  mimeType = mimeType,
                )
              if (file != null) {
                val shareableUri =
                  runCatching { PropertyMediaEncoder.getShareableVideoUri(appContext, file) }
                    .getOrNull()
                if (shareableUri != null) {
                  _pendingExternalVideo.value =
                    PlayableVideo(
                      uri = shareableUri,
                      mimeType = mimeType,
                      title = property.title,
                    )
                } else {
                  _statusMessage.value = "Unable to prepare walkthrough video for playback."
                }
              } else {
                _statusMessage.value = "Unable to prepare walkthrough video for playback."
              }
            }
          }
          .onFailure { err ->
            _statusMessage.value =
              extractFirestoreErrorMessage(err, "Failed to load walkthrough video.")
          }
        _videoLoading.value = false
      }
      return
    }

    _statusMessage.value = "Walkthrough video format is not supported on this device."
  }

  fun consumePendingExternalVideo() {
    _pendingExternalVideo.value = null
  }

  fun showInAppFallbackVideo(video: PlayableVideo) {
    _inAppFallbackVideo.value = video
  }

  fun dismissVideoPlayer() {
    _inAppFallbackVideo.value = null
  }

  private companion object {
    const val TAG = "PropertyDetailVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
