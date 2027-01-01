package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppConfig
import com.example.data.model.BannedPhone
import com.example.data.model.DEFAULT_FALLBACK_UPI
import com.example.data.model.FirestoreTelemetrySnapshot
import com.example.data.model.Profile
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.repository.ADMIN_PHONE
import com.example.data.repository.normalizePhone10
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonInputFieldColors
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.WalletModerationFilter
import com.example.ui.viewmodel.computeWalletBalanceBreakdown
import java.text.NumberFormat
import java.util.Locale

private val WALLET_PRESET_AMOUNTS = listOf(10, 50, 100, 250, 500)

@Composable
fun AdminWalletModerationTabV2(
  isDeposit: Boolean,
  liveUpiDisplay: String,
  requests: List<WalletRequest>,
  profilesById: Map<String, Profile>,
  selectedFilter: WalletModerationFilter,
  approvedTotal: Double,
  approvedCount: Int,
  isMutating: Boolean,
  onSelectFilter: (WalletModerationFilter) -> Unit,
  onModerate: (requestId: String, newStatus: String, adminNote: String?) -> Unit,
  onCopiedFeedback: (String) -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  var moderatingTarget by remember { mutableStateOf<Pair<WalletRequest, String>?>(null) }

  val filtered = remember(requests, selectedFilter) {
    when (selectedFilter) {
      WalletModerationFilter.ALL -> requests
      WalletModerationFilter.PENDING -> requests.filter { it.status.equals("pending", ignoreCase = true) }
      WalletModerationFilter.APPROVED -> requests.filter { it.status.equals("approved", ignoreCase = true) }
      WalletModerationFilter.REJECTED -> requests.filter { it.status.equals("rejected", ignoreCase = true) }
    }
  }

  val headerText = if (isDeposit) {
    "UPI DEPOSIT REQUESTS ($liveUpiDisplay)"
  } else {
    "PLAYER WITHDRAWALS (UPI & REDEEM CODE)"
  }
  val summaryTitle = if (isDeposit) "TOTAL APPROVED DEPOSITS" else "TOTAL APPROVED WITHDRAWALS"

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag(if (isDeposit) "admin_deposits_tab" else "admin_withdrawals_tab"),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(
        text = headerText,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp),
        color = ElectricCyanNeon,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Green summary banner matching reference screenshots
    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF061B14),
        border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag(if (isDeposit) "admin_approved_deposits_banner" else "admin_approved_withdrawals_banner"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = summaryTitle,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
              color = EmeraldVerified.copy(alpha = 0.9f),
            )
            Text(
              text = formatCurrency(approvedTotal),
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = EmeraldContainer,
            border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
          ) {
            Text(
              text = "$approvedCount Approved",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = EmeraldVerified,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
      }
    }

    // Status filter chips: ALL | PENDING | APPROVED | REJECTED
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WalletModerationFilter.entries.forEach { filter ->
          val selected = selectedFilter == filter
          Surface(
            onClick = { onSelectFilter(filter) },
            shape = RoundedCornerShape(10.dp),
            color = if (selected) DeepNeonBlueFill else NeonCard,
            border = BorderStroke(
              width = 1.dp,
              color = if (selected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.4f),
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("admin_${if (isDeposit) "deposit" else "withdraw"}_filter_${filter.name.lowercase()}"),
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = filter.label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) ElectricCyanNeon else TextSecondary,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "No ${if (isDeposit) "deposit" else "withdrawal"} requests in ${selectedFilter.label}.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(20.dp),
          )
        }
      }
    } else {
      items(filtered, key = { it.id }) { req ->
        val player = profilesById[req.user_id]
        val statusUpper = req.status.uppercase()
        val isPending = req.status.equals("pending", ignoreCase = true)
        val isApproved = req.status.equals("approved", ignoreCase = true)
        val statusColor = when {
          isApproved -> EmeraldVerified
          isPending -> AmberAccent
          else -> DangerText
        }
        val statusBg = when {
          isApproved -> EmeraldContainer
          isPending -> AmberContainer
          else -> DangerBg
        }
        val isRedeem = !isDeposit && (req.upi_id?.contains("@") == true && req.utr_reference?.contains("redeem", ignoreCase = true) == true)
        val destinationValue = if (isDeposit) {
          req.utr_reference?.takeLast(4)?.ifBlank { "-" } ?: "-"
        } else {
          req.upi_id?.ifBlank { req.utr_reference } ?: "-"
        }

        NeonGlowCard(
          cornerRadius = 16.dp,
          borderColor = ElectricCyanNeon.copy(alpha = 0.45f),
          outerGlowColor = NeonCardOuterGlow,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_wallet_req_${req.id}"),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            // Header: IGN (+ method badge on withdrawals) | status badge
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text = player?.in_game_name?.takeIf { it.isNotBlank() }?.uppercase() ?: "PLAYER ${req.user_id.take(6).uppercase()}",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (!isDeposit) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isRedeem) AmberContainer else DeepNeonBlueFill,
                    border = BorderStroke(1.dp, if (isRedeem) AmberAccent.copy(alpha = 0.65f) else ElectricCyanNeon.copy(alpha = 0.6f)),
                  ) {
                    Text(
                      text = if (isRedeem) "REDEEM" else "UPI",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                      color = if (isRedeem) GoldPodium else ElectricCyanBright,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusBg,
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
              ) {
                Text(
                  text = statusUpper,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = statusColor,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
              }
            }

            // Player metadata lines
            val uidText = player?.free_fire_uid?.takeIf { it.isNotBlank() } ?: "-"
            val phoneText = player?.phone?.takeIf { it.isNotBlank() }?.let { "+91${normalizePhone10(it)}" } ?: "-"
            Text(
              text = if (isDeposit) "FF UID: $uidText • $phoneText" else "FF UID: $uidText • Phone: $phoneText",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
            if (!player?.email.isNullOrBlank()) {
              Text(
                text = player?.email.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyanBright.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (!req.created_at.isNullOrBlank()) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = null, tint = TextMuted, modifier = Modifier.size(12.dp))
                Text(
                  text = "Submitted: ${formatIsoTimestamp(req.created_at)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
              }
            }

            // Inner Amount + UTR / Destination Box with copy icon
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = PureBlack,
              border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = if (isDeposit) "AMOUNT PAID" else "AMOUNT",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextMuted,
                  )
                  Text(
                    text = formatCurrency(req.amount),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (isDeposit) EmeraldVerified else GoldPodium,
                  )
                }
                Column(
                  modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = when {
                      isDeposit -> "TXN LAST 4 DIGITS"
                      isRedeem -> "REDEEM EMAIL"
                      else -> "UPI ID"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextMuted,
                  )
                  Text(
                    text = destinationValue,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontWeight = FontWeight.Bold,
                      fontFamily = if (isDeposit) FontFamily.Monospace else FontFamily.Default,
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = {
                    clipboard.setText(AnnotatedString(destinationValue))
                    onCopiedFeedback("Copied $destinationValue")
                  },
                  modifier = Modifier.testTag("admin_copy_req_${req.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy reference",
                    tint = ElectricCyanNeon,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            // Received on UPI strip (Deposits)
            if (isDeposit) {
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFF061321),
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Filled.QrCode2, contentDescription = null, tint = ElectricCyanNeon, modifier = Modifier.size(15.dp))
                  Column {
                    Text(
                      text = "RECEIVED ON UPI",
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
                      color = TextMuted,
                    )
                    Text(
                      text = liveUpiDisplay,
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = ElectricCyanBright,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }

            if (!req.admin_note.isNullOrBlank()) {
              Text(
                text = "Admin Note: ${req.admin_note}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }

            if (isPending) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { moderatingTarget = req to "approved" },
                  enabled = !isMutating,
                  colors = ButtonDefaults.buttonColors(containerColor = EmeraldContainer, contentColor = EmeraldVerified),
                  border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.7f)),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("admin_approve_req_${req.id}"),
                ) {
                  Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Approve", fontWeight = FontWeight.Bold)
                }
                Button(
                  onClick = { moderatingTarget = req to "rejected" },
                  enabled = !isMutating,
                  colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
                  border = BorderStroke(1.dp, DangerBorder),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("admin_reject_req_${req.id}"),
                ) {
                  Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Reject", fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }
    }
  }

  moderatingTarget?.let { (target, newStatus) ->
    var noteDraft by rememberSaveable(target.id, newStatus) {
      mutableStateOf(
        if (newStatus == "rejected") "Transaction ID could not be verified" else ""
      )
    }
    AlertDialog(
      onDismissRequest = { moderatingTarget = null },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "${newStatus.replaceFirstChar { it.uppercase() }} ${formatCurrency(target.amount)}?",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val isEscrowWithdraw = target.type.equals("withdrawal", ignoreCase = true) && target.escrow_deducted == true
          Text(
            text = when {
              newStatus == "approved" && isEscrowWithdraw ->
                "Marks this withdrawal as PAID. No second deduction is made — ${formatCurrency(target.amount)} was already held from Winnings when requested."
              newStatus == "rejected" && isEscrowWithdraw ->
                "Marks this withdrawal as REJECTED and atomically refunds ${formatCurrency(target.amount)} back into the player's Winnings balance."
              newStatus == "approved" ->
                "Approving updates the player's Supabase wallet balance atomically and writes a ledger entry."
              else ->
                "Add an optional reason visible to the player and audit log."
            },
            style = MaterialTheme.typography.bodySmall,
          )
          OutlinedTextField(
            value = noteDraft,
            onValueChange = { noteDraft = it },
            label = { Text("Admin Note (optional)") },
            singleLine = false,
            colors = neonInputFieldColors(),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            moderatingTarget = null
            onModerate(target.id, newStatus, noteDraft.ifBlank { null })
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (newStatus == "approved") EmeraldContainer else DangerBg,
            contentColor = if (newStatus == "approved") EmeraldVerified else DangerText,
          ),
          border = BorderStroke(
            1.dp,
            if (newStatus == "approved") EmeraldVerified else DangerBorder,
          ),
        ) {
          Text("Confirm ${newStatus.replaceFirstChar { it.uppercase() }}")
        }
      },
      dismissButton = {
        TextButton(onClick = { moderatingTarget = null }) {
          Text("Cancel", color = TextSecondary)
        }
      },
    )
  }
}

@Composable
fun AdminPlayersTabContentV2(
  exactCount: Long?,
  players: List<Profile>,
  walletRequests: List<WalletRequest> = emptyList(),
  walletTransactionsByUserId: Map<String, List<WalletLedgerEntry>> = emptyMap(),
  entriesByUserId: Map<String, List<TournamentEntry>> = emptyMap(),
  bannedPhones: List<BannedPhone>,
  isMutating: Boolean,
  onManageWallet: (Profile) -> Unit,
  onResetPassword: (Profile) -> Unit,
  onBanPhone: (phone: String, reason: String?) -> Unit,
  onUnbanPhone: (id: String) -> Unit,
  onRemoveFromLeaderboard: (Profile) -> Unit,
  onClearOldTransactions: () -> Unit,
) {
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showBanDialog by rememberSaveable { mutableStateOf(false) }
  var prefillBanPhone by rememberSaveable { mutableStateOf("") }
  var showClearTxConfirm by rememberSaveable { mutableStateOf(false) }
  var confirmRemovePlayer by remember { mutableStateOf<Profile?>(null) }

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
    modifier = Modifier
      .fillMaxSize()
      .testTag("admin_players_tab"),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Blue total accounts card
    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF071A32),
        border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "TOTAL ACCOUNTS / REGISTERED PLAYERS",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = ElectricCyanBright,
            )
            Text(
              text = exactCount?.let { NumberFormat.getIntegerInstance(Locale.US).format(it) } ?: "--",
              style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
              modifier = Modifier.testTag("admin_exact_player_count"),
            )
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = DeepNeonBlueFill,
            border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
          ) {
            Text(
              text = "SUPABASE EXACT",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = ElectricCyanNeon,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    // Red BAN BY PHONE NUMBER button
    item {
      Button(
        onClick = {
          prefillBanPhone = ""
          showBanDialog = true
        },
        enabled = !isMutating,
        colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
        border = BorderStroke(1.dp, DangerBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("admin_ban_by_phone_button"),
      ) {
        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("BAN BY PHONE NUMBER", fontWeight = FontWeight.ExtraBold)
      }
    }

    // Dark-amber CLEAR OLD TRANSACTIONS & START FRESH button
    item {
      Button(
        onClick = { showClearTxConfirm = true },
        enabled = !isMutating,
        colors = ButtonDefaults.buttonColors(containerColor = AmberContainer, contentColor = AmberAccent),
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("admin_clear_old_tx_button"),
      ) {
        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text("CLEAR OLD TRANSACTIONS & START FRESH", fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }

    // Dark-red ACTIVE BANNED PHONES (N) panel
    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1A080C),
        border = BorderStroke(1.dp, DangerBorder.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "ACTIVE BANNED PHONES (${bannedPhones.size})",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = DangerText,
          )
          if (bannedPhones.isEmpty()) {
            Text(
              text = "No banned phones currently active.",
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted,
            )
          } else {
            bannedPhones.forEach { entry ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "+91${normalizePhone10(entry.phone)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                  )
                  Text(
                    text = entry.reason ?: "Restricted",
                    style = MaterialTheme.typography.labelSmall,
                    color = DangerText.copy(alpha = 0.9f),
                  )
                }
                entry.id?.let { id ->
                  TextButton(onClick = { onUnbanPhone(id) }) {
                    Text("Unban", color = ElectricCyanNeon, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }

    // Search bar
    item {
      NeonOutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        label = { Text("Search players by IGN, FF UID, Phone, or Email") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyanNeon) },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_players_search_input"),
      )
    }

    // Player cards
    items(filtered, key = { it.id }) { player ->
      val phone10 = normalizePhone10(player.phone)
      val isPrimaryAdmin = phone10 == ADMIN_PHONE
      val isBanned = player.is_banned == true || bannedPhones.any { normalizePhone10(it.phone) == phone10 && phone10.isNotBlank() }
      val ign = player.in_game_name?.takeIf { it.isNotBlank() } ?: "Unnamed Survivor"
      val initial = ign.firstOrNull()?.uppercaseChar()?.toString() ?: "S"
      val breakdown = remember(
        player.id,
        player.wallet_balance,
        player.deposit_balance,
        player.winning_balance,
        walletRequests,
        walletTransactionsByUserId,
        entriesByUserId,
      ) {
        computeWalletBalanceBreakdown(
          totalBalance = player.wallet_balance,
          requests = walletRequests.filter { it.user_id == player.id },
          userEntries = entriesByUserId[player.id].orEmpty(),
          profileDepositBalance = player.deposit_balance,
          profileWinningBalance = player.winning_balance,
          ledgerEntries = walletTransactionsByUserId[player.id].orEmpty(),
        )
      }
      val winBal = breakdown.winningBalance
      val depBal = breakdown.depositBalance

      NeonGlowCard(
        cornerRadius = 14.dp,
        borderColor = when {
          isPrimaryAdmin -> AmberAccent.copy(alpha = 0.65f)
          isBanned -> DangerBorder
          else -> ElectricCyanNeon.copy(alpha = 0.45f)
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_player_card_${player.id}"),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = if (isPrimaryAdmin) AmberContainer else DeepNeonBlueFill,
              border = BorderStroke(1.dp, if (isPrimaryAdmin) AmberAccent else ElectricCyanNeon),
              modifier = Modifier.size(40.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = initial,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = if (isPrimaryAdmin) GoldPodium else ElectricCyanNeon,
                )
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = ign,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = when {
                    isPrimaryAdmin -> AmberContainer
                    isBanned -> DangerBg
                    else -> EmeraldContainer
                  },
                  border = BorderStroke(
                    1.dp,
                    when {
                      isPrimaryAdmin -> AmberAccent
                      isBanned -> DangerBorder
                      else -> EmeraldVerified
                    },
                  ),
                ) {
                  Text(
                    text = when {
                      isPrimaryAdmin -> "ADMIN EXEMPT"
                      isBanned -> "BANNED"
                      else -> "ACTIVE"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                    color = when {
                      isPrimaryAdmin -> GoldPodium
                      isBanned -> DangerText
                      else -> EmeraldVerified
                    },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              Text(
                text = "UID: ${player.free_fire_uid ?: "-"} • ${if (phone10.length == 10) "+91$phone10" else "-"}",
                style = MaterialTheme.typography.bodySmall,
                color = ElectricCyanBright,
              )
              if (!player.email.isNullOrBlank()) {
                Text(
                  text = player.email,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          // Balance summary strip: Total | Dep | Win
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = PureBlack,
            border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("Total: ${formatCurrency(player.wallet_balance)}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
              Text("Dep: ${formatCurrency(depBal)}", style = MaterialTheme.typography.labelSmall, color = ElectricCyanBright)
              Text("Win: ${formatCurrency(winBal)}", style = MaterialTheme.typography.labelSmall, color = GoldPodium)
            }
          }

          // 3 Action Buttons: Wallet | Reset Password | Admin (locked) or Ban Phone
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OutlinedButton(
              onClick = { onManageWallet(player) },
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.7f)),
              contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("admin_player_wallet_${player.id}"),
            ) {
              Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = ElectricCyanNeon, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Wallet", fontSize = 11.sp, color = ElectricCyanNeon, maxLines = 1)
            }
            OutlinedButton(
              onClick = { onResetPassword(player) },
              enabled = !isMutating && !player.email.isNullOrBlank(),
              border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
              contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
              modifier = Modifier
                .weight(1.2f)
                .heightIn(min = 48.dp)
                .testTag("admin_player_reset_pw_${player.id}"),
            ) {
              Icon(Icons.Filled.Key, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Reset PW", fontSize = 11.sp, color = AmberAccent, maxLines = 1)
            }
            if (isPrimaryAdmin) {
              OutlinedButton(
                onClick = {},
                enabled = false,
                border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp),
              ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = GoldPodium, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Admin", fontSize = 11.sp, color = GoldPodium, maxLines = 1)
              }
            } else {
              OutlinedButton(
                onClick = {
                  prefillBanPhone = phone10
                  showBanDialog = true
                },
                border = BorderStroke(1.dp, DangerBorder),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("admin_player_ban_${player.id}"),
              ) {
                Icon(Icons.Filled.Block, contentDescription = null, tint = DangerText, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Ban", fontSize = 11.sp, color = DangerText, maxLines = 1)
              }
            }
          }

          if (!isPrimaryAdmin) {
            Button(
              onClick = { confirmRemovePlayer = player },
              enabled = !isMutating,
              colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
              border = BorderStroke(1.dp, DangerBorder.copy(alpha = 0.8f)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("admin_remove_lb_${player.id}"),
            ) {
              Icon(Icons.Filled.PersonRemove, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Remove from Leaderboard", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }
  }

  if (showBanDialog) {
    var phoneDraft by rememberSaveable(prefillBanPhone) { mutableStateOf(prefillBanPhone) }
    var reasonDraft by rememberSaveable { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showBanDialog = false },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = { Text("Ban By Phone Number", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Primary Admin +91$ADMIN_PHONE is strictly exempt.", style = MaterialTheme.typography.labelSmall, color = GoldPodium)
          OutlinedTextField(
            value = phoneDraft,
            onValueChange = { phoneDraft = it.filter(Char::isDigit).take(12) },
            label = { Text("10-Digit Mobile Number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = neonInputFieldColors(),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = reasonDraft,
            onValueChange = { reasonDraft = it },
            label = { Text("Reason (optional)") },
            colors = neonInputFieldColors(),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showBanDialog = false
            onBanPhone(phoneDraft, reasonDraft)
          },
          enabled = phoneDraft.length >= 10,
          colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
          border = BorderStroke(1.dp, DangerBorder),
        ) {
          Text("Ban Phone")
        }
      },
      dismissButton = {
        TextButton(onClick = { showBanDialog = false }) { Text("Cancel", color = TextSecondary) }
      },
    )
  }

  if (showClearTxConfirm) {
    AlertDialog(
      onDismissRequest = { showClearTxConfirm = false },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = { Text("Clear Old Transactions?", fontWeight = FontWeight.Bold) },
      text = {
        Text("Removes finalized (APPROVED / REJECTED) wallet requests older than 30 days via Supabase RPC. Player balances remain intact.")
      },
      confirmButton = {
        Button(
          onClick = {
            showClearTxConfirm = false
            onClearOldTransactions()
          },
          colors = ButtonDefaults.buttonColors(containerColor = AmberContainer, contentColor = AmberAccent),
          border = BorderStroke(1.dp, AmberAccent),
        ) {
          Text("Clear Old Records")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearTxConfirm = false }) { Text("Cancel", color = TextSecondary) }
      },
    )
  }

  confirmRemovePlayer?.let { target ->
    AlertDialog(
      onDismissRequest = { confirmRemovePlayer = null },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = { Text("Remove from Leaderboard?", fontWeight = FontWeight.Bold) },
      text = { Text("Removes ${target.in_game_name ?: "this player"} from the public leaderboard standings.") },
      confirmButton = {
        Button(
          onClick = {
            confirmRemovePlayer = null
            onRemoveFromLeaderboard(target)
          },
          colors = ButtonDefaults.buttonColors(containerColor = DangerBg, contentColor = DangerText),
          border = BorderStroke(1.dp, DangerBorder),
        ) {
          Text("Remove")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmRemovePlayer = null }) { Text("Cancel", color = TextSecondary) }
      },
    )
  }
}

@Composable
fun ManagePlayerWalletSheet(
  player: Profile,
  walletRequests: List<WalletRequest> = emptyList(),
  walletLedgerEntries: List<WalletLedgerEntry> = emptyList(),
  playerEntries: List<TournamentEntry> = emptyList(),
  isSubmitting: Boolean,
  walletError: String? = null,
  onClearError: () -> Unit = {},
  onDismiss: () -> Unit,
  onSubmit: (isCredit: Boolean, amount: Double, countAsWinnings: Boolean, reason: String?) -> Unit,
) {
  var isCredit by rememberSaveable(player.id) { mutableStateOf(true) }
  var amountText by rememberSaveable(player.id) { mutableStateOf("50") }
  var noteText by rememberSaveable(player.id) { mutableStateOf("") }
  var countAsWinnings by rememberSaveable(player.id) { mutableStateOf(false) }
  var awaitingLargeConfirm by remember(player.id) { mutableStateOf(false) }
  var lastSubmitTapMs by remember(player.id) { mutableStateOf(0L) }

  val parsedAmount = amountText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
  val breakdown = remember(
    player.id,
    player.wallet_balance,
    player.deposit_balance,
    player.winning_balance,
    walletRequests,
    walletLedgerEntries,
    playerEntries,
  ) {
    computeWalletBalanceBreakdown(
      totalBalance = player.wallet_balance,
      requests = walletRequests,
      userEntries = playerEntries,
      profileDepositBalance = player.deposit_balance,
      profileWinningBalance = player.winning_balance,
      ledgerEntries = walletLedgerEntries,
    )
  }
  val currentTotal = breakdown.totalBalance
  val currentWin = breakdown.winningBalance
  val currentDep = breakdown.depositBalance

  val bucketLabel = if (countAsWinnings) "Winnings" else "Deposit"
  val selectedBucketCurrent = if (countAsWinnings) currentWin else currentDep
  val exceedsBucketOnDebit = !isCredit && parsedAmount > selectedBucketCurrent + 0.001

  val delta = if (isCredit) parsedAmount else -parsedAmount
  val newDep = if (countAsWinnings) currentDep else (currentDep + delta).coerceAtLeast(0.0)
  val newWin = if (countAsWinnings) (currentWin + delta).coerceAtLeast(0.0) else currentWin
  val newTotal = (newDep + newWin).coerceAtLeast(0.0)

  val displayAmountInt = if (parsedAmount % 1.0 == 0.0) parsedAmount.toInt().toString() else String.format(Locale.US, "%.2f", parsedAmount)
  val isLargeAmount = parsedAmount >= 500.0
  val canSubmit = !isSubmitting && parsedAmount > 0.0 && !exceedsBucketOnDebit

  val resetDraftGuards = {
    awaitingLargeConfirm = false
    if (!walletError.isNullOrBlank()) onClearError()
  }

  Dialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    NeonGlowCard(
      cornerRadius = 20.dp,
      containerColor = Color(0xFF07111F),
      borderColor = ElectricCyanNeon.copy(alpha = 0.7f),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .testTag("manage_player_wallet_sheet"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column {
          Text(
            text = "MANAGE PLAYER WALLET",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
          Text(
            text = "${player.in_game_name?.ifBlank { "Player" } ?: "Player"} • FF UID ${player.free_fire_uid ?: "-"}",
            style = MaterialTheme.typography.bodySmall,
            color = ElectricCyanBright,
          )
        }

        // + Credit (+) / - Deduct (-) Toggle
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            onClick = {
              isCredit = true
              resetDraftGuards()
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(10.dp),
            color = if (isCredit) EmeraldContainer else NeonInputFill,
            border = BorderStroke(1.dp, if (isCredit) EmeraldVerified else NeonCardBorder.copy(alpha = 0.35f)),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("wallet_sheet_credit_toggle"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "+ Credit (+)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isCredit) EmeraldVerified else TextSecondary,
              )
            }
          }
          Surface(
            onClick = {
              isCredit = false
              resetDraftGuards()
            },
            enabled = !isSubmitting,
            shape = RoundedCornerShape(10.dp),
            color = if (!isCredit) DangerBg else NeonInputFill,
            border = BorderStroke(1.dp, if (!isCredit) DangerBorder else NeonCardBorder.copy(alpha = 0.35f)),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("wallet_sheet_deduct_toggle"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "- Deduct (-)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if (!isCredit) DangerText else TextSecondary,
              )
            }
          }
        }

        // Preset amount chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          WALLET_PRESET_AMOUNTS.forEach { preset ->
            val active = parsedAmount == preset.toDouble()
            Surface(
              onClick = {
                amountText = preset.toString()
                resetDraftGuards()
              },
              enabled = !isSubmitting,
              shape = RoundedCornerShape(10.dp),
              color = if (active) DeepNeonBlueFill else PureBlack,
              border = BorderStroke(1.dp, if (active) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.4f)),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(
                  text = "₹$preset",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = if (active) ElectricCyanNeon else TextPrimary,
                )
              }
            }
          }
        }

        NeonOutlinedTextField(
          value = amountText,
          onValueChange = { raw ->
            val filtered = raw.filter { ch -> ch.isDigit() || ch == '.' }
            if (filtered.count { it == '.' } <= 1) {
              amountText = filtered
              resetDraftGuards()
            }
          },
          enabled = !isSubmitting,
          label = { Text("Amount (₹)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_sheet_amount_input"),
        )

        NeonOutlinedTextField(
          value = noteText,
          onValueChange = {
            noteText = it
            if (!walletError.isNullOrBlank()) onClearError()
          },
          enabled = !isSubmitting,
          label = { Text("Transaction Note / Reason") },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_sheet_note_input"),
        )

        // Amber switch: Count as Winnings
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = AmberContainer.copy(alpha = 0.7f),
          border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.55f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "Count as Winnings",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = GoldPodium,
              )
              Text(
                text = when {
                  isCredit && countAsWinnings -> "Routes 100% to Winnings & logs Admin Winnings Credit"
                  isCredit -> "Routes 100% to Deposit & logs Admin Deposit Credit"
                  countAsWinnings -> "Deducts 100% from Winnings & logs Admin Debit"
                  else -> "Deducts 100% from Deposit & logs Admin Debit"
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
            Switch(
              checked = countAsWinnings,
              onCheckedChange = {
                countAsWinnings = it
                resetDraftGuards()
              },
              enabled = !isSubmitting,
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = AmberAccent,
              ),
              modifier = Modifier.testTag("wallet_sheet_winnings_switch"),
            )
          }
        }

        // Current vs New Balance Preview box
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = PureBlack,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Current Balance", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
              Text(formatCurrency(currentTotal), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            }
            Text(
              text = "Current Dep: ${formatCurrency(currentDep)} • Win: ${formatCurrency(currentWin)}",
              style = MaterialTheme.typography.labelSmall,
              color = TextMuted,
            )
            HorizontalDivider(color = NeonCardBorder.copy(alpha = 0.25f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("New Balance Preview", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = ElectricCyanBright)
              Text(
                text = formatCurrency(newTotal),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isCredit) EmeraldVerified else DangerText,
                modifier = Modifier.testTag("wallet_sheet_preview_total"),
              )
            }
            Text(
              text = "Dep: ${formatCurrency(newDep)} • Win: ${formatCurrency(newWin)}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = if (countAsWinnings) GoldPodium else ElectricCyanBright,
              modifier = Modifier.testTag("wallet_sheet_preview_buckets"),
            )
            if (parsedAmount > 0.0) {
              Text(
                text = "${if (isCredit) "+" else "-"}${formatCurrency(parsedAmount)} → $bucketLabel balance only",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
              )
            }
          }
        }

        if (exceedsBucketOnDebit) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = DangerBg,
            border = BorderStroke(1.dp, DangerBorder),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("wallet_sheet_debit_warning"),
          ) {
            Text(
              text = "Insufficient $bucketLabel balance (available: ${formatCurrency(selectedBucketCurrent)}).",
              style = MaterialTheme.typography.bodySmall,
              color = DangerText,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (awaitingLargeConfirm && isLargeAmount && canSubmit) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = AmberContainer,
            border = BorderStroke(1.dp, AmberAccent),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("wallet_sheet_large_confirm_banner"),
          ) {
            Text(
              text = "Large ${if (isCredit) "credit" else "debit"} of ₹$displayAmountInt to $bucketLabel. Tap Confirm below to proceed.",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = GoldPodium,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        if (!walletError.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = DangerBg,
            border = BorderStroke(1.dp, DangerBorder),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("wallet_sheet_error_banner"),
          ) {
            Text(
              text = walletError,
              style = MaterialTheme.typography.bodySmall,
              color = DangerText,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        Button(
          onClick = {
            val nowMs = System.currentTimeMillis()
            if (isSubmitting || nowMs - lastSubmitTapMs < 600L) return@Button
            if (isLargeAmount && !awaitingLargeConfirm) {
              awaitingLargeConfirm = true
              lastSubmitTapMs = nowMs
              return@Button
            }
            lastSubmitTapMs = nowMs
            awaitingLargeConfirm = false
            onSubmit(isCredit, parsedAmount, countAsWinnings, noteText.trim().ifBlank { null })
          },
          enabled = canSubmit,
          colors = ButtonDefaults.buttonColors(
            containerColor = when {
              awaitingLargeConfirm && isLargeAmount -> AmberContainer
              isCredit -> EmeraldContainer
              else -> DangerBg
            },
            contentColor = when {
              awaitingLargeConfirm && isLargeAmount -> GoldPodium
              isCredit -> EmeraldVerified
              else -> DangerText
            },
          ),
          border = BorderStroke(
            1.dp,
            when {
              awaitingLargeConfirm && isLargeAmount -> AmberAccent
              isCredit -> EmeraldVerified
              else -> DangerBorder
            },
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("wallet_sheet_submit_button"),
        ) {
          if (isSubmitting) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
              Text(
                text = if (isCredit) "CREDITING..." else "DEDUCTING...",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              )
            }
          } else {
            val prefix = when {
              awaitingLargeConfirm && isLargeAmount && isCredit -> "CONFIRM CREDIT"
              awaitingLargeConfirm && isLargeAmount -> "CONFIRM DEDUCT"
              isCredit -> "CREDIT"
              else -> "DEDUCT"
            }
            Text(
              text = "$prefix ₹$displayAmountInt",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            )
          }
        }

        TextButton(
          onClick = onDismiss,
          enabled = !isSubmitting,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text("Cancel", color = TextSecondary, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}

@Composable
fun AdminAnnouncementsTabContentV2(
  currentNotice: String,
  isMutating: Boolean,
  onSaveNotice: (notice: String, title: String?) -> Unit,
) {
  var titleDraft by rememberSaveable { mutableStateOf("Notice") }
  var draftNotice by rememberSaveable(currentNotice) { mutableStateOf(currentNotice) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("admin_announcements_tab"),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      NeonGlowCard(
        cornerRadius = 16.dp,
        borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Campaign, contentDescription = null, tint = ElectricCyanNeon, modifier = Modifier.size(18.dp))
            Text(
              text = "HOME PLAYER POLL MANAGER",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = ElectricCyanNeon,
            )
          }
          Text(
            text = "Player votes are synced on Home. Active polls highlight your most requested Free Fire modes.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }
      }
    }

    item {
      NeonGlowCard(
        cornerRadius = 16.dp,
        borderColor = AmberAccent.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "PUBLISH NOTICE OR PUSH ALERT",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = GoldPodium,
          )
          NeonOutlinedTextField(
            value = titleDraft,
            onValueChange = { titleDraft = it },
            label = { Text("Notice Title") },
            modifier = Modifier.fillMaxWidth(),
          )
          NeonOutlinedTextField(
            value = draftNotice,
            onValueChange = { draftNotice = it },
            label = { Text("Announcement Message (Supabase `notices` + Home ticker)") },
            singleLine = false,
            modifier = Modifier.fillMaxWidth(),
          )
          NeonPrimaryCtaButton(
            onClick = { onSaveNotice(draftNotice, titleDraft) },
            enabled = !isMutating && draftNotice.isNotBlank(),
            isLoading = isMutating,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_publish_notice_button"),
          ) {
            Text("PUBLISH NOTICE", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
          }
        }
      }
    }
  }
}

@Composable
fun AdminSecurityTabContentV2(
  appConfig: AppConfig,
  telemetry: FirestoreTelemetrySnapshot,
  isOffPeakIstNow: Boolean,
  bannedPhones: List<BannedPhone>,
  bannedTableAvailable: Boolean,
  isMutating: Boolean,
  onRefreshTelemetry: () -> Unit,
  onToggleOffPeakOverride: (Boolean) -> Unit,
  onCleanConfigLogsNote: () -> Unit,
  onBanPhone: (String, String?) -> Unit,
  onUnbanPhone: (String) -> Unit,
  onLockAdmin: () -> Unit,
) {
  var phoneToBan by rememberSaveable { mutableStateOf("") }
  var reasonInput by rememberSaveable { mutableStateOf("") }
  val liveUpi = appConfig.liveWalletUpiDisplay.ifBlank { DEFAULT_FALLBACK_UPI }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("admin_security_tab"),
    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // 1. SPARK QUOTA & RETENTION TOOLS
    item {
      NeonGlowCard(
        cornerRadius = 16.dp,
        borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "SPARK QUOTA & RETENTION TOOLS",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = ElectricCyanNeon,
              )
              Text(
                text = if (isOffPeakIstNow) "Off-peak window active (IST >= 13:30)" else "Peak window (IST < 13:30)",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOffPeakIstNow) EmeraldVerified else AmberAccent,
              )
            }
            IconButton(
              onClick = onRefreshTelemetry,
              modifier = Modifier.testTag("admin_telemetry_refresh_button"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = "Refresh Firestore config", tint = ElectricCyanNeon)
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = PureBlack,
            border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = "SESSION READ & WRITE TELEMETRY",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.5.sp),
                color = TextMuted,
              )
              Text(
                text = "Reads: ${telemetry.reads} (${telemetry.readCalls} calls) • Writes: ${telemetry.writes} • Cache Hits: ${telemetry.cacheHits}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
              if (telemetry.lastUpdatedLabel.isNotBlank()) {
                Text("Last sync: ${telemetry.lastUpdatedLabel}", style = MaterialTheme.typography.labelSmall, color = ElectricCyanBright)
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Override 13:30 IST off-peak cleanup guard",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Switch(
              checked = telemetry.offPeakOverrideEnabled,
              onCheckedChange = onToggleOffPeakOverride,
              colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = ElectricCyanNeon),
              modifier = Modifier.testTag("admin_offpeak_override_switch"),
            )
          }

          OutlinedButton(
            onClick = onCleanConfigLogsNote,
            enabled = isOffPeakIstNow || telemetry.offPeakOverrideEnabled,
            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_clean_logs_button"),
          ) {
            Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("CLEAN 15-DAY CONFIG LOGS (BATCH 80)", color = AmberAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }

          Text(
            text = "Scoped strictly to Firestore telemetry/config logs to stay safely within Spark 20k/day write quota. Core user data & balances remain in Supabase.",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
          )
        }
      }
    }

    // 2. MULTI-QR ROTATION live view
    item {
      NeonGlowCard(
        cornerRadius = 16.dp,
        borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "MULTI-QR ROTATION",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = ElectricCyanNeon,
          )
          Text(
            text = "Save 2–3 UPI QRs in Firestore `app_config/security`. Only the slot set to YES is shown to players in My Wallet.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )

          // LIVE IN MY WALLET pill
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF061B14),
            border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("LIVE IN MY WALLET", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = EmeraldVerified)
                Text(
                  text = if (appConfig.isUsingFallbackUpi) "Default UPI • $liveUpi" else "${appConfig.activeQrSlots.first().label} • $liveUpi",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (appConfig.isUsingFallbackUpi) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = AmberContainer,
                  border = BorderStroke(1.dp, AmberAccent),
                ) {
                  Text(
                    text = "FALLBACK",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                    color = GoldPodium,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
          }

          if (appConfig.qrSlots.isNotEmpty()) {
            appConfig.qrSlots.forEach { slot ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(slot.label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                  Text(slot.upiId, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = if (slot.isActive) EmeraldContainer else NeonInputFill,
                  border = BorderStroke(1.dp, if (slot.isActive) EmeraldVerified else NeonCardBorder.copy(alpha = 0.4f)),
                ) {
                  Text(
                    text = if (slot.isActive) "YES" else "NO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (slot.isActive) EmeraldVerified else TextMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
            }
          }
        }
      }
    }

    // 3. LIVE WALLET LIMITS & SUPPORT LINKS preview
    item {
      NeonGlowCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "LIVE WALLET LIMITS (app_config/wallet_limits)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanNeon,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Deposit: ₹${appConfig.minDeposit} – ₹${appConfig.maxDeposit}", style = MaterialTheme.typography.bodySmall, color = Color.White)
            Text("Withdraw: ₹${appConfig.minWithdraw} – ₹${appConfig.maxWithdraw}", style = MaterialTheme.typography.bodySmall, color = GoldPodium)
          }
          HorizontalDivider(color = NeonCardBorder.copy(alpha = 0.25f))
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = ElectricCyanBright, modifier = Modifier.size(16.dp))
            Text("SUPPORT LINKS (app_config/support_links)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = ElectricCyanBright)
          }
          Text("Tagline: ${appConfig.tagline}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
          Text("Telegram: ${appConfig.supportTelegram.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("Instagram: ${appConfig.supportInstagram.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("WhatsApp: ${appConfig.supportWhatsapp.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text("Share Link: ${appConfig.shareLink.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }

    // 4. BANNED PHONES & LOCK GATE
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
