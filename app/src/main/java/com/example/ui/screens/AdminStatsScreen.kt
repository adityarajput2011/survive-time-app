package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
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
import com.example.data.model.BannedPhone
import com.example.data.model.Profile
import com.example.data.model.Tournament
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
import java.text.NumberFormat
import java.util.Locale

private val ADMIN_OBSIDIAN_BG = Color(0xFF04070C)

private val ADMIN_MATCH_FILTER_CHIPS = listOf(
  null to "All",
  "Survival" to "SURVIVAL",
  "Per Kill" to "PER KILL",
  "Lone Wolf" to "LONE WOLF",
  "Lone Wolf Head" to "LONE WOLF HEAD",
  "Clash Squad" to "CLASH SQUAD",
  "Clash Squad Head" to "CLASH SQUAD HEAD",
  "Free Match" to "FREE MATCH",
)

private val ADMIN_MODE_OPTIONS = listOf(
  "Survival",
  "Per Kill",
  "Lone Wolf 1V1",
  "Lone Wolf 2V2",
  "Lone Wolf Head 1V1",
  "Lone Wolf Head 2V2",
  "Clash Squad 1V1",
  "Clash Squad 2V2",
  "Clash Squad Head 1V1",
  "Clash Squad Head 2V2",
  "Free Match",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminStatsScreen(
  state: AdminStatsUiState,
  onSetVerifyMode: (AdminVerifyMode) -> Unit,
  onVerifyUnlock: (String) -> Unit,
  onLockAdmin: () -> Unit,
  onSelectTab: (AdminConsoleTab) -> Unit,
  onSelectModeFilter: (String?) -> Unit,
  onRefresh: () -> Unit,
  onCreateTournament: (title: String, mode: String, entryFee: Double, prizePool: Double, maxSlots: Int, startsAt: String?) -> Unit,
  onUpdateTournament: (id: String, title: String, mode: String, entryFee: Double, prizePool: Double, maxSlots: Int, startsAt: String?) -> Unit,
  onUpdateRoom: (id: String, roomId: String, roomPassword: String) -> Unit,
  onUpdateStatus: (id: String, status: String) -> Unit,
  onDeleteTournament: (id: String) -> Unit,
  onOpenTournamentPlayers: (Tournament) -> Unit,
  onCloseTournamentPlayers: () -> Unit,
  onModerateWalletRequest: (id: String, newStatus: String) -> Unit,
  onBanPhone: (phone: String, reason: String?) -> Unit,
  onUnbanPhone: (id: String) -> Unit,
  onSaveRules: (String) -> Unit,
  onSaveNotice: (String) -> Unit,
  onAddSubAdmin: (String) -> Unit,
  onRemoveSubAdmin: (String) -> Unit,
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
                text = "UNLOCKED • LIVE SUPABASE CONTROL",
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
            value = state.totalMatchesCount.toString(),
            label = "Matches",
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
              .padding(horizontal = 14.dp, vertical = 4.dp),
          ) {
            Text(
              text = state.errorMessage.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = AmberWarm,
              modifier = Modifier.padding(10.dp),
            )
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
                    else -> "upcoming"
                  }
                  onUpdateStatus(t.id, nextStatus)
                },
                onViewPlayers = onOpenTournamentPlayers,
                onEditTournament = { editingTournament = it },
                onDeleteTournament = { deletingTournament = it },
              )
            }
            AdminConsoleTab.DEPOSIT -> {
              AdminWalletModerationTab(
                title = "PENDING & RECENT UPI DEPOSITS",
                emptyText = "No UPI deposit requests found.",
                requests = state.walletRequests.filter { it.type.equals("deposit", ignoreCase = true) },
                isDeposit = true,
                isMutating = state.isMutating,
                onApprove = { onModerateWalletRequest(it.id, "approved") },
                onReject = { onModerateWalletRequest(it.id, "rejected") },
              )
            }
            AdminConsoleTab.WITHDRAW -> {
              AdminWalletModerationTab(
                title = "WITHDRAWAL REQUESTS",
                emptyText = "No withdrawal requests found.",
                requests = state.walletRequests.filter { it.type.equals("withdrawal", ignoreCase = true) },
                isDeposit = false,
                isMutating = state.isMutating,
                onApprove = { onModerateWalletRequest(it.id, "approved") },
                onReject = { onModerateWalletRequest(it.id, "rejected") },
              )
            }
            AdminConsoleTab.PLAYERS -> {
              AdminPlayersTabContent(
                exactCount = state.registeredPlayerCount,
                players = state.players,
              )
            }
            AdminConsoleTab.SECURITY -> {
              AdminSecurityTabContent(
                bannedPhones = state.bannedPhones,
                bannedTableAvailable = state.bannedTableAvailable,
                isMutating = state.isMutating,
                onBanPhone = onBanPhone,
                onUnbanPhone = onUnbanPhone,
                onLockAdmin = onLockAdmin,
              )
            }
            AdminConsoleTab.ANNOUNCEMENTS -> {
              AdminAnnouncementsTabContent(
                currentNotice = state.noticeBannerText,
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
              AdminBannersTabContent()
            }
          }
        }
      }
    }
  }

  // Create Tournament Dialog
  if (showCreateDialog) {
    TournamentFormDialog(
      titleText = "Create Free Fire Tournament",
      initial = null,
      isMutating = state.isMutating,
      onDismiss = { showCreateDialog = false },
      onSubmit = { title, mode, entry, pool, slots, startsAt ->
        showCreateDialog = false
        onCreateTournament(title, mode, entry, pool, slots, startsAt)
      },
    )
  }

  // Edit Tournament Dialog
  editingTournament?.let { target ->
    TournamentFormDialog(
      titleText = "Edit Match Details",
      initial = target,
      isMutating = state.isMutating,
      onDismiss = { editingTournament = null },
      onSubmit = { title, mode, entry, pool, slots, startsAt ->
        editingTournament = null
        onUpdateTournament(target.id, title, mode, entry, pool, slots, startsAt)
      },
    )
  }

  // Room ID & Password Dialog
  roomEditingTournament?.let { target ->
    RoomCredentialsDialog(
      tournament = target,
      onDismiss = { roomEditingTournament = null },
      onSave = { roomId, roomPass ->
        roomEditingTournament = null
        onUpdateRoom(target.id, roomId, roomPass)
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
    AlertDialog(
      onDismissRequest = { deletingTournament = null },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text("Delete Tournament?", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
      },
      text = {
        Text("Are you sure you want to delete \"${target.title}\"? This removes it from Supabase.")
      },
      confirmButton = {
        Button(
          onClick = {
            deletingTournament = null
            onDeleteTournament(target.id)
          },
          colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
          border = BorderStroke(1.dp, DangerBorder),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingTournament = null }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }

  // Joined Players Dialog
  state.viewingPlayersTournament?.let { target ->
    AlertDialog(
      onDismissRequest = onCloseTournamentPlayers,
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Players • ${target.title}",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      text = {
        if (state.isLoadingEntries) {
          Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = ElectricCyanNeon, modifier = Modifier.size(28.dp))
          }
        } else if (state.viewingTournamentEntries.isEmpty()) {
          Text("No players have joined this lobby yet.", style = MaterialTheme.typography.bodyMedium)
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.viewingTournamentEntries.take(15).forEach { entry ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = PureBlack,
                border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Slot #${entry.slot_number ?: "-"} • ${entry.user_id.take(10)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                  )
                  Text(
                    text = "Kills: ${entry.kills ?: 0} • ${formatCurrency(entry.payout ?: 0.0)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyanBright,
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = onCloseTournamentPlayers,
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyanNeon),
        ) {
          Text("Close")
        }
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
    if (selected == null) {
      state.tournaments
    } else {
      state.tournaments.filter {
        normalizeModeLabel(it.mode).equals(selected, ignoreCase = true)
      }
    }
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
  onOpenRoomEditor: () -> Unit,
  onToggleStatus: () -> Unit,
  onViewPlayers: () -> Unit,
  onEditTournament: () -> Unit,
  onEditRules: () -> Unit,
  onDeleteTournament: () -> Unit,
) {
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val thumbRes = modeSpec?.bannerResId ?: R.drawable.img_all_matches_banner
  val isLive = tournament.status.equals("live", ignoreCase = true)
  val isUpcoming = tournament.status.equals("upcoming", ignoreCase = true)
  val statusColor = when {
    isLive -> EmeraldVerified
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
        AsyncImage(
          model = thumbRes,
          contentDescription = tournament.mode,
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

      // Action Row 1: Room ID & Notify | Go Live / Complete
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AdminActionChipButton(
          label = "Room ID & Notify",
          icon = Icons.Filled.NotificationsActive,
          tint = TextPrimary,
          borderColor = ElectricCyanNeon.copy(alpha = 0.48f),
          onClick = onOpenRoomEditor,
          modifier = Modifier.weight(1f),
        )
        val statusBtnLabel = when {
          isUpcoming -> "Go Live"
          isLive -> "Complete"
          else -> "Reopen"
        }
        AdminActionChipButton(
          label = statusBtnLabel,
          icon = Icons.Filled.PlayArrow,
          tint = EmeraldVerified,
          borderColor = EmeraldVerified.copy(alpha = 0.6f),
          onClick = onToggleStatus,
          modifier = Modifier.weight(1f),
        )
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
              text = if (isDeposit) "UTR: ${req.utr_reference ?: "-"}" else "UPI: ${req.upi_id ?: "-"}",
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

@Composable
private fun AdminBannersTabContent() {
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(
        text = "ACTIVE ARENA BANNERS",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = ElectricCyanNeon,
      )
    }
    item {
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AsyncImage(
            model = R.drawable.img_all_matches_banner,
            contentDescription = "All Matches Home Banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 96.dp, height = 56.dp).clip(RoundedCornerShape(10.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text("HOME • ALL MATCHES", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text("Primary hero banner with dark bottom scrim", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
          }
        }
      }
    }
    items(ArenaModeCatalog.allModes, key = { it.key }) { mode ->
      NeonGlowCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          AsyncImage(
            model = mode.bannerResId,
            contentDescription = mode.gridLabel,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 88.dp, height = 52.dp).clip(RoundedCornerShape(10.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(mode.gridLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(mode.badgeLabel, style = MaterialTheme.typography.bodySmall, color = ElectricCyanBright)
          }
        }
      }
    }
  }
}

@Composable
private fun TournamentFormDialog(
  titleText: String,
  initial: Tournament?,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onSubmit: (title: String, mode: String, entryFee: Double, prizePool: Double, maxSlots: Int, startsAt: String?) -> Unit,
) {
  var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
  var mode by rememberSaveable { mutableStateOf(initial?.mode ?: "Lone Wolf 1V1") }
  var entryFee by rememberSaveable { mutableStateOf(initial?.entry_fee?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "10") }
  var prizePool by rememberSaveable { mutableStateOf(initial?.prize_pool?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "18") }
  var maxSlots by rememberSaveable { mutableStateOf(initial?.max_slots?.toString() ?: "2") }
  var startsAt by rememberSaveable { mutableStateOf(initial?.starts_at.orEmpty()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = NeonElevated,
    titleContentColor = Color.White,
    textContentColor = TextSecondary,
    title = {
      Text(titleText, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Match Title") },
          singleLine = true,
          colors = neonInputFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ADMIN_MODE_OPTIONS.forEach { option ->
            val selected = mode.equals(option, ignoreCase = true)
            Surface(
              onClick = { mode = option },
              shape = RoundedCornerShape(8.dp),
              color = if (selected) DeepNeonBlueFill else PureBlack,
              border = BorderStroke(1.dp, if (selected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.4f)),
            ) {
              Text(
                text = option,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ElectricCyanNeon else TextSecondary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                maxLines = 1,
              )
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = entryFee,
            onValueChange = { entryFee = it },
            label = { Text("Entry (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            colors = neonInputFieldColors(),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = prizePool,
            onValueChange = { prizePool = it },
            label = { Text("Pool (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            colors = neonInputFieldColors(),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = maxSlots,
            onValueChange = { maxSlots = it.filter(Char::isDigit) },
            label = { Text("Slots") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = neonInputFieldColors(),
            modifier = Modifier.weight(0.8f),
          )
        }
        OutlinedTextField(
          value = startsAt,
          onValueChange = { startsAt = it },
          label = { Text("Start Time (ISO UTC optional)") },
          singleLine = true,
          colors = neonInputFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSubmit(
            title.ifBlank { mode },
            mode,
            entryFee.toDoubleOrNull() ?: 0.0,
            prizePool.toDoubleOrNull() ?: 0.0,
            maxSlots.toIntOrNull()?.coerceAtLeast(2) ?: 2,
            startsAt.ifBlank { null },
          )
        },
        enabled = !isMutating,
        colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
        border = BorderStroke(1.dp, ElectricCyanNeon),
      ) {
        Text(if (initial == null) "Create" else "Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = TextSecondary)
      }
    },
  )
}

@Composable
private fun RoomCredentialsDialog(
  tournament: Tournament,
  onDismiss: () -> Unit,
  onSave: (String, String) -> Unit,
) {
  var roomId by rememberSaveable { mutableStateOf(tournament.room_id.orEmpty()) }
  var roomPass by rememberSaveable { mutableStateOf(tournament.room_password.orEmpty()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = NeonElevated,
    titleContentColor = Color.White,
    textContentColor = TextSecondary,
    title = {
      Text("Room ID & Password", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tournament.title, style = MaterialTheme.typography.bodySmall, color = ElectricCyanBright)
        OutlinedTextField(
          value = roomId,
          onValueChange = { roomId = it },
          label = { Text("Custom Room ID") },
          singleLine = true,
          colors = neonInputFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = roomPass,
          onValueChange = { roomPass = it },
          label = { Text("Room Password") },
          singleLine = true,
          colors = neonInputFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(roomId, roomPass) },
        colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
        border = BorderStroke(1.dp, ElectricCyanNeon),
      ) {
        Text("Publish Room")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = TextSecondary)
      }
    },
  )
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
