package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PaymentPurpose
import com.example.data.UpiPaymentHelper
import com.example.data.UpiPaymentStatus
import com.example.data.UpiPaymentVerificationResult
import com.example.ui.theme.BrokerBlue
import com.example.ui.theme.BrokerGreen
import com.example.ui.theme.BrokerIndigo
import com.example.ui.theme.BrokerAmber
import com.example.ui.theme.BrokerPurple

@Composable
fun UpiPaymentDialog(
  purpose: PaymentPurpose,
  isSubmitting: Boolean = false,
  actionDescription: String = purpose.subtitle,
  onDismiss: () -> Unit,
  onConfirmPayment: (verifiedReferenceCode: String) -> Unit,
) {
  val context = LocalContext.current
  var orderRef by remember(purpose) { mutableStateOf(UpiPaymentHelper.generateOrderRef(purpose)) }
  var paymentStatus by remember(purpose) { mutableStateOf(UpiPaymentStatus.IDLE) }
  var verificationResult by remember(purpose) { mutableStateOf<UpiPaymentVerificationResult?>(null) }
  var hasDispatchedSuccess by remember(purpose) { mutableStateOf(false) }

  val upiLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
      val parsed =
        UpiPaymentHelper.parseUpiActivityResult(
          resultCode = activityResult.resultCode,
          data = activityResult.data,
          orderRef = orderRef,
        )
      verificationResult = parsed
      paymentStatus = parsed.status
      if (parsed.isVerifiedSuccess && !hasDispatchedSuccess) {
        hasDispatchedSuccess = true
        onConfirmPayment(parsed.verifiedReference)
      }
    }

  val isBusy =
    isSubmitting ||
      paymentStatus == UpiPaymentStatus.WAITING_FOR_UPI ||
      paymentStatus == UpiPaymentStatus.SUCCESS

  val launchTrackedPayment: () -> Unit = {
    if (!isBusy) {
      val freshOrderRef = UpiPaymentHelper.generateOrderRef(purpose)
      orderRef = freshOrderRef
      verificationResult = null
      if (!UpiPaymentHelper.hasUpiApp(context, purpose, freshOrderRef)) {
        paymentStatus = UpiPaymentStatus.NO_UPI_APP
        verificationResult =
          UpiPaymentVerificationResult(
            status = UpiPaymentStatus.NO_UPI_APP,
            orderRef = freshOrderRef,
            message =
              "No UPI app (Google Pay, PhonePe, Paytm, BHIM) found on this device. Install a UPI app to complete verified ₹${purpose.amountInr} payment.",
          )
      } else {
        try {
          val upiIntent = UpiPaymentHelper.buildUpiPaymentIntent(purpose, freshOrderRef)
          val chooser = Intent.createChooser(upiIntent, "Pay ₹${purpose.amountInr} via UPI")
          paymentStatus = UpiPaymentStatus.WAITING_FOR_UPI
          upiLauncher.launch(chooser)
        } catch (_: ActivityNotFoundException) {
          paymentStatus = UpiPaymentStatus.NO_UPI_APP
          verificationResult =
            UpiPaymentVerificationResult(
              status = UpiPaymentStatus.NO_UPI_APP,
              orderRef = freshOrderRef,
              message = "No UPI app available to handle this transaction. Payment was not completed.",
            )
        } catch (err: Exception) {
          paymentStatus = UpiPaymentStatus.FAILED
          verificationResult =
            UpiPaymentVerificationResult(
              status = UpiPaymentStatus.FAILED,
              orderRef = freshOrderRef,
              message = err.localizedMessage ?: "Unable to launch UPI app. Please try again.",
            )
        }
      }
    }
  }

  AlertDialog(
    onDismissRequest = { if (!isBusy) onDismiss() },
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.AccountBalanceWallet,
          contentDescription = null,
          tint = BrokerPurple,
          modifier = Modifier.size(24.dp),
        )
        Text(
          text = purpose.title,
          fontWeight = FontWeight.Bold,
          color = BrokerIndigo,
          fontSize = 18.sp,
        )
      }
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("upi_payment_tracker_dialog"),
      ) {
        Text(
          text = actionDescription,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          lineHeight = 18.sp,
        )

        // Amount & Merchant Card
        Surface(
          color = BrokerIndigo.copy(alpha = 0.08f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, BrokerIndigo.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Compulsory Amount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "₹${purpose.amountInr}",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrokerGreen,
                modifier = Modifier.testTag("upi_dialog_amount"),
              )
            }
            Text(
              text = "Merchant: ${UpiPaymentHelper.MERCHANT_NAME}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = BrokerIndigo,
            )
            Text(
              text = "UPI ID: ${UpiPaymentHelper.UPI_ID}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Order Ref: $orderRef",
              style = MaterialTheme.typography.labelSmall,
              color = BrokerBlue,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.testTag("upi_order_ref_text"),
            )
          }
        }

        // Live 3-Step UPI Payment Tracker
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("upi_tracker_steps_card"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = BrokerIndigo,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "Live UPI Payment Verification Tracker",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = BrokerIndigo,
              )
            }

            TrackerStepRow(
              stepNumber = "1",
              title = "Payment Order Created",
              subtitle = "Unique Ref $orderRef ready for ₹${purpose.amountInr}",
              state = TrackerStepState.DONE,
            )

            val step2State =
              when (paymentStatus) {
                UpiPaymentStatus.IDLE -> TrackerStepState.PENDING
                UpiPaymentStatus.WAITING_FOR_UPI -> TrackerStepState.IN_PROGRESS
                UpiPaymentStatus.SUCCESS -> TrackerStepState.DONE
                UpiPaymentStatus.PENDING_SUBMITTED -> TrackerStepState.WARNING
                UpiPaymentStatus.FAILED,
                UpiPaymentStatus.CANCELLED,
                UpiPaymentStatus.NO_UPI_APP,
                -> TrackerStepState.ERROR
              }
            val step2Subtitle =
              when (paymentStatus) {
                UpiPaymentStatus.IDLE -> "Tap Pay button to open GPay / PhonePe / Paytm / BHIM"
                UpiPaymentStatus.WAITING_FOR_UPI -> "Waiting for UPI app & bank SUCCESS callback..."
                UpiPaymentStatus.SUCCESS ->
                  "Bank verified SUCCESS (Ref: ${verificationResult?.verifiedReference.orEmpty()})"
                UpiPaymentStatus.PENDING_SUBMITTED -> "Bank returned PENDING — not confirmed yet"
                UpiPaymentStatus.CANCELLED -> "Cancelled — payment not completed"
                UpiPaymentStatus.FAILED -> "Failed — bank rejected or unverified callback"
                UpiPaymentStatus.NO_UPI_APP -> "No UPI app installed on this device"
              }
            TrackerStepRow(
              stepNumber = "2",
              title = "UPI App & Bank Confirmation",
              subtitle = step2Subtitle,
              state = step2State,
            )

            val step3State =
              when {
                paymentStatus == UpiPaymentStatus.SUCCESS && isSubmitting ->
                  TrackerStepState.IN_PROGRESS
                paymentStatus == UpiPaymentStatus.SUCCESS -> TrackerStepState.DONE
                else -> TrackerStepState.LOCKED
              }
            val step3Subtitle =
              when {
                paymentStatus == UpiPaymentStatus.SUCCESS && isSubmitting ->
                  "Payment verified! Completing & saving now..."
                paymentStatus == UpiPaymentStatus.SUCCESS ->
                  "Verified! Proceeding automatically."
                else -> "Locked until UPI bank confirms SUCCESS"
              }
            TrackerStepRow(
              stepNumber = "3",
              title = "Auto-Verify & Save",
              subtitle = step3Subtitle,
              state = step3State,
            )
          }
        }

        // Strict Status Feedback Banner
        verificationResult?.let { result ->
          val (bgColor, fgColor, icon) =
            when (result.status) {
              UpiPaymentStatus.SUCCESS ->
                Triple(BrokerGreen.copy(alpha = 0.14f), BrokerGreen, Icons.Filled.CheckCircle)
              UpiPaymentStatus.PENDING_SUBMITTED ->
                Triple(BrokerAmber.copy(alpha = 0.14f), BrokerAmber, Icons.Filled.HourglassTop)
              UpiPaymentStatus.CANCELLED ->
                Triple(
                  MaterialTheme.colorScheme.errorContainer,
                  MaterialTheme.colorScheme.onErrorContainer,
                  Icons.Filled.Cancel,
                )
              else ->
                Triple(
                  MaterialTheme.colorScheme.errorContainer,
                  MaterialTheme.colorScheme.onErrorContainer,
                  Icons.Filled.ErrorOutline,
                )
            }
          Surface(
            color = bgColor,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("upi_tracker_status_banner"),
          ) {
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().padding(10.dp),
            ) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(18.dp).padding(top = 1.dp),
              )
              Text(
                text = result.message,
                style = MaterialTheme.typography.bodySmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 17.sp,
              )
            }
          }
        }

        // Anti-bypass security note
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "Automatic verification only — manual confirmation is disabled. Unpaid actions are blocked.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      val isRetry =
        paymentStatus == UpiPaymentStatus.FAILED ||
          paymentStatus == UpiPaymentStatus.CANCELLED ||
          paymentStatus == UpiPaymentStatus.PENDING_SUBMITTED ||
          paymentStatus == UpiPaymentStatus.NO_UPI_APP
      Button(
        onClick = launchTrackedPayment,
        enabled = !isBusy,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (paymentStatus == UpiPaymentStatus.SUCCESS) BrokerGreen else BrokerBlue,
          ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.height(48.dp).testTag("upi_open_app_button"),
      ) {
        when {
          paymentStatus == UpiPaymentStatus.WAITING_FOR_UPI -> {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Waiting for UPI...", fontWeight = FontWeight.Bold, color = Color.White)
          }

          paymentStatus == UpiPaymentStatus.SUCCESS || isSubmitting -> {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Verified • Saving...", fontWeight = FontWeight.Bold, color = Color.White)
          }

          isRetry -> {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Retry ₹${purpose.amountInr} UPI", fontWeight = FontWeight.Bold, color = Color.White)
          }

          else -> {
            Icon(
              imageVector = Icons.Filled.Payments,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Pay ₹${purpose.amountInr} via UPI", fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isBusy,
        modifier = Modifier.height(48.dp).testTag("upi_cancel_button"),
      ) {
        Text("Cancel")
      }
    },
  )
}

private enum class TrackerStepState {
  DONE,
  IN_PROGRESS,
  PENDING,
  WARNING,
  ERROR,
  LOCKED,
}

@Composable
private fun TrackerStepRow(
  stepNumber: String,
  title: String,
  subtitle: String,
  state: TrackerStepState,
) {
  val badgeColor =
    when (state) {
      TrackerStepState.DONE -> BrokerGreen
      TrackerStepState.IN_PROGRESS -> BrokerBlue
      TrackerStepState.WARNING -> BrokerAmber
      TrackerStepState.ERROR -> MaterialTheme.colorScheme.error
      TrackerStepState.PENDING -> BrokerIndigo.copy(alpha = 0.65f)
      TrackerStepState.LOCKED -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }

  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Surface(
      color = badgeColor.copy(alpha = 0.16f),
      shape = CircleShape,
      modifier = Modifier.size(26.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        when (state) {
          TrackerStepState.DONE ->
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = BrokerGreen,
              modifier = Modifier.size(18.dp),
            )
          TrackerStepState.IN_PROGRESS ->
            CircularProgressIndicator(
              color = BrokerBlue,
              strokeWidth = 2.dp,
              modifier = Modifier.size(15.dp),
            )
          TrackerStepState.ERROR ->
            Icon(
              imageVector = Icons.Filled.Cancel,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(17.dp),
            )
          TrackerStepState.WARNING ->
            Icon(
              imageVector = Icons.Filled.HourglassTop,
              contentDescription = null,
              tint = BrokerAmber,
              modifier = Modifier.size(16.dp),
            )
          TrackerStepState.LOCKED ->
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
          TrackerStepState.PENDING ->
            Text(
              text = stepNumber,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = badgeColor,
            )
        }
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color =
          if (state == TrackerStepState.LOCKED) MaterialTheme.colorScheme.onSurfaceVariant
          else MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color =
          when (state) {
            TrackerStepState.DONE -> BrokerGreen
            TrackerStepState.ERROR -> MaterialTheme.colorScheme.error
            TrackerStepState.WARNING -> BrokerAmber
            else -> MaterialTheme.colorScheme.onSurfaceVariant
          },
        lineHeight = 15.sp,
      )
    }
  }
}
