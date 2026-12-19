package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.PropertyRepository
import com.example.data.UiState
import com.example.data.extractFirestoreErrorMessage
import com.example.data.model.ListingStatus
import com.example.data.model.ListingType
import com.example.data.model.PaymentMethod
import com.example.data.model.PremiumMembership
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyChat
import com.example.data.model.PropertyListing
import com.example.data.model.PropertySearchMatcher
import com.example.data.model.ReferralCodeInfo
import com.example.data.model.ReferralInstallRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MarketplaceFilter(
  val searchQuery: String = "",
  val listingType: ListingType? = null,
  val category: PropertyCategory? = null,
  val minPrice: Long? = null,
  val maxPrice: Long? = null,
  val favoritesOnly: Boolean = false,
)

class MarketplaceViewModel(
  private val propertyRepository: PropertyRepository,
  private val chatRepository: ChatRepository,
  val currentUserId: String,
) : ViewModel() {

  private val _filter = MutableStateFlow(MarketplaceFilter())
  val filter: StateFlow<MarketplaceFilter> = _filter.asStateFlow()

  private val _actionBanner = MutableStateFlow<String?>(null)
  val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

  private val _isSubmitting = MutableStateFlow(false)
  val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

  private val _extraActiveProperties = MutableStateFlow<List<PropertyListing>>(emptyList())
  private val _lastActiveCursor = MutableStateFlow<DocumentSnapshot?>(null)
  private val _hasMoreActiveProperties = MutableStateFlow(true)
  val hasMoreActiveProperties: StateFlow<Boolean> = _hasMoreActiveProperties.asStateFlow()
  private val _isLoadingMoreProperties = MutableStateFlow(false)
  val isLoadingMoreProperties: StateFlow<Boolean> = _isLoadingMoreProperties.asStateFlow()
  private var lastLiveCursor: DocumentSnapshot? = null

  val userProfile: StateFlow<UserProfile?> =
    propertyRepository
      .observeUserProfile(currentUserId)
      .catch { error ->
        unwrapFirestoreOrThrow(error, "userProfile")
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val activePropertiesState: StateFlow<UiState<List<PropertyListing>>> =
    propertyRepository
      .observeActiveProperties()
      .map<List<PropertyListing>, UiState<List<PropertyListing>>> { UiState.Success(it) }
      .catch { error ->
        val root = unwrapFirestoreOrThrow(error, "activeProperties")
        emit(UiState.Error(extractFirestoreErrorMessage(root, "Failed to load properties.")))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val myPropertiesState: StateFlow<UiState<List<PropertyListing>>> =
    propertyRepository
      .observeMyProperties(currentUserId)
      .map<List<PropertyListing>, UiState<List<PropertyListing>>> { UiState.Success(it) }
      .catch { error ->
        val root = unwrapFirestoreOrThrow(error, "myProperties")
        emit(UiState.Error(extractFirestoreErrorMessage(root, "Failed to load your listings.")))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val favoriteIds: StateFlow<Set<String>> =
    propertyRepository
      .observeFavoriteIds(currentUserId)
      .catch { error ->
        unwrapFirestoreOrThrow(error, "favorites")
        emit(emptySet())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val unlockedPropertyIds: StateFlow<Set<String>> =
    propertyRepository
      .observeUnlockedPropertyIds(currentUserId)
      .catch { error ->
        unwrapFirestoreOrThrow(error, "unlocks")
        emit(emptySet())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val membership: StateFlow<PremiumMembership?> =
    propertyRepository
      .observeMembership(currentUserId)
      .catch { error ->
        unwrapFirestoreOrThrow(error, "membership")
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val myChatsState: StateFlow<UiState<List<PropertyChat>>> =
    chatRepository
      .observeMyChats(currentUserId)
      .map<List<PropertyChat>, UiState<List<PropertyChat>>> { UiState.Success(it) }
      .catch { error ->
        val root = unwrapFirestoreOrThrow(error, "chats")
        emit(UiState.Error(extractFirestoreErrorMessage(root, "Failed to load chats.")))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val filteredPropertiesState: StateFlow<UiState<List<PropertyListing>>> =
    combine(activePropertiesState, _extraActiveProperties, _filter, favoriteIds) { state, extra, filterVal, favs ->
        when (state) {
          is UiState.Loading -> UiState.Loading
          is UiState.Error -> state
          is UiState.Success -> {
            val seenIds = HashSet<String>(state.data.size + extra.size)
            val merged = buildList {
              state.data.forEach { if (seenIds.add(it.id)) add(it) }
              extra.forEach { if (seenIds.add(it.id)) add(it) }
            }
            val filtered =
              merged.filter { item ->
                val matchesType =
                  filterVal.listingType == null || item.listingType == filterVal.listingType.name
                val matchesCat =
                  filterVal.category == null || item.propertyCategory == filterVal.category.name
                val matchesMin = filterVal.minPrice == null || item.price >= filterVal.minPrice
                val matchesMax = filterVal.maxPrice == null || item.price <= filterVal.maxPrice
                val matchesFav = !filterVal.favoritesOnly || item.id in favs
                val matchesQuery = PropertySearchMatcher.matches(item, filterVal.searchQuery)
                matchesType && matchesCat && matchesMin && matchesMax && matchesFav && matchesQuery
              }
            UiState.Success(filtered)
          }
        }
      }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  @OptIn(ExperimentalCoroutinesApi::class)
  val myReferralCodeInfo: StateFlow<ReferralCodeInfo?> =
    userProfile
      .flatMapLatest { profile ->
        val code = profile?.referralCode?.trim().orEmpty()
        if (code.length >= 4) propertyRepository.observeReferralCodeInfo(code)
        else flowOf(null)
      }
      .catch { error ->
        unwrapFirestoreOrThrow(error, "referralCodeInfo")
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val myReferrals: StateFlow<List<ReferralInstallRecord>> =
    propertyRepository
      .observeMyReferrals(currentUserId)
      .catch { error ->
        unwrapFirestoreOrThrow(error, "myReferrals")
        emit(emptyList())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
      )

  fun ensureProfile(
    user: FirebaseUser,
    preferredDisplayName: String? = null,
    pendingReferralCode: String? = null,
    preferredCity: String? = null,
    preferredState: String? = null,
    preferredPinCode: String? = null,
    onReferralApplied: () -> Unit = {},
  ) {
    viewModelScope.launch {
      propertyRepository
        .ensureUserProfile(
          user = user,
          preferredDisplayName = preferredDisplayName,
          pendingReferralCode = pendingReferralCode,
          preferredCity = preferredCity,
          preferredState = preferredState,
          preferredPinCode = preferredPinCode,
        )
        .onSuccess { notice ->
          if (!notice.isNullOrBlank()) {
            _actionBanner.value = notice
            onReferralApplied()
          }
        }
    }
  }

  fun updateSearchQuery(query: String) {
    _filter.value = _filter.value.copy(searchQuery = query)
  }

  fun setListingTypeFilter(type: ListingType?) {
    _filter.value = _filter.value.copy(listingType = type)
  }

  fun setCategoryFilter(category: PropertyCategory?) {
    _filter.value = _filter.value.copy(category = category)
  }

  fun setPriceRange(minPrice: Long?, maxPrice: Long?) {
    _filter.value = _filter.value.copy(minPrice = minPrice, maxPrice = maxPrice)
  }

  fun toggleFavoritesOnly() {
    _filter.value = _filter.value.copy(favoritesOnly = !_filter.value.favoritesOnly)
  }

  fun setFavoritesOnly(enabled: Boolean) {
    _filter.value = _filter.value.copy(favoritesOnly = enabled)
  }

  fun resetFilters() {
    _filter.value = MarketplaceFilter()
  }

  fun clearBanner() {
    _actionBanner.value = null
  }

  fun loadMoreActiveProperties() {
    if (_isLoadingMoreProperties.value || !_hasMoreActiveProperties.value) return
    val currentLiveSize = (activePropertiesState.value as? UiState.Success)?.data?.size ?: 0
    if (currentLiveSize < PropertyRepository.DEFAULT_PAGE_SIZE.toInt() && _lastActiveCursor.value == null) {
      _hasMoreActiveProperties.value = false
      return
    }
    viewModelScope.launch {
      _isLoadingMoreProperties.value = true
      var cursor = _lastActiveCursor.value ?: lastLiveCursor
      if (cursor == null) {
        val firstPage = propertyRepository.fetchActivePropertiesPage(lastVisible = null)
        firstPage.onSuccess { (_, lastDoc) ->
          cursor = lastDoc
          lastLiveCursor = lastDoc
        }.onFailure { err ->
          _isLoadingMoreProperties.value = false
          _actionBanner.value = extractFirestoreErrorMessage(err, "Unable to load more properties.")
          return@launch
        }
      }
      if (cursor == null) {
        _hasMoreActiveProperties.value = false
        _isLoadingMoreProperties.value = false
        return@launch
      }
      propertyRepository
        .fetchActivePropertiesPage(lastVisible = cursor)
        .onSuccess { (nextItems, nextCursor) ->
          if (nextItems.isEmpty()) {
            _hasMoreActiveProperties.value = false
          } else {
            val existingIds = _extraActiveProperties.value.map { it.id }.toHashSet()
            _extraActiveProperties.value =
              _extraActiveProperties.value + nextItems.filter { it.id !in existingIds }
            _lastActiveCursor.value = nextCursor
            if (nextItems.size < PropertyRepository.DEFAULT_PAGE_SIZE.toInt()) {
              _hasMoreActiveProperties.value = false
            }
          }
        }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Unable to load more properties.")
        }
      _isLoadingMoreProperties.value = false
    }
  }

  fun toggleFavorite(propertyId: String) {
    val isFav = propertyId in favoriteIds.value
    viewModelScope.launch {
      propertyRepository.toggleFavorite(currentUserId, propertyId, isFav).onFailure { err ->
        _actionBanner.value = extractFirestoreErrorMessage(err, "Unable to update bookmark.")
      }
    }
  }

  fun updateUserRole(role: UserRole) {
    viewModelScope.launch {
      propertyRepository
        .updateUserRole(currentUserId, role)
        .onSuccess { _actionBanner.value = "Workspace mode updated to ${role.label}." }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Unable to update role.")
        }
    }
  }

  fun updateUserLocation(city: String, state: String, pinCode: String = "") {
    viewModelScope.launch {
      propertyRepository
        .updateUserLocation(currentUserId, city, state, pinCode)
        .onSuccess { _actionBanner.value = "Your City & State saved successfully." }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Unable to update location.")
        }
    }
  }

  fun seedStarterListings(ownerName: String, ownerEmail: String) {
    if (_isSubmitting.value) return
    viewModelScope.launch {
      _isSubmitting.value = true
      propertyRepository
        .seedStarterShowcaseListings(ownerName, ownerEmail)
        .onSuccess { count ->
          _actionBanner.value = "Added $count verified showcase properties to your catalog."
        }
        .onFailure { err ->
          _actionBanner.value =
            extractFirestoreErrorMessage(err, "Could not add showcase listings.")
        }
      _isSubmitting.value = false
    }
  }

  fun createProperty(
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
    latitude: Double? = null,
    longitude: Double? = null,
    floor: String = "",
    depositAmount: Long? = null,
    monthlyRent: Long? = null,
    buildingAge: String = "",
    hasLift: Boolean? = null,
    pinCode: String = "",
    city: String = "",
    state: String = "",
    videoChunks: List<String> = emptyList(),
    videoMimeType: String = "video/mp4",
    onCreated: (String) -> Unit,
  ) {
    if (_isSubmitting.value) return
    viewModelScope.launch {
      _isSubmitting.value = true
      propertyRepository
        .createProperty(
          title = title,
          description = description,
          price = price,
          location = location,
          ownerName = ownerName,
          contactPhone = contactPhone,
          contactEmail = contactEmail,
          whatsappEnabled = whatsappEnabled,
          listingType = listingType,
          category = category,
          bedrooms = bedrooms,
          areaSqFt = areaSqFt,
          photoKeys = photoKeys,
          videoLabel = videoLabel,
          totalMediaBytes = totalMediaBytes,
          latitude = latitude,
          longitude = longitude,
          floor = floor,
          depositAmount = depositAmount,
          monthlyRent = monthlyRent,
          buildingAge = buildingAge,
          hasLift = hasLift,
          pinCode = pinCode,
          city = city,
          state = state,
          videoChunks = videoChunks,
          videoMimeType = videoMimeType,
        )
        .onSuccess { propertyId ->
          _actionBanner.value = "Property published with PII Vault protection."
          onCreated(propertyId)
        }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Failed to publish property.")
        }
      _isSubmitting.value = false
    }
  }

  fun updatePropertyStatus(propertyId: String, status: ListingStatus) {
    viewModelScope.launch {
      propertyRepository
        .updatePropertyStatus(propertyId, status)
        .onSuccess { _actionBanner.value = "Listing marked as ${status.label}." }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Failed to update listing status.")
        }
    }
  }

  fun togglePropertyStatus(property: PropertyListing) {
    val next =
      if (property.status == ListingStatus.ACTIVE.name) ListingStatus.CLOSED
      else ListingStatus.ACTIVE
    updatePropertyStatus(property.id, next)
  }

  fun deleteProperty(propertyId: String) {
    viewModelScope.launch {
      propertyRepository
        .deleteProperty(propertyId)
        .onSuccess { _actionBanner.value = "Listing removed permanently." }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Failed to delete listing.")
        }
    }
  }

  fun redeemReferralCode(
    rawCode: String,
    userName: String,
    userEmail: String,
    onSuccess: (String) -> Unit = {},
  ) {
    if (_isSubmitting.value) return
    viewModelScope.launch {
      _isSubmitting.value = true
      propertyRepository
        .redeemReferralCode(currentUserId, userName, userEmail, rawCode)
        .onSuccess { applied ->
          _actionBanner.value = "Referral code $applied applied successfully!"
          onSuccess(applied)
        }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Could not apply referral code.")
        }
      _isSubmitting.value = false
    }
  }

  fun purchaseBuyerPass999(referenceCode: String, onSuccess: (String) -> Unit = {}) {
    if (_isSubmitting.value) return
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = propertyRepository.purchaseBuyerPass999(currentUserId, referenceCode)
      _isSubmitting.value = false
      result
        .onSuccess { ref ->
          _actionBanner.value = "1-Month Buyer Pass (₹999) activated! 10 owner contacts & Map unlocked ($ref)."
          onSuccess(ref)
        }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Failed to activate 1-Month Pass.")
        }
    }
  }

  fun purchaseExtraContacts499(referenceCode: String, onSuccess: (String) -> Unit = {}) {
    if (_isSubmitting.value) return
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = propertyRepository.purchaseExtraContacts499(currentUserId, referenceCode)
      _isSubmitting.value = false
      result
        .onSuccess { ref ->
          _actionBanner.value = "+10 extra owner contacts unlocked for ₹499 ($ref)."
          onSuccess(ref)
        }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Failed to add extra contacts.")
        }
    }
  }

  fun purchaseListingCredit(
    listingType: ListingType,
    referenceCode: String,
    onSuccess: (String) -> Unit = {},
  ) {
    if (_isSubmitting.value) return
    viewModelScope.launch {
      _isSubmitting.value = true
      val result = propertyRepository.purchaseListingCredit(currentUserId, listingType, referenceCode)
      _isSubmitting.value = false
      result
        .onSuccess { ref ->
          val fee = if (listingType == ListingType.SALE) "₹999" else "₹499"
          _actionBanner.value = "${listingType.label} listing fee ($fee) verified ($ref). Saving your property..."
          onSuccess(ref)
        }
        .onFailure { err ->
          _actionBanner.value = extractFirestoreErrorMessage(err, "Failed to record listing payment.")
        }
    }
  }

  fun activatePremiumPass(method: PaymentMethod, onSuccess: (String) -> Unit = {}) {
    _actionBanner.value = "Verified UPI payment is required to activate the 1-Month Buyer Pass."
  }

  suspend fun deleteUserAccountData(): Result<Unit> {
    return propertyRepository.deleteUserAccountData(currentUserId)
  }

  fun showMessage(message: String) {
    _actionBanner.value = message
  }

  private fun unwrapFirestoreOrThrow(error: Throwable, stream: String): Throwable {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val root = firestoreError ?: error
    Log.w(TAG, "Error observing $stream", root)
    return root
  }

  private companion object {
    const val TAG = "MarketplaceVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
