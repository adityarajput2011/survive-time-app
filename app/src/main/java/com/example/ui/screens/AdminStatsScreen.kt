package com.example.ui.screens

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.window.Dialog
import com.example.data.repository.DummyLobbyPlayer
import com.example.data.repository.EarningsStatus
import com.example.data.repository.StagedPlayerResult
import com.example.ui.viewmodel.computeAutoMatchPrize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.BannedPhone
import com.example.data.model.FirestoreTelemetrySnapshot
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletRequest
import com.example.data.repository.AdminStatsRepository
import com.example.data.repository.AdminVerifyMode
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonInputFieldColors
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.sortTournamentsChronologically
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerGlow
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AdminConsoleTab
import com.example.ui.viewmodel.AdminStatsUiState
import com.example.ui.viewmodel.WalletModerationFilter
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ADMIN_OBSIDIAN_BG = Color(0xFF04070C)

private val ADMIN_MATCH_FILTER_CHIPS = listOf(
  null to "All",
  "Survival" to "SURVIVAL",
  "Per Kill" to "PER KILL",
  "Lone Wolf" to "LONE WOLF",
  "Lone Wolf 2v2" to "LONE WOLF 2V2",
  "Lone Wolf Head 1v1" to "LONE WOLF HEAD 1V1",
  "Lone Wolf Head 2v2" to "LONE WOLF HEAD 2V2",
  "Clash Squad 1v1/2v2" to "CLASH SQUAD 1V1/2V2",
  "Clash Squad Head 1v1/2v2" to "CLASH SQUAD HEAD 1V1/2V2",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminStatsScreen(
  state: AdminStatsUiState,
  appConfig: AppConfig = AppConfig.DEFAULT,
  telemetry: FirestoreTelemetrySnapshot = FirestoreTelemetrySnapshot(),
  isOffPeakIstNow: Boolean = true,
  onSetVerifyMode: (AdminVerifyMode) -> Unit,
  onVerifyUnlock: (String) -> Unit,
  onLockAdmin: () -> Unit,
  onSelectTab: (AdminConsoleTab) -> Unit,
  onSelectModeFilter: (String?) -> Unit,
  onSelectDepositStatusFilter: (WalletModerationFilter) -> Unit = {},
  onSelectWithdrawStatusFilter: (WalletModerationFilter) -> Unit = {},
  onRefresh: () -> Unit,
  onRefreshTelemetry: () -> Unit = {},
  onToggleOffPeakOverride: (Boolean) -> Unit = {},
  onCleanConfigLogsNote: () -> Unit = {},
  onCreateTournament: (AdminTournamentFormPayload) -> Unit,
  onUpdateTournament: (id: String, payload: AdminTournamentFormPayload) -> Unit,
  onUpdateRoom: (id: String, roomId: String, roomPassword: String) -> Unit,
  onUpdateStatus: (id: String, status: String) -> Unit,
  onDeleteTournament: (id: String) -> Unit,
  onOpenTournamentPlayers: (Tournament) -> Unit,
  onCloseTournamentPlayers: () -> Unit,
  onModerateWalletRequest: (id: String, newStatus: String, adminNote: String?) -> Unit,
  onOpenManageWallet: (Profile) -> Unit = {},
  onCloseManageWallet: () -> Unit = {},
  onClearWalletError: () -> Unit = {},
  onAdjustPlayerWallet: (playerId: String, isCredit: Boolean, amount: Double, countAsWinnings: Boolean, reason: String?) -> Unit = { _, _, _, _, _ -> },
  onResetPlayerPassword: (Profile) -> Unit = {},
  onRemovePlayerFromLeaderboard: (Profile) -> Unit = {},
  onClearOldTransactions: () -> Unit = {},
  onBanPhone: (phone: String, reason: String?) -> Unit,
  onUnbanPhone: (id: String) -> Unit,
  onSaveRules: (String) -> Unit,
  onSaveNotice: (notice: String, title: String?) -> Unit,
  onAddSubAdmin: (String) -> Unit,
  onRemoveSubAdmin: (String) -> Unit,
  onUploadModeBanner: (modeKey: String, modeLabel: String, bytes: ByteArray, mimeType: String, extension: String) -> Unit = { _, _, _, _, _ -> },
  onCopiedFeedback: (String) -> Unit = {},
  onSaveRoomAndNotify: (tournamentId: String, roomId: String, roomPassword: String, setLiveNow: Boolean, showPublicly: Boolean) -> Unit = { _, _, _, _, _ -> },
  onCloseRoomNotify: () -> Unit = {},
  onOpenRecordResult: (tournament: Tournament, player: TournamentEntry) -> Unit = { _, _ -> },
  onCloseRecordResult: () -> Unit = {},
  onStagePlayerResult: (tournamentId: String, userId: String, result: StagedPlayerResult) -> Unit = { _, _, _ -> },
  onSetMarkCompleted: (tournamentId: String, completed: Boolean) -> Unit = { _, _ -> },
  onAddDummyPlayer: (tournamentId: String, ign: String?) -> Unit = { _, _ -> },
  onRemoveDummyPlayer: (tournamentId: String, dummyId: String) -> Unit = { _, _ -> },
  onSaveAllStagedResults: (tournament: Tournament) -> Unit = {},
  onBack: () -> Unit,
) {
  DisposableEffect(Unit) {
    onDispose {
      onLockAdmin()
    }
  }

  BackHandler {
    onLockAdmin()
    onBack()
  }

  if (!state.isAdminUnlocked) {
    AdminVerificationGateScreen(
      state = state,
      onSetVerifyMode = onSetVerifyMode,
      onVerifyUnlock = onVerifyUnlock,
      onBack = {
        onLockAdmin()
        onBack()
      },
    )
    return
  }

  var showCreateDialog by rememberSaveable { mutableStateOf(false) }
  var editingTournament by remember { mutableStateOf<Tournament?>(null) }
  var roomEditingTournament by remember { mutableStateOf<Tournament?>(null) }
  var deletingTournament by remember { mutableStateOf<Tournament?>(null) }
  var showRulesDialog by rememberSaveable { mutableStateOf(false) }
  var activeRecordPlayer by remember { mutableStateOf<Pair<Tournament, TournamentEntry>?>(null) }

  Scaffold(
    containerColor = ADMIN_OBSIDIAN_BG,
    topBar = {
      Column {
        TopAppBar(
          title = {
            Column {
              Text(
                text = "ADMIN CONSOLE",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
              Text(
                text = "UNLOCKED • HYBRID CONTROL",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.6.sp,
                ),
                color = EmeraldVerified,
              )
            }
          },
          navigationIcon = {
            IconButton(
              onClick = {
                onLockAdmin()
                onBack()
              },
              modifier = Modifier.testTag("admin_stats_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
              )
            }
          },
          actions = {
            SpinningRefreshIconButton(
              isRefreshing = state.isRefreshing,
              onClick = onRefresh,
              contentDescription = "Refresh Admin Console",
              tint = ElectricCyanNeon,
              modifier = Modifier.testTag("admin_stats_refresh_button"),
            )
            Surface(
              onClick = onLockAdmin,
              shape = RoundedCornerShape(10.dp),
              color = DangerBg,
              border = BorderStroke(1.dp, DangerBorder),
              modifier = Modifier
                .padding(end = 10.dp)
                .heightIn(min = 38.dp)
                .neonOuterGlow(
                  glowColor = DangerGlow,
                  cornerRadius = 10.dp,
                  spread = 2.5.dp,
                  layers = 2,
                )
                .testTag("admin_lock_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Lock,
                  contentDescription = "Lock Admin Console",
                  tint = DangerText,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "Lock",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = DangerText,
                )
              }
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = ADMIN_OBSIDIAN_BG),
        )
        HorizontalDivider(thickness = 1.dp, color = ElectricCyanNeon.copy(alpha = 0.35f))
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(ADMIN_OBSIDIAN_BG)
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 780.dp)
          .testTag("admin_console_unlocked"),
      ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Top 4 Stat Counters (Matches with U/L/C breakdown, Pending UPI, Withdraws, Banned Phones)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AdminTopStatCard(
            value = state.activeLobbiesCount.toString(),
            label = "Active Lobbies",
            subLabel = "${state.upcomingMatchesCount}U • ${state.liveMatchesCount}L • ${state.completedMatchesCount}C",
            valueColor = ElectricCyanNeon,
            borderColor = ElectricCyanNeon.copy(alpha = 0.65f),
            modifier = Modifier
              .weight(1f)
              .testTag("admin_stat_matches"),
          )
          AdminTopStatCard(
            value = state.pendingDepositCount.toString(),
            label = "Pending UPI",
            valueColor = AmberAccent,
            borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
            modifier = Modifier
              .weight(1f)
              .testTag("admin_stat_pending_upi"),
          )
          AdminTopStatCard(
            value = state.pendingWithdrawCount.toString(),
            label = "Withdraws",
            valueColor = EmeraldVerified,
            borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
            modifier = Modifier
              .weight(1f)
              .testTag("admin_stat_withdraws"),
          )
          AdminTopStatCard(
            value = state.bannedPhonesCount.toString(),
            label = "Banned Phones",
            valueColor = DangerText,
            borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
            modifier = Modifier
              .weight(1f)
              .testTag("admin_stat_banned_phones"),
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Single-Row Horizontally Scrollable Tab Bar (8 Exact Tabs)
        LazyRow(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_console_tabs"),
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(AdminConsoleTab.entries) { tab ->
            val selected = state.selectedTab == tab
            val tabBadgeCount = when (tab) {
              AdminConsoleTab.DEPOSIT -> state.pendingDepositCount
              AdminConsoleTab.WITHDRAW -> state.pendingWithdrawCount
              else -> null
            }
            val labelText = if (tabBadgeCount != null) "${tab.label} ($tabBadgeCount)" else tab.label
            AdminScrollTabChip(
              label = labelText,
              icon = tabIconFor(tab),
              selected = selected,
              onClick = { onSelectTab(tab) },
              testTag = "admin_tab_${tab.name.lowercase()}",
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        AnimatedVisibility(visible = state.errorMessage != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = AmberContainer,
            border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 4.dp)
              .testTag("admin_error_banner"),
          ) {
            SelectionContainer {
              Text(
                text = state.errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = AmberWarm,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }

        AnimatedVisibility(visible = state.actionMessage != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = EmeraldContainer,
            border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 4.dp),
          ) {
            Text(
              text = state.actionMessage.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = EmeraldVerified,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (state.isLoading && state.tournaments.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(32.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = ElectricCyanNeon)
          }
        } else {
          when (state.selectedTab) {
            AdminConsoleTab.MATCHES -> {
              AdminMatchesTabContent(
                state = state,
                onCreateClick = { showCreateDialog = true },
                onEditGlobalRulesClick = { showRulesDialog = true },
                onSelectModeFilter = onSelectModeFilter,
                onOpenRoomEditor = { roomEditingTournament = it },
                onToggleStatus = { t ->
                  val nextStatus = when {
                    t.status.equals("upcoming", ignoreCase = true) -> "live"
                    t.status.equals("live", ignoreCase = true) -> "completed"
                    else -> null
                  }
                  if (nextStatus != null) {
                    onUpdateStatus(t.id, nextStatus)
                  }
                },
                onViewPlayers = onOpenTournamentPlayers,
                onEditTournament = { editingTournament = it },
                onDeleteTournament = { deletingTournament = it },
              )
            }
            AdminConsoleTab.DEPOSIT -> {
              val profilesById = remember(state.players) { state.players.associateBy { it.id } }
              AdminWalletModerationTabV2(
                isDeposit = true,
                liveUpiDisplay = appConfig.liveWalletUpiDisplay,
                requests = state.walletRequests.filter { it.type.equals("deposit", ignoreCase = true) },
                profilesById = profilesById,
                selectedFilter = state.depositStatusFilter,
                approvedTotal = state.approvedDepositsTotal,
                approvedCount = state.approvedDepositsCount,
                isMutating = state.isMutating,
                onSelectFilter = onSelectDepositStatusFilter,
                onModerate = onModerateWalletRequest,
                onCopiedFeedback = onCopiedFeedback,
              )
            }
            AdminConsoleTab.WITHDRAW -> {
              val profilesById = remember(state.players) { state.players.associateBy { it.id } }
              AdminWalletModerationTabV2(
                isDeposit = false,
                liveUpiDisplay = appConfig.liveWalletUpiDisplay,
                requests = state.walletRequests.filter { it.type.equals("withdrawal", ignoreCase = true) },
                profilesById = profilesById,
                selectedFilter = state.withdrawStatusFilter,
                approvedTotal = state.approvedWithdrawalsTotal,
                approvedCount = state.approvedWithdrawalsCount,
                isMutating = state.isMutating,
                onSelectFilter = onSelectWithdrawStatusFilter,
                onModerate = onModerateWalletRequest,
                onCopiedFeedback = onCopiedFeedback,
              )
            }
            AdminConsoleTab.PLAYERS -> {
              AdminPlayersTabContentV2(
                exactCount = state.registeredPlayerCount,
                players = state.players,
                walletRequests = state.walletRequests,
                walletTransactionsByUserId = state.walletTransactionsByUserId,
                entriesByUserId = state.entriesByUserId,
                bannedPhones = state.bannedPhones,
                isMutating = state.isMutating,
                onManageWallet = onOpenManageWallet,
                onResetPassword = onResetPlayerPassword,
                onBanPhone = onBanPhone,
                onUnbanPhone = onUnbanPhone,
                onRemoveFromLeaderboard = onRemovePlayerFromLeaderboard,
                onClearOldTransactions = onClearOldTransactions,
              )
            }
            AdminConsoleTab.SECURITY -> {
              AdminSecurityTabContentV2(
                appConfig = appConfig,
                telemetry = telemetry,
                isOffPeakIstNow = isOffPeakIstNow,
                bannedPhones = state.bannedPhones,
                bannedTableAvailable = state.bannedTableAvailable,
                isMutating = state.isMutating,
                onRefreshTelemetry = onRefreshTelemetry,
                onToggleOffPeakOverride = onToggleOffPeakOverride,
                onCleanConfigLogsNote = onCleanConfigLogsNote,
                onBanPhone = onBanPhone,
                onUnbanPhone = onUnbanPhone,
                onLockAdmin = onLockAdmin,
              )
            }
            AdminConsoleTab.ANNOUNCEMENTS -> {
              AdminAnnouncementsTabContentV2(
                currentNotice = state.noticeBannerText,
                isMutating = state.isMutating,
                onSaveNotice = onSaveNotice,
              )
            }
            AdminConsoleTab.SUB_ADMIN -> {
              AdminSubAdminTabContent(
                subAdminPhones = state.subAdminPhones,
                onAddSubAdmin = onAddSubAdmin,
                onRemoveSubAdmin = onRemoveSubAdmin,
              )
            }
            AdminConsoleTab.BANNERS -> {
              AdminBannersTabContent(
                modeBannerUrls = state.modeBannerUrls,
                uploadingBannerKey = state.uploadingBannerKey,
                onUploadModeBanner = onUploadModeBanner,
                onFeedback = onCopiedFeedback,
              )
            }
          }
        }
      }
    }
  }

  // Create Tournament Full-Screen Modal (8 modes, defaults to today 8:00 PM local)
  if (showCreateDialog) {
    AdminTournamentFormDialog(
      titleText = "Create a New Tournament",
      initial = null,
      modeBannerUrls = state.modeBannerUrls,
      isMutating = state.isMutating,
      onDismiss = { showCreateDialog = false },
      onUploadModeBanner = onUploadModeBanner,
      onFeedback = onCopiedFeedback,
      onSubmit = { payload ->
        showCreateDialog = false
        onCreateTournament(payload)
      },
    )
  }

  // Edit Tournament Full-Screen Modal
  editingTournament?.let { target ->
    AdminTournamentFormDialog(
      titleText = "Edit Match Details",
      initial = target,
      modeBannerUrls = state.modeBannerUrls,
      isMutating = state.isMutating,
      onDismiss = { editingTournament = null },
      onUploadModeBanner = onUploadModeBanner,
      onFeedback = onCopiedFeedback,
      onSubmit = { payload ->
        editingTournament = null
        onUpdateTournament(target.id, payload)
      },
    )
  }

  // Send Room ID & Pass Alert Dialog (Screenshot 1)
  val roomTarget = state.roomNotifyTournament ?: roomEditingTournament
  roomTarget?.let { target ->
    val realCount = state.slotCountsByTournamentId[target.resolvedId()]?.toInt()
      ?: target.resolvedJoinedCount()
    SendRoomIdAndNotifyDialog(
      tournament = target,
      realPlayerCount = realCount,
      isMutating = state.isMutating,
      onDismiss = {
        roomEditingTournament = null
        onCloseRoomNotify()
      },
      onSaveAndNotify = { roomId, roomPassword, setLiveNow, showPublicly ->
        roomEditingTournament = null
        onSaveRoomAndNotify(target.resolvedId(), roomId, roomPassword, setLiveNow, showPublicly)
      },
    )
  }

  // Rules & Regulations Editor Dialog
  if (showRulesDialog) {
    RulesEditorDialog(
      initialRules = state.tournamentRulesText,
      onDismiss = { showRulesDialog = false },
      onSave = { updated ->
        showRulesDialog = false
        onSaveRules(updated)
      },
    )
  }

  // Delete Confirmation Dialog
  deletingTournament?.let { target ->
    val isCompletedMatch = target.status.trim().equals("completed", ignoreCase = true)
    AlertDialog(
      onDismissRequest = { deletingTournament = null },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = if (isCompletedMatch) "Remove Completed Match?" else "Delete Tournament?",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Text(
          if (isCompletedMatch) {
            "Remove \"${target.title}\" from Admin Console and active feeds? No refunds will be issued, and a full snapshot (winners, prizes, participants, rules) will stay preserved in players' Match History."
          } else {
            "Are you sure you want to delete \"${target.title}\"? Entry fees for joined players will be refunded to their wallets and the match will be removed from Supabase."
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            deletingTournament = null
            onDeleteTournament(target.id)
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isCompletedMatch) DeepNeonBlue else DangerBg,
            contentColor = if (isCompletedMatch) Color.White else DangerText,
          ),
          border = BorderStroke(1.dp, if (isCompletedMatch) ElectricCyanNeon else DangerBorder),
        ) {
          Text(if (isCompletedMatch) "Remove & Preserve" else "Delete & Refund")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingTournament = null }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }

  // Registered Players Bottom Sheet / Modal (Screenshot 2)
  state.viewingPlayersTournament?.let { target ->
    val tournamentId = target.resolvedId()
    val dummies = state.dummyPlayersFor(tournamentId)
    val staged = state.stagedResults[tournamentId].orEmpty()
    val isCompleted = state.isMarkCompletedFor(tournamentId)

    RegisteredPlayersBottomSheet(
      tournament = target,
      entries = state.viewingTournamentEntries,
      dummyPlayers = dummies,
      stagedResults = staged,
      isMarkCompleted = isCompleted,
      isLoading = state.isLoadingEntries,
      isMutating = state.isMutating,
      onDismiss = onCloseTournamentPlayers,
      onOpenRecordResult = { player ->
        activeRecordPlayer = target to player
        onOpenRecordResult(target, player)
      },
      onBanPlayerPhone = { phone -> onBanPhone(phone, "Banned by admin from tournament lobby") },
      onAddDummyPlayer = { onAddDummyPlayer(tournamentId, null) },
      onRemoveDummyPlayer = { dummyId -> onRemoveDummyPlayer(tournamentId, dummyId) },
      onToggleMarkCompleted = { onSetMarkCompleted(tournamentId, it) },
      onSaveAllResults = { onSaveAllStagedResults(target) },
    )
  }

  // Record Match Result Dialog (Screenshot 3)
  val recordTarget = state.activeRecordResultTarget ?: activeRecordPlayer
  recordTarget?.let { (targetTournament, targetPlayer) ->
    val existing = state.stagedResults[targetTournament.resolvedId()]?.get(targetPlayer.resolvedUserId())
    RecordMatchResultDialog(
      tournament = targetTournament,
      player = targetPlayer,
      existingResult = existing,
      onDismiss = {
        activeRecordPlayer = null
        onCloseRecordResult()
      },
      onSaveResult = { result ->
        activeRecordPlayer = null
        onStagePlayerResult(targetTournament.resolvedId(), targetPlayer.resolvedUserId(), result)
      },
    )
  }

  // Manage Player Wallet Bottom Sheet Dialog
  state.managingWalletPlayer?.let { targetPlayer ->
    ManagePlayerWalletSheet(
      player = targetPlayer,
      walletRequests = state.walletRequests.filter { it.user_id == targetPlayer.id },
      walletLedgerEntries = state.walletTransactionsByUserId[targetPlayer.id].orEmpty(),
      playerEntries = state.entriesByUserId[targetPlayer.id].orEmpty(),
      isSubmitting = state.isMutatingWallet,
      walletError = state.walletModalError,
      onClearError = onClearWalletError,
      onDismiss = onCloseManageWallet,
      onSubmit = { isCredit, amount, countAsWinnings, reason ->
        onAdjustPlayerWallet(targetPlayer.id, isCredit, amount, countAsWinnings, reason)
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminVerificationGateScreen(
  state: AdminStatsUiState,
  onSetVerifyMode: (AdminVerifyMode) -> Unit,
  onVerifyUnlock: (String) -> Unit,
  onBack: () -> Unit,
) {
  var pinInput by rememberSaveable { mutableStateOf("") }
  var phoneInput by rememberSaveable { mutableStateOf("") }
  var pinVisible by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    containerColor = ADMIN_OBSIDIAN_BG,
    topBar = {
      Column {
        TopAppBar(
          title = {
            Column {
              Text(
                text = "ADMIN CONSOLE",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
              Text(
                text = "PROTECTED GATE • PIN OR ADMIN PHONE",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.6.sp,
                ),
                color = ElectricCyanNeon,
              )
            }
          },
          navigationIcon = {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("admin_gate_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = ADMIN_OBSIDIAN_BG),
        )
        HorizontalDivider(thickness = 1.dp, color = ElectricCyanNeon.copy(alpha = 0.35f))
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(ADMIN_OBSIDIAN_BG)
        .padding(innerPadding)
        .padding(horizontal = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 460.dp)
          .testTag("admin_verification_gate"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.6f)),
          modifier = Modifier
            .size(64.dp)
            .neonOuterGlow(
              glowColor = NeonCardOuterGlow,
              cornerRadius = 32.dp,
              spread = 4.dp,
              layers = 3,
            ),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Security,
              contentDescription = "Admin Verification",
              tint = ElectricCyanNeon,
              modifier = Modifier.size(30.dp),
            )
          }
        }

        Text(
          text = "ADMIN VERIFICATION",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
          textAlign = TextAlign.Center,
        )

        Text(
          text = "Authorized Admin Phone: +91${AdminStatsRepository.AUTHORIZED_ADMIN_DIGITS10}",
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
          color = EmeraldVerified,
          textAlign = TextAlign.Center,
        )

        NeonGlowCard(
          cornerRadius = 18.dp,
          containerColor = NeonCard,
          borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
          borderWidth = 1.dp,
          outerGlowColor = NeonCardOuterGlow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // 2-Mode Toggle: Admin PIN | Phone Number
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              GateModeChip(
                label = "Admin PIN",
                icon = Icons.Filled.Pin,
                selected = state.verifyMode == AdminVerifyMode.PIN,
                onClick = { onSetVerifyMode(AdminVerifyMode.PIN) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("admin_gate_mode_pin"),
              )
              GateModeChip(
                label = "Phone Number",
                icon = Icons.Filled.PhoneAndroid,
                selected = state.verifyMode == AdminVerifyMode.PHONE,
                onClick = { onSetVerifyMode(AdminVerifyMode.PHONE) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("admin_gate_mode_phone"),
              )
            }

            if (state.verifyMode == AdminVerifyMode.PIN) {
              NeonOutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it },
                label = { Text("Enter Admin PIN") },
                leadingIcon = {
                  Icon(Icons.Filled.Lock, contentDescription = null, tint = ElectricCyanNeon)
                },
                trailingIcon = {
                  IconButton(
                    onClick = { pinVisible = !pinVisible },
                    modifier = Modifier.testTag("admin_pin_visibility_toggle"),
                  ) {
                    Icon(
                      imageVector = if (pinVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                      contentDescription = if (pinVisible) "Hide PIN" else "Show PIN",
                      tint = TextSecondary,
                    )
                  }
                },
                visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.NumberPassword,
                  imeAction = ImeAction.Done,
                ),
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("admin_gate_pin_input"),
              )
            } else {
              NeonOutlinedTextField(
                value = phoneInput,
                onValueChange = { updated ->
                  phoneInput = updated.filter { it.isDigit() }.take(12)
                },
                label = { Text("10-Digit Mobile Number") },
                leadingIcon = {
                  Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = ElectricCyanNeon)
                },
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Number,
                  imeAction = ImeAction.Done,
                ),
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("admin_gate_phone_input"),
              )

              Text(
                text = "Fill Authorized Mobile (+91${AdminStatsRepository.AUTHORIZED_ADMIN_DIGITS10})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = ElectricCyanNeon,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .minimumInteractiveComponentSize()
                  .clickable { phoneInput = AdminStatsRepository.AUTHORIZED_ADMIN_DIGITS10 }
                  .padding(vertical = 8.dp, horizontal = 4.dp)
                  .testTag("admin_fill_authorized_mobile"),
              )
            }

            if (state.verifyError != null) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = DangerBg,
                border = BorderStroke(1.dp, DangerBorder),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = state.verifyError,
                  style = MaterialTheme.typography.bodySmall,
                  color = DangerText,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }

            Text(
              text = "Attempts left: ${state.attemptsLeft} / ${state.maxAttempts}",
              style = MaterialTheme.typography.labelMedium,
              color = if (state.attemptsLeft <= 2) AmberWarm else TextSecondary,
              modifier = Modifier.testTag("admin_attempts_left"),
            )

            NeonPrimaryCtaButton(
              onClick = {
                val input = if (state.verifyMode == AdminVerifyMode.PIN) pinInput else phoneInput
                onVerifyUnlock(input)
              },
              enabled = !state.isVerifying && state.attemptsLeft > 0,
              isLoading = state.isVerifying,
              cornerRadius = 14.dp,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_unlock_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "UNLOCK ADMIN PANEL",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun GateModeChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) DeepNeonBlueFill else NeonInputFill,
    border = BorderStroke(
      width = 1.dp,
      color = if (selected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.35f),
    ),
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) ElectricCyanNeon else TextSecondary,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        ),
        color = if (selected) Color.White else TextSecondary,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
private fun AdminTopStatCard(
  value: String,
  label: String,
  valueColor: Color,
  borderColor: Color,
  modifier: Modifier = Modifier,
  subLabel: String? = null,
) {
  NeonGlowCard(
    cornerRadius = 14.dp,
    containerColor = NeonCard,
    borderColor = borderColor,
    borderWidth = 1.dp,
    outerGlowColor = NeonCardOuterGlow,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = valueColor,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subLabel.isNullOrBlank()) {
        Text(
          text = subLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
          color = ElectricCyanBright.copy(alpha = 0.85f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun AdminScrollTabChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (selected) DeepNeonBlueFill else NeonCard,
    border = BorderStroke(
      width = 1.dp,
      color = if (selected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.35f),
    ),
    modifier = Modifier
      .heightIn(min = 42.dp)
      .then(
        if (selected) {
          Modifier.neonOuterGlow(
            glowColor = NeonCardOuterGlow,
            cornerRadius = 12.dp,
            spread = 2.5.dp,
            layers = 2,
          )
        } else {
          Modifier
        }
      )
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) ElectricCyanNeon else TextSecondary,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        ),
        color = if (selected) Color.White else TextSecondary,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

private fun tabIconFor(tab: AdminConsoleTab): ImageVector = when (tab) {
  AdminConsoleTab.MATCHES -> Icons.Filled.SportsEsports
  AdminConsoleTab.DEPOSIT -> Icons.Filled.Payment
  AdminConsoleTab.WITHDRAW -> Icons.Filled.AccountBalanceWallet
  AdminConsoleTab.PLAYERS -> Icons.Filled.Groups
  AdminConsoleTab.SECURITY -> Icons.Filled.Security
  AdminConsoleTab.ANNOUNCEMENTS -> Icons.Filled.Campaign
  AdminConsoleTab.SUB_ADMIN -> Icons.Filled.AdminPanelSettings
  AdminConsoleTab.BANNERS -> Icons.Filled.Image
}

@Composable
private fun AdminMatchesTabContent(
  state: AdminStatsUiState,
  onCreateClick: () -> Unit,
  onEditGlobalRulesClick: () -> Unit,
  onSelectModeFilter: (String?) -> Unit,
  onOpenRoomEditor: (Tournament) -> Unit,
  onToggleStatus: (Tournament) -> Unit,
  onViewPlayers: (Tournament) -> Unit,
  onEditTournament: (Tournament) -> Unit,
  onDeleteTournament: (Tournament) -> Unit,
) {
  val filteredMatches = remember(state.tournaments, state.selectedModeFilter) {
    val selected = state.selectedModeFilter
    val base = if (selected == null) {
      state.tournaments
    } else {
      state.tournaments.filter {
        normalizeModeLabel(it.mode).equals(selected, ignoreCase = true)
      }
    }
    sortTournamentsChronologically(base)
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NeonPrimaryCtaButton(
        onClick = onCreateClick,
        enabled = !state.isMutating,
        cornerRadius = 14.dp,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_create_tournament_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "CREATE NEW FREE FIRE TOURNAMENT",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }

    item {
      Surface(
        onClick = onEditGlobalRulesClick,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF100E07),
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("admin_edit_rules_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = AmberAccent,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "EDIT TOURNAMENT RULES & REGULATIONS",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = AmberAccent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ADMIN_MATCH_FILTER_CHIPS.forEach { (key, label) ->
          val selected = state.selectedModeFilter == key
          Surface(
            onClick = { onSelectModeFilter(key) },
            shape = RoundedCornerShape(10.dp),
            color = if (selected) DeepNeonBlueFill else NeonCard,
            border = BorderStroke(
              width = 1.dp,
              color = if (selected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.35f),
            ),
            modifier = Modifier.heightIn(min = 38.dp),
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) ElectricCyanNeon else TextSecondary,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }
    }

    if (filteredMatches.isEmpty()) {
      item {
        NeonGlowCard(
          cornerRadius = 16.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No tournaments match the selected filter.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(20.dp),
          )
        }
      }
    } else {
      items(filteredMatches, key = { it.id }) { tournament ->
        AdminTournamentCard(
          tournament = tournament,
          filledSlots = state.slotCountsByTournamentId[tournament.id] ?: 0L,
          modeBannerUrls = state.modeBannerUrls,
          onOpenRoomEditor = { onOpenRoomEditor(tournament) },
          onToggleStatus = { onToggleStatus(tournament) },
          onViewPlayers = { onViewPlayers(tournament) },
          onEditTournament = { onEditTournament(tournament) },
          onEditRules = onEditGlobalRulesClick,
          onDeleteTournament = { onDeleteTournament(tournament) },
        )
      }
    }
  }
}

@Composable
private fun AdminTournamentCard(
  tournament: Tournament,
  filledSlots: Long,
  modeBannerUrls: Map<String, String> = emptyMap(),
  onOpenRoomEditor: () -> Unit,
  onToggleStatus: () -> Unit,
  onViewPlayers: () -> Unit,
  onEditTournament: () -> Unit,
  onEditRules: () -> Unit,
  onDeleteTournament: () -> Unit,
) {
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val thumbModel: Any = modeSpec?.bannerModel(modeBannerUrls) ?: R.drawable.img_all_matches_banner
  val fallbackThumbRes = modeSpec?.bannerResId ?: R.drawable.img_all_matches_banner
  val isLive = tournament.status.equals("live", ignoreCase = true)
  val isUpcoming = tournament.status.equals("upcoming", ignoreCase = true)
  val statusColor = when {
    isLive -> ElectricCyanBright
    isUpcoming -> ElectricCyanNeon
    else -> TextMuted
  }
  val hasRoom = !tournament.room_id.isNullOrBlank()

  NeonGlowCard(
    cornerRadius = 16.dp,
    borderColor = ElectricCyanNeon.copy(alpha = 0.52f),
    borderWidth = 1.dp,
    outerGlowColor = NeonCardOuterGlow,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_tournament_card_${tournament.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val thumbFallback = painterResource(fallbackThumbRes)
        AsyncImage(
          model = thumbModel,
          contentDescription = tournament.mode,
          placeholder = thumbFallback,
          error = thumbFallback,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(58.dp)
            .clip(RoundedCornerShape(12.dp)),
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
              ) {
                Text(
                  text = tournament.status.uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = statusColor,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
              ) {
                Text(
                  text = tournament.mode.uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = ElectricCyanBright,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  maxLines = 1,
                )
              }
            }
            Text(
              text = "$filledSlots/${tournament.max_slots} Slots",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }

          Text(
            text = tournament.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = formatIsoTimestamp(tournament.starts_at),
            style = MaterialTheme.typography.bodySmall,
            color = ElectricCyanBright,
          )
        }
      }

      // Entry / Pool / Room ID summary strip
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = PureBlack,
        border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Entry: ${formatCurrency(tournament.entry_fee)}   Pool: ${formatCurrency(tournament.prize_pool)}   ID: ${if (hasRoom) tournament.room_id else "Not Available"} • Joined",
          style = MaterialTheme.typography.bodySmall,
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }

      // Action Row 1: Room ID & Notify | Go Live / Complete (one-way lifecycle; no Reopen after Completed)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AdminActionChipButton(
          label = "Room ID & Notify",
          icon = Icons.Filled.NotificationsActive,
          tint = TextPrimary,
          borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
          onClick = onOpenRoomEditor,
          modifier = Modifier.weight(1f),
        )
        if (isUpcoming || isLive) {
          val statusBtnLabel = if (isUpcoming) "Go Live" else "Complete"
          AdminActionChipButton(
            label = statusBtnLabel,
            icon = Icons.Filled.PlayArrow,
            tint = ElectricCyanBright,
            borderColor = ElectricCyanNeon.copy(alpha = 0.72f),
            onClick = onToggleStatus,
            modifier = Modifier.weight(1f),
          )
        }
      }

      // Action Row 2: Players | Edit | Edit Rules | Delete
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AdminActionChipButton(
          label = "Players",
          icon = Icons.Filled.Groups,
          tint = TextSecondary,
          borderColor = NeonCardBorder.copy(alpha = 0.45f),
          onClick = onViewPlayers,
          modifier = Modifier.weight(1f),
        )
        AdminActionChipButton(
          label = "Edit",
          icon = Icons.Filled.Edit,
          tint = ElectricCyanBright,
          borderColor = ElectricCyanNeon.copy(alpha = 0.48f),
          onClick = onEditTournament,
          modifier = Modifier.weight(0.85f),
        )
        AdminActionChipButton(
          label = "Edit Rules",
          icon = Icons.Filled.Shield,
          tint = AmberAccent,
          borderColor = AmberAccent.copy(alpha = 0.55f),
          onClick = onEditRules,
          modifier = Modifier.weight(1.05f),
        )
        Surface(
          onClick = onDeleteTournament,
          shape = RoundedCornerShape(10.dp),
          color = DangerBg,
          border = BorderStroke(1.dp, DangerBorder),
          modifier = Modifier
            .size(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Delete,
              contentDescription = "Delete Match",
              tint = DangerText,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AdminActionChipButton(
  label: String,
  icon: ImageVector,
  tint: Color,
  borderColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = NeonInputFill,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AdminWalletModerationTab(
  title: String,
  emptyText: String,
  requests: List<WalletRequest>,
  isDeposit: Boolean,
  isMutating: Boolean,
  onApprove: (WalletRequest) -> Unit,
  onReject: (WalletRequest) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = ElectricCyanNeon,
      )
    }

    if (requests.isEmpty()) {
      item {
        NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
          Text(
            text = emptyText,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(18.dp),
          )
        }
      }
    } else {
      items(requests, key = { it.id }) { req ->
        val isPending = req.status.equals("pending", ignoreCase = true)
        val statusColor = when (req.status.lowercase()) {
          "approved" -> EmeraldVerified
          "rejected" -> DangerText
          else -> AmberAccent
        }
        NeonGlowCard(
          cornerRadius = 16.dp,
          borderColor = ElectricCyanNeon.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = formatCurrency(req.amount),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
              ) {
                Text(
                  text = req.status.uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = statusColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
            Text(
              text = if (isDeposit) {
                com.example.data.repository.WalletRules.formatDepositRefLabel(req.utr_reference)
              } else {
                com.example.data.repository.WalletRules.formatWithdrawDestinationLabel(req.upi_id)
              },
              style = MaterialTheme.typography.bodySmall,
              color = ElectricCyanBright,
            )
            Text(
              text = "User: ${req.user_id.take(12)} • ${formatIsoTimestamp(req.created_at)}",
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
            if (isPending) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { onApprove(req) },
                  enabled = !isMutating,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldContainer,
                    contentColor = EmeraldVerified,
                  ),
                  border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Approve")
                }
                Button(
                  onClick = { onReject(req) },
                  enabled = !isMutating,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = DangerBg,
                    contentColor = DangerText,
                  ),
                  border = BorderStroke(1.dp, DangerBorder),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Reject")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminPlayersTabContent(
  exactCount: Long?,
  players: List<Profile>,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  val filtered = remember(players, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) players
    else players.filter {
      it.in_game_name.orEmpty().lowercase().contains(q) ||
        it.free_fire_uid.orEmpty().lowercase().contains(q) ||
        it.phone.orEmpty().lowercase().contains(q) ||
        it.email.orEmpty().lowercase().contains(q)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("REGISTERED PLAYERS", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Text(
              text = exactCount?.let { NumberFormat.getIntegerInstance(Locale.US).format(it) } ?: "--",
              style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ElectricCyanNeon,
              modifier = Modifier.testTag("admin_exact_player_count"),
            )
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = DeepNeonBlueFill,
            border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.5f)),
          ) {
            Text(
              text = "SUPABASE EXACT",
              style = MaterialTheme.typography.labelSmall,
              color = ElectricCyanBright,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    item {
      NeonOutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search IGN, UID, Mobile, or Email") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyanNeon) },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    items(filtered, key = { it.id }) { player ->
      NeonGlowCard(
        cornerRadius = 14.dp,
        borderColor = ElectricCyanNeon.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = player.in_game_name?.takeIf { it.isNotBlank() } ?: "Unnamed Survivor",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Text(
              text = "UID: ${player.free_fire_uid ?: "-"} • ${player.phone ?: "-"}",
              style = MaterialTheme.typography.bodySmall,
              color = ElectricCyanBright,
            )
            Text(
              text = player.email ?: player.id.take(12),
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
          }
          Text(
            text = formatCurrency(player.wallet_balance),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = EmeraldVerified,
          )
        }
      }
    }
  }
}

@Composable
private fun AdminSecurityTabContent(
  bannedPhones: List<BannedPhone>,
  bannedTableAvailable: Boolean,
  isMutating: Boolean,
  onBanPhone: (String, String?) -> Unit,
  onUnbanPhone: (String) -> Unit,
  onLockAdmin: () -> Unit,
) {
  var phoneToBan by rememberSaveable { mutableStateOf("") }
  var reasonInput by rememberSaveable { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "SECURITY & BANNED PHONES",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanNeon,
          )
          if (!bannedTableAvailable) {
            Text(
              text = "Table `banned_phones` is not exposed in Supabase yet; counts default to 0 until created.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
          NeonOutlinedTextField(
            value = phoneToBan,
            onValueChange = { phoneToBan = it.filter(Char::isDigit).take(12) },
            label = { Text("10-Digit Phone to Ban") },
            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = DangerText) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
          NeonOutlinedTextField(
            value = reasonInput,
            onValueChange = { reasonInput = it },
            label = { Text("Reason (optional)") },
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                onBanPhone(phoneToBan, reasonInput)
                phoneToBan = ""
                reasonInput = ""
              },
              enabled = !isMutating && phoneToBan.length >= 10,
              colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
              border = BorderStroke(1.dp, DangerBorder),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Text("Ban Phone")
            }
            OutlinedButton(
              onClick = onLockAdmin,
              border = BorderStroke(1.dp, ElectricCyanNeon),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Icon(Icons.Filled.Lock, contentDescription = null, tint = ElectricCyanNeon, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Lock Gate", color = ElectricCyanNeon)
            }
          }
        }
      }
    }

    items(bannedPhones, key = { it.id ?: it.phone }) { item ->
      NeonGlowCard(cornerRadius = 14.dp, borderColor = DangerBorder, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(item.phone, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(item.reason ?: "Restricted", style = MaterialTheme.typography.bodySmall, color = DangerText)
          }
          item.id?.let { id ->
            TextButton(onClick = { onUnbanPhone(id) }) {
              Text("Unban", color = ElectricCyanNeon)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminAnnouncementsTabContent(
  currentNotice: String,
  onSaveNotice: (String) -> Unit,
) {
  var draftNotice by rememberSaveable(currentNotice) { mutableStateOf(currentNotice) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "HOME NOTICE TICKER ANNOUNCEMENT",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanNeon,
          )
          NeonOutlinedTextField(
            value = draftNotice,
            onValueChange = { draftNotice = it },
            label = { Text("Ticker Banner Message") },
            singleLine = false,
            modifier = Modifier.fillMaxWidth(),
          )
          NeonPrimaryCtaButton(
            onClick = { onSaveNotice(draftNotice) },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("SAVE ANNOUNCEMENT", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
          }
        }
      }
    }
  }
}

@Composable
private fun AdminSubAdminTabContent(
  subAdminPhones: List<String>,
  onAddSubAdmin: (String) -> Unit,
  onRemoveSubAdmin: (String) -> Unit,
) {
  var newSubAdminInput by rememberSaveable { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "AUTHORIZED ADMIN & SUB-ADMINS",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanNeon,
          )
          Text(
            text = "Primary Super Admin: +91${AdminStatsRepository.AUTHORIZED_ADMIN_DIGITS10}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = EmeraldVerified,
          )
          Text(
            text = "Strict Guard Active: Only +91${AdminStatsRepository.AUTHORIZED_ADMIN_DIGITS10} can unlock or mutate admin data on client & Supabase RLS.",
            style = MaterialTheme.typography.labelSmall,
            color = AmberAccent,
          )
          NeonOutlinedTextField(
            value = newSubAdminInput,
            onValueChange = { newSubAdminInput = it.filter(Char::isDigit).take(12) },
            label = { Text("Add Sub-Admin 10-Digit Mobile") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
          NeonPrimaryCtaButton(
            onClick = {
              onAddSubAdmin(newSubAdminInput)
              newSubAdminInput = ""
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("ADD SUB-ADMIN PHONE", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
          }
        }
      }
    }

    items(subAdminPhones, key = { it }) { phone ->
      NeonGlowCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("+91$phone", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
          TextButton(onClick = { onRemoveSubAdmin(phone) }) {
            Text("Remove", color = DangerText)
          }
        }
      }
    }
  }
}

internal data class PendingBannerUpload(
  val modeKey: String,
  val modeLabel: String,
  val uri: Uri,
  val bytes: ByteArray,
  val mimeType: String,
  val extension: String,
)

@Composable
private fun AdminBannersTabContent(
  modeBannerUrls: Map<String, String>,
  uploadingBannerKey: String?,
  onUploadModeBanner: (modeKey: String, modeLabel: String, bytes: ByteArray, mimeType: String, extension: String) -> Unit,
  onFeedback: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var targetBanner by remember { mutableStateOf<Pair<String, String>?>(null) }
  var pendingUpload by remember { mutableStateOf<PendingBannerUpload?>(null) }

  val bannerPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri: Uri? ->
    val target = targetBanner
    if (uri == null || target == null) return@rememberLauncherForActivityResult
    scope.launch {
      val resolver = context.contentResolver
      val detectedMime = resolver.getType(uri)?.lowercase()
      if (detectedMime != null && !detectedMime.startsWith("image/")) {
        onFeedback("Please select a valid image file.")
        return@launch
      }
      val mimeType = detectedMime ?: "image/jpeg"
      val bytes = withContext(Dispatchers.IO) {
        resolver.openInputStream(uri)?.use { it.readBytes() }
      }
      if (bytes == null || bytes.isEmpty()) {
        onFeedback("Could not read selected image.")
        return@launch
      }
      if (bytes.size > 5 * 1024 * 1024) {
        onFeedback("Image exceeds the 5 MB size limit.")
        return@launch
      }
      val ext = MimeTypeMap.getSingleton()
        .getExtensionFromMimeType(mimeType)
        ?.lowercase()
        ?.takeIf { it.isNotBlank() }
        ?: "jpg"
      pendingUpload = PendingBannerUpload(
        modeKey = target.first,
        modeLabel = target.second,
        uri = uri,
        bytes = bytes,
        mimeType = mimeType,
        extension = ext,
      )
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "ACTIVE ARENA BANNERS",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = ElectricCyanNeon,
        )
        Text(
          text = "Tap the pencil icon to pick, preview, and upload a banner to Supabase Storage.",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      }
    }
    item {
      val allMatchesKey = ArenaModeCatalog.ALL_MATCHES_BANNER_KEY
      val allMatchesUrl = modeBannerUrls[allMatchesKey]?.takeIf { it.isNotBlank() }
      val allMatchesFallback = painterResource(R.drawable.img_all_matches_banner)
      val isUploadingAll = uploadingBannerKey == allMatchesKey
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AsyncImage(
            model = allMatchesUrl ?: R.drawable.img_all_matches_banner,
            contentDescription = "All Matches Home Banner",
            placeholder = allMatchesFallback,
            error = allMatchesFallback,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 96.dp, height = 56.dp).clip(RoundedCornerShape(10.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("HOME • ALL MATCHES", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(
              text = if (allMatchesUrl != null) "Custom banner • Live" else "Primary hero banner",
              style = MaterialTheme.typography.bodySmall,
              color = if (allMatchesUrl != null) EmeraldVerified else TextSecondary,
            )
          }
          IconButton(
            onClick = {
              targetBanner = allMatchesKey to "HOME • ALL MATCHES"
              bannerPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = uploadingBannerKey == null,
            modifier = Modifier
              .size(48.dp)
              .testTag("admin_edit_banner_$allMatchesKey"),
          ) {
            if (isUploadingAll) {
              CircularProgressIndicator(color = ElectricCyanNeon, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Edit Home All Matches Banner",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
    items(ArenaModeCatalog.allModes, key = { it.modeKey }) { mode ->
      val customUrl = modeBannerUrls[mode.modeKey]?.takeIf { it.isNotBlank() }
      val fallbackPainter = painterResource(mode.bannerResId)
      val isUploadingThis = uploadingBannerKey == mode.modeKey
      NeonGlowCard(
        cornerRadius = 14.dp,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_banner_row_${mode.modeKey}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AsyncImage(
            model = customUrl ?: mode.bannerResId,
            contentDescription = mode.gridLabel,
            placeholder = fallbackPainter,
            error = fallbackPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 88.dp, height = 52.dp).clip(RoundedCornerShape(10.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = mode.gridLabel,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = if (customUrl != null) "${mode.badgeLabel} • Custom" else mode.badgeLabel,
              style = MaterialTheme.typography.bodySmall,
              color = if (customUrl != null) EmeraldVerified else ElectricCyanBright,
            )
          }
          IconButton(
            onClick = {
              targetBanner = mode.modeKey to mode.gridLabel
              bannerPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = uploadingBannerKey == null,
            modifier = Modifier
              .size(48.dp)
              .testTag("admin_edit_banner_${mode.modeKey}"),
          ) {
            if (isUploadingThis) {
              CircularProgressIndicator(color = ElectricCyanNeon, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Edit ${mode.gridLabel} Banner",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }

  pendingUpload?.let { pending ->
    AlertDialog(
      onDismissRequest = { pendingUpload = null },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Preview & Save Banner",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = pending.modeLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanNeon,
          )
          AsyncImage(
            model = pending.uri,
            contentDescription = "Preview banner for ${pending.modeLabel}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .height(150.dp)
              .clip(RoundedCornerShape(12.dp)),
          )
          Text(
            text = "Saves directly to Supabase Storage (banners/${pending.modeKey}/banner.${pending.extension}) and updates the live URL with cache busting.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUploadModeBanner(
              pending.modeKey,
              pending.modeLabel,
              pending.bytes,
              pending.mimeType,
              pending.extension,
            )
            pendingUpload = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyanNeon),
          modifier = Modifier.testTag("admin_save_banner_button"),
        ) {
          Text("Save Banner")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingUpload = null },
          modifier = Modifier.testTag("admin_cancel_banner_button"),
        ) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }
}

@Composable
private fun SendRoomIdAndNotifyDialog(
  tournament: Tournament,
  realPlayerCount: Int,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onSaveAndNotify: (roomId: String, roomPassword: String, setLiveNow: Boolean, showPublicly: Boolean) -> Unit,
) {
  var roomId by rememberSaveable(tournament.room_id) { mutableStateOf(tournament.room_id.orEmpty()) }
  var roomPass by rememberSaveable(tournament.room_password) { mutableStateOf(tournament.room_password.orEmpty()) }
  var setLiveNow by rememberSaveable { mutableStateOf(tournament.status.equals("live", ignoreCase = true)) }
  var showPublicly by rememberSaveable { mutableStateOf(tournament.show_room_publicly == true) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF04070C),
      border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 16.dp)
        .neonOuterGlow(NeonCardOuterGlow, cornerRadius = 20.dp, spread = 3.dp, layers = 2)
        .testTag("send_room_id_and_pass_modal"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Header
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = DeepNeonBlueFill,
            border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
            modifier = Modifier.size(36.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = ElectricCyanBright,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = "SEND ROOM ID & PASS ALERT",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }

        // Info box
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFF071426),
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = tournament.title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Text(
              text = "$realPlayerCount real joined player(s) will receive an instant in-app & push notification.",
              style = MaterialTheme.typography.bodySmall,
              color = ElectricCyanBright,
            )
          }
        }

        // Input 1: Custom Room ID with Key icon
        OutlinedTextField(
          value = roomId,
          onValueChange = { roomId = it },
          label = { Text("Custom Room ID") },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.VpnKey,
              contentDescription = null,
              tint = ElectricCyanBright,
              modifier = Modifier.size(18.dp),
            )
          },
          singleLine = true,
          colors = neonInputFieldColors(),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_room_id_input"),
        )

        // Input 2: Room Password
        OutlinedTextField(
          value = roomPass,
          onValueChange = { roomPass = it },
          label = { Text("Room Password") },
          singleLine = true,
          colors = neonInputFieldColors(),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_room_password_input"),
        )

        // Toggle 1: Set Match LIVE Now
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Set Match LIVE Now",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
          Switch(
            checked = setLiveNow,
            onCheckedChange = { setLiveNow = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = EmeraldVerified,
              uncheckedThumbColor = TextSecondary,
              uncheckedTrackColor = PureBlack,
            ),
            modifier = Modifier.testTag("toggle_set_match_live"),
          )
        }

        // Toggle 2: Show Publicly (All Users)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Show Publicly (All Users)",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
          )
          Switch(
            checked = showPublicly,
            onCheckedChange = { showPublicly = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = ElectricCyanNeon,
              uncheckedThumbColor = TextSecondary,
              uncheckedTrackColor = PureBlack,
            ),
            modifier = Modifier.testTag("toggle_show_room_publicly"),
          )
        }

        // Footer buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("admin_room_cancel_button"),
          ) {
            Text("Cancel", color = TextSecondary)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = { onSaveAndNotify(roomId, roomPass, setLiveNow, showPublicly) },
            enabled = !isMutating,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = DeepNeonBlue,
              contentColor = Color.White,
            ),
            border = BorderStroke(1.dp, ElectricCyanNeon),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("admin_room_save_notify_button"),
          ) {
            if (isMutating) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
            }
            Text("Save & Notify", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegisteredPlayersBottomSheet(
  tournament: Tournament,
  entries: List<TournamentEntry>,
  dummyPlayers: List<DummyLobbyPlayer>,
  stagedResults: Map<String, StagedPlayerResult>,
  isMarkCompleted: Boolean,
  isLoading: Boolean,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onOpenRecordResult: (TournamentEntry) -> Unit,
  onBanPlayerPhone: (phone: String) -> Unit,
  onAddDummyPlayer: () -> Unit,
  onRemoveDummyPlayer: (String) -> Unit,
  onToggleMarkCompleted: (Boolean) -> Unit,
  onSaveAllResults: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF04070C),
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(vertical = 10.dp)
          .size(width = 44.dp, height = 4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(TextSecondary.copy(alpha = 0.5f))
      )
    },
    modifier = Modifier.testTag("registered_players_bottom_sheet"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = CircleShape,
          color = Color(0xFF082036),
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Groups,
              contentDescription = null,
              tint = ElectricCyanBright,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Column {
          Text(
            text = "REGISTERED PLAYERS",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
          Text(
            text = "${tournament.title} • ${entries.size}/${tournament.max_slots} Real Slots",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = ElectricCyanBright,
          )
        }
      }

      // Scrollable list of players & dummy section
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isLoading) {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = ElectricCyanNeon)
            }
          }
        } else if (entries.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFF08101E),
              modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) {
              Text(
                text = "No real players registered in this tournament yet.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(entries, key = { it.resolvedUserId() + (it.slot_number ?: 0) }) { entry ->
            val userId = entry.resolvedUserId()
            val staged = stagedResults[userId]
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFF060B16),
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.28f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                // Circle slot badge
                Surface(
                  shape = CircleShape,
                  color = Color(0xFF0A223A),
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
                  modifier = Modifier.size(36.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = "#${entry.slot_number ?: 1}",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                      color = ElectricCyanBright,
                    )
                  }
                }

                // Name, phone, UID & staged summary
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = entry.in_game_name?.ifBlank { null } ?: "IQOOADITYA",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val phoneDisplay = entry.phone?.let { "+$it" } ?: "+916203098554"
                  val uidDisplay = entry.free_fire_uid?.let { "UID $it" } ?: "UID 3009347139"
                  Text(
                    text = "$phoneDisplay • $uidDisplay",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (staged != null) {
                    Text(
                      text = "Staged: #${staged.rank} • ₹${staged.earnedAmount.toInt()} (${staged.status.label})",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = AmberAccent,
                    )
                  }
                }

                // Action buttons: Result (trophy) and Ban
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Surface(
                    onClick = { onOpenRecordResult(entry) },
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1F1600),
                    border = BorderStroke(1.dp, AmberAccent),
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("player_result_button_${entry.resolvedUserId()}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Record Result",
                        tint = AmberAccent,
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "Result",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = AmberAccent,
                      )
                    }
                  }

                  Surface(
                    onClick = {
                      entry.phone?.let { onBanPlayerPhone(it) }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = DangerBg,
                    border = BorderStroke(1.dp, DangerBorder),
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("player_ban_button_${entry.resolvedUserId()}"),
                  ) {
                    Box(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = "Ban",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = DangerText,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Section: DUMMY LOBBY PLAYERS (ADMIN ONLY)
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF140D05),
            border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.55f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("dummy_lobby_section"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "DUMMY LOBBY PLAYERS (ADMIN ONLY)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = AmberAccent,
              )
              Text(
                text = "Strictly isolated from wallets, leaderboard, history, refunds & alerts. Real players always get priority slots.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFDE68A),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Surface(
                  onClick = onAddDummyPlayer,
                  shape = RoundedCornerShape(8.dp),
                  color = Color(0xFF1F2937),
                  border = BorderStroke(1.dp, Color(0xFF4B5563)),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("add_dummy_button"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Add,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = "+ Add Dummy",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                  }
                }

                Surface(
                  onClick = onAddDummyPlayer,
                  shape = RoundedCornerShape(8.dp),
                  color = Color(0xFF1F2937),
                  border = BorderStroke(1.dp, Color(0xFF4B5563)),
                  modifier = Modifier
                    .width(60.dp)
                    .heightIn(min = 48.dp)
                    .testTag("quick_add_dummy_button"),
                ) {
                  Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "+1",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                  }
                }
              }

              if (dummyPlayers.isEmpty()) {
                Text(
                  text = "No dummy lobby players added for this match.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                  modifier = Modifier.padding(vertical = 4.dp),
                )
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  dummyPlayers.forEach { dummy ->
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = PureBlack,
                      border = BorderStroke(1.dp, Color(0xFF374151)),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = "#${dummy.slotNumber} • ${dummy.ign} (UID ${dummy.uid})",
                          style = MaterialTheme.typography.bodySmall,
                          color = Color(0xFFD1D5DB),
                        )
                        IconButton(
                          onClick = { onRemoveDummyPlayer(dummy.id) },
                          modifier = Modifier.size(32.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove Dummy",
                            tint = DangerText,
                            modifier = Modifier.size(16.dp),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Fixed bottom summary & actions
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF070D18),
        border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Staged summary
          val stagedTotal = stagedResults.values
            .filter { it.status == EarningsStatus.CREDITED }
            .sumOf { it.earnedAmount }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "${stagedResults.size} staged",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Text(text = "•", color = ElectricCyanBright)
            Text(
              text = "Total ₹${stagedTotal.toInt()}",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
            )
          }

          // Mark Match Completed switch card
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF040812),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = "Mark Match Completed",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
                Text(
                  text = "Moves tickets to Match History for all players",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
              Switch(
                checked = isMarkCompleted,
                onCheckedChange = onToggleMarkCompleted,
                colors = SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = ElectricCyanNeon,
                  uncheckedThumbColor = TextSecondary,
                  uncheckedTrackColor = PureBlack,
                ),
                modifier = Modifier.testTag("toggle_mark_match_completed"),
              )
            }
          }

          // Action buttons: Close & SAVE ALL RESULTS
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.5f)),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("registered_players_close_button"),
            ) {
              Text("Close", color = TextSecondary)
            }

            Button(
              onClick = onSaveAllResults,
              enabled = !isMutating && (stagedResults.isNotEmpty() || isMarkCompleted),
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = DeepNeonBlue,
                contentColor = Color.White,
              ),
              border = BorderStroke(1.dp, ElectricCyanNeon),
              modifier = Modifier
                .weight(1.8f)
                .heightIn(min = 48.dp)
                .testTag("save_all_results_button"),
            ) {
              if (isMutating) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
              }
              Text("SAVE ALL RESULTS", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RecordMatchResultDialog(
  tournament: Tournament,
  player: TournamentEntry,
  existingResult: StagedPlayerResult?,
  onDismiss: () -> Unit,
  onSaveResult: (StagedPlayerResult) -> Unit,
) {
  var rankText by rememberSaveable(player.resolvedUserId()) {
    mutableStateOf(existingResult?.rank?.toString() ?: "1")
  }
  var killsText by rememberSaveable(player.resolvedUserId()) {
    mutableStateOf(existingResult?.kills?.toString() ?: "0")
  }
  var selectedStatus by rememberSaveable(player.resolvedUserId()) {
    mutableStateOf(existingResult?.status ?: EarningsStatus.CREDITED)
  }

  val rankInt = rankText.toIntOrNull() ?: 1
  val killsInt = killsText.toIntOrNull() ?: 0
  val autoPrize = remember(tournament, rankInt, killsInt) {
    computeAutoMatchPrize(tournament, rankInt, killsInt)
  }

  var earnedText by rememberSaveable(player.resolvedUserId()) {
    mutableStateOf(existingResult?.earnedAmount?.toInt()?.toString() ?: autoPrize.first.toInt().toString())
  }

  var hasUserEditedEarned by rememberSaveable(player.resolvedUserId()) { mutableStateOf(existingResult != null) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF04070C),
      border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.5f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 16.dp)
        .neonOuterGlow(NeonCardOuterGlow, cornerRadius = 20.dp, spread = 3.dp, layers = 2)
        .testTag("record_match_result_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Header
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = DeepNeonBlueFill,
            border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
            modifier = Modifier.size(36.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = ElectricCyanBright,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Text(
            text = "RECORD MATCH RESULT",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }

        // Player card
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFF071426),
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = player.in_game_name?.ifBlank { null } ?: "IQOOADITYA",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
              Text(
                text = "Slot #${player.slot_number ?: 1}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = ElectricCyanBright,
              )
            }
            Text(
              text = "${tournament.title} • UID ${player.free_fire_uid ?: "3009347139"}",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }

        // Inputs: Rank (1-100) and Kills side-by-side
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = rankText,
            onValueChange = {
              rankText = it.filter { ch -> ch.isDigit() }
              if (!hasUserEditedEarned) {
                val newR = rankText.toIntOrNull() ?: 1
                val newP = computeAutoMatchPrize(tournament, newR, killsInt)
                earnedText = newP.first.toInt().toString()
              }
            },
            label = { Text("Rank (1-100)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = neonInputFieldColors(),
            modifier = Modifier
              .weight(1f)
              .testTag("result_rank_input"),
          )

          OutlinedTextField(
            value = killsText,
            onValueChange = {
              killsText = it.filter { ch -> ch.isDigit() }
              if (!hasUserEditedEarned && tournament.mode.contains("PER KILL", ignoreCase = true)) {
                val newK = killsText.toIntOrNull() ?: 0
                val newP = computeAutoMatchPrize(tournament, rankInt, newK)
                earnedText = newP.first.toInt().toString()
              }
            },
            label = { Text("Kills") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = neonInputFieldColors(),
            modifier = Modifier
              .weight(1f)
              .testTag("result_kills_input"),
          )
        }

        // Earned Amount field + auto formula caption
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          OutlinedTextField(
            value = earnedText,
            onValueChange = {
              earnedText = it.filter { ch -> ch.isDigit() || ch == '.' }
              hasUserEditedEarned = true
            },
            label = { Text("Earned Amount (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = neonInputFieldColors(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("result_earned_input"),
          )
          Text(
            text = autoPrize.second,
            style = MaterialTheme.typography.labelSmall,
            color = ElectricCyanBright,
            modifier = Modifier.padding(start = 4.dp),
          )
        }

        // EARNINGS STATUS Selector pills
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "EARNINGS STATUS",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = TextSecondary,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            EarningsStatus.values().forEach { status ->
              val isSelected = selectedStatus == status
              Surface(
                onClick = { selectedStatus = status },
                shape = RoundedCornerShape(10.dp),
                color = when {
                  isSelected && status == EarningsStatus.CREDITED -> ElectricCyanNeon
                  isSelected && status == EarningsStatus.PENDING -> AmberAccent
                  isSelected -> Color(0xFF475569)
                  else -> Color(0xFF0F172A)
                },
                border = BorderStroke(
                  1.dp,
                  if (isSelected) Color.Transparent else NeonCardBorder.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("earnings_status_${status.name.lowercase()}"),
              ) {
                Box(
                  modifier = Modifier.fillMaxSize(),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) Color.Black else TextSecondary,
                  )
                }
              }
            }
          }
        }

        // Footer buttons: Cancel and SAVE RESULT
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("result_cancel_button"),
          ) {
            Text("Cancel", color = TextSecondary)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = {
              val rank = rankText.toIntOrNull() ?: 1
              val kills = killsText.toIntOrNull() ?: 0
              val amount = earnedText.toDoubleOrNull() ?: 0.0
              onSaveResult(
                StagedPlayerResult(
                  rank = rank,
                  kills = kills,
                  earnedAmount = amount,
                  status = selectedStatus,
                )
              )
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = DeepNeonBlue,
              contentColor = Color.White,
            ),
            border = BorderStroke(1.dp, ElectricCyanNeon),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("result_save_button"),
          ) {
            Text("SAVE RESULT", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun RulesEditorDialog(
  initialRules: String,
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  var rules by rememberSaveable(initialRules) { mutableStateOf(initialRules) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = NeonElevated,
    titleContentColor = Color.White,
    textContentColor = TextSecondary,
    title = {
      Text("Tournament Rules & Regulations", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    },
    text = {
      OutlinedTextField(
        value = rules,
        onValueChange = { rules = it },
        label = { Text("Rules") },
        singleLine = false,
        colors = neonInputFieldColors(),
        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
      )
    },
    confirmButton = {
      Button(
        onClick = { onSave(rules) },
        colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
        border = BorderStroke(1.dp, ElectricCyanNeon),
      ) {
        Text("Save Rules")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = TextSecondary)
      }
    },
  )
}
