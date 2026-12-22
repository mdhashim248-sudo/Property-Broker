package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AppUpdateChecker
import com.example.data.AppUpdateRequirement
import com.example.data.ChatRepository
import com.example.data.LocalNotificationStore
import com.example.data.NetworkMonitor
import com.example.data.NotificationDeepLink
import com.example.data.OfflineCacheManager
import com.example.data.PremiumSchedule
import com.example.data.PropertyAlertMatcher
import com.example.data.PropertyLocalNotifier
import com.example.data.PropertyRepository
import com.example.data.ReferralInstallStore
import com.example.data.SavedPropertyAlert
import com.example.data.TermsAcceptanceStore
import com.example.data.UiState
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.deleteAuthenticatedFirebaseAccount
import com.example.data.model.ListingType
import com.example.data.model.PropertySearchMatcher
import com.example.data.model.UserRole
import com.example.data.signOutUser
import com.example.ui.screens.AddPropertyScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ChatsListScreen
import com.example.ui.screens.ExplorePropertiesScreen
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.screens.HeavyDepositOptionsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MyPropertiesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PremiumScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PropertyDetailScreen
import com.example.ui.screens.ReferralScreen
import com.example.ui.screens.RentOptionsScreen
import com.example.ui.screens.SuspendedAccountScreen
import com.example.ui.screens.TermsAndConditionsScreen
import com.example.ui.theme.PropertyBrokerTheme
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.PropertyAiViewModel
import com.example.ui.viewmodel.PropertyDetailViewModel
import com.example.ui.viewmodel.PropertySmartParseViewModel
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

object Routes {
  const val HOME = "home"
  const val RENT_OPTIONS = "rent_options"
  const val HEAVY_DEPOSIT_OPTIONS = "heavy_deposit_options"
  const val PROPERTY_LIST = "property_list/{mode}"
  const val ADD_PROPERTY = "add_property/{listingType}?aiPaste={aiPaste}"
  const val PROPERTY_DETAIL = "property_detail/{propertyId}"
  const val CHATS = "chats"
  const val CHAT_THREAD = "chat_thread/{chatId}"
  const val AI_ASSISTANT = "ai_assistant"
  const val NOTIFICATIONS = "notifications"
  const val PROFILE = "profile"
  const val MY_PROPERTIES = "my_properties"
  const val REFERRALS = "referrals"
  const val PREMIUM = "premium"
  const val TERMS = "terms"

  fun propertyList(mode: String) = "property_list/$mode"
  fun addProperty(type: ListingType, expandAiPaste: Boolean = false) =
    "add_property/${type.name}?aiPaste=$expandAiPaste"
  fun propertyDetail(propertyId: String) = "property_detail/$propertyId"
  fun chatThread(chatId: String) = "chat_thread/$chatId"
}

private const val NAV_ANIM_DURATION_MS = 200

class MainActivity : ComponentActivity() {
  private val deepLinkFlow = MutableStateFlow<NotificationDeepLink?>(null)
  private var appUpdateManager: AppUpdateManager? = null
  private var updateFlowActive = false
  private val playUpdateLauncher =
    registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
      updateFlowActive = false
      if (result.resultCode != RESULT_OK) {
        // Re-check Play update status so an available immediate update stays enforced
        checkPlayStoreImmediateUpdate(resumeOnly = true)
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
    configureAppCheck(this, intent)
    // STEP 2: Enable persistent Firestore offline cache (100 MB) and Coil disk image cache (100 MB)
    OfflineCacheManager.initialize(this)
    // STEP 3: Check Google Play Immediate In-App Update right at launch (even before sign-in)
    appUpdateManager = runCatching { AppUpdateManagerFactory.create(this) }.getOrNull()
    checkPlayStoreImmediateUpdate(resumeOnly = false)
    deepLinkFlow.value = PropertyLocalNotifier.extractDeepLink(intent)
    enableEdgeToEdge()
    setContent {
      PropertyBrokerTheme {
        val pendingDeepLink by deepLinkFlow.collectAsStateWithLifecycle()
        AppNavigation(
          pendingDeepLink = pendingDeepLink,
          onConsumeDeepLink = { deepLinkFlow.value = null },
          onTriggerPlayUpdate = { onFallback ->
            triggerPlayStoreImmediateUpdate(onFallback = onFallback)
          },
        )
      }
    }
  }

  override fun onResume() {
    super.onResume()
    checkPlayStoreImmediateUpdate(resumeOnly = true)
  }

  private fun checkPlayStoreImmediateUpdate(resumeOnly: Boolean) {
    val manager = appUpdateManager ?: return
    if (updateFlowActive) return
    runCatching {
      manager.appUpdateInfo.addOnSuccessListener { info ->
        val shouldStart =
          when (info.updateAvailability()) {
            UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> true
            UpdateAvailability.UPDATE_AVAILABLE -> !resumeOnly
            else -> false
          }
        if (shouldStart && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
          runCatching {
            updateFlowActive = true
            manager.startUpdateFlowForResult(
              info,
              playUpdateLauncher,
              AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
            )
          }.onFailure {
            updateFlowActive = false
          }
        }
      }
    }
  }

  private fun triggerPlayStoreImmediateUpdate(onFallback: () -> Unit) {
    val manager = appUpdateManager
    if (manager == null) {
      onFallback()
      return
    }
    runCatching {
      manager.appUpdateInfo
        .addOnSuccessListener { info ->
          val canLaunchPlay =
            (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ||
              info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) &&
              info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
          if (canLaunchPlay) {
            val started =
              runCatching {
                updateFlowActive = true
                manager.startUpdateFlowForResult(
                  info,
                  playUpdateLauncher,
                  AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
                )
                true
              }.getOrDefault(false)
            if (!started) {
              updateFlowActive = false
              onFallback()
            }
          } else {
            onFallback()
          }
        }
        .addOnFailureListener {
          onFallback()
        }
    }.onFailure {
      onFallback()
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    PropertyLocalNotifier.extractDeepLink(intent)?.let { link ->
      deepLinkFlow.value = link
    }
  }
}

@Composable
fun AppNavigation(
  pendingDeepLink: NotificationDeepLink? = null,
  onConsumeDeepLink: () -> Unit = {},
  onTriggerPlayUpdate: (onFallback: () -> Unit) -> Unit = { fallback -> fallback() },
) {
  val context = LocalContext.current
  val auth =
    remember(context) {
      runCatching {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
          FirebaseApp.initializeApp(context.applicationContext)
        }
        Firebase.auth
      }.getOrNull()
    }
  val authState = remember(auth) { auth?.authStateFlow() ?: flowOf(null) }
  val currentUser by authState.collectAsStateWithLifecycle(initialValue = auth?.currentUser)
  val user = currentUser

  var suspendedLockedEmail by remember { mutableStateOf<String?>(null) }
  var pendingSignUpName by remember { mutableStateOf<String?>(null) }
  var pendingSignUpPhone by remember { mutableStateOf<String?>(null) }
  var pendingSignUpCity by remember { mutableStateOf<String?>(null) }
  var pendingSignUpState by remember { mutableStateOf<String?>(null) }
  var pendingSignUpPinCode by remember { mutableStateOf<String?>(null) }
  val notificationStore = remember(context) { LocalNotificationStore(context) }
  val termsAcceptanceStore = remember(context) { TermsAcceptanceStore(context) }
  val referralInstallStore = remember(context) { ReferralInstallStore(context) }
  val gateScope = rememberCoroutineScope()
  val gateCredentialManager = remember(context) { CredentialManager.create(context) }

  if (suspendedLockedEmail != null) {
    SuspendedAccountScreen(
      userEmail = suspendedLockedEmail.orEmpty(),
      onSignOut = {
        suspendedLockedEmail = null
        notificationStore.resetWatchBaselines()
        signOutUser(gateCredentialManager, gateScope)
      },
    )
  } else if (user == null) {
    AuthScreen(
      initialReferralCode = referralInstallStore.getPendingReferralCode(),
      onAuthSuccess = { name, phone, refCode, city, stateName, pinCode ->
        if (!name.isNullOrBlank()) pendingSignUpName = name
        if (!phone.isNullOrBlank()) pendingSignUpPhone = phone
        if (!refCode.isNullOrBlank()) referralInstallStore.savePendingReferralCode(refCode)
        if (!city.isNullOrBlank()) pendingSignUpCity = city
        if (!stateName.isNullOrBlank()) pendingSignUpState = stateName
        if (!pinCode.isNullOrBlank()) pendingSignUpPinCode = pinCode
      },
    )
  } else {
    key(user.uid) {
      var hasAcceptedTerms by remember(user.uid) {
        mutableStateOf(termsAcceptanceStore.hasAccepted(user.uid))
      }
      var updateRequirement by remember(user.uid) {
        mutableStateOf<AppUpdateRequirement?>(null)
      }
      var isCheckingUpdate by remember(user.uid) { mutableStateOf(false) }
      var updateCheckTrigger by remember(user.uid) { mutableStateOf(0) }
      val lifecycleOwner = LocalLifecycleOwner.current

      var isFirstResume by remember(user.uid) { mutableStateOf(true) }

      DisposableEffect(lifecycleOwner, user.uid) {
        val observer = LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            if (isFirstResume) {
              isFirstResume = false
            } else {
              updateCheckTrigger++
            }
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      LaunchedEffect(user.uid, updateCheckTrigger) {
        isCheckingUpdate = true
        val requirement =
          runCatching {
            val db = OfflineCacheManager.getConfiguredFirestore(context)
            AppUpdateChecker.fetchUpdateRequirement(db)
          }.getOrNull()
        if (requirement != null) {
          updateRequirement = requirement
        }
        isCheckingUpdate = false
      }

      val activeUpdateReq = updateRequirement
      if (activeUpdateReq != null && (activeUpdateReq.isUpdateRequired || activeUpdateReq.isMaintenanceMode)) {
        ForceUpdateScreen(
          requirement = activeUpdateReq,
          isChecking = isCheckingUpdate,
          onUpdateNow = {
            onTriggerPlayUpdate {
              AppUpdateChecker.openPlayStoreUpdate(context, activeUpdateReq.playStoreUrl)
            }
          },
          onCheckAgain = { updateCheckTrigger++ },
        )
      } else if (!hasAcceptedTerms) {
        TermsAndConditionsScreen(
          isPremiumActive = false,
          requireAcceptance = true,
          onAcceptTerms = {
            termsAcceptanceStore.markAccepted(user.uid)
            hasAcceptedTerms = true
          },
          onBack = {},
          onOpenHome = {},
          onOpenProfile = {},
          onOpenMyProperties = {},
          onOpenReferrals = {},
          onOpenPremium = {},
          onSignOut = {
            notificationStore.resetWatchBaselines()
            pendingSignUpName = null
            pendingSignUpPhone = null
            pendingSignUpCity = null
            pendingSignUpState = null
            pendingSignUpPinCode = null
            signOutUser(gateCredentialManager, gateScope)
          },
        )
      } else {
        AuthenticatedShell(
          user = user,
          preferredName = pendingSignUpName,
          preferredPhone = pendingSignUpPhone.orEmpty(),
          preferredCity = pendingSignUpCity,
          preferredState = pendingSignUpState,
          preferredPinCode = pendingSignUpPinCode,
          notificationStore = notificationStore,
          termsAcceptanceStore = termsAcceptanceStore,
          referralInstallStore = referralInstallStore,
          pendingDeepLink = pendingDeepLink,
          onConsumeDeepLink = onConsumeDeepLink,
          onSuspendedLock = { email ->
            suspendedLockedEmail = email
            notificationStore.resetWatchBaselines()
            pendingSignUpName = null
            pendingSignUpPhone = null
            pendingSignUpCity = null
            pendingSignUpState = null
            pendingSignUpPinCode = null
          },
          onSignOutCleanup = {
            notificationStore.resetWatchBaselines()
            pendingSignUpName = null
            pendingSignUpPhone = null
            pendingSignUpCity = null
            pendingSignUpState = null
            pendingSignUpPinCode = null
          },
        )
      }
    }
  }
}

@Composable
private fun AuthenticatedShell(
  user: FirebaseUser,
  preferredName: String?,
  preferredPhone: String,
  preferredCity: String?,
  preferredState: String?,
  preferredPinCode: String?,
  notificationStore: LocalNotificationStore,
  termsAcceptanceStore: TermsAcceptanceStore,
  referralInstallStore: ReferralInstallStore,
  pendingDeepLink: NotificationDeepLink?,
  onConsumeDeepLink: () -> Unit,
  onSuspendedLock: (String) -> Unit,
  onSignOutCleanup: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val marketplaceViewModel: MarketplaceViewModel =
    viewModel(
      key = user.uid,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val db = OfflineCacheManager.getConfiguredFirestore(app)
            MarketplaceViewModel(
              propertyRepository = PropertyRepository(db),
              chatRepository = ChatRepository(db),
              currentUserId = user.uid,
            )
          }
        },
    )

  LaunchedEffect(user.uid, preferredName, preferredCity, preferredState) {
    val pendingRef = referralInstallStore.getPendingReferralCode().ifBlank { null }
    marketplaceViewModel.ensureProfile(
      user = user,
      preferredDisplayName = preferredName,
      pendingReferralCode = pendingRef,
      preferredCity = preferredCity,
      preferredState = preferredState,
      preferredPinCode = preferredPinCode,
      onReferralApplied = { referralInstallStore.clearPendingReferralCode() },
    )
  }

  val userProfile by marketplaceViewModel.userProfile.collectAsStateWithLifecycle()
  val activePropertiesState by
    marketplaceViewModel.activePropertiesState.collectAsStateWithLifecycle()
  val filteredPropertiesState by
    marketplaceViewModel.filteredPropertiesState.collectAsStateWithLifecycle()
  val hasMoreActiveProperties by
    marketplaceViewModel.hasMoreActiveProperties.collectAsStateWithLifecycle()
  val isLoadingMoreProperties by
    marketplaceViewModel.isLoadingMoreProperties.collectAsStateWithLifecycle()
  val favoriteIds by marketplaceViewModel.favoriteIds.collectAsStateWithLifecycle()
  val membership by marketplaceViewModel.membership.collectAsStateWithLifecycle()
  val myChatsState by marketplaceViewModel.myChatsState.collectAsStateWithLifecycle()
  val filter by marketplaceViewModel.filter.collectAsStateWithLifecycle()
  val actionBanner by marketplaceViewModel.actionBanner.collectAsStateWithLifecycle()
  val isSubmitting by marketplaceViewModel.isSubmitting.collectAsStateWithLifecycle()

  val savedAlerts by notificationStore.savedAlerts.collectAsStateWithLifecycle()
  val notificationSettings by notificationStore.settings.collectAsStateWithLifecycle()
  val recentAlerts by notificationStore.recentAlerts.collectAsStateWithLifecycle()

  var isDeletingAccount by remember { mutableStateOf(false) }

  val isPremiumActive =
    remember(membership) { membership?.isBuyerPassActive() == true }
  val showPremiumOption = remember { PremiumSchedule.isPaymentSystemLive() }
  val activeAlertCount by remember { derivedStateOf { savedAlerts.count { it.enabled } } }
  val unreadAlertCount by remember { derivedStateOf { recentAlerts.count { !it.isRead } } }

  val aiViewModel: PropertyAiViewModel = viewModel(key = "${user.uid}_ai_vm")
  var homeSearchQuery by remember { mutableStateOf("") }

  val activePropertiesList by remember {
    derivedStateOf { (activePropertiesState as? UiState.Success)?.data.orEmpty() }
  }

  val homeSearchMatchCount by remember {
    derivedStateOf {
      val data = (activePropertiesState as? UiState.Success)?.data ?: return@derivedStateOf null
      if (homeSearchQuery.isBlank()) null
      else data.count { item -> PropertySearchMatcher.matches(item, homeSearchQuery) }
    }
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val activeChatId =
    if (backStackEntry?.destination?.route == Routes.CHAT_THREAD) {
      backStackEntry?.arguments?.getString("chatId")
    } else null
  val snackbarHostState = remember { SnackbarHostState() }

  fun navigateSingleTop(route: String) {
    navController.navigate(route) {
      launchSingleTop = true
    }
  }

  LaunchedEffect(pendingDeepLink) {
    pendingDeepLink?.let { link ->
      when (link.type) {
        PropertyLocalNotifier.DEEP_LINK_PROPERTY ->
          navigateSingleTop(Routes.propertyDetail(link.targetId))
        PropertyLocalNotifier.DEEP_LINK_CHAT ->
          navigateSingleTop(Routes.chatThread(link.targetId))
      }
      onConsumeDeepLink()
    }
  }

  LaunchedEffect(activePropertiesState) {
    val loaded = (activePropertiesState as? UiState.Success)?.data ?: return@LaunchedEffect
    val triggered = notificationStore.processPropertiesSnapshot(loaded)
    triggered.firstOrNull()?.let { alert ->
      snackbarHostState.showSnackbar("Alert: ${alert.title}")
    }
  }

  LaunchedEffect(myChatsState) {
    val loadedChats = (myChatsState as? UiState.Success)?.data ?: return@LaunchedEffect
    val triggered = notificationStore.processChatsSnapshot(loadedChats, user.uid, activeChatId)
    triggered.firstOrNull()?.let { alert ->
      snackbarHostState.showSnackbar(alert.title)
    }
  }

  LaunchedEffect(actionBanner) {
    actionBanner?.let {
      snackbarHostState.showSnackbar(it)
      marketplaceViewModel.clearBanner()
    }
  }

  val displayName =
    preferredName?.ifBlank { null }
      ?: userProfile?.displayName?.ifBlank { null }
      ?: user.displayName?.ifBlank { null }
      ?: user.email?.substringBefore("@")
      ?: "Member"
  val userEmail = user.email ?: ""

  val performSignOut: () -> Unit = {
    scope.launch {
      PremiumSchedule.resetServerTimeSync()
      OfflineCacheManager.clearMediaCache(context)
      runCatching { OfflineCacheManager.getConfiguredFirestore(context).clearPersistence() }
      onSignOutCleanup()
      signOutUser(credentialManager, scope)
    }
  }

  val performDeleteAccount: () -> Unit = {
    if (!isDeletingAccount) {
      scope.launch {
        isDeletingAccount = true
        val dataResult = marketplaceViewModel.deleteUserAccountData()
        if (dataResult.isFailure) {
          isDeletingAccount = false
          marketplaceViewModel.showMessage(
            "Unable to delete account data right now. Please try again."
          )
          return@launch
        }
        notificationStore.clearHistory()
        notificationStore.resetWatchBaselines()
        termsAcceptanceStore.clearAcceptance(user.uid)
        OfflineCacheManager.clearMediaCache(context)
        runCatching { OfflineCacheManager.getConfiguredFirestore(context).clearPersistence() }
        val authResult = deleteAuthenticatedFirebaseAccount(credentialManager)
        isDeletingAccount = false
        if (authResult.isSuccess) {
          PremiumSchedule.resetServerTimeSync()
          onSignOutCleanup()
        } else {
          marketplaceViewModel.showMessage(
            "Please sign out and sign in again to complete account deletion."
          )
        }
      }
    }
  }

  if (userProfile?.isSuspended == true) {
    LaunchedEffect(user.uid, userProfile?.isSuspended) {
      PremiumSchedule.resetServerTimeSync()
      OfflineCacheManager.clearMediaCache(context)
      runCatching { OfflineCacheManager.getConfiguredFirestore(context).clearPersistence() }
      onSuspendedLock(userEmail)
      signOutUser(credentialManager, scope)
    }
    SuspendedAccountScreen(
      userEmail = userEmail,
      onSignOut = performSignOut,
    )
    return
  }

  val isOnlineFlow = remember(context) { NetworkMonitor.observeIsOnline(context) }
  val isOnline by
    isOnlineFlow.collectAsStateWithLifecycle(
      initialValue = remember(context) { NetworkMonitor.isCurrentlyOnline(context) }
    )
  var wasOffline by remember { mutableStateOf(false) }
  val backOnlineMessage = stringResource(R.string.back_online_sync_message)

  LaunchedEffect(isOnline) {
    if (!isOnline) {
      wasOffline = true
    } else if (wasOffline) {
      wasOffline = false
      snackbarHostState.showSnackbar(backOnlineMessage)
    }
  }

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      AnimatedVisibility(
        visible = !isOnline,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier =
            Modifier.fillMaxWidth()
              .background(Color(0xFF1E293B))
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 8.dp)
              .testTag("offline_mode_banner"),
        ) {
          Icon(
            imageVector = Icons.Filled.CloudOff,
            contentDescription = null,
            tint = Color(0xFFFBBF24),
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.offline_banner_message),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp,
          )
        }
      }
      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .then(
              if (!isOnline) Modifier.consumeWindowInsets(WindowInsets.statusBars)
              else Modifier
            )
      ) {
        NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = {
          fadeIn(tween(NAV_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) +
            slideInHorizontally(tween(NAV_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) {
              it / 10
            }
        },
        exitTransition = {
          fadeOut(tween(NAV_ANIM_DURATION_MS, easing = FastOutSlowInEasing))
        },
        popEnterTransition = {
          fadeIn(tween(NAV_ANIM_DURATION_MS, easing = FastOutSlowInEasing))
        },
        popExitTransition = {
          fadeOut(tween(NAV_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) +
            slideOutHorizontally(tween(NAV_ANIM_DURATION_MS, easing = FastOutSlowInEasing)) {
              it / 10
            }
        },
      ) {
        composable(Routes.HOME) {
          HomeDashboardScreen(
            displayName = displayName,
            favoriteCount = favoriteIds.size,
            activeAlertCount = activeAlertCount,
            unreadAlertCount = unreadAlertCount,
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            searchQuery = homeSearchQuery,
            searchMatchCount = homeSearchMatchCount,
            onSearchQueryChange = { q -> homeSearchQuery = q },
            onSearchSubmit = { q ->
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.updateSearchQuery(q.trim())
              navController.navigate(Routes.propertyList("SEARCH"))
            },
            onQuickFilterListingType = { type ->
              marketplaceViewModel.resetFilters()
              if (homeSearchQuery.isNotBlank()) {
                marketplaceViewModel.updateSearchQuery(homeSearchQuery.trim())
              }
              marketplaceViewModel.setListingTypeFilter(type)
              val routeMode =
                when (type) {
                  ListingType.SALE -> "SALE"
                  ListingType.RENT -> "RENT"
                  ListingType.HEAVY_DEPOSIT -> "HEAVY_DEPOSIT"
                }
              navController.navigate(Routes.propertyList(routeMode))
            },
            onQuickFilterCategory = { category ->
              marketplaceViewModel.resetFilters()
              if (homeSearchQuery.isNotBlank()) {
                marketplaceViewModel.updateSearchQuery(homeSearchQuery.trim())
              }
              marketplaceViewModel.setCategoryFilter(category)
              navController.navigate(Routes.propertyList("SEARCH"))
            },
            onOpenAiTool = { navigateSingleTop(Routes.AI_ASSISTANT) },
            onOpenAiSmartAdd = {
              navController.navigate(Routes.addProperty(ListingType.SALE, expandAiPaste = true))
            },
            onOpenAlerts = { navigateSingleTop(Routes.NOTIFICATIONS) },
            onOpenSaleList = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setListingTypeFilter(ListingType.SALE)
              navController.navigate(Routes.propertyList("SALE"))
            },
            onOpenBuyList = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setListingTypeFilter(ListingType.SALE)
              navController.navigate(Routes.propertyList("BUY"))
            },
            onOpenRentOptions = { navigateSingleTop(Routes.RENT_OPTIONS) },
            onOpenHeavyDeposit = { navigateSingleTop(Routes.HEAVY_DEPOSIT_OPTIONS) },
            onOpenMap = {
              marketplaceViewModel.resetFilters()
              navController.navigate(Routes.propertyList("MAP"))
            },
            onOpenFavorites = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setFavoritesOnly(true)
              navController.navigate(Routes.propertyList("FAVORITES"))
            },
            onOpenChats = { navigateSingleTop(Routes.CHATS) },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
            onOpenMyProperties = { navigateSingleTop(Routes.MY_PROPERTIES) },
            onOpenReferrals = { navigateSingleTop(Routes.REFERRALS) },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onOpenTerms = { navigateSingleTop(Routes.TERMS) },
            onSignOut = performSignOut,
          )
        }

        composable(Routes.RENT_OPTIONS) {
          RentOptionsScreen(
            onBack = { navController.popBackStack() },
            onSelectOwner = { navController.navigate(Routes.addProperty(ListingType.RENT)) },
            onSelectRenter = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setListingTypeFilter(ListingType.RENT)
              navController.navigate(Routes.propertyList("RENT"))
            },
          )
        }

        composable(Routes.HEAVY_DEPOSIT_OPTIONS) {
          HeavyDepositOptionsScreen(
            onBack = { navController.popBackStack() },
            onSelectOwner = {
              navController.navigate(Routes.addProperty(ListingType.HEAVY_DEPOSIT))
            },
            onSelectSeeker = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setListingTypeFilter(ListingType.HEAVY_DEPOSIT)
              navController.navigate(Routes.propertyList("HEAVY_DEPOSIT"))
            },
          )
        }

        composable(
          route = Routes.PROPERTY_LIST,
          arguments = listOf(navArgument("mode") { type = NavType.StringType }),
        ) { entry ->
          val mode = entry.arguments?.getString("mode") ?: "BUY"
          val canAdd = mode == "SALE"
          val isFavMode = mode == "FAVORITES"
          val isMapMode = mode == "MAP"
          val screenTitle =
            when (mode) {
              "SALE" -> "Sale Properties"
              "RENT" -> "Rent Properties"
              "HEAVY_DEPOSIT" -> "Heavy Deposit Properties"
              "FAVORITES" -> "Favorites"
              "MAP" -> "Property Map"
              "PRICE_FILTER" -> "Properties by Price"
              "SEARCH" -> "Search Results"
              else -> "Buy Properties"
            }

          val unlockedIds by marketplaceViewModel.unlockedPropertyIds.collectAsStateWithLifecycle()

          ExplorePropertiesScreen(
            screenTitle = screenTitle,
            canAddProperty = canAdd,
            isFavoritesScreen = isFavMode,
            initialMapMode = isMapMode,
            propertiesState = filteredPropertiesState,
            filter = filter,
            favoriteIds = favoriteIds,
            unlockedIds = unlockedIds,
            membership = membership,
            currentUserId = user.uid,
            hasMore = hasMoreActiveProperties,
            isLoadingMore = isLoadingMoreProperties,
            onLoadMore = marketplaceViewModel::loadMoreActiveProperties,
            onBack = { navController.popBackStack() },
            onSearchChange = marketplaceViewModel::updateSearchQuery,
            onListingTypeChange = marketplaceViewModel::setListingTypeFilter,
            onPriceRangeChange = marketplaceViewModel::setPriceRange,
            onCategoryChange = marketplaceViewModel::setCategoryFilter,
            onToggleFavorite = marketplaceViewModel::toggleFavorite,
            onOpenFavorites = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setFavoritesOnly(true)
              navController.navigate(Routes.propertyList("FAVORITES"))
            },
            onSaveSearchAlert = {
              val alertName =
                PropertyAlertMatcher.buildDefaultName(
                  listingType = filter.listingType,
                  category = filter.category,
                  locationQuery = filter.searchQuery,
                  minPrice = filter.minPrice,
                  maxPrice = filter.maxPrice,
                )
              notificationStore.saveAlert(
                SavedPropertyAlert(
                  name = alertName,
                  listingType = filter.listingType,
                  category = filter.category,
                  locationQuery = filter.searchQuery.trim(),
                  minPrice = filter.minPrice,
                  maxPrice = filter.maxPrice,
                )
              )
              scope.launch {
                snackbarHostState.showSnackbar("Saved alert: $alertName")
              }
            },
            onOpenPropertyDetail = { propertyId ->
              navController.navigate(Routes.propertyDetail(propertyId))
            },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onAddProperty = {
              val addType =
                if (mode == "HEAVY_DEPOSIT") ListingType.HEAVY_DEPOSIT else ListingType.SALE
              navController.navigate(Routes.addProperty(addType))
            },
          )
        }

        composable(
          route = Routes.ADD_PROPERTY,
          arguments =
            listOf(
              navArgument("listingType") { type = NavType.StringType },
              navArgument("aiPaste") {
                type = NavType.BoolType
                defaultValue = false
              },
            ),
        ) { entry ->
          val listingType =
            ListingType.fromRaw(entry.arguments?.getString("listingType"))
          val expandAiPaste = entry.arguments?.getBoolean("aiPaste") ?: false
          val smartParseViewModel: PropertySmartParseViewModel = viewModel(entry)
          val smartParseState by smartParseViewModel.uiState.collectAsStateWithLifecycle()
          val requiresGate =
            remember(listingType, membership) {
              !PremiumSchedule.canAddProperty(listingType, membership)
            }
          AddPropertyScreen(
            listingType = listingType,
            defaultOwnerName = displayName,
            defaultPhone = preferredPhone,
            defaultEmail = userEmail,
            isSubmitting = isSubmitting,
            requiresPremiumGate = requiresGate,
            membership = membership,
            smartParseState = smartParseState,
            expandAiSmartPaste = expandAiPaste,
            onParseSmartText = smartParseViewModel::parseRawPropertyText,
            onResetSmartParse = smartParseViewModel::resetState,
            onPayListingFee = { selectedType, refCode, onPaidSuccess ->
              marketplaceViewModel.purchaseListingCredit(
                listingType = selectedType,
                referenceCode = refCode,
                onSuccess = { onPaidSuccess() },
              )
            },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onBack = { navController.popBackStack() },
            onSubmit = {
              title,
              description,
              price,
              location,
              ownerName,
              contactPhone,
              contactEmail,
              whatsappEnabled,
              type,
              category,
              bedrooms,
              areaSqFt,
              photoKeys,
              videoLabel,
              totalMediaBytes,
              latitude,
              longitude,
              floor,
              depositAmount,
              monthlyRent,
              buildingAge,
              hasLift,
              pinCode,
              city,
              state,
              videoChunks,
              videoMimeType ->
              marketplaceViewModel.createProperty(
                title = title,
                description = description,
                price = price,
                location = location,
                ownerName = ownerName,
                contactPhone = contactPhone,
                contactEmail = contactEmail,
                whatsappEnabled = whatsappEnabled,
                listingType = type,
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
                onCreated = { createdId ->
                  navController.popBackStack()
                  navController.navigate(Routes.propertyDetail(createdId))
                },
              )
            },
          )
        }

        composable(
          route = Routes.PROPERTY_DETAIL,
          arguments = listOf(navArgument("propertyId") { type = NavType.StringType }),
        ) { entry ->
          val propertyId = entry.arguments?.getString("propertyId") ?: return@composable
          val detailViewModel: PropertyDetailViewModel =
            viewModel(
              key = "${user.uid}_detail_$propertyId",
              factory =
                viewModelFactory {
                  initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = OfflineCacheManager.getConfiguredFirestore(app)
                    PropertyDetailViewModel(
                      propertyRepository = PropertyRepository(db),
                      chatRepository = ChatRepository(db),
                      currentUserId = user.uid,
                      propertyId = propertyId,
                    )
                  }
                },
            )
          PropertyDetailScreen(
            viewModel = detailViewModel,
            currentUserId = user.uid,
            currentUserName = displayName,
            isFavorite = propertyId in favoriteIds,
            onToggleFavorite = { marketplaceViewModel.toggleFavorite(propertyId) },
            onDeleteProperty = { id -> marketplaceViewModel.deleteProperty(id) },
            onOpenChat = { chatId -> navController.navigate(Routes.chatThread(chatId)) },
            onBack = { navController.popBackStack() },
          )
        }

        composable(Routes.CHATS) {
          ChatsListScreen(
            chatsState = myChatsState,
            currentUserId = user.uid,
            onBack = { navController.popBackStack() },
            onOpenChat = { chatId -> navController.navigate(Routes.chatThread(chatId)) },
          )
        }

        composable(
          route = Routes.CHAT_THREAD,
          arguments = listOf(navArgument("chatId") { type = NavType.StringType }),
        ) { entry ->
          val chatId = entry.arguments?.getString("chatId") ?: return@composable
          val chatViewModel: ChatViewModel =
            viewModel(
              key = "${user.uid}_chat_$chatId",
              factory =
                viewModelFactory {
                  initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = OfflineCacheManager.getConfiguredFirestore(app)
                    ChatViewModel(
                      chatRepository = ChatRepository(db),
                      currentUserId = user.uid,
                      chatId = chatId,
                    )
                  }
                },
            )
          ChatThreadScreen(
            viewModel = chatViewModel,
            currentUserName = displayName,
            onMessageSent = { text -> notificationStore.markLocallySentMessage(chatId, text) },
            onBack = { navController.popBackStack() },
          )
        }

        composable(Routes.AI_ASSISTANT) {
          AiAssistantScreen(
            viewModel = aiViewModel,
            availableProperties = activePropertiesList,
            onBack = { navController.popBackStack() },
          )
        }

        composable(Routes.NOTIFICATIONS) {
          NotificationsScreen(
            savedAlerts = savedAlerts,
            settings = notificationSettings,
            recentAlerts = recentAlerts,
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            onTogglePropertyAlerts = { notificationStore.setPropertyAlertsEnabled(it) },
            onToggleChatAlerts = { notificationStore.setChatAlertsEnabled(it) },
            onSaveAlert = { alert ->
              notificationStore.saveAlert(alert)
              scope.launch { snackbarHostState.showSnackbar("Saved alert: ${alert.name}") }
            },
            onToggleAlertItem = { notificationStore.toggleAlert(it) },
            onDeleteAlertItem = { notificationStore.deleteAlert(it) },
            onMarkAllRead = { notificationStore.markAllRead() },
            onClearHistory = { notificationStore.clearHistory() },
            onOpenRecord = { record ->
              notificationStore.markRead(record.id)
              if (record.type == LocalNotificationStore.TYPE_CHAT_MESSAGE) {
                navController.navigate(Routes.chatThread(record.targetId))
              } else {
                navController.navigate(Routes.propertyDetail(record.targetId))
              }
            },
            onBack = { navController.popBackStack() },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
            onOpenMyProperties = { navigateSingleTop(Routes.MY_PROPERTIES) },
            onOpenReferrals = { navigateSingleTop(Routes.REFERRALS) },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onOpenTerms = { navigateSingleTop(Routes.TERMS) },
            onSignOut = performSignOut,
          )
        }

        composable(Routes.PROFILE) {
          val myPropertiesState by
            marketplaceViewModel.myPropertiesState.collectAsStateWithLifecycle()
          val unlockedIds by marketplaceViewModel.unlockedPropertyIds.collectAsStateWithLifecycle()
          val myReferralCodeInfo by
            marketplaceViewModel.myReferralCodeInfo.collectAsStateWithLifecycle()
          val myReferrals by marketplaceViewModel.myReferrals.collectAsStateWithLifecycle()
          val myListingsCount by remember(myPropertiesState) {
            derivedStateOf { (myPropertiesState as? UiState.Success)?.data?.size ?: 0 }
          }
          val myReferralInstallCount =
            remember(myReferralCodeInfo, myReferrals) {
              maxOf(myReferralCodeInfo?.installCount ?: 0L, myReferrals.size.toLong())
            }
          ProfileScreen(
            displayName = displayName,
            email = userEmail,
            currentRole = UserRole.fromRaw(userProfile?.role),
            city = userProfile?.city.orEmpty(),
            state = userProfile?.state.orEmpty(),
            pinCode = userProfile?.pinCode.orEmpty(),
            referralCode = userProfile?.referralCode.orEmpty(),
            referralInstallCount = myReferralInstallCount,
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            myListingsCount = myListingsCount,
            favoriteCount = favoriteIds.size,
            unlockedCount = unlockedIds.size,
            activeAlertsCount = activeAlertCount,
            isDeletingAccount = isDeletingAccount,
            onSelectRole = { role -> marketplaceViewModel.updateUserRole(role) },
            onUpdateLocation = { c, s, p -> marketplaceViewModel.updateUserLocation(c, s, p) },
            onBack = { navController.popBackStack() },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenMyProperties = { navigateSingleTop(Routes.MY_PROPERTIES) },
            onOpenReferrals = { navigateSingleTop(Routes.REFERRALS) },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onOpenAlerts = { navigateSingleTop(Routes.NOTIFICATIONS) },
            onOpenTerms = { navigateSingleTop(Routes.TERMS) },
            onOpenFavorites = {
              marketplaceViewModel.resetFilters()
              marketplaceViewModel.setFavoritesOnly(true)
              navController.navigate(Routes.propertyList("FAVORITES"))
            },
            onSignOut = performSignOut,
            onDeleteAccount = performDeleteAccount,
          )
        }

        composable(Routes.MY_PROPERTIES) {
          val myPropertiesState by
            marketplaceViewModel.myPropertiesState.collectAsStateWithLifecycle()
          MyPropertiesScreen(
            myPropertiesState = myPropertiesState,
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            onBack = { navController.popBackStack() },
            onOpenPropertyDetail = { propertyId ->
              navController.navigate(Routes.propertyDetail(propertyId))
            },
            onUpdateStatus = { propertyId, status ->
              marketplaceViewModel.updatePropertyStatus(propertyId, status)
            },
            onDeleteProperty = { propertyId ->
              marketplaceViewModel.deleteProperty(propertyId)
            },
            onAddProperty = { listingType ->
              navController.navigate(Routes.addProperty(listingType))
            },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
            onOpenReferrals = { navigateSingleTop(Routes.REFERRALS) },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onOpenTerms = { navigateSingleTop(Routes.TERMS) },
            onSignOut = performSignOut,
          )
        }

        composable(Routes.REFERRALS) {
          val myReferralCodeInfo by
            marketplaceViewModel.myReferralCodeInfo.collectAsStateWithLifecycle()
          val myReferrals by marketplaceViewModel.myReferrals.collectAsStateWithLifecycle()
          ReferralScreen(
            myReferralCode = userProfile?.referralCode.orEmpty(),
            referredByCode = userProfile?.referredByCode.orEmpty(),
            referralCodeInfo = myReferralCodeInfo,
            myReferrals = myReferrals,
            isSubmitting = isSubmitting,
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            onRedeemCode = { code ->
              marketplaceViewModel.redeemReferralCode(
                rawCode = code,
                userName = displayName,
                userEmail = userEmail,
                onSuccess = { referralInstallStore.clearPendingReferralCode() },
              )
            },
            onBack = { navController.popBackStack() },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
            onOpenMyProperties = { navigateSingleTop(Routes.MY_PROPERTIES) },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onOpenTerms = { navigateSingleTop(Routes.TERMS) },
            onSignOut = performSignOut,
          )
        }

        composable(Routes.PREMIUM) {
          PremiumScreen(
            membership = membership,
            isSubmitting = isSubmitting,
            onBuyBuyerPass999 = { refCode ->
              marketplaceViewModel.purchaseBuyerPass999(refCode)
            },
            onBuyExtraContacts499 = { refCode ->
              marketplaceViewModel.purchaseExtraContacts499(refCode)
            },
            onBuyListingCredit = { type, refCode ->
              marketplaceViewModel.purchaseListingCredit(type, refCode)
            },
            onBack = { navController.popBackStack() },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
            onOpenMyProperties = { navigateSingleTop(Routes.MY_PROPERTIES) },
            onOpenReferrals = { navigateSingleTop(Routes.REFERRALS) },
            onOpenTerms = { navigateSingleTop(Routes.TERMS) },
            onSignOut = performSignOut,
          )
        }

        composable(Routes.TERMS) {
          TermsAndConditionsScreen(
            isPremiumActive = isPremiumActive,
            showPremiumOption = showPremiumOption,
            onBack = { navController.popBackStack() },
            onOpenHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
            onOpenProfile = { navigateSingleTop(Routes.PROFILE) },
            onOpenMyProperties = { navigateSingleTop(Routes.MY_PROPERTIES) },
            onOpenReferrals = { navigateSingleTop(Routes.REFERRALS) },
            onOpenPremium = { navigateSingleTop(Routes.PREMIUM) },
            onSignOut = performSignOut,
          )
        }
      }
      }
    }
  }
}
