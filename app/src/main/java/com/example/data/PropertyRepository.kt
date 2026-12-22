package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.data.model.ContactUnlock
import com.example.data.model.FavoriteRef
import com.example.data.model.ListingStatus
import com.example.data.model.ListingType
import com.example.data.model.PaymentMethod
import com.example.data.model.PremiumMembership
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyContact
import com.example.data.model.PropertyListing
import com.example.data.model.PropertyMediaChunk
import com.example.data.model.PropertyMediaLimits
import com.example.data.model.ReferralCodeInfo
import com.example.data.model.ReferralInstallRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class PropertyRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(OfflineCacheManager.getConfiguredFirestore(context))

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  suspend fun ensureUserProfile(
    user: FirebaseUser,
    preferredDisplayName: String? = null,
    pendingReferralCode: String? = null,
    preferredCity: String? = null,
    preferredState: String? = null,
    preferredPinCode: String? = null,
    appVersion: String = BuildConfig.VERSION_NAME,
    appVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
  ): Result<String?> {
    val uid = user.uid
    val path = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val existingSnap = docRef.get().await()
      if (existingSnap.exists() && existingSnap.getBoolean("isSuspended") == true) {
        return Result.success(null)
      }
      val cleanPreferred = preferredDisplayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
      val resolvedName =
        cleanPreferred
          ?: existingSnap.getString("displayName")?.takeIf { it.isNotBlank() }
          ?: user.displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
          ?: user.email?.substringBefore("@")?.take(80)
          ?: "Verified Member"

      val cleanAppVersion = appVersion.trim().ifEmpty { BuildConfig.VERSION_NAME }.take(32)
      val cleanAppVersionCode = appVersionCode.coerceIn(0L, 1_000_000L)
      val existingCity = existingSnap.getString("city")?.trim().orEmpty()
      val existingState = existingSnap.getString("state")?.trim().orEmpty()
      val existingPin = existingSnap.getString("pinCode")?.trim().orEmpty()

      var resolvedCity = preferredCity?.trim()?.takeIf { it.isNotEmpty() }?.take(80) ?: existingCity
      var resolvedState = preferredState?.trim()?.takeIf { it.isNotEmpty() }?.take(80) ?: existingState
      var resolvedPin =
        preferredPinCode?.trim()?.filter(Char::isDigit)?.takeIf { it.isNotEmpty() }?.take(12)
          ?: existingPin

      if (resolvedCity.isBlank() || resolvedState.isBlank()) {
        val detected = UserLocationHelper.detectApproximateCityState()
        if (detected != null) {
          if (resolvedCity.isBlank() && detected.city.isNotBlank()) {
            resolvedCity = detected.city.take(80)
          }
          if (resolvedState.isBlank() && detected.state.isNotBlank()) {
            resolvedState = detected.state.take(80)
          }
          if (resolvedPin.isBlank() && detected.pinCode.isNotBlank()) {
            resolvedPin = detected.pinCode.take(12)
          }
        }
      }

      var referralCode = existingSnap.getString("referralCode")?.trim().orEmpty()
      if (referralCode.isEmpty()) {
        referralCode = allocateUniqueReferralCode(uid, resolvedName)
      } else {
        // Ensure code doc exists for older users if needed
        runCatching {
          val codeRef = db.collection("referral_codes").document(referralCode)
          if (!codeRef.get().await().exists()) {
            codeRef
              .set(
                mapOf(
                  "code" to referralCode,
                  "ownerId" to uid,
                  "ownerName" to resolvedName,
                  "installCount" to 0L,
                  "createdAt" to FieldValue.serverTimestamp(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              )
              .await()
          }
        }
      }

      if (!existingSnap.exists()) {
        val payload =
          mapOf(
            "userId" to uid,
            "displayName" to resolvedName,
            "email" to (user.email ?: "").take(160),
            "photoUrl" to user.photoUrl?.toString()?.take(600),
            "role" to UserRole.BOTH.name,
            "city" to resolvedCity.takeIf { it.isNotEmpty() },
            "state" to resolvedState.takeIf { it.isNotEmpty() },
            "pinCode" to resolvedPin.takeIf { it.isNotEmpty() },
            "appVersion" to cleanAppVersion,
            "appVersionCode" to cleanAppVersionCode,
            "referralCode" to referralCode,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(payload).await()
      } else {
        val updates =
          mutableMapOf<String, Any>(
            "appVersion" to cleanAppVersion,
            "appVersionCode" to cleanAppVersionCode,
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (cleanPreferred != null) {
          updates["displayName"] = cleanPreferred
        }
        if (resolvedCity.isNotEmpty() && resolvedCity != existingCity) {
          updates["city"] = resolvedCity
        }
        if (resolvedState.isNotEmpty() && resolvedState != existingState) {
          updates["state"] = resolvedState
        }
        if (resolvedPin.isNotEmpty() && resolvedPin != existingPin) {
          updates["pinCode"] = resolvedPin
        }
        if (existingSnap.getString("referralCode").isNullOrBlank() && referralCode.isNotEmpty()) {
          updates["referralCode"] = referralCode
        }
        docRef.update(updates).await()
      }

      var referralNotice: String? = null
      val existingReferredBy = existingSnap.getString("referredByCode").orEmpty()
      val cleanPending =
        pendingReferralCode?.trim()?.uppercase()?.filter { it.isLetterOrDigit() }.orEmpty()
      if (existingReferredBy.isEmpty() && cleanPending.length >= 4) {
        val redeemRes =
          redeemReferralCode(
            userId = uid,
            userName = resolvedName,
            userEmail = user.email ?: "",
            rawCode = cleanPending,
          )
        if (redeemRes.isSuccess) {
          referralNotice = "Referral code $cleanPending applied!"
        }
      }
      Result.success(referralNotice)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun allocateUniqueReferralCode(uid: String, ownerName: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val secureRandom = SecureRandom()
    repeat(8) {
      val randomSuffix =
        buildString {
          repeat(6) {
            append(alphabet[secureRandom.nextInt(alphabet.length)])
          }
        }
      val candidate = "PB$randomSuffix"
      val codeRef = db.collection("referral_codes").document(candidate)
      val snap = runCatching { codeRef.get().await() }.getOrNull()
      if (snap != null && !snap.exists()) {
        val written =
          runCatching {
            codeRef
              .set(
                mapOf(
                  "code" to candidate,
                  "ownerId" to uid,
                  "ownerName" to ownerName.take(80),
                  "installCount" to 0L,
                  "createdAt" to FieldValue.serverTimestamp(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                )
              )
              .await()
            true
          }.getOrDefault(false)
        if (written) return candidate
      }
    }
    val fallback = "PB${uid.uppercase().filter(Char::isLetterOrDigit).take(6).padEnd(6, '7')}"
    runCatching {
      db.collection("referral_codes")
        .document(fallback)
        .set(
          mapOf(
            "code" to fallback,
            "ownerId" to uid,
            "ownerName" to ownerName.take(80),
            "installCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    }
    return fallback
  }

  fun observeReferralCodeInfo(code: String): Flow<ReferralCodeInfo?> = flow {
    val clean = code.trim().uppercase()
    if (clean.length < 4) {
      emit(null)
      return@flow
    }
    val uid = requireUserId()
    db.collection("referral_codes")
      .document(clean)
      .snapshots()
      .map { snap ->
        snap.toObject(ReferralCodeInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.GET, "referral_codes/$clean", uid)
        throw error
      }
      .collect { emit(it) }
  }

  fun observeMyReferrals(userId: String): Flow<List<ReferralInstallRecord>> =
    db.collection("referrals")
      .whereEqualTo("referrerUserId", userId)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(50)
      .snapshots()
      .map { snap ->
        snap.toObjects(
          ReferralInstallRecord::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.LIST, "referrals", userId)
        throw error
      }

  suspend fun redeemReferralCode(
    userId: String,
    userName: String,
    userEmail: String,
    rawCode: String,
  ): Result<String> {
    var path = "referral_codes"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user referral redemption." }
      val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(20)
      require(code.length in 4..20) { "Enter a valid referral code (e.g. PB7X9K2M)." }

      val existingReferral = db.collection("referrals").document(uid).get().await()
      if (existingReferral.exists()) {
        return Result.failure(IllegalStateException("You have already redeemed a referral code."))
      }

      path = "referral_codes/$code"
      val codeRef = db.collection("referral_codes").document(code)
      val codeSnap = codeRef.get().await()
      if (!codeSnap.exists()) {
        return Result.failure(IllegalArgumentException("Referral code '$code' was not found."))
      }
      val referrerId = codeSnap.getString("ownerId").orEmpty()
      if (referrerId.isBlank() || referrerId == uid) {
        return Result.failure(IllegalArgumentException("You cannot use your own referral code."))
      }

      path = "referrals/$uid"
      val referralRef = db.collection("referrals").document(uid)
      val userRef = db.collection("users").document(uid)
      val installPayload =
        mapOf(
          "referredUserId" to uid,
          "referredUserName" to userName.trim().ifBlank { "Member" }.take(80),
          "referrerUserId" to referrerId,
          "referralCode" to code,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      // Atomic single-use attribution matching firestore.rules existsAfter/!exists lock
      db.runBatch { batch ->
          batch.set(referralRef, installPayload)
          batch.update(
            codeRef,
            mapOf(
              "installCount" to FieldValue.increment(1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          batch.update(
            userRef,
            mapOf(
              "referredByCode" to code,
              "referredByUserId" to referrerId,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()

      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> =
    db.collection("users")
      .document(userId)
      .snapshots()
      .map { snap ->
        if (!snap.metadata.isFromCache && !snap.metadata.hasPendingWrites()) {
          val serverTs = snap.getTimestamp("lastActiveAt") ?: snap.getTimestamp("updatedAt")
          serverTs?.let { PremiumSchedule.syncServerTime(it.toDate().time) }
        }
        val parsed =
          snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val suspendedFlag = snap.getBoolean("isSuspended") == true
        parsed?.copy(isSuspended = suspendedFlag || parsed.isSuspended)
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.GET, "users/$userId", userId)
        throw error
      }

  suspend fun updateUserRole(userId: String, role: UserRole): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      db.collection("users")
        .document(userId)
        .update(mapOf("role" to role.name, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateUserLocation(
    userId: String,
    city: String,
    state: String,
    pinCode: String = "",
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanCity = city.trim().take(80)
      val cleanState = state.trim().take(80)
      val cleanPin = pinCode.trim().filter(Char::isDigit).take(12)
      require(cleanCity.isNotEmpty() || cleanState.isNotEmpty()) {
        "Please enter your City or State."
      }
      db.collection("users")
        .document(userId)
        .update(
          mapOf(
            "city" to cleanCity,
            "state" to cleanState,
            "pinCode" to cleanPin,
            "appVersion" to BuildConfig.VERSION_NAME.take(32),
            "appVersionCode" to BuildConfig.VERSION_CODE.toLong(),
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteUserAccountData(userId: String): Result<Unit> {
    var path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      // Delete user's own listings & private contacts (bounded per pass)
      while (true) {
        val ownListings =
          db.collection("properties")
            .whereEqualTo("ownerId", userId)
            .limit(50)
            .get()
            .await()
        if (ownListings.isEmpty) break
        var deletedInBatch = 0
        for (doc in ownListings.documents) {
          runCatching {
            val mediaDocs = doc.reference.collection("media").limit(25).get().await()
            for (mediaDoc in mediaDocs.documents) {
              runCatching { mediaDoc.reference.delete().await() }
            }
          }
          runCatching { doc.reference.collection("private").document("contact").delete().await() }
          if (runCatching { doc.reference.delete().await() }.isSuccess) {
            deletedInBatch++
          }
        }
        if (deletedInBatch == 0 || ownListings.size() < 50) break
      }
      // Delete user's saved favorites (bounded per pass)
      while (true) {
        val favs =
          db.collection("users")
            .document(userId)
            .collection("favorites")
            .limit(100)
            .get()
            .await()
        if (favs.isEmpty) break
        var deletedInBatch = 0
        for (fav in favs.documents) {
          if (runCatching { fav.reference.delete().await() }.isSuccess) {
            deletedInBatch++
          }
        }
        if (deletedInBatch == 0 || favs.size() < 100) break
      }
      // Delete user profile document
      path = "users/$userId"
      db.collection("users").document(userId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  fun observeActiveProperties(pageSize: Long = DEFAULT_PAGE_SIZE): Flow<List<PropertyListing>> = flow {
    val uid = requireUserId()
    val path = "properties"
    emit(emptyList())
    db.collection(path)
      .whereEqualTo("status", ListingStatus.ACTIVE.name)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(pageSize.coerceIn(1L, 100L))
      .snapshots()
      .map { snap ->
        snap.toObjects(PropertyListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.LIST, path, uid)
        throw error
      }
      .collect { emit(it) }
  }

  suspend fun fetchActivePropertiesPage(
    lastVisible: DocumentSnapshot?,
    pageSize: Long = DEFAULT_PAGE_SIZE,
  ): Result<Pair<List<PropertyListing>, DocumentSnapshot?>> {
    val path = "properties"
    return try {
      requireUserId()
      var q: Query =
        db.collection(path)
          .whereEqualTo("status", ListingStatus.ACTIVE.name)
          .orderBy("createdAt", Query.Direction.DESCENDING)
          .limit(pageSize.coerceIn(1L, 100L))
      if (lastVisible != null) {
        q = q.startAfter(lastVisible)
      }
      val snap = q.get().await()
      val items =
        snap.toObjects(PropertyListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      Result.success(items to snap.documents.lastOrNull())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  fun observeMyProperties(userId: String): Flow<List<PropertyListing>> =
    db.collection("properties")
      .whereEqualTo("ownerId", userId)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(50)
      .snapshots()
      .map { snap ->
        snap.toObjects(PropertyListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.LIST, "properties", userId)
        throw error
      }

  fun observeProperty(propertyId: String): Flow<PropertyListing?> = flow {
    val uid = requireUserId()
    val path = "properties/$propertyId"
    db.collection("properties")
      .document(propertyId)
      .snapshots()
      .map { snap ->
        snap.toObject(PropertyListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.GET, path, uid)
        throw error
      }
      .collect { emit(it) }
  }

  fun observeFavoriteIds(userId: String): Flow<Set<String>> =
    db.collection("users")
      .document(userId)
      .collection("favorites")
      .limit(100)
      .snapshots()
      .map { snap ->
        snap
          .toObjects(FavoriteRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .map { it.propertyId.ifBlank { it.id } }
          .toSet()
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(
          error,
          OperationType.LIST,
          "users/$userId/favorites",
          userId,
        )
        throw error
      }

  suspend fun toggleFavorite(
    userId: String,
    propertyId: String,
    currentlyFavorite: Boolean,
  ): Result<Unit> {
    val path = "users/$userId/favorites/$propertyId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user favorite update" }
      val docRef = db.collection("users").document(userId).collection("favorites").document(propertyId)
      if (currentlyFavorite) {
        docRef.delete().await()
      } else {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "propertyId" to propertyId,
              "createdAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeUnlockedPropertyIds(userId: String): Flow<Set<String>> =
    db.collection("users")
      .document(userId)
      .collection("unlocks")
      .limit(100)
      .snapshots()
      .map { snap ->
        snap
          .toObjects(ContactUnlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .map { it.propertyId.ifBlank { it.id } }
          .toSet()
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(error, OperationType.LIST, "users/$userId/unlocks", userId)
        throw error
      }

  fun observeMembership(userId: String): Flow<PremiumMembership?> =
    db.collection("users")
      .document(userId)
      .collection("private")
      .document("membership")
      .snapshots()
      .map { snap ->
        if (!snap.metadata.isFromCache && !snap.metadata.hasPendingWrites()) {
          snap.getTimestamp("updatedAt")?.let { PremiumSchedule.syncServerTime(it.toDate().time) }
        }
        snap.toObject(
          PremiumMembership::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }
      .catch { error ->
        logSnapshotErrorIfSignedIn(
          error,
          OperationType.GET,
          "users/$userId/private/membership",
          userId,
        )
        throw error
      }

  suspend fun createProperty(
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
  ): Result<String> {
    var path = "properties"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim()
      val cleanLocation = location.trim()
      val cleanPinCode = pinCode.trim().filter(Char::isDigit).take(12)
      val cleanCity = city.trim().take(80)
      val cleanState = state.trim().take(80)
      val cleanOwner = ownerName.trim()
      val cleanPhone = contactPhone.trim()
      val cleanDesc = description.trim()
      val cleanEmail = contactEmail.trim()
      val cleanFloor = floor.trim().take(40)
      val cleanBuildingAge = buildingAge.trim().take(40)
      val cleanPhotos =
        photoKeys
          .map { it.trim().take(180_000) }
          .filter { it.isNotEmpty() }
          .take(PropertyMediaLimits.MAX_PHOTOS)
      val cleanVideoChunks = videoChunks.map { it.trim() }.filter { it.isNotEmpty() }.take(14)
      val safeMime =
        PropertyMediaEncoder.normalizeVideoMimeType(videoMimeType).let { m ->
          if (m in setOf("video/mp4", "video/webm", "video/3gpp", "video/quicktime")) m else "video/mp4"
        }
      val cleanVideo =
        if (cleanVideoChunks.isNotEmpty()) {
          PropertyMediaEncoder.buildFirestoreVideoLabel(cleanVideoChunks.size, safeMime)
        } else {
          videoLabel.trim().take(300)
        }

      require(cleanTitle.length in 3..100) { "Title must be 3–100 characters." }
      require(cleanLocation.length in 2..120) { "Address must be 2–120 characters." }
      require(cleanOwner.length in 1..80) { "Owner name is required." }
      require(cleanPhone.length in 7..20) { "Contact phone must be 7–20 digits." }
      require(price in 1L..10_000_000_000L) { "Enter a valid property price." }
      require(bedrooms in 0L..20L) { "Bedrooms must be between 0 and 20." }
      require(areaSqFt in 0L..1_000_000L) { "Area must be between 0 and 1,000,000 sq.ft." }
      require(cleanPhotos.size in PropertyMediaLimits.MIN_PHOTOS..PropertyMediaLimits.MAX_PHOTOS) {
        "Upload up to ${PropertyMediaLimits.MAX_PHOTOS} photos (${PropertyMediaLimits.MIN_PHOTOS}–${PropertyMediaLimits.MAX_PHOTOS})."
      }
      require(totalMediaBytes in 0L..PropertyMediaLimits.MAX_TOTAL_BYTES) {
        "Combined photos & video must not exceed 8 MB."
      }
      if (latitude != null) {
        require(latitude.isFinite() && latitude in -90.0..90.0) { "Invalid latitude coordinate." }
      }
      if (longitude != null) {
        require(longitude.isFinite() && longitude in -180.0..180.0) { "Invalid longitude coordinate." }
      }
      if (depositAmount != null) {
        require(depositAmount in 0L..10_000_000_000L) { "Enter a valid deposit amount." }
      }
      if (monthlyRent != null) {
        require(monthlyRent in 0L..10_000_000_000L) { "Enter a valid monthly rent." }
      }

      // Enforce verified payment credit BEFORE creating the property when payment system is live
      if (PremiumSchedule.isPaymentSystemLive()) {
        val memSnap =
          db.collection("users")
            .document(uid)
            .collection("private")
            .document("membership")
            .get()
            .await()
        val fieldName =
          if (listingType == ListingType.SALE) "saleListingCredits" else "rentListingCredits"
        val availableCredits = memSnap.getLong(fieldName) ?: 0L
        if (availableCredits <= 0L) {
          val feeInr = PremiumSchedule.requiredListingFeeInr(listingType)
          return Result.failure(
            IllegalStateException(
              "Verified ₹$feeInr UPI payment is required before saving this ${listingType.label} property."
            )
          )
        }
      }

      val docRef = db.collection("properties").document()
      val contactRef = docRef.collection("private").document("contact")
      val memRef =
        db.collection("users").document(uid).collection("private").document("membership")
      path = docRef.path

      // Exact map coordinates are stored inside private/contact (protected by rules), never on public listing.
      val propertyPayload =
        mapOf(
          "ownerId" to uid,
          "ownerName" to cleanOwner,
          "title" to cleanTitle,
          "description" to cleanDesc.take(1200),
          "price" to price,
          "location" to cleanLocation,
          "pinCode" to cleanPinCode.takeIf { it.isNotEmpty() },
          "city" to cleanCity.takeIf { it.isNotEmpty() },
          "state" to cleanState.takeIf { it.isNotEmpty() },
          "listingType" to listingType.name,
          "propertyCategory" to category.name,
          "bedrooms" to bedrooms,
          "areaSqFt" to areaSqFt,
          "photoKeys" to cleanPhotos,
          "hasVideo" to cleanVideo.isNotEmpty(),
          "videoLabel" to cleanVideo,
          "totalMediaBytes" to totalMediaBytes,
          "verifiedListing" to false,
          "status" to ListingStatus.ACTIVE.name,
          "floor" to cleanFloor.takeIf { it.isNotEmpty() },
          "depositAmount" to if (listingType == ListingType.RENT) depositAmount else null,
          "monthlyRent" to if (listingType == ListingType.HEAVY_DEPOSIT) monthlyRent else null,
          "buildingAge" to cleanBuildingAge.takeIf { it.isNotEmpty() },
          "hasLift" to hasLift,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      val contactPayload =
        mapOf(
          "ownerId" to uid,
          "contactPhone" to cleanPhone,
          "contactEmail" to cleanEmail.take(160),
          "whatsappEnabled" to whatsappEnabled,
          "latitude" to latitude,
          "longitude" to longitude,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      // Atomic transaction: create property + private contact/GPS + consume 1 listing credit when live
      db.runTransaction { tx ->
          if (PremiumSchedule.isPaymentSystemLive()) {
            val memSnap = tx.get(memRef)
            val fieldName =
              if (listingType == ListingType.SALE) "saleListingCredits" else "rentListingCredits"
            val currentCredits = memSnap.getLong(fieldName) ?: 0L
            check(currentCredits >= 1L) {
              val feeInr = PremiumSchedule.requiredListingFeeInr(listingType)
              "Verified ₹$feeInr UPI payment is required before saving this ${listingType.label} property."
            }
            tx.update(
              memRef,
              mapOf(
                fieldName to (currentCredits - 1L),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          tx.set(docRef, propertyPayload)
          tx.set(contactRef, contactPayload)
          null
        }
        .await()

      if (cleanVideoChunks.isNotEmpty()) {
        val totalChunks = cleanVideoChunks.size
        cleanVideoChunks.forEachIndexed { idx, chunkData ->
          val chunkRef = docRef.collection("media").document("video_$idx")
          path = chunkRef.path
          val chunkPayload =
            mapOf(
              "ownerId" to uid,
              "propertyId" to docRef.id,
              "kind" to "VIDEO_CHUNK",
              "chunkIndex" to idx.toLong(),
              "totalChunks" to totalChunks.toLong(),
              "mimeType" to safeMime,
              "data" to chunkData.take(750_000),
              "createdAt" to FieldValue.serverTimestamp(),
            )
          chunkRef.set(chunkPayload).await()
        }
      }

      // Backfill user's city/state profile if not yet recorded
      if (cleanCity.isNotEmpty() || cleanState.isNotEmpty()) {
        runCatching {
          val userRef = db.collection("users").document(uid)
          val userSnap = userRef.get().await()
          if (userSnap.exists()) {
            val updates = mutableMapOf<String, Any>()
            if (userSnap.getString("city").isNullOrBlank() && cleanCity.isNotEmpty()) {
              updates["city"] = cleanCity
            }
            if (userSnap.getString("state").isNullOrBlank() && cleanState.isNotEmpty()) {
              updates["state"] = cleanState
            }
            if (userSnap.getString("pinCode").isNullOrBlank() && cleanPinCode.isNotEmpty()) {
              updates["pinCode"] = cleanPinCode
            }
            if (updates.isNotEmpty()) {
              updates["updatedAt"] = FieldValue.serverTimestamp()
              userRef.update(updates).await()
            }
          }
        }
      }

      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun fetchPropertyVideoChunks(propertyId: String): Result<Pair<String, List<String>>> {
    val path = "properties/$propertyId/media"
    return try {
      requireUserId()
      val mediaQuery = db.collection("properties").document(propertyId).collection("media")
      val snap =
        try {
          mediaQuery.get().await()
        } catch (networkErr: Exception) {
          if (networkErr is CancellationException) throw networkErr
          mediaQuery.get(Source.CACHE).await()
        }
      val chunks =
        snap
          .toObjects(PropertyMediaChunk::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .filter { it.kind == "VIDEO_CHUNK" && it.data.isNotBlank() }
          .sortedBy { it.chunkIndex }
      val mimeType = chunks.firstOrNull()?.mimeType?.ifBlank { "video/mp4" } ?: "video/mp4"
      Result.success(mimeType to chunks.map { it.data })
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  suspend fun updatePropertyStatus(propertyId: String, status: ListingStatus): Result<Unit> {
    val path = "properties/$propertyId"
    return try {
      requireUserId()
      db.collection("properties")
        .document(propertyId)
        .update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteProperty(propertyId: String): Result<Unit> {
    var path = "properties/$propertyId/private/contact"
    return try {
      requireUserId()
      val propRef = db.collection("properties").document(propertyId)
      val mediaDocs = propRef.collection("media").get().await()
      for (mediaDoc in mediaDocs.documents) {
        mediaDoc.reference.delete().await()
      }
      propRef.collection("private").document("contact").delete().await()
      path = propRef.path
      propRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun purchaseBuyerPass999(
    userId: String,
    rawReferenceCode: String = "",
  ): Result<String> {
    val path = "users/$userId/private/membership"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user membership write." }
      val refCode =
        UpiPaymentHelper.sanitizeVerifiedReference(rawReferenceCode)
          ?: return Result.failure(
            IllegalArgumentException("Verified UPI transaction ID is required. Payment was not confirmed.")
          )
      val now = PremiumSchedule.currentServerTimeMillis()
      val expiresAt = now + (PremiumSchedule.BUYER_PASS_DURATION_DAYS * 24L * 60L * 60L * 1000L)
      val payRef = db.collection("users").document(uid).collection("payments").document(refCode)
      val consumedRef =
        db.collection("users").document(uid).collection("consumed_payments").document(refCode)
      val memRef =
        db.collection("users").document(uid).collection("private").document("membership")

      db.runTransaction { tx ->
          val existingPay = tx.get(payRef)
          check(!existingPay.exists()) { "This UPI transaction ID has already been redeemed." }
          val existingConsumed = tx.get(consumedRef)
          check(!existingConsumed.exists()) { "This UPI transaction ID has already been used." }
          val existingSnap = tx.get(memRef)
          val existingSaleCredits = existingSnap.getLong("saleListingCredits") ?: 0L
          val existingRentCredits = existingSnap.getLong("rentListingCredits") ?: 0L

          tx.set(
            payRef,
            mapOf(
              "userId" to uid,
              "purpose" to PaymentPurpose.BUYER_PASS_999.name,
              "amountInr" to PaymentPurpose.BUYER_PASS_999.amountInr,
              "upiId" to UpiPaymentHelper.UPI_ID,
              "referenceCode" to refCode,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          tx.set(
            consumedRef,
            mapOf(
              "userId" to uid,
              "referenceCode" to refCode,
              "purpose" to PaymentPurpose.BUYER_PASS_999.name,
              "consumedAt" to FieldValue.serverTimestamp(),
            ),
          )
          if (existingSnap.exists()) {
            tx.update(
              memRef,
              mapOf(
                "planName" to "1-Month Buyer Pass (UPI)",
                "amountPaid" to PremiumSchedule.BUYER_PASS_FEE_INR,
                "premiumActive" to true,
                "referenceCode" to refCode,
                "expiresAtMillis" to expiresAt,
                "contactQuotaLimit" to PremiumSchedule.MONTHLY_CONTACT_BASE_QUOTA,
                "contactsUsed" to 0L,
                "saleListingCredits" to existingSaleCredits,
                "rentListingCredits" to existingRentCredits,
                "cycleStartedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            tx.set(
              memRef,
              mapOf(
                "userId" to uid,
                "planName" to "1-Month Buyer Pass (UPI)",
                "amountPaid" to PremiumSchedule.BUYER_PASS_FEE_INR,
                "premiumActive" to true,
                "referenceCode" to refCode,
                "expiresAtMillis" to expiresAt,
                "contactQuotaLimit" to PremiumSchedule.MONTHLY_CONTACT_BASE_QUOTA,
                "contactsUsed" to 0L,
                "saleListingCredits" to 0L,
                "rentListingCredits" to 0L,
                "cycleStartedAtMillis" to now,
                "activatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          null
        }
        .await()
      Result.success(refCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun purchaseExtraContacts499(
    userId: String,
    rawReferenceCode: String = "",
  ): Result<String> {
    val path = "users/$userId/private/membership"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user top-up write." }
      val refCode =
        UpiPaymentHelper.sanitizeVerifiedReference(rawReferenceCode)
          ?: return Result.failure(
            IllegalArgumentException("Verified UPI transaction ID is required. Payment was not confirmed.")
          )
      val payRef = db.collection("users").document(uid).collection("payments").document(refCode)
      val consumedRef =
        db.collection("users").document(uid).collection("consumed_payments").document(refCode)
      val memRef =
        db.collection("users").document(uid).collection("private").document("membership")

      db.runTransaction { tx ->
          check(!tx.get(payRef).exists() && !tx.get(consumedRef).exists()) {
            "This UPI transaction ID has already been redeemed."
          }
          val existingSnap = tx.get(memRef)
          val existing =
            existingSnap.toObject(
              PremiumMembership::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          check(
            existing != null &&
              existing.isBuyerPassActive(PremiumSchedule.currentServerTimeMillis())
          ) {
            "Activate the ₹999 1-Month Buyer Pass before purchasing extra contacts."
          }
          val nextLimit =
            (existing.effectiveQuotaLimit() + PremiumSchedule.EXTRA_CONTACTS_PACK_SIZE).coerceAtMost(1000L)
          val nextTotalPaid =
            (existing.amountPaid + PremiumSchedule.EXTRA_CONTACTS_TOPUP_INR).coerceAtMost(100_000L)

          tx.set(
            payRef,
            mapOf(
              "userId" to uid,
              "purpose" to PaymentPurpose.EXTRA_CONTACTS_499.name,
              "amountInr" to PaymentPurpose.EXTRA_CONTACTS_499.amountInr,
              "upiId" to UpiPaymentHelper.UPI_ID,
              "referenceCode" to refCode,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          tx.set(
            consumedRef,
            mapOf(
              "userId" to uid,
              "referenceCode" to refCode,
              "purpose" to PaymentPurpose.EXTRA_CONTACTS_499.name,
              "consumedAt" to FieldValue.serverTimestamp(),
            ),
          )
          tx.update(
            memRef,
            mapOf(
              "contactQuotaLimit" to nextLimit,
              "amountPaid" to nextTotalPaid,
              "referenceCode" to refCode,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          null
        }
        .await()
      Result.success(refCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun purchaseListingCredit(
    userId: String,
    listingType: ListingType,
    rawReferenceCode: String = "",
  ): Result<String> {
    val path = "users/$userId/private/membership"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user listing credit write." }
      val purpose =
        if (listingType == ListingType.SALE) PaymentPurpose.SALE_LISTING_999
        else PaymentPurpose.RENT_LISTING_499
      val refCode =
        UpiPaymentHelper.sanitizeVerifiedReference(rawReferenceCode)
          ?: return Result.failure(
            IllegalArgumentException("Verified UPI transaction ID is required. Payment was not confirmed.")
          )
      val payRef = db.collection("users").document(uid).collection("payments").document(refCode)
      val consumedRef =
        db.collection("users").document(uid).collection("consumed_payments").document(refCode)
      val memRef =
        db.collection("users").document(uid).collection("private").document("membership")

      db.runTransaction { tx ->
          check(!tx.get(payRef).exists() && !tx.get(consumedRef).exists()) {
            "This UPI transaction ID has already been redeemed."
          }
          val existingSnap = tx.get(memRef)
          tx.set(
            payRef,
            mapOf(
              "userId" to uid,
              "purpose" to purpose.name,
              "amountInr" to purpose.amountInr,
              "upiId" to UpiPaymentHelper.UPI_ID,
              "referenceCode" to refCode,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          tx.set(
            consumedRef,
            mapOf(
              "userId" to uid,
              "referenceCode" to refCode,
              "purpose" to purpose.name,
              "consumedAt" to FieldValue.serverTimestamp(),
            ),
          )
          if (existingSnap.exists()) {
            val currentPaid = existingSnap.getLong("amountPaid") ?: 0L
            val updates =
              mutableMapOf<String, Any>(
                "amountPaid" to (currentPaid + purpose.amountInr).coerceAtMost(100_000L),
                "referenceCode" to refCode,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            if (listingType == ListingType.SALE) {
              val currentSale = existingSnap.getLong("saleListingCredits") ?: 0L
              updates["saleListingCredits"] = (currentSale + 1L).coerceAtMost(100L)
            } else {
              val currentRent = existingSnap.getLong("rentListingCredits") ?: 0L
              updates["rentListingCredits"] = (currentRent + 1L).coerceAtMost(100L)
            }
            tx.update(memRef, updates)
          } else {
            tx.set(
              memRef,
              mapOf(
                "userId" to uid,
                "planName" to purpose.title,
                "amountPaid" to purpose.amountInr,
                "premiumActive" to false,
                "referenceCode" to refCode,
                "expiresAtMillis" to 0L,
                "contactQuotaLimit" to 0L,
                "contactsUsed" to 0L,
                "saleListingCredits" to if (listingType == ListingType.SALE) 1L else 0L,
                "rentListingCredits" to if (listingType != ListingType.SALE) 1L else 0L,
                "cycleStartedAtMillis" to PremiumSchedule.currentServerTimeMillis(),
                "activatedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          null
        }
        .await()
      Result.success(refCode)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun revealContactUsingBuyerPass(
    userId: String,
    propertyId: String,
  ): Result<String> {
    val path = "users/$userId/unlocks/$propertyId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Refusing cross-user unlock write." }
      val unlockRef =
        db.collection("users").document(uid).collection("unlocks").document(propertyId)
      val memRef =
        db.collection("users").document(uid).collection("private").document("membership")

      val resultRef =
        db.runTransaction { tx ->
            if (tx.get(unlockRef).exists()) {
              return@runTransaction "ALREADY-UNLOCKED"
            }
            val memSnap = tx.get(memRef)
            val membership =
              memSnap.toObject(
                PremiumMembership::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            val nowMillis = PremiumSchedule.currentServerTimeMillis()
            check(membership != null && membership.isBuyerPassActive(nowMillis)) {
              "Buy the ₹999 1-Month Buyer Pass to unlock owner contacts."
            }
            val limit = membership.effectiveQuotaLimit()
            val used = membership.contactsUsed
            check(used < limit) {
              "Monthly limit reached ($used/$limit contacts used). Pay ₹499 to add +10 more owner contacts."
            }
            val refCode = "PASS-${used + 1}-OF-$limit"
            tx.set(
              unlockRef,
              mapOf(
                "userId" to uid,
                "propertyId" to propertyId,
                "amountPaid" to 0L,
                "paymentMethod" to PaymentMethod.PASS_QUOTA.name,
                "referenceCode" to refCode,
                "unlockedAt" to FieldValue.serverTimestamp(),
              ),
            )
            tx.update(
              memRef,
              mapOf(
                "contactsUsed" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            refCode
          }
          .await()
      Result.success(resultRef)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun activatePremiumPass(
    userId: String,
    @Suppress("UNUSED_PARAMETER") paymentMethod: PaymentMethod,
  ): Result<String> = purchaseBuyerPass999(userId)

  suspend fun getProtectedContact(propertyId: String): Result<PropertyContact?> {
    val path = "properties/$propertyId/private/contact"
    return try {
      requireUserId()
      val contactRef =
        db.collection("properties")
          .document(propertyId)
          .collection("private")
          .document("contact")
      val snap =
        try {
          contactRef.get().await()
        } catch (networkErr: Exception) {
          if (networkErr is CancellationException) throw networkErr
          contactRef.get(Source.CACHE).await()
        }
      Result.success(
        snap.toObject(
          PropertyContact::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun seedStarterShowcaseListings(
    ownerName: String,
    ownerEmail: String,
  ): Result<Int> {
    return try {
      requireUserId()
      val starterSpecs =
        listOf(
          StarterSpec(
            title = "3BHK Sea-View Sky Residence",
            description =
              "Sunlit corner residence with floor-to-ceiling coastal views, private deck, biometric lobby access, and 2 covered EV parking bays.",
            price = 34500000L,
            location = "Worli Sea Face, Mumbai",
            listingType = ListingType.SALE,
            category = PropertyCategory.APARTMENT,
            bedrooms = 3L,
            areaSqFt = 1850L,
            photoKeys = listOf("preset:apartment", "preset:keys"),
            phone = "+919820112233",
            latitude = 19.0176,
            longitude = 72.8156,
            buildingAge = "2 Years",
            hasLift = true,
          ),
          StarterSpec(
            title = "Minimalist Designer Loft Studio",
            description =
              "Fully furnished loft featuring custom oak cabinetry, dedicated WFH bay, smart keypad entry, and walking distance to metro.",
            price = 52000L,
            location = "Bandra West, Mumbai",
            listingType = ListingType.RENT,
            category = PropertyCategory.STUDIO,
            bedrooms = 1L,
            areaSqFt = 640L,
            photoKeys = listOf("preset:studio"),
            phone = "+919820445566",
            latitude = 19.0596,
            longitude = 72.8295,
            floor = "4th Floor",
            depositAmount = 150000L,
            buildingAge = "4 Years",
            hasLift = true,
          ),
          StarterSpec(
            title = "4BHK Tropical Courtyard Villa",
            description =
              "Private lap pool, landscaped courtyard, double-height living pavilion, 24x7 perimeter security, and solar backup.",
            price = 145000L,
            location = "Assagao, North Goa",
            listingType = ListingType.RENT,
            category = PropertyCategory.VILLA,
            bedrooms = 4L,
            areaSqFt = 3400L,
            photoKeys = listOf("preset:villa", "preset:apartment"),
            phone = "+919820778899",
            latitude = 15.5937,
            longitude = 73.7640,
            floor = "Ground + 1",
            depositAmount = 300000L,
            buildingAge = "New",
            hasLift = false,
          ),
        )
      var created = 0
      for (spec in starterSpecs) {
        val result =
          createProperty(
            title = spec.title,
            description = spec.description,
            price = spec.price,
            location = spec.location,
            ownerName = ownerName.ifBlank { "Verified Owner" },
            contactPhone = spec.phone,
            contactEmail = ownerEmail,
            whatsappEnabled = true,
            listingType = spec.listingType,
            category = spec.category,
            bedrooms = spec.bedrooms,
            areaSqFt = spec.areaSqFt,
            photoKeys = spec.photoKeys,
            videoLabel = "",
            totalMediaBytes = spec.photoKeys.size * PropertyMediaLimits.PRESET_ESTIMATED_BYTES,
            latitude = spec.latitude,
            longitude = spec.longitude,
            floor = spec.floor,
            depositAmount = spec.depositAmount,
            monthlyRent = spec.monthlyRent,
            buildingAge = spec.buildingAge,
            hasLift = spec.hasLift,
          )
        if (result.isSuccess) created++
      }
      Result.success(created)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private data class StarterSpec(
    val title: String,
    val description: String,
    val price: Long,
    val location: String,
    val listingType: ListingType,
    val category: PropertyCategory,
    val bedrooms: Long,
    val areaSqFt: Long,
    val photoKeys: List<String>,
    val phone: String,
    val latitude: Double,
    val longitude: Double,
    val floor: String = "",
    val depositAmount: Long? = null,
    val monthlyRent: Long? = null,
    val buildingAge: String = "",
    val hasLift: Boolean? = null,
  )

  private fun logSnapshotErrorIfSignedIn(
    error: Throwable,
    op: OperationType,
    path: String,
    uid: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, op, path)
    }
  }

  companion object {
    const val DEFAULT_PAGE_SIZE = 30L
  }
}
