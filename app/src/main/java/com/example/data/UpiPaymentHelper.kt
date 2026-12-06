package com.example.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID

enum class PaymentPurpose(
  val title: String,
  val amountInr: Long,
  val subtitle: String,
  val orderPrefix: String,
) {
  SALE_LISTING_999(
    title = "Sale Property Listing Fee",
    amountInr = 999L,
    subtitle = "Compulsory ₹999 one-time UPI payment required before saving a property For Sale.",
    orderPrefix = "PB999S",
  ),
  RENT_LISTING_499(
    title = "Rent / Heavy Deposit Listing Fee",
    amountInr = 499L,
    subtitle = "Compulsory ₹499 one-time UPI payment required before saving a Rent or Heavy Deposit property.",
    orderPrefix = "PB499R",
  ),
  BUYER_PASS_999(
    title = "1-Month Buyer & Renter Pass",
    amountInr = 999L,
    subtitle = "Unlock Map View + up to 10 verified owner contacts for 30 days.",
    orderPrefix = "PB999B",
  ),
  EXTRA_CONTACTS_499(
    title = "Extra 10 Owner Contacts Top-Up",
    amountInr = 499L,
    subtitle = "Add +10 more owner contact unlocks to your active 1-month pass.",
    orderPrefix = "PB499T",
  ),
}

enum class UpiPaymentStatus {
  IDLE,
  WAITING_FOR_UPI,
  SUCCESS,
  PENDING_SUBMITTED,
  FAILED,
  CANCELLED,
  NO_UPI_APP,
}

data class UpiPaymentVerificationResult(
  val status: UpiPaymentStatus,
  val orderRef: String,
  val upiTxnId: String = "",
  val approvalRefNo: String = "",
  val responseCode: String = "",
  val rawStatus: String = "",
  val message: String,
) {
  val verifiedReference: String
    get() =
      UpiPaymentHelper.sanitizeVerifiedReference(upiTxnId)
        ?: UpiPaymentHelper.sanitizeVerifiedReference(approvalRefNo)
        ?: ""

  val isVerifiedSuccess: Boolean
    get() = status == UpiPaymentStatus.SUCCESS && verifiedReference.length >= 4
}

object UpiPaymentHelper {
  const val UPI_ID = "8881141188@okbizaxis"
  const val MERCHANT_NAME = "Qasmi Enterprises"
  const val UPI_LINK_499 =
    "upi://pay?pa=8881141188@okbizaxis&pn=Qasmi%20Enterprises&am=499&cu=INR"
  const val UPI_LINK_999 =
    "upi://pay?pa=8881141188@okbizaxis&pn=Qasmi%20Enterprises&am=999&cu=INR"

  fun generateOrderRef(purpose: PaymentPurpose): String {
    val suffix = UUID.randomUUID().toString().replace("-", "").take(10).uppercase(Locale.US)
    return "${purpose.orderPrefix}$suffix"
  }

  fun buildUpiPaymentUri(purpose: PaymentPurpose, orderRef: String): Uri {
    val cleanRef = orderRef.trim().filter { it.isLetterOrDigit() }.take(32)
    val note = "Property Broker ${purpose.title}".take(50)
    return Uri.Builder()
      .scheme("upi")
      .authority("pay")
      .appendQueryParameter("pa", UPI_ID)
      .appendQueryParameter("pn", MERCHANT_NAME)
      .appendQueryParameter("tr", cleanRef)
      .appendQueryParameter("tid", cleanRef)
      .appendQueryParameter("tn", note)
      .appendQueryParameter("am", purpose.amountInr.toString())
      .appendQueryParameter("cu", "INR")
      .build()
  }

  /**
   * Builds a UPI payment Intent WITHOUT FLAG_ACTIVITY_NEW_TASK so
   * ActivityResultContracts.StartActivityForResult receives the NPCI bank callback.
   */
  fun buildUpiPaymentIntent(purpose: PaymentPurpose, orderRef: String): Intent {
    return Intent(Intent.ACTION_VIEW, buildUpiPaymentUri(purpose, orderRef))
  }

  fun hasUpiApp(context: Context, purpose: PaymentPurpose, orderRef: String): Boolean {
    return runCatching {
      val intent = buildUpiPaymentIntent(purpose, orderRef)
      context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
    }.getOrDefault(false)
  }

  /**
   * Strictly verifies the NPCI UPI callback returned by Google Pay, PhonePe, Paytm, BHIM, etc.
   * Rejects cancelled, failed, pending/submitted, empty, or missing-txnId responses so unpaid
   * actions can never bypass payment verification.
   */
  fun parseUpiActivityResult(
    resultCode: Int,
    data: Intent?,
    orderRef: String,
  ): UpiPaymentVerificationResult {
    if (resultCode != Activity.RESULT_OK || data == null) {
      return UpiPaymentVerificationResult(
        status = UpiPaymentStatus.CANCELLED,
        orderRef = orderRef,
        message = "Payment was cancelled before completion. Please complete UPI payment to proceed.",
      )
    }

    val rawResponse = data.getStringExtra("response").orEmpty().trim()
    val parsedParams = parseResponseQueryParams(rawResponse)

    val rawStatus =
      firstNonBlank(
        parsedParams["status"],
        data.getStringExtra("Status"),
        data.getStringExtra("status"),
      ).uppercase(Locale.US)

    val txnId =
      firstNonBlank(
        parsedParams["txnid"],
        data.getStringExtra("txnId"),
        data.getStringExtra("txnid"),
      )

    val approvalRefNo =
      firstNonBlank(
        parsedParams["approvalrefno"],
        data.getStringExtra("ApprovalRefNo"),
        data.getStringExtra("approvalRefNo"),
      )

    val responseCode =
      firstNonBlank(
        parsedParams["responsecode"],
        data.getStringExtra("responseCode"),
        data.getStringExtra("ResponseCode"),
      ).uppercase(Locale.US)

    val returnedTxnRef =
      firstNonBlank(
        parsedParams["txnref"],
        data.getStringExtra("txnRef"),
        data.getStringExtra("tr"),
      )

    val validResponseCode =
      responseCode.isEmpty() ||
        responseCode == "00" ||
        responseCode == "0" ||
        responseCode == "SUCCESS"

    val hasBankReference =
      (sanitizeVerifiedReference(txnId)?.length ?: 0) >= 4 ||
        (sanitizeVerifiedReference(approvalRefNo)?.length ?: 0) >= 4

    val txnRefMatchesIfPresent =
      returnedTxnRef.isBlank() ||
        returnedTxnRef.equals(orderRef, ignoreCase = true)

    return when {
      rawStatus == "SUCCESS" && validResponseCode && hasBankReference && txnRefMatchesIfPresent -> {
        val displayRef = sanitizeVerifiedReference(txnId) ?: sanitizeVerifiedReference(approvalRefNo).orEmpty()
        UpiPaymentVerificationResult(
          status = UpiPaymentStatus.SUCCESS,
          orderRef = orderRef,
          upiTxnId = txnId,
          approvalRefNo = approvalRefNo,
          responseCode = responseCode,
          rawStatus = rawStatus,
          message = "UPI payment verified successfully! Ref: $displayRef",
        )
      }

      rawStatus == "SUCCESS" -> {
        UpiPaymentVerificationResult(
          status = UpiPaymentStatus.FAILED,
          orderRef = orderRef,
          upiTxnId = txnId,
          approvalRefNo = approvalRefNo,
          responseCode = responseCode,
          rawStatus = rawStatus,
          message = "UPI app did not return a valid bank Transaction ID / Approval Ref. Payment not verified.",
        )
      }

      rawStatus == "SUBMITTED" || rawStatus == "PENDING" -> {
        UpiPaymentVerificationResult(
          status = UpiPaymentStatus.PENDING_SUBMITTED,
          orderRef = orderRef,
          upiTxnId = txnId,
          approvalRefNo = approvalRefNo,
          responseCode = responseCode,
          rawStatus = rawStatus,
          message = "Payment is pending with your bank (status: $rawStatus). Property cannot be saved until bank confirms SUCCESS.",
        )
      }

      rawStatus == "FAILURE" || rawStatus == "FAILED" -> {
        val codeSuffix = if (responseCode.isNotBlank()) " (Code: $responseCode)" else ""
        UpiPaymentVerificationResult(
          status = UpiPaymentStatus.FAILED,
          orderRef = orderRef,
          upiTxnId = txnId,
          approvalRefNo = approvalRefNo,
          responseCode = responseCode,
          rawStatus = rawStatus,
          message = "UPI payment failed$codeSuffix. Nothing was saved. Please retry payment.",
        )
      }

      else -> {
        UpiPaymentVerificationResult(
          status = UpiPaymentStatus.CANCELLED,
          orderRef = orderRef,
          upiTxnId = txnId,
          approvalRefNo = approvalRefNo,
          responseCode = responseCode,
          rawStatus = rawStatus,
          message = "UPI payment was not completed or returned an unverified status. Please complete payment to continue.",
        )
      }
    }
  }

  /**
   * Sanitizes a verified bank/UPI transaction reference. Returns null if blank or invalid so
   * unverified / empty references are always rejected.
   */
  fun sanitizeVerifiedReference(input: String?): String? {
    val clean =
      input
        .orEmpty()
        .trim()
        .uppercase(Locale.US)
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        .take(56)
    return if (clean.length >= 4) clean else null
  }

  private fun parseResponseQueryParams(rawResponse: String): Map<String, String> {
    if (rawResponse.isBlank()) return emptyMap()
    val result = mutableMapOf<String, String>()
    rawResponse.split("&").forEach { pair ->
      val eqIdx = pair.indexOf('=')
      if (eqIdx > 0) {
        val key = pair.substring(0, eqIdx).trim().lowercase(Locale.US)
        val rawVal = pair.substring(eqIdx + 1).trim()
        val decodedVal =
          runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal).trim()
        if (key.isNotEmpty()) {
          result[key] = decodedVal
        }
      }
    }
    return result
  }

  private fun firstNonBlank(vararg values: String?): String {
    for (v in values) {
      val trimmed = v?.trim().orEmpty()
      if (trimmed.isNotEmpty() && !trimmed.equals("null", ignoreCase = true)) {
        return trimmed
      }
    }
    return ""
  }
}
