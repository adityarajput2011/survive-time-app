package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.data.remote.RealtimeEvent
import com.example.data.repository.isAuthorizedAdminProfile
import com.example.ui.components.PulseReticleLogo
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.neonCrystalBorderBrush
import com.example.ui.components.neonOuterGlow
import com.example.ui.screens.AdminStatsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConfirmMatchEntryBottomSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.MyMatchesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.TournamentDetailsFullScreenDialog
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.ElectricSkyCyan
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleBright
import com.example.ui.theme.NeonPurpleGlow
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SurviveTimeTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AdminStatsViewModel
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.LeaderboardViewModel
import com.example.ui.viewmodel.MatchesViewModel
import com.example.ui.viewmodel.WalletViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

object NavRoutes {
  const val HOME = "home"
  const val TOURNAMENTS = "tournaments"
  const val MY_MATCHES = "my_matches"
  const val LEADERBOARD = "leaderboard"
  const val WALLET = "wallet"
  const val PROFILE = "profile"
  const val ADMIN_STATS = "admin_stats"
}

sealed class NavTabIcon {
  data class Vector(val selected: ImageVector, val unselected: ImageVector) : NavTabIcon()
  data class Drawable(val resId: Int) : NavTabIcon()
}

data class BottomNavDestination(
  val route: String,
  val labelRes: Int,
  val icon: NavTabIcon,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  private val pendingRecoveryToken = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    extractRecoveryToken(intent)?.let { pendingRecoveryToken.value = it }
    val container = (application as SurviveTimeApp).container

    setContent {
      SurviveTimeTheme {
        val recoveryToken by pendingRecoveryToken.collectAsStateWithLifecycle()
        SurviveTimeRoot(
          container = container,
          incomingRecoveryToken = recoveryToken,
          onConsumeRecoveryToken = { pendingRecoveryToken.value = null },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    extractRecoveryToken(intent)?.let { pendingRecoveryToken.value = it }
  }

  private fun extractRecoveryToken(intent: Intent?): String? {
    val uri: Uri = intent?.data ?: return null
    val isResetHost = uri.scheme.equals("survivetime", ignoreCase = true) &&
      uri.host.equals("reset-password", ignoreCase = true)
    if (!isResetHost && uri.path?.contains("reset-password", ignoreCase = true) != true) {
      return null
    }
    val fragment = uri.fragment.orEmpty()
    val fragmentParams = fragment.split("&").mapNotNull { part ->
      val idx = part.indexOf('=')
      if (idx > 0) part.substring(0, idx) to Uri.decode(part.substring(idx + 1)) else null
    }.toMap()
    val queryType = uri.getQueryParameter("type") ?: fragmentParams["type"]
    val accessToken = uri.getQueryParameter("access_token") ?: fragmentParams["access_token"]
    return if (!accessToken.isNullOrBlank() && (queryType == null || queryType.equals("recovery", ignoreCase = true))) {
      accessToken
    } else {
      null
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurviveTimeRoot(
  container: AppContainer,
  incomingRecoveryToken: String? = null,
  onConsumeRecoveryToken: () -> Unit = {},
) {
  val authViewModel: AuthViewModel = viewModel(
    factory = AuthViewModel.Factory(container.authRepository)
  )
  val authState by authViewModel.uiState.collectAsStateWithLifecycle()
  val appConfig by container.firestoreConfigRepository.appConfig.collectAsStateWithLifecycle()

  val rootLifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(rootLifecycleOwner) {
    container.firestoreConfigRepository.startAppConfigListener()
    onDispose {
      container.firestoreConfigRepository.stopAppConfigListener()
    }
  }

  LaunchedEffect(incomingRecoveryToken) {
    if (!incomingRecoveryToken.isNullOrBlank()) {
      authViewModel.enterPasswordRecovery(incomingRecoveryToken)
      onConsumeRecoveryToken()
    }
  }

  if (authState.isInitializing) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(PureBlack),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_survive_time_dragon),
          contentDescription = "Survive Time Logo",
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(196.dp),
        )
        Text(
          text = "INITIALIZING",
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.5.sp,
          ),
          color = ElectricCyanBright,
        )
      }
    }
    return
  }

  if (!authState.isAuthenticated || !authState.recoveryAccessToken.isNullOrBlank()) {
    LaunchedEffect(Unit) {
      container.realtimeClient.disconnect()
    }
    AuthScreen(
      authState = authState,
      appConfig = appConfig,
      onSignIn = authViewModel::signIn,
      onSignUp = authViewModel::signUp,
      onForgotPassword = authViewModel::sendPasswordReset,
      onLookupMaskedEmail = authViewModel::lookupMaskedEmailForPhone,
      onChangePassword = authViewModel::changePassword,
      onCompleteRecovery = authViewModel::completeRecoveryPasswordReset,
      onCancelRecovery = authViewModel::cancelRecoveryMode,
      onClearMessages = authViewModel::clearMessages,
    )
    return
  }

  val matchesViewModel: MatchesViewModel = viewModel(
    factory = MatchesViewModel.Factory(container.tournamentRepository, container.sessionStore)
  )
  val leaderboardViewModel: LeaderboardViewModel = viewModel(
    factory = LeaderboardViewModel.Factory(container.leaderboardRepository)
  )
  val walletViewModel: WalletViewModel = viewModel(
    factory = WalletViewModel.Factory(container.walletRepository, container.sessionStore)
  )
  val adminStatsViewModel: AdminStatsViewModel = viewModel(
    factory = AdminStatsViewModel.Factory(container.adminStatsRepository, container.sessionStore)
  )

  val matchesState by matchesViewModel.uiState.collectAsStateWithLifecycle()
  val leaderboardState by leaderboardViewModel.uiState.collectAsStateWithLifecycle()
  val walletState by walletViewModel.uiState.collectAsStateWithLifecycle()
  val adminStatsState by adminStatsViewModel.uiState.collectAsStateWithLifecycle()
  val pollVote by container.sessionStore.pollVoteFlow.collectAsStateWithLifecycle(initialValue = null)
  val savedPlayerName by container.sessionStore.playerNameFlow(authState.userId).collectAsStateWithLifecycle(initialValue = null)

  var showNotificationsDialog by rememberSaveable { mutableStateOf(false) }

  val notificationPermissionContext = LocalContext.current
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      // Sync FCM token once permission is granted
    }
  }
  LaunchedEffect(authState.userId) {
    if (!authState.userId.isNullOrBlank()) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
          notificationPermissionContext,
          Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
      ) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
      runCatching { container.authRepository.syncFcmToken() }
    }
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val currentRoute = currentDestination?.route
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentRouteState by rememberUpdatedState(currentRoute)
  val currentUserIdState by rememberUpdatedState(authState.userId)
  val currentAdminUnlockedState by rememberUpdatedState(adminStatsState.isAdminUnlocked)
  val lastRouteSyncMs = remember { mutableMapOf<String, Long>() }
  val hasHandledInitialResume = remember { mutableStateOf(false) }
  val hasInitializedRouteRef = remember { mutableStateOf(false) }

  fun silentRefetchForRoute(route: String?, userId: String?, force: Boolean = false) {
    val key = route ?: NavRoutes.HOME
    val now = System.currentTimeMillis()
    val previous = lastRouteSyncMs[key] ?: 0L
    if (!force && (now - previous) < 2_500L) return
    lastRouteSyncMs[key] = now

    when (key) {
      NavRoutes.HOME -> {
        authViewModel.refreshProfile(silent = true)
        matchesViewModel.refresh(silent = true)
      }
      NavRoutes.TOURNAMENTS -> {
        matchesViewModel.refresh(silent = true)
      }
      NavRoutes.MY_MATCHES -> {
        matchesViewModel.refreshMyMatches(silent = true)
      }
      NavRoutes.LEADERBOARD -> {
        leaderboardViewModel.loadLeaderboard(silent = true)
      }
      NavRoutes.WALLET -> {
        authViewModel.refreshProfile(silent = true)
        walletViewModel.loadRequests(userId, silent = true)
      }
      NavRoutes.PROFILE -> {
        authViewModel.refreshProfile(silent = true)
        matchesViewModel.refreshMyMatches(silent = true)
      }
      NavRoutes.ADMIN_STATS -> {
        if (currentAdminUnlockedState) {
          adminStatsViewModel.loadDashboard(silent = true)
        }
      }
    }
  }

  LaunchedEffect(authState.userId, authState.profile?.id) {
    val uid = authState.userId
    val pid = authState.profile?.id
    adminStatsViewModel.resetGateOnAccountSwitch()
    lastRouteSyncMs.clear()
    hasInitializedRouteRef.value = false
    matchesViewModel.loadInitial(uid, pid)
    leaderboardViewModel.loadLeaderboard("all", silent = false)
    walletViewModel.loadRequests(uid, silent = false)
    if (!uid.isNullOrBlank()) {
      container.realtimeClient.connectForUser(uid)
    } else {
      container.realtimeClient.disconnect()
    }
  }

  // Forward refreshed JWT tokens to active Realtime channels automatically
  LaunchedEffect(authState.userId) {
    container.sessionStore.sessionFlow.collect { session ->
      if (session.isAuthenticated && session.userId == authState.userId) {
        container.realtimeClient.updateAccessToken(session.accessToken)
      }
    }
  }

  val isAuthorizedAdmin = remember(authState.profile) {
    isAuthorizedAdminProfile(authState.profile)
  }

  // Toggle unfiltered admin realtime channels strictly when authorized admin console is unlocked
  LaunchedEffect(isAuthorizedAdmin, adminStatsState.isAdminUnlocked) {
    container.realtimeClient.setAdminMonitoring(isAuthorizedAdmin && adminStatsState.isAdminUnlocked)
  }

  // Subscribe to Realtime events (tournaments, notices, profiles, wallets, reconnects)
  LaunchedEffect(authState.userId) {
    container.realtimeClient.events.collect { event ->
      when (event) {
        is RealtimeEvent.TournamentChanged -> {
          matchesViewModel.applyRealtimeEvent(event)
          if (currentAdminUnlockedState) {
            adminStatsViewModel.loadDashboard(silent = true)
          }
        }
        is RealtimeEvent.NoticeChanged -> {
          matchesViewModel.applyRealtimeEvent(event)
        }
        is RealtimeEvent.ParticipantChanged -> {
          matchesViewModel.applyRealtimeEvent(event)
          if (currentAdminUnlockedState) {
            adminStatsViewModel.loadDashboard(silent = true)
          }
        }
        is RealtimeEvent.ProfileChanged -> {
          val record = event.newRecord
          if (record != null) {
            authViewModel.applyRealtimeProfile(record)
          }
          authViewModel.refreshProfile(silent = true)
          walletViewModel.loadRequests(currentUserIdState, silent = true)
          if (currentAdminUnlockedState) {
            adminStatsViewModel.loadDashboard(silent = true)
          }
        }
        is RealtimeEvent.WalletChanged -> {
          authViewModel.refreshProfile(silent = true)
          walletViewModel.loadRequests(currentUserIdState, silent = true)
          if (currentAdminUnlockedState) {
            adminStatsViewModel.loadDashboard(silent = true)
          }
        }
        is RealtimeEvent.AdminDataChanged -> {
          if (currentAdminUnlockedState) {
            adminStatsViewModel.loadDashboard(silent = true)
          }
        }
        is RealtimeEvent.Reconnected -> {
          authViewModel.refreshProfile(silent = true)
          silentRefetchForRoute(currentRouteState, currentUserIdState, force = true)
        }
      }
    }
  }

  // Silent tab-switch refetch (keeps existing UI visible; always force-queries tournament_participants on My Matches)
  LaunchedEffect(currentRoute) {
    if (currentRoute == null) return@LaunchedEffect
    if (!hasInitializedRouteRef.value) {
      hasInitializedRouteRef.value = true
      lastRouteSyncMs[currentRoute] = System.currentTimeMillis()
      return@LaunchedEffect
    }
    silentRefetchForRoute(
      route = currentRoute,
      userId = authState.userId,
      force = currentRoute == NavRoutes.MY_MATCHES,
    )
  }

  // Lifecycle-aware Realtime cleanup on unmount/stop & silent refetch on resume (visibilitychange equivalent)
  DisposableEffect(lifecycleOwner, authState.userId) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> {
          currentUserIdState?.let { uid ->
            if (uid.isNotBlank()) container.realtimeClient.connectForUser(uid)
          }
        }
        Lifecycle.Event.ON_RESUME -> {
          if (!hasHandledInitialResume.value) {
            hasHandledInitialResume.value = true
          } else {
            authViewModel.refreshProfile(silent = true)
            silentRefetchForRoute(currentRouteState, currentUserIdState, force = true)
          }
        }
        Lifecycle.Event.ON_STOP -> {
          container.realtimeClient.disconnect()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      container.realtimeClient.disconnect()
    }
  }

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  // Exactly 4 bottom navigation tabs: Home, Tournaments, My Matches, Leaderboard
  val destinations = remember {
    listOf(
      BottomNavDestination(
        route = NavRoutes.HOME,
        labelRes = R.string.nav_home,
        icon = NavTabIcon.Vector(Icons.Filled.Home, Icons.Outlined.Home),
        testTag = "nav_home",
      ),
      BottomNavDestination(
        route = NavRoutes.TOURNAMENTS,
        labelRes = R.string.nav_tournaments,
        icon = NavTabIcon.Vector(Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
        testTag = "nav_tournaments",
      ),
      BottomNavDestination(
        route = NavRoutes.MY_MATCHES,
        labelRes = R.string.nav_my_matches,
        icon = NavTabIcon.Drawable(R.drawable.ic_nav_swords),
        testTag = "nav_my_matches",
      ),
      BottomNavDestination(
        route = NavRoutes.LEADERBOARD,
        labelRes = R.string.nav_leaderboard,
        icon = NavTabIcon.Drawable(R.drawable.ic_nav_leaderboard),
        testTag = "nav_leaderboard",
      ),
    )
  }

  val showMainChrome = currentRoute in listOf(
    NavRoutes.HOME,
    NavRoutes.TOURNAMENTS,
    NavRoutes.MY_MATCHES,
    NavRoutes.LEADERBOARD,
    NavRoutes.WALLET,
  ) || currentRoute == null

  val showTopHeader = currentRoute == NavRoutes.HOME || currentRoute == null

  fun navigateTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  val playerIgn = authState.profile?.in_game_name?.takeIf { it.isNotBlank() } ?: "Survivor"

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(PureBlack)
  ) {
    val useNavigationRail = maxWidth >= 840.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (showMainChrome && useNavigationRail) {
        NavigationRail(
          containerColor = NeonSurface,
          contentColor = Color.White,
          modifier = Modifier.fillMaxHeight(),
        ) {
          Spacer(modifier = Modifier.size(12.dp))
          destinations.forEach { dest ->
            val isSelected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
            val label = stringResource(dest.labelRes)
            NavigationRailItem(
              selected = isSelected,
              onClick = { navigateTab(dest.route) },
              icon = {
                NavDestinationIcon(
                  icon = dest.icon,
                  isSelected = isSelected,
                  contentDescription = label,
                  tint = if (isSelected) ElectricCyanNeon else TextMuted,
                )
              },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
              colors = NavigationRailItemDefaults.colors(
                selectedIconColor = ElectricCyanNeon,
                selectedTextColor = ElectricCyanNeon,
                indicatorColor = Color.Transparent,
                unselectedIconColor = TextMuted,
                unselectedTextColor = TextMuted,
              ),
              modifier = Modifier.testTag(dest.testTag),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f),
        containerColor = PureBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
          if (showTopHeader) {
            TopAppBar(
              title = {
                // Top bar left: Dual-tone cyan/purple avatar circle + bold "SURVIVE TIME" and IGN below
                Row(
                  modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .minimumInteractiveComponentSize()
                    .clickable { navController.navigate(NavRoutes.PROFILE) }
                    .padding(end = 6.dp)
                    .testTag("topbar_profile_button"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    shape = CircleShape,
                    color = NeonCard,
                    border = BorderStroke(
                      1.2.dp,
                      neonCrystalBorderBrush(cyanAlpha = 0.90f, purpleAlpha = 0.78f),
                    ),
                    modifier = Modifier
                      .size(40.dp)
                      .neonOuterGlow(
                        glowColor = NeonCardOuterGlow,
                        cornerRadius = 20.dp,
                        spread = 2.5.dp,
                        layers = 2,
                        secondaryGlowColor = NeonPurpleGlow,
                      ),
                  ) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier.fillMaxSize(),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = "Player Profile",
                        tint = ElectricSkyCyan,
                        modifier = Modifier.size(20.dp),
                      )
                      val avatarUrl = authState.profile?.avatar_url?.takeIf { it.isNotBlank() }
                      if (avatarUrl != null) {
                        AsyncImage(
                          model = avatarUrl,
                          contentDescription = "Player avatar",
                          contentScale = ContentScale.Crop,
                          modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        )
                      }
                    }
                  }
                  Column {
                    Text(
                      text = "SURVIVE TIME",
                      style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        letterSpacing = 0.8.sp,
                      ),
                      color = ElectricSkyCyan,
                      maxLines = 1,
                      softWrap = false,
                    )
                    Text(
                      text = playerIgn.uppercase(),
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        letterSpacing = 0.7.sp,
                      ),
                      color = TextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              },
              actions = {
                // Circular glowing notification bell button
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(end = 6.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Surface(
                    onClick = { showNotificationsDialog = true },
                    shape = CircleShape,
                    color = NeonCard,
                    border = BorderStroke(
                      1.1.dp,
                      neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.74f),
                    ),
                    modifier = Modifier
                      .size(40.dp)
                      .neonOuterGlow(
                        glowColor = NeonCardOuterGlow,
                        cornerRadius = 20.dp,
                        spread = 2.5.dp,
                        layers = 2,
                        secondaryGlowColor = NeonPurpleGlow,
                      )
                      .testTag("topbar_notifications_button"),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = "Notifications",
                        tint = ElectricSkyCyan,
                        modifier = Modifier.size(19.dp),
                      )
                    }
                  }
                }

                // Wallet balance pill on the right with sharp dual-tone cyan/purple border + tight bloom
                Surface(
                  onClick = { navController.navigate(NavRoutes.WALLET) },
                  shape = RoundedCornerShape(12.dp),
                  color = NeonCard,
                  border = BorderStroke(
                    1.1.dp,
                    neonCrystalBorderBrush(cyanAlpha = 0.88f, purpleAlpha = 0.76f),
                  ),
                  modifier = Modifier
                    .padding(end = 12.dp)
                    .neonOuterGlow(
                      glowColor = NeonCardOuterGlow,
                      cornerRadius = 12.dp,
                      spread = 2.5.dp,
                      layers = 2,
                      secondaryGlowColor = NeonPurpleGlow,
                    )
                    .testTag("topbar_wallet_pill"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.AccountBalanceWallet,
                      contentDescription = "Wallet Balance",
                      tint = ElectricSkyCyan,
                      modifier = Modifier.size(16.dp),
                    )
                    if (authState.isLoadingProfile && authState.profile == null) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = ElectricCyan,
                      )
                    } else {
                      Text(
                        text = formatCurrency(authState.profile?.wallet_balance ?: 0.0),
                        style = MaterialTheme.typography.labelLarge.copy(
                          fontWeight = FontWeight.Bold,
                          fontSize = 14.5.sp,
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false,
                      )
                    }
                  }
                }
              },
              colors = TopAppBarDefaults.topAppBarColors(
                containerColor = PureBlack,
                titleContentColor = Color.White,
              ),
            )
          }
        },
        bottomBar = {
          if (showMainChrome && !useNavigationRail) {
            SurviveTimeBottomNavBar(
              destinations = destinations,
              isRouteSelected = { route ->
                currentDestination?.hierarchy?.any { it.route == route } == true
              },
              onSelectRoute = ::navigateTab,
            )
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .then(if (showMainChrome && !showTopHeader) Modifier.statusBarsPadding() else Modifier)
        ) {
          NavHost(
            navController = navController,
            startDestination = NavRoutes.HOME,
          ) {
            composable(NavRoutes.HOME) {
              HomeScreen(
                profile = authState.profile,
                matchesState = matchesState,
                selectedPollOption = pollVote,
                noticeText = adminStatsState.noticeBannerText,
                appConfig = appConfig,
                onVotePoll = { optionId ->
                  scope.launch {
                    container.sessionStore.savePollVote(optionId)
                    snackbarHostState.showSnackbar("Vote recorded!")
                  }
                },
                onOpenAllMatches = {
                  matchesViewModel.selectModeFilter(null)
                  navigateTab(NavRoutes.TOURNAMENTS)
                },
                onOpenFreeMatches = {
                  matchesViewModel.selectModeFilter("Free Match")
                  navigateTab(NavRoutes.TOURNAMENTS)
                },
                onRefresh = {
                  authViewModel.refreshProfile(silent = false)
                  matchesViewModel.refresh(silent = false)
                },
                onShowFeedback = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                isRefreshing = matchesState.isRefreshing || authState.isRefreshingProfile,
              )
            }
            composable(NavRoutes.TOURNAMENTS) {
              MatchesScreen(
                state = matchesState,
                onSelectMode = matchesViewModel::selectModeFilter,
                onSelectTeamSize = matchesViewModel::selectTeamSizeFilter,
                onRefresh = { matchesViewModel.refresh(silent = false) },
                onLoadNextPage = matchesViewModel::loadNextPage,
                onOpenTournament = matchesViewModel::openTournamentDetails,
                onJoinTournament = matchesViewModel::openConfirmJoinSheet,
              )
            }
            composable(NavRoutes.MY_MATCHES) {
              MyMatchesScreen(
                matchesState = matchesState,
                onOpenTournamentDetail = matchesViewModel::openTournamentDetails,
                onBrowseTournaments = { navigateTab(NavRoutes.TOURNAMENTS) },
                onRefresh = { matchesViewModel.refreshMyMatches(silent = true) },
                onCopiedFeedback = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onBack = { navigateTab(NavRoutes.HOME) },
                onOpenNotifications = { showNotificationsDialog = true },
              )
            }
            composable(NavRoutes.LEADERBOARD) {
              LeaderboardScreen(
                state = leaderboardState,
                currentUserId = authState.userId,
                onSelectPeriod = { period -> leaderboardViewModel.loadLeaderboard(period, silent = false) },
                onRefresh = {
                  leaderboardViewModel.loadLeaderboard(
                    period = leaderboardState.selectedPeriod,
                    silent = false,
                    isManualRefresh = true,
                  )
                },
              )
            }
            composable(NavRoutes.WALLET) {
              val walletTournamentsById = remember(matchesState.tournaments, matchesState.joinedTournamentsById) {
                matchesState.tournaments.associateBy { it.resolvedId() } + matchesState.joinedTournamentsById
              }
              WalletScreen(
                profile = authState.profile,
                walletState = walletState,
                userEntries = matchesState.userEntriesByTournamentId.values,
                tournamentsById = walletTournamentsById,
                appConfig = appConfig,
                onSelectQuickDepositAmount = { amount -> walletViewModel.selectQuickDepositAmount(amount, appConfig) },
                onCustomDepositTextChanged = walletViewModel::onCustomDepositTextChanged,
                onOpenAddMoneyQr = { walletViewModel.openQrDeposit(authState.userId, appConfig) },
                onResumeDraft = walletViewModel::resumePendingDepositDraft,
                onDiscardDraft = { walletViewModel.discardDepositDraft(authState.userId) },
                onDraftLast4Changed = { raw -> walletViewModel.updateDraftLast4(authState.userId, raw) },
                onRefreshDraftTimer = { walletViewModel.refreshDepositTimer(authState.userId) },
                onDismissQrKeepDraft = { walletViewModel.dismissQrDepositKeepDraft(authState.userId) },
                onSubmitDepositFromModal = {
                  walletViewModel.submitDepositFromModal(authState.userId, appConfig) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                  }
                },
                onOpenWithdrawModal = { walletViewModel.openWithdrawModal(authState.userEmail) },
                onCloseWithdrawModal = walletViewModel::closeWithdrawModal,
                onSelectWithdrawMethod = walletViewModel::setWithdrawMethod,
                onWithdrawAmountChanged = walletViewModel::updateWithdrawAmount,
                onWithdrawUpiChanged = walletViewModel::updateWithdrawUpiId,
                onWithdrawEmailChanged = walletViewModel::updateWithdrawEmail,
                onConfirmWithdraw = { withdrawableBalance ->
                  walletViewModel.submitWithdrawalFromModal(
                    userId = authState.userId,
                    withdrawableBalance = withdrawableBalance,
                    appConfig = appConfig,
                    onSuccess = { msg ->
                      authViewModel.refreshProfile(silent = true)
                      walletViewModel.loadRequests(authState.userId, silent = true)
                      if (currentAdminUnlockedState) {
                        adminStatsViewModel.loadDashboard(silent = true)
                      }
                      scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                  )
                },
                onCopiedFeedback = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onRefresh = {
                  authViewModel.refreshProfile(silent = false)
                  walletViewModel.loadRequests(
                    userId = authState.userId,
                    silent = false,
                    isManualRefresh = true,
                  )
                },
                onBack = { navController.popBackStack() },
              )
            }
            composable(NavRoutes.PROFILE) {
              ProfileScreen(
                authState = authState,
                matchesState = matchesState,
                savedPlayerName = savedPlayerName,
                isAuthorizedAdmin = isAuthorizedAdmin,
                appConfig = appConfig,
                onSaveProfile = { playerName, ign, uid, phone ->
                  scope.launch {
                    authState.userId?.let { container.sessionStore.savePlayerName(it, playerName) }
                  }
                  authViewModel.updateProfile(ign, uid, phone)
                },
                onUploadAvatar = authViewModel::uploadAvatar,
                onOpenAdminStats = {
                  if (isAuthorizedAdmin) {
                    adminStatsViewModel.lockAdmin()
                    navController.navigate(NavRoutes.ADMIN_STATS)
                  }
                },
                onSignOut = authViewModel::signOut,
                onShowFeedback = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onBack = { navController.popBackStack() },
              )
            }
            composable(NavRoutes.ADMIN_STATS) {
              if (!isAuthorizedAdmin) {
                LaunchedEffect(Unit) {
                  adminStatsViewModel.lockAdmin()
                  val poppedToProfile = navController.popBackStack(NavRoutes.PROFILE, inclusive = false)
                  if (!poppedToProfile) {
                    navController.navigate(NavRoutes.HOME) {
                      popUpTo(navController.graph.findStartDestination().id)
                      launchSingleTop = true
                    }
                  }
                }
                Box(modifier = Modifier.fillMaxSize().background(PureBlack))
                return@composable
              }
              AdminStatsScreen(
                state = adminStatsState,
                appConfig = appConfig,
                onSetVerifyMode = adminStatsViewModel::setVerifyMode,
                onVerifyUnlock = adminStatsViewModel::verifyAndUnlock,
                onLockAdmin = adminStatsViewModel::lockAdmin,
                onSelectTab = adminStatsViewModel::selectTab,
                onSelectModeFilter = adminStatsViewModel::selectModeFilter,
                onSelectDepositStatusFilter = adminStatsViewModel::selectDepositStatusFilter,
                onSelectWithdrawStatusFilter = adminStatsViewModel::selectWithdrawStatusFilter,
                onRefresh = {
                  adminStatsViewModel.loadDashboard(silent = false, isManualRefresh = true)
                  matchesViewModel.refresh(silent = true)
                },
                onCreateTournament = { payload ->
                  adminStatsViewModel.createTournament(
                    title = payload.title,
                    mode = payload.mode,
                    entryFee = payload.entryFee,
                    prizePool = payload.prizePool,
                    maxSlots = payload.maxSlots,
                    startsAt = payload.startsAtIsoUtc,
                    status = payload.status,
                    roomId = payload.roomId,
                    roomPassword = payload.roomPassword,
                  )
                  matchesViewModel.refresh(silent = true)
                },
                onUpdateTournament = { id, payload ->
                  adminStatsViewModel.updateTournamentDetails(
                    tournamentId = id,
                    title = payload.title,
                    mode = payload.mode,
                    entryFee = payload.entryFee,
                    prizePool = payload.prizePool,
                    maxSlots = payload.maxSlots,
                    startsAt = payload.startsAtIsoUtc,
                    status = payload.status,
                    roomId = payload.roomId,
                    roomPassword = payload.roomPassword,
                  )
                  matchesViewModel.refresh(silent = true)
                },
                onUpdateRoom = { id, roomId, roomPass ->
                  adminStatsViewModel.updateRoomCredentials(id, roomId, roomPass)
                  matchesViewModel.refresh(silent = true)
                },
                onUpdateStatus = { id, status ->
                  adminStatsViewModel.updateTournamentStatus(
                    tournamentId = id,
                    newStatus = status,
                    onSuccess = { matchesViewModel.refresh(silent = true) },
                  )
                },
                onDeleteTournament = { id ->
                  adminStatsViewModel.deleteTournament(
                    tournamentId = id,
                    onSuccess = { deletedId ->
                      matchesViewModel.onTournamentDeleted(deletedId)
                      authViewModel.refreshProfile(silent = true)
                      walletViewModel.loadRequests(authState.userId, silent = true)
                    },
                  )
                },
                onOpenTournamentPlayers = adminStatsViewModel::openTournamentPlayers,
                onCloseTournamentPlayers = adminStatsViewModel::closeTournamentPlayers,
                onModerateWalletRequest = { id, newStatus, adminNote, redeemCode ->
                  adminStatsViewModel.moderateWalletRequest(
                    requestId = id,
                    newStatus = newStatus,
                    adminNote = adminNote,
                    redeemCode = redeemCode,
                    onSuccess = { updated, message ->
                      scope.launch { snackbarHostState.showSnackbar(message) }
                      if (updated.user_id == authState.userId || updated.user_id == authState.profile?.id) {
                        authViewModel.refreshProfile(silent = true)
                        walletViewModel.loadRequests(authState.userId, silent = true)
                      }
                    },
                  )
                },
                onOpenManageWallet = adminStatsViewModel::openManagePlayerWallet,
                onCloseManageWallet = adminStatsViewModel::closeManagePlayerWallet,
                onClearWalletError = adminStatsViewModel::clearWalletModalError,
                onAdjustPlayerWallet = { playerId, isCredit, amount, countAsWinnings, reason ->
                  adminStatsViewModel.adjustPlayerWallet(
                    playerId = playerId,
                    isCredit = isCredit,
                    amount = amount,
                    countAsWinnings = countAsWinnings,
                    reason = reason,
                    onSuccess = { updated, message ->
                      scope.launch { snackbarHostState.showSnackbar(message) }
                      if (updated.id == authState.userId || updated.id == authState.profile?.id) {
                        authViewModel.applyRealtimeProfile(updated)
                        authViewModel.refreshProfile(silent = true)
                        walletViewModel.loadRequests(authState.userId, silent = true)
                      }
                    },
                  )
                },
                onResetPlayerPassword = adminStatsViewModel::sendPlayerPasswordReset,
                onRemovePlayerFromLeaderboard = adminStatsViewModel::removePlayerFromLeaderboard,
                onClearOldTransactions = adminStatsViewModel::clearOldTransactions,
                onBanPhone = adminStatsViewModel::banPhone,
                onUnbanPhone = adminStatsViewModel::unbanPhone,
                onSaveRules = adminStatsViewModel::saveTournamentRules,
                onSaveNotice = adminStatsViewModel::saveHomeNotice,
                onAddSubAdmin = adminStatsViewModel::addSubAdminPhone,
                onRemoveSubAdmin = adminStatsViewModel::removeSubAdminPhone,
                onUploadModeBanner = { modeKey, modeLabel, bytes, mimeType, ext ->
                  adminStatsViewModel.uploadModeBanner(
                    modeKey = modeKey,
                    modeLabel = modeLabel,
                    bytes = bytes,
                    mimeType = mimeType,
                    extension = ext,
                    onUploaded = { url ->
                      matchesViewModel.applyModeBannerUrl(modeKey, url)
                    },
                  )
                },
                onCopiedFeedback = { msg ->
                  scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                onSaveRoomAndNotify = { id, roomId, roomPassword, setLiveNow, showPublicly ->
                  adminStatsViewModel.saveRoomAndNotify(
                    tournamentId = id,
                    roomId = roomId,
                    roomPassword = roomPassword,
                    setLiveNow = setLiveNow,
                    showPublicly = showPublicly,
                    onSuccess = { matchesViewModel.refresh(silent = true) },
                  )
                },
                onCloseRoomNotify = adminStatsViewModel::closeRoomNotify,
                onOpenRecordResult = adminStatsViewModel::openRecordResult,
                onCloseRecordResult = adminStatsViewModel::closeRecordResult,
                onStagePlayerResult = adminStatsViewModel::stagePlayerResult,
                onSetMarkCompleted = adminStatsViewModel::setMarkCompleted,
                onAddDummyPlayer = adminStatsViewModel::addDummyPlayer,
                onRemoveDummyPlayer = adminStatsViewModel::removeDummyPlayer,
                onSaveAllStagedResults = { tournament ->
                  adminStatsViewModel.saveAllStagedResults(
                    tournament = tournament,
                    onSuccess = { matchesViewModel.refresh(silent = true) },
                  )
                },
                onBack = {
                  adminStatsViewModel.lockAdmin()
                  navController.popBackStack()
                },
              )
            }
          }
        }
      }
    }
  }

  if (showNotificationsDialog) {
    AlertDialog(
      onDismissRequest = { showNotificationsDialog = false },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Arena Notices",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = PureBlack,
            border = BorderStroke(1.dp, DeepNeonBlue),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text("Tournament Rooms", style = MaterialTheme.typography.labelMedium, color = ElectricCyanBright)
              Text(
                text = "Room ID & Password appear inside My Matches 15 minutes before start time.",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = PureBlack,
            border = BorderStroke(1.dp, DeepNeonBlue),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text("Wallet Verification", style = MaterialTheme.typography.labelMedium, color = ElectricCyanBright)
              Text(
                text = stringResource(R.string.wallet_verification_banner),
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { showNotificationsDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyan),
        ) {
          Text("Got It")
        }
      },
    )
  }

  LaunchedEffect(matchesState.actionMessage) {
    val msg = matchesState.actionMessage?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    matchesViewModel.clearMessages()
  }

  val visibleMatchError = matchesState.errorMessage?.takeIf { it.isNotBlank() }
  if (visibleMatchError != null && matchesState.confirmingJoinTournament == null) {
    AlertDialog(
      onDismissRequest = matchesViewModel::clearMessages,
      containerColor = NeonSurface,
      titleContentColor = DangerText,
      textContentColor = Color.White,
      title = {
        Text(
          text = "Action Failed",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Text(
          text = visibleMatchError,
          style = MaterialTheme.typography.bodySmall,
          color = Color.White,
        )
      },
      confirmButton = {
        Button(
          onClick = matchesViewModel::clearMessages,
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyan),
        ) {
          Text("OK")
        }
      },
    )
  }

  val handleConfirmAndJoin = {
    matchesViewModel.joinTournamentFromConfirmSheet(
      walletBalance = authState.profile?.wallet_balance ?: 0.0,
      onSyncAfterJoin = { joinedTournament, remainingBalance ->
        coroutineScope {
          val profileJob = async { authViewModel.refreshProfileNow() }
          val walletJob = async {
            walletViewModel.refreshWalletAfterJoin(
              userId = authState.userId,
              tournamentId = joinedTournament.resolvedId(),
              tournamentMode = joinedTournament.mode,
              entryFee = joinedTournament.entry_fee,
              balanceAfter = remainingBalance,
              matchStartIso = joinedTournament.effectiveStartRaw,
            )
          }
          profileJob.await()
          walletJob.await()
        }
        if (currentAdminUnlockedState) {
          adminStatsViewModel.loadDashboard(silent = true)
        }
      },
    )
  }

  TournamentDetailsFullScreenDialog(
    state = matchesState,
    currentUserId = authState.userId,
    profileId = authState.profile?.id,
    playerIgn = playerIgn,
    walletBalance = authState.profile?.wallet_balance ?: 0.0,
    adminRulesText = adminStatsState.tournamentRulesText,
    onEnsureLiveDetailsLoaded = matchesViewModel::ensureTournamentDetailsLoaded,
    onRetryLoadDetails = matchesViewModel::refreshSelectedTournamentDetails,
    onClose = matchesViewModel::closeTournamentDetails,
    onOpenConfirmJoin = matchesViewModel::openConfirmJoinSheet,
    onDismissConfirmJoin = matchesViewModel::closeConfirmJoinSheet,
    onConfirmAndJoin = handleConfirmAndJoin,
    onShowFeedback = { msg ->
      scope.launch { snackbarHostState.showSnackbar(msg) }
    },
  )

  val cardConfirmTournament = matchesState.confirmingJoinTournament
  if (matchesState.selectedTournament == null && cardConfirmTournament != null) {
    ConfirmMatchEntryBottomSheet(
      tournament = cardConfirmTournament,
      playerIgn = playerIgn,
      walletBalance = authState.profile?.wallet_balance ?: 0.0,
      isJoining = matchesState.isJoining,
      errorMessage = matchesState.joinSheetError,
      onConfirmJoin = handleConfirmAndJoin,
      onDismiss = matchesViewModel::closeConfirmJoinSheet,
    )
  }
}

@Composable
private fun SurviveTimeBottomNavBar(
  destinations: List<BottomNavDestination>,
  isRouteSelected: (String) -> Boolean,
  onSelectRoute: (String) -> Unit,
) {
  val inactiveColor = TextMuted
  Surface(
    color = NeonSurface,
    tonalElevation = 0.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(
            Brush.horizontalGradient(
              colors = listOf(
                ElectricCyanNeon.copy(alpha = 0.55f),
                NeonPurple.copy(alpha = 0.65f),
                ElectricCyanNeon.copy(alpha = 0.55f),
              )
            )
          )
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .height(66.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        destinations.forEach { dest ->
          val isSelected = isRouteSelected(dest.route)
          val label = stringResource(dest.labelRes)
          val itemColor = if (isSelected) ElectricSkyCyan else inactiveColor

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .semantics { selected = isSelected }
              .clickable(
                role = Role.Tab,
                onClick = { onSelectRoute(dest.route) },
              )
              .testTag(dest.testTag),
            contentAlignment = Alignment.Center,
          ) {
            if (isSelected) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                  brush = Brush.verticalGradient(
                    colors = listOf(
                      ElectricCyanNeon.copy(alpha = 0.14f),
                      NeonPurple.copy(alpha = 0.06f),
                      Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.55f,
                  )
                )
              }
              Box(
                modifier = Modifier
                  .align(Alignment.TopCenter)
                  .width(40.dp)
                  .height(2.5.dp)
                  .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                  .background(
                    Brush.horizontalGradient(
                      colors = listOf(ElectricCyanNeon, NeonPurpleBright)
                    )
                  )
              )
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              NavDestinationIcon(
                icon = dest.icon,
                isSelected = isSelected,
                contentDescription = label,
                tint = itemColor,
              )
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = itemColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NavDestinationIcon(
  icon: NavTabIcon,
  isSelected: Boolean,
  contentDescription: String,
  tint: Color,
) {
  when (icon) {
    is NavTabIcon.Vector -> {
      Icon(
        imageVector = if (isSelected) icon.selected else icon.unselected,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(22.dp),
      )
    }
    is NavTabIcon.Drawable -> {
      Icon(
        painter = painterResource(icon.resId),
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

