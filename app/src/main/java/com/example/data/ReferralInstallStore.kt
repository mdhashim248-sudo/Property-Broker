package com.example.data

import android.content.Context

class ReferralInstallStore(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun savePendingReferralCode(rawCode: String) {
    val clean = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(20)
    if (clean.isNotEmpty()) {
      prefs.edit().putString(KEY_PENDING_CODE, clean).apply()
    }
  }

  fun getPendingReferralCode(): String =
    prefs.getString(KEY_PENDING_CODE, "")?.trim().orEmpty()

  fun clearPendingReferralCode() {
    prefs.edit().remove(KEY_PENDING_CODE).apply()
  }

  private companion object {
    const val PREFS_NAME = "property_broker_referral_install_store"
    const val KEY_PENDING_CODE = "pending_referral_code"
  }
}
