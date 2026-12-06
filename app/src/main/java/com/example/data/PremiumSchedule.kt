package com.example.data

import com.example.data.model.ListingType
import com.example.data.model.PremiumMembership
import java.util.TimeZone

/**
 * Controls payment & premium pass access rules.
 * The previously scheduled Premium Plan / payment activation has been removed —
 * Property Broker is 100% Free for listing properties, viewing maps, and contacting owners.
 */
object PremiumSchedule {
  const val SALE_LISTING_FEE_INR = 0L
  const val RENT_LISTING_FEE_INR = 0L
  const val BUYER_PASS_FEE_INR = 0L
  const val EXTRA_CONTACTS_TOPUP_INR = 0L
  const val BUYER_PASS_DURATION_DAYS = 30L
  const val MONTHLY_CONTACT_BASE_QUOTA = 10L
  const val EXTRA_CONTACTS_PACK_SIZE = 10L

  fun testingWindowEndMillis(): Long = 0L

  fun activationStartMillis(timeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")): Long =
    Long.MAX_VALUE

  fun isTestingWindowActive(nowMillis: Long = System.currentTimeMillis()): Boolean = false

  fun isPermanentlyActive(nowMillis: Long = System.currentTimeMillis()): Boolean = false

  fun isPaymentSystemLive(nowMillis: Long = System.currentTimeMillis()): Boolean = false

  fun isFreeHoldPeriod(nowMillis: Long = System.currentTimeMillis()): Boolean = true

  // Compatibility aliases
  fun isPremiumFeatureEnabled(nowMillis: Long = System.currentTimeMillis()): Boolean = false

  fun isFreeAccessPeriod(nowMillis: Long = System.currentTimeMillis()): Boolean = true

  fun requiredListingFeeInr(listingType: ListingType): Long = 0L

  fun canAddProperty(
    listingType: ListingType,
    membership: PremiumMembership?,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean = true

  fun canViewMap(
    isOwner: Boolean,
    membership: PremiumMembership?,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean = true

  fun canViewContact(
    isOwner: Boolean,
    isUnlocked: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
  ): Boolean = true

  fun scheduleSummaryText(nowMillis: Long = System.currentTimeMillis()): String =
    "Property Broker is 100% Free for all users — no Premium plan or listing fee is active."
}
