package com.example.data

import com.example.data.model.ListingType
import com.example.data.model.PremiumMembership
import java.util.Calendar
import java.util.TimeZone
import kotlin.concurrent.Volatile

/**
 * 3-phase payment & access schedule driven by Firestore server timestamp (UTC/IST),
 * NOT device clock, so changing phone date cannot bypass payments.
 *
 * Phase 1 — Live Testing Window: before 23 Nov 2026 14:00 IST (08:30 UTC)
 * Phase 2 — Free Hold Window (100% Free): 23 Nov 2026 14:00 IST through 31 Jan 2027 23:59:59 UTC
 * Phase 3 — Permanent Activation: from 1 Feb 2027 00:00 UTC onward
 *
 * Note: Firestore Security Rules (`request.time`) are ALWAYS the authoritative enforcer.
 */
object PremiumSchedule {
  const val SALE_LISTING_FEE_INR = 999L
  const val RENT_LISTING_FEE_INR = 499L
  const val BUYER_PASS_FEE_INR = 999L
  const val EXTRA_CONTACTS_TOPUP_INR = 499L
  const val BUYER_PASS_DURATION_DAYS = 30L
  const val MONTHLY_CONTACT_BASE_QUOTA = 10L
  const val EXTRA_CONTACTS_PACK_SIZE = 10L

  @Volatile private var serverTimeOffsetMillis: Long = 0L
  @Volatile private var hasServerTimeSync: Boolean = false

  /** Records the delta between Firestore server time and local monotonic/wall time. */
  fun syncServerTime(serverMillis: Long) {
    if (serverMillis > 1_700_000_000_000L) {
      serverTimeOffsetMillis = serverMillis - System.currentTimeMillis()
      hasServerTimeSync = true
    }
  }

  /** Resets offset on sign-out. */
  fun resetServerTimeSync() {
    serverTimeOffsetMillis = 0L
    hasServerTimeSync = false
  }

  /** Best-known server epoch millis (synced from Firestore server timestamps). */
  fun currentServerTimeMillis(): Long =
    if (hasServerTimeSync) System.currentTimeMillis() + serverTimeOffsetMillis
    else System.currentTimeMillis()

  fun testingWindowEndMillis(): Long =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      set(2026, Calendar.NOVEMBER, 23, 8, 30, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

  fun activationStartMillis(timeZone: TimeZone = TimeZone.getTimeZone("UTC")): Long =
    Calendar.getInstance(timeZone).apply {
      set(2027, Calendar.FEBRUARY, 1, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

  fun isTestingWindowActive(nowMillis: Long = currentServerTimeMillis()): Boolean =
    nowMillis < testingWindowEndMillis()

  fun isPermanentlyActive(nowMillis: Long = currentServerTimeMillis()): Boolean =
    nowMillis >= activationStartMillis(TimeZone.getTimeZone("UTC"))

  fun isPaymentSystemLive(nowMillis: Long = currentServerTimeMillis()): Boolean =
    isTestingWindowActive(nowMillis) || isPermanentlyActive(nowMillis)

  fun isFreeHoldPeriod(nowMillis: Long = currentServerTimeMillis()): Boolean =
    !isPaymentSystemLive(nowMillis)

  // Compatibility aliases
  fun isPremiumFeatureEnabled(nowMillis: Long = currentServerTimeMillis()): Boolean =
    isPaymentSystemLive(nowMillis)

  fun isFreeAccessPeriod(nowMillis: Long = currentServerTimeMillis()): Boolean =
    isFreeHoldPeriod(nowMillis)

  fun requiredListingFeeInr(listingType: ListingType): Long =
    when (listingType) {
      ListingType.SALE -> SALE_LISTING_FEE_INR
      ListingType.RENT, ListingType.HEAVY_DEPOSIT -> RENT_LISTING_FEE_INR
    }

  fun canAddProperty(
    listingType: ListingType,
    membership: PremiumMembership?,
    nowMillis: Long = currentServerTimeMillis(),
  ): Boolean {
    if (!isPaymentSystemLive(nowMillis)) return true
    return membership?.hasCreditFor(listingType) == true
  }

  fun canViewMap(
    isOwner: Boolean,
    membership: PremiumMembership?,
    nowMillis: Long = currentServerTimeMillis(),
  ): Boolean {
    if (isOwner || !isPaymentSystemLive(nowMillis)) return true
    return membership?.isBuyerPassActive(nowMillis) == true
  }

  fun canViewContact(
    isOwner: Boolean,
    isUnlocked: Boolean,
    nowMillis: Long = currentServerTimeMillis(),
  ): Boolean {
    if (isOwner || !isPaymentSystemLive(nowMillis)) return true
    return isUnlocked
  }

  fun scheduleSummaryText(nowMillis: Long = currentServerTimeMillis()): String =
    when {
      isTestingWindowActive(nowMillis) ->
        "Live Testing Phase — Sale ₹999, Rent/Heavy Deposit ₹499, Buyer Pass ₹999 (10 contacts/30 days)."
      isFreeHoldPeriod(nowMillis) ->
        "Free Hold Window active through 31 Jan 2027 (server time). Paid plans activate 1 Feb 2027 UTC."
      else ->
        "Standard Plans Active — Sale ₹999, Rent/Heavy Deposit ₹499, Buyer Pass ₹999 (10 contacts), Top-up ₹499 (+10)."
    }
}
