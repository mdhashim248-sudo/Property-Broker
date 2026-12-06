package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.PremiumSchedule
import com.example.data.model.ReferralCodeInfo
import com.example.data.model.ReferralInstallRecord
import com.example.ui.theme.BrokerAmber
import com.example.ui.theme.BrokerBlue
import com.example.ui.theme.BrokerGreen
import com.example.ui.theme.BrokerIndigo
import com.example.ui.theme.BrokerPurple
import com.example.ui.theme.WhatsAppGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReferralScreen(
  myReferralCode: String,
  referredByCode: String,
  referralCodeInfo: ReferralCodeInfo?,
  myReferrals: List<ReferralInstallRecord>,
  isSubmitting: Boolean,
  isPremiumActive: Boolean,
  showPremiumOption: Boolean = PremiumSchedule.isPaymentSystemLive(),
  onRedeemCode: (String) -> Unit,
  onBack: () -> Unit,
  onOpenHome: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenMyProperties: () -> Unit,
  onOpenPremium: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
) {
  val context = LocalContext.current
  var friendCodeInput by remember { mutableStateOf("") }
  val installCount = maxOf(referralCodeInfo?.installCount ?: 0L, myReferrals.size.toLong())
  val progressToMega = (installCount.toFloat() / 500f).coerceIn(0f, 1f)

  val playStoreUrl = "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
  val shareReferralInvite: () -> Unit = {
    val codeText = myReferralCode.ifBlank { "Generating..." }
    val shareMessage =
      buildString {
        appendLine("🏆 Refer Karein aur Jeetein! Download Property Broker App!")
        appendLine("Use my Referral Code during Sign Up / Install: $codeText")
        appendLine()
        appendLine("Buy, Sell, Rent & Heavy Deposit verified properties directly.")
        append("Download App: $playStoreUrl")
      }
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Join Property Broker with my Referral Code $codeText")
        putExtra(Intent.EXTRA_TEXT, shareMessage)
      }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Share Referral Code"))
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        title = { Text(stringResource(R.string.menu_refer_earn), fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          AppOverflowMenu(
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            onOpenHome = onOpenHome,
            onOpenProfile = onOpenProfile,
            onOpenMyProperties = onOpenMyProperties,
            onOpenReferrals = {},
            onOpenPremium = onOpenPremium,
            onOpenTerms = onOpenTerms,
            onSignOut = onSignOut,
            menuButtonTestTag = "referral_overflow_menu",
          )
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
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .background(MaterialTheme.colorScheme.background),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier =
          Modifier.widthIn(max = 580.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
      ) {
        // User-provided Referral Mega Reward Poster
        Card(
          shape = RoundedCornerShape(16.dp),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
          modifier = Modifier.fillMaxWidth().testTag("referral_screen_poster"),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_referral_poster),
            contentDescription = stringResource(R.string.referral_poster_cd),
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
          )
        }

        // Your Unique Referral Code Card
        Card(
          shape = RoundedCornerShape(16.dp),
          elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
          modifier = Modifier.fillMaxWidth().testTag("my_referral_code_card"),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .background(Brush.linearGradient(listOf(BrokerIndigo, BrokerBlue)))
                .padding(18.dp),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.CardGiftcard,
                  contentDescription = null,
                  tint = Color(0xFFFFD54F),
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = "YOUR UNIQUE REFERRAL CODE",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.sp,
                  color = Color.White.copy(alpha = 0.9f),
                )
              }

              Surface(
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                  Text(
                    text = myReferralCode.ifBlank { "Generating..." },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                    color = Color.White,
                    modifier = Modifier.testTag("referral_code_value"),
                  )
                  IconButton(
                    onClick = {
                      if (myReferralCode.isNotBlank()) {
                        val clipboard =
                          context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                          ClipData.newPlainText("Referral Code", myReferralCode)
                        )
                        Toast.makeText(context, "Referral code copied!", Toast.LENGTH_SHORT).show()
                      }
                    },
                    modifier = Modifier.size(48.dp).testTag("copy_referral_code_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ContentCopy,
                      contentDescription = "Copy referral code",
                      tint = Color.White,
                    )
                  }
                }
              }

              Button(
                onClick = shareReferralInvite,
                enabled = myReferralCode.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("share_referral_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Share,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Share Code & Invite Friends",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
              }
            }
          }
        }

        // Referral Progress & Milestones Card
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column {
                Text(
                  text = "Verified App Installs",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = BrokerIndigo,
                )
                Text(
                  text = "Tracked automatically for Admin rewards",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Surface(
                color = BrokerGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
              ) {
                Text(
                  text = "$installCount / 500",
                  fontSize = 16.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = BrokerGreen,
                  modifier =
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                      .testTag("referral_install_count"),
                )
              }
            }

            LinearProgressIndicator(
              progress = { progressToMega },
              color = BrokerGreen,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              MilestoneChip(
                title = "1+ Installs",
                reward = "₹1 / referral",
                reached = installCount >= 1L,
                modifier = Modifier.weight(1f),
              )
              MilestoneChip(
                title = "100 Installs",
                reward = "+₹100 Bonus",
                reached = installCount >= 100L,
                modifier = Modifier.weight(1f),
              )
              MilestoneChip(
                title = "500 Installs",
                reward = "Up to ₹5,000",
                reached = installCount >= 500L,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        // Redeem Friend's Referral Code (One-time if skipped at install/signup)
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            if (referredByCode.isNotBlank()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Verified,
                  contentDescription = null,
                  tint = BrokerGreen,
                  modifier = Modifier.size(22.dp),
                )
                Column {
                  Text(
                    text = "Referral Code Applied",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = BrokerGreen,
                  )
                  Text(
                    text = "You joined using code: $referredByCode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else {
              Text(
                text = "Have a Friend's Referral Code?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BrokerIndigo,
              )
              Text(
                text = "Enter the referral code shared with you during app installation (one-time only).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                OutlinedTextField(
                  value = friendCodeInput,
                  onValueChange = {
                    friendCodeInput = it.uppercase().filter(Char::isLetterOrDigit).take(20)
                  },
                  placeholder = { Text(stringResource(R.string.referral_code_placeholder)) },
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("redeem_referral_input"),
                )
                Button(
                  onClick = { onRedeemCode(friendCodeInput) },
                  enabled = friendCodeInput.length >= 4 && !isSubmitting,
                  colors = ButtonDefaults.buttonColors(containerColor = BrokerPurple),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.height(54.dp).testTag("redeem_referral_button"),
                ) {
                  if (isSubmitting) {
                    CircularProgressIndicator(
                      color = Color.White,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(18.dp),
                    )
                  } else {
                    Text("Apply", fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }

        // List of Friends Who Installed Using User's Code
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.GroupAdd,
                contentDescription = null,
                tint = BrokerBlue,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = "People Who Joined via Your Code (${myReferrals.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BrokerIndigo,
              )
            }

            if (myReferrals.isEmpty()) {
              Text(
                text = "No referred installs yet. Share your code above on WhatsApp to start earning!",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
              myReferrals.forEach { rec ->
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Surface(
                        color = BrokerBlue.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp),
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Text(
                            text = rec.referredUserName.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                            fontWeight = FontWeight.Bold,
                            color = BrokerBlue,
                          )
                        }
                      }
                      Column {
                        Text(
                          text = rec.referredUserName.ifBlank { "Verified Member" },
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 14.sp,
                        )
                        val dateText =
                          rec.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                        Text(
                          text = "Installed on $dateText",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = "Verified install",
                      tint = BrokerGreen,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }

        OutlinedButton(
          onClick = onOpenTerms,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Read Referral & Payment Rules", color = BrokerIndigo, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun MilestoneChip(
  title: String,
  reward: String,
  reached: Boolean,
  modifier: Modifier = Modifier,
) {
  val accent = if (reached) BrokerGreen else BrokerAmber
  Surface(
    color = accent.copy(alpha = 0.12f),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
      Text(
        text = title,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = reward,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = accent,
        textAlign = TextAlign.Center,
      )
    }
  }
}
