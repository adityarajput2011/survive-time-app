package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PendingDepositDraft
import com.example.data.model.AppConfig
import com.example.data.model.Profile
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.repository.WalletRules
import com.example.data.repository.WithdrawMethod
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.parseIsoToEpochMillis
import java.util.Locale
import kotlin.math.abs
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueContainer
import com.example.ui.theme.VerifiedBlueGlow
import com.example.ui.viewmodel.WalletUiState
import com.example.ui.viewmodel.computeWalletBalanceBreakdown
import com.example.ui.viewmodel.normalizeJoinDebitTitle

private val QUICK_DEPOSIT_AMOUNTS = listOf(10, 50, 100, 250, 500)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
  profile: Profile?,
  walletState: WalletUiState,
  userEntries: Collection<TournamentEntry>,
  tournamentsById: Map<String, Tournament> = emptyMap(),
  appConfig: AppConfig = AppConfig.DEFAULT,
  onSelectQuickDepositAmount: (Int) -> Unit,
  onCustomDepositTextChanged: (String) -> Unit,
  onOpenAddMoneyQr: () -> Unit,
  onResumeDraft: () -> Unit,
  onDiscardDraft: () -> Unit,
  onDraftLast4Changed: (String) -> Unit,
  onRefreshDraftTimer: () -> Unit,
  onDismissQrKeepDraft: () -> Unit,
  onSubmitDepositFromModal: () -> Unit,
  onOpenWithdrawModal: () -> Unit,
  onCloseWithdrawModal: () -> Unit,
  onSelectWithdrawMethod: (WithdrawMethod) -> Unit,
  onWithdrawAmountChanged: (String) -> Unit,
  onWithdrawUpiChanged: (String) -> Unit,
  onWithdrawEmailChanged: (String) -> Unit,
  onConfirmWithdraw: (withdrawableBalance: Double) -> Unit,
  onCopiedFeedback: (String) -> Unit,
  onRefresh: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(enabled = !walletState.showQrDepositModal && !walletState.showWithdrawModal, onBack = onBack)

  val breakdown = remember(
    profile?.wallet_balance,
    profile?.deposit_balance,
    profile?.winning_balance,
    walletState.requests,
    walletState.ledgerEntries,
    userEntries,
  ) {
    computeWalletBalanceBreakdown(
      totalBalance = profile?.wallet_balance ?: 0.0,
      requests = walletState.requests,
      userEntries = userEntries,
      profileDepositBalance = profile?.deposit_balance,
      profileWinningBalance = profile?.winning_balance,
      ledgerEntries = walletState.ledgerEntries,
    )
  }

  val transactionHistory = remember(walletState.requests, walletState.ledgerEntries) {
    buildUnifiedWalletHistory(walletState.requests, walletState.ledgerEntries)
  }
  var selectedHistoryFilter by rememberSaveable { mutableStateOf(WalletHistoryFilter.ALL) }
  val filteredTransactionHistory = remember(transactionHistory, selectedHistoryFilter) {
    filterWalletHistory(transactionHistory, selectedHistoryFilter)
  }

  val addMoneyPreviewAmount = walletState.customDepositText.toIntOrNull()
    ?: walletState.selectedDepositAmount

  Scaffold(
    containerColor = PureBlack,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "MY WALLET",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("wallet_back_button"),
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
            isRefreshing = walletState.isRefreshing,
            onClick = onRefresh,
            contentDescription = "Refresh wallet",
            tint = ElectricCyanNeon,
            modifier = Modifier.testTag("wallet_refresh_button"),
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PureBlack),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 720.dp)
          .testTag("wallet_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Unified Total Wallet Balance Card (matches reference screenshot)
        item {
          NeonGlowCard(
            cornerRadius = 18.dp,
            borderColor = ElectricCyanNeon.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(DeepNeonBlueFill, NeonCard)
                  )
                )
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Top balance header row
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "Total Wallet Balance",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricCyanNeon,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = formatCurrency(breakdown.totalBalance),
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    modifier = Modifier.testTag("wallet_balance_value"),
                  )
                }

                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = DeepNeonBlueFill,
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.4f)),
                  modifier = Modifier.size(48.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.AccountBalanceWallet,
                      contentDescription = "Wallet balance",
                      tint = ElectricCyanNeon,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }

              // Deposit Balance | Winning Balance
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = NeonInputFill,
                  border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_deposit_balance_card"),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "DEPOSIT BALANCE",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = TextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = formatCurrency(breakdown.depositBalance),
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                      color = Color.White,
                    )
                  }
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = NeonInputFill,
                  border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.5f)),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_winning_balance_card"),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = "WINNING BALANCE",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = TextSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = formatCurrency(breakdown.winningBalance),
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                      color = GoldPodium,
                    )
                  }
                }
              }

              // Total Won | Played Matches
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = NeonInputFill,
                  border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.35f)),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_total_won_card"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.EmojiEvents,
                      contentDescription = null,
                      tint = GoldPodium,
                      modifier = Modifier.size(18.dp),
                    )
                    Column {
                      Text(
                        text = "Total Won",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                      )
                      Text(
                        text = formatCurrency(breakdown.totalWon),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = GoldPodium,
                      )
                    }
                  }
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = NeonInputFill,
                  border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.35f)),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_played_matches_card"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Payments,
                      contentDescription = null,
                      tint = VerifiedBlue,
                      modifier = Modifier.size(18.dp),
                    )
                    Column {
                      Text(
                        text = "Played",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                      )
                      Text(
                        text = "${breakdown.playedMatches} Matches",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
              }

              // Amber/Gold Withdraw Winnings Button inside the card
              Surface(
                onClick = onOpenWithdrawModal,
                shape = RoundedCornerShape(10.dp),
                color = AmberContainer.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("wallet_withdraw_button"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                  Text(
                    text = "Withdraw Winnings (${formatCurrency(breakdown.winningBalance)})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = GoldPodium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }

        // Status Banners (hide duplicate green pending-deposit alert; pending deposits stay visible in Transaction History)
        val visibleSuccessMessage = walletState.successMessage
          ?.takeIf {
            it.isNotBlank() &&
              !it.contains("Deposit request for", ignoreCase = true) &&
              !it.contains("submitted as pending verification", ignoreCase = true)
          }
        if (!walletState.errorMessage.isNullOrBlank() || !visibleSuccessMessage.isNullOrBlank()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              AnimatedVisibility(visible = !walletState.errorMessage.isNullOrBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = AmberContainer,
                  border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_error_banner"),
                ) {
                  Text(
                    text = walletState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarm,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }
              AnimatedVisibility(visible = !visibleSuccessMessage.isNullOrBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = VerifiedBlueContainer,
                  border = BorderStroke(1.dp, VerifiedBlue.copy(alpha = 0.78f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .neonOuterGlow(
                      glowColor = VerifiedBlueGlow,
                      cornerRadius = 12.dp,
                      spread = 4.dp,
                      layers = 2,
                    )
                    .testTag("wallet_success_banner"),
                ) {
                  Text(
                    text = visibleSuccessMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricCyanNeon,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }
            }
          }
        }

        // Pending Payment Card (matches Image 2 behavior when closed before submitting)
        val draft = walletState.pendingDepositDraft
        if (draft != null && !walletState.showQrDepositModal) {
          item {
            PendingDepositDraftCard(
              draft = draft,
              isSubmitting = walletState.isSubmitting,
              errorMessage = walletState.modalErrorMessage,
              onLast4Change = onDraftLast4Changed,
              onRefreshTimer = onRefreshDraftTimer,
              onSubmit = onSubmitDepositFromModal,
              onScanQr = onResumeDraft,
              onCancel = onDiscardDraft,
            )
          }
        }

        // ADD MONEY TO WALLET Card (matches reference screenshot)
        item {
          NeonGlowCard(
            cornerRadius = 18.dp,
            borderColor = ElectricCyanNeon.copy(alpha = 0.6f),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("wallet_add_money_card"),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Header row: QR icon + ADD MONEY TO WALLET | ₹10 - ₹500 badge
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(
                    imageVector = Icons.Filled.QrCode2,
                    contentDescription = null,
                    tint = ElectricCyanNeon,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = "ADD MONEY TO WALLET",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = NeonInputFill,
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.5f)),
                ) {
                  Text(
                    text = "₹${appConfig.minDeposit} - ₹${appConfig.maxDeposit}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyanNeon,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }

              // Single row of 5 equal-width chips: ₹10, ₹50, ₹100, ₹250, ₹500
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                QUICK_DEPOSIT_AMOUNTS.forEach { amount ->
                  val isSelected = walletState.customDepositText == amount.toString()
                  Surface(
                    onClick = { onSelectQuickDepositAmount(amount) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) DeepNeonBlueFill else NeonInputFill,
                    border = BorderStroke(
                      width = if (isSelected) 1.4.dp else 1.dp,
                      color = if (isSelected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier
                      .weight(1f)
                      .heightIn(min = 48.dp)
                      .then(
                        if (isSelected) {
                          Modifier.neonOuterGlow(
                            glowColor = ElectricCyanNeon.copy(alpha = 0.28f),
                            cornerRadius = 8.dp,
                            spread = 2.5.dp,
                            layers = 2,
                          )
                        } else {
                          Modifier
                        }
                      )
                      .testTag("wallet_chip_$amount"),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = "₹$amount",
                        style = MaterialTheme.typography.labelMedium.copy(
                          fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        ),
                        color = if (isSelected) Color.White else TextSecondary,
                        maxLines = 1,
                      )
                    }
                  }
                }
              }

              // Floating label custom amount input with ₹ prefix
              NeonOutlinedTextField(
                value = walletState.customDepositText,
                onValueChange = onCustomDepositTextChanged,
                label = { Text("Enter amount to add") },
                placeholder = { Text("100") },
                leadingIcon = {
                  Text(
                    text = "₹",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyanNeon,
                  )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Number,
                  imeAction = ImeAction.Done,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("wallet_deposit_amount_input"),
              )

              Text(
                text = "Minimum ₹${appConfig.minDeposit} and maximum ₹${appConfig.maxDeposit} per UPI transaction.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
              )

              // Outlined dark cyan CTA button: "+ Add ₹X"
              Surface(
                onClick = onOpenAddMoneyQr,
                enabled = !walletState.isSubmitting,
                shape = RoundedCornerShape(10.dp),
                color = DeepNeonBlueFill.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.65f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 50.dp)
                  .testTag("wallet_add_money_button"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                  Text(
                    text = "+  Add ₹$addMoneyPreviewAmount",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = ElectricCyanBright,
                  )
                }
              }
            }
          }
        }

        // TRANSACTION HISTORY Header + 3 Tabs (ALL, IN, OUT)
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "TRANSACTION HISTORY",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
              if (walletState.isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = ElectricCyanNeon,
                )
              }
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_history_tabs"),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              WalletHistoryFilter.entries.forEach { tab ->
                val isSelected = selectedHistoryFilter == tab
                Surface(
                  onClick = { selectedHistoryFilter = tab },
                  shape = RoundedCornerShape(10.dp),
                  color = if (isSelected) DeepNeonBlueFill else NeonCard,
                  border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.4f),
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("wallet_history_tab_${tab.name.lowercase(Locale.US)}"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = tab.label,
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                      ),
                      color = if (isSelected) ElectricCyanNeon else TextSecondary,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                }
              }
            }
          }
        }

        if (!walletState.isLoading && filteredTransactionHistory.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = NeonCard,
              border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.35f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("wallet_empty_history"),
            ) {
              Text(
                text = when (selectedHistoryFilter) {
                  WalletHistoryFilter.ALL -> "No wallet transactions yet."
                  WalletHistoryFilter.IN -> "No incoming transactions yet."
                  WalletHistoryFilter.OUT -> "No outgoing transactions yet."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
              )
            }
          }
        } else {
          items(items = filteredTransactionHistory, key = { it.stableKey }) { historyItem ->
            when (historyItem) {
              is WalletHistoryItem.RequestItem -> WalletRequestRow(
                request = historyItem.request,
                onCopiedFeedback = onCopiedFeedback,
              )
              is WalletHistoryItem.LedgerItem -> WalletLedgerRow(
                ledger = historyItem.ledger,
                tournamentsById = tournamentsById,
              )
            }
          }
        }
      }
    }
  }

  if (walletState.showWithdrawModal) {
    WithdrawWinningsModal(
      withdrawableBalance = breakdown.winningBalance,
      method = walletState.withdrawMethod,
      amountText = walletState.withdrawAmountText,
      upiId = walletState.withdrawUpiId,
      deliveryEmail = walletState.withdrawEmail,
      minWithdrawInr = appConfig.minWithdraw,
      maxWithdrawInr = appConfig.maxWithdraw,
      isSubmitting = walletState.isSubmitting,
      errorMessage = walletState.modalErrorMessage,
      onSelectMethod = onSelectWithdrawMethod,
      onAmountChange = onWithdrawAmountChanged,
      onUpiIdChange = onWithdrawUpiChanged,
      onEmailChange = onWithdrawEmailChanged,
      onConfirm = { onConfirmWithdraw(breakdown.winningBalance) },
      onDismiss = onCloseWithdrawModal,
    )
  }

  val activeDraft = walletState.pendingDepositDraft
  if (walletState.showQrDepositModal && activeDraft != null) {
    QrDepositModal(
      draft = activeDraft,
      appConfig = appConfig,
      isSubmitting = walletState.isSubmitting,
      errorMessage = walletState.modalErrorMessage,
      onLast4Change = onDraftLast4Changed,
      onRefreshTimer = onRefreshDraftTimer,
      onSubmit = onSubmitDepositFromModal,
      onCopiedUpi = onCopiedFeedback,
      onDismissKeepDraft = onDismissQrKeepDraft,
    )
  }
}

@Composable
private fun PendingDepositDraftCard(
  draft: PendingDepositDraft,
  isSubmitting: Boolean,
  errorMessage: String?,
  onLast4Change: (String) -> Unit,
  onRefreshTimer: () -> Unit,
  onSubmit: () -> Unit,
  onScanQr: () -> Unit,
  onCancel: () -> Unit,
) {
  var remainingSeconds by remember(draft.expiresAtEpochMs) {
    val diffMs = (draft.expiresAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
    mutableLongStateOf(diffMs / 1000L)
  }

  LaunchedEffect(draft.expiresAtEpochMs) {
    while (true) {
      val diffMs = (draft.expiresAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
      remainingSeconds = diffMs / 1000L
      if (diffMs <= 0L) break
      delay(1000L)
    }
  }

  val minutes = remainingSeconds / 60L
  val seconds = remainingSeconds % 60L
  val timerLabel = String.format("QR %d:%02d", minutes, seconds)
  val isExpired = remainingSeconds <= 0L
  val last4Digits = draft.last4Digits.filter(Char::isDigit).take(4)
  val isLast4Ready = last4Digits.length == 4

  NeonGlowCard(
    cornerRadius = 18.dp,
    borderColor = ElectricCyanNeon.copy(alpha = 0.65f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("wallet_pending_draft_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            colors = listOf(DeepNeonBlueFill, NeonCard)
          )
        )
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header row: receipt icon + title/subtitle | live "QR MM:SS" timer pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp),
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = ElectricCyanNeon,
            modifier = Modifier
              .padding(top = 2.dp)
              .size(20.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = "PENDING PAYMENT • ₹${draft.amount}",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("pending_payment_title"),
            )
            Text(
              text = "Completed UPI payment? Enter the last 4 digits of your Transaction ID below.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }

        Surface(
          onClick = { if (isExpired) onRefreshTimer() },
          shape = RoundedCornerShape(8.dp),
          color = if (isExpired) AmberContainer else NeonInputFill,
          border = BorderStroke(
            width = 1.dp,
            color = if (isExpired) AmberWarm.copy(alpha = 0.7f) else ElectricCyanNeon.copy(alpha = 0.65f),
          ),
          modifier = Modifier.testTag("pending_payment_timer"),
        ) {
          Text(
            text = if (isExpired) "QR 0:00" else timerLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isExpired) AmberWarm else ElectricCyanNeon,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      // Inner dark container with Last 4 digits input & counter
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = NeonCard,
        border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          NeonOutlinedTextField(
            value = last4Digits,
            onValueChange = onLast4Change,
            placeholder = { Text("Last 4 Digits of Transaction ID") },
            leadingIcon = {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = ElectricCyanNeon,
                modifier = Modifier.size(18.dp),
              )
            },
            trailingIcon = if (isLast4Ready) {
              {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "4 digits entered",
                  tint = VerifiedBlue,
                  modifier = Modifier.size(20.dp),
                )
              }
            } else {
              null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Number,
              imeAction = ImeAction.Done,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pending_payment_last4_input"),
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 2.dp),
          ) {
            if (isLast4Ready) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Valid transaction digits",
                tint = VerifiedBlue,
                modifier = Modifier.size(14.dp),
              )
            }
            Text(
              text = "${last4Digits.length}/4 digits • Exact submission date & time will be recorded.",
              style = MaterialTheme.typography.bodySmall,
              color = if (isLast4Ready) VerifiedBlue else TextSecondary,
              modifier = Modifier.testTag("pending_payment_digit_counter"),
            )
          }
        }
      }

      if (isExpired) {
        Surface(
          onClick = onRefreshTimer,
          shape = RoundedCornerShape(10.dp),
          color = AmberContainer,
          border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("pending_payment_expired_banner"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = "Session expired • Tap to start a fresh 5:00 deposit timer",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = AmberWarm,
            )
          }
        }
      }

      AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = AmberContainer,
          border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_payment_error"),
        ) {
          Text(
            text = errorMessage.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = AmberWarm,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      // Full-width bright gradient Submit Deposit button
      NeonPrimaryCtaButton(
        onClick = onSubmit,
        enabled = isLast4Ready && !isSubmitting,
        isLoading = isSubmitting,
        cornerRadius = 10.dp,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("pending_payment_submit_button"),
      ) {
        Text(
          text = "Submit Deposit",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = if (isLast4Ready) TextPrimary else TextMuted,
        )
      }

      // Scan QR | Cancel
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          onClick = onScanQr,
          enabled = !isSubmitting,
          shape = RoundedCornerShape(10.dp),
          color = NeonInputFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("wallet_resume_draft_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.QrCode2,
              contentDescription = "Scan QR",
              tint = ElectricCyanNeon,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
              text = "Scan QR",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = ElectricCyanNeon,
            )
          }
        }

        Surface(
          onClick = onCancel,
          enabled = !isSubmitting,
          shape = RoundedCornerShape(10.dp),
          color = NeonInputFill,
          border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.4f)),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("wallet_discard_draft_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "Cancel",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = TextSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WalletRequestRow(
  request: WalletRequest,
  onCopiedFeedback: (String) -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current
  val isDeposit = request.type.lowercase(Locale.US) == "deposit"
  val isRedeem = !isDeposit && (
    WalletRules.isRedeemRequest(request.upi_id) ||
      !request.redeem_code.isNullOrBlank() ||
      request.utr_reference?.contains("redeem", ignoreCase = true) == true
    )
  val statusLower = request.status.trim().lowercase(Locale.US)
  val badgeText = when {
    !isDeposit && statusLower in setOf("approved", "completed", "paid") -> "APPROVED"
    !isDeposit && statusLower in setOf("rejected", "refunded") -> "REJECTED"
    !isDeposit -> "PENDING"
    statusLower == "approved" -> "APPROVED"
    statusLower == "rejected" -> "REJECTED"
    else -> "PENDING"
  }
  val (statusColor, statusBg, statusBorder) = when (badgeText) {
    "APPROVED" -> Triple(ElectricCyanNeon, VerifiedBlueContainer, VerifiedBlue.copy(alpha = 0.85f))
    "REJECTED" -> Triple(DangerText, DangerBg, DangerBorder)
    else -> Triple(AmberAccent, AmberContainer, AmberAccent.copy(alpha = 0.55f))
  }
  val redeemCodeValue = if (isRedeem && badgeText == "APPROVED") request.resolvedRedeemCode() else null

  NeonGlowCard(
    cornerRadius = 14.dp,
    borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
    outerGlowColor = NeonCardOuterGlow,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("wallet_request_row_${request.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.4f)),
        ) {
          Icon(
            imageVector = when {
              isDeposit -> Icons.Filled.ArrowDownward
              isRedeem -> Icons.Filled.ConfirmationNumber
              else -> Icons.Filled.ArrowUpward
            },
            contentDescription = request.type,
            tint = when {
              isDeposit -> ElectricCyan
              isRedeem -> VerifiedBlue
              else -> ElectricCyanBright
            },
            modifier = Modifier.padding(10.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = when {
              isDeposit -> "Deposit"
              isRedeem -> "REDEEM CODE"
              else -> "UPI WITHDRAWAL"
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
          Spacer(modifier = Modifier.height(2.dp))
          val refLabel = when {
            isDeposit -> WalletRules.formatDepositRefLabel(request.utr_reference)
            isRedeem -> WalletRules.extractRedeemEmail(request.upi_id)
              .ifBlank { request.upi_id?.trim().orEmpty().ifBlank { "-" } }
            else -> request.upi_id?.trim()?.takeIf { it.isNotEmpty() } ?: "-"
          }
          Text(
            text = refLabel,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            softWrap = true,
            maxLines = Int.MAX_VALUE,
            overflow = TextOverflow.Clip,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = formatIsoTimestamp(request.created_at),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "${if (isDeposit) "+" else "-"}${formatCurrency(request.amount)}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = if (isDeposit) VerifiedBlue else Color.White,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = statusBg,
            border = BorderStroke(1.dp, statusBorder),
            modifier = if (badgeText == "APPROVED") {
              Modifier.neonOuterGlow(
                glowColor = VerifiedBlueGlow,
                cornerRadius = 6.dp,
                spread = 4.dp,
                layers = 2,
              )
            } else {
              Modifier
            },
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = statusColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      if (!redeemCodeValue.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = PureBlack,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.6f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("wallet_redeem_code_box_${request.id}"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Text(
                text = "REDEEM CODE",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.8.sp,
                ),
                color = ElectricCyanNeon,
              )
              Text(
                text = redeemCodeValue,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontFamily = FontFamily.Monospace,
                  letterSpacing = 0.8.sp,
                ),
                color = Color.White,
                softWrap = true,
                maxLines = Int.MAX_VALUE,
                overflow = TextOverflow.Clip,
              )
            }
            IconButton(
              onClick = {
                clipboard.setText(AnnotatedString(redeemCodeValue))
                Toast.makeText(context, "Redeem code copied", Toast.LENGTH_SHORT).show()
                onCopiedFeedback("Redeem code copied: $redeemCodeValue")
              },
              modifier = Modifier.testTag("wallet_copy_redeem_${request.id}"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Copy redeem code",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (!request.admin_note.isNullOrBlank() && (isRedeem || badgeText == "REJECTED")) {
        Text(
          text = request.admin_note.trim(),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
          softWrap = true,
          maxLines = Int.MAX_VALUE,
          overflow = TextOverflow.Clip,
        )
      }
    }
  }
}

enum class WalletHistoryFilter(val label: String) {
  ALL("ALL"),
  IN("IN"),
  OUT("OUT"),
}

fun filterWalletHistory(
  items: List<WalletHistoryItem>,
  filter: WalletHistoryFilter,
): List<WalletHistoryItem> {
  return when (filter) {
    WalletHistoryFilter.ALL -> items
    WalletHistoryFilter.IN -> items.filter { item ->
      when (item) {
        is WalletHistoryItem.RequestItem ->
          item.request.type.equals("deposit", ignoreCase = true)
        is WalletHistoryItem.LedgerItem ->
          item.ledger.resolvedDirection().equals("credit", ignoreCase = true)
      }
    }
    WalletHistoryFilter.OUT -> items.filter { item ->
      when (item) {
        is WalletHistoryItem.RequestItem ->
          item.request.type.equals("withdrawal", ignoreCase = true)
        is WalletHistoryItem.LedgerItem ->
          !item.ledger.resolvedDirection().equals("credit", ignoreCase = true)
      }
    }
  }
}

sealed class WalletHistoryItem(
  val stableKey: String,
  val createdAt: String?,
) {
  data class RequestItem(val request: WalletRequest) :
    WalletHistoryItem(
      "req_${request.id.trim().ifEmpty { "${request.type}_${request.amount}_${request.created_at}" }}",
      request.created_at,
    )

  data class LedgerItem(val ledger: WalletLedgerEntry) :
    WalletHistoryItem(
      "ledger_${ledger.id.trim().ifEmpty { "${ledger.type}_${ledger.request_id}_${ledger.tournament_id}_${ledger.amount}_${ledger.created_at}" }}",
      ledger.created_at,
    )
}

fun buildUnifiedWalletHistory(
  requests: List<WalletRequest>,
  ledgerEntries: List<WalletLedgerEntry>,
): List<WalletHistoryItem> {
  val distinctRequests = requests.distinctBy { req ->
    req.id.trim().ifEmpty { "${req.type}_${req.amount}_${req.created_at}" }
  }
  val withdrawalRequests = distinctRequests.filter { it.type.equals("withdrawal", ignoreCase = true) }
  val depositRequests = distinctRequests.filter { it.type.equals("deposit", ignoreCase = true) }
  val withdrawalRequestIds = withdrawalRequests
    .mapNotNull { it.id.trim().lowercase(Locale.US).takeIf(String::isNotEmpty) }
    .toSet()
  val depositRequestIds = depositRequests
    .mapNotNull { it.id.trim().lowercase(Locale.US).takeIf(String::isNotEmpty) }
    .toSet()
  val allRequestIds = withdrawalRequestIds + depositRequestIds
  val rejectedWithdrawals = withdrawalRequests.filter {
    it.status.trim().lowercase(Locale.US) in setOf("rejected", "refunded")
  }
  val approvedNotes = distinctRequests
    .filter { it.status.equals("approved", ignoreCase = true) }
    .mapNotNull { it.admin_note?.trim()?.lowercase(Locale.US)?.takeIf(String::isNotEmpty) }
    .toSet()

  val distinctLedger = ledgerEntries.distinctBy { entry ->
    entry.id.trim().ifEmpty {
      "${entry.type}_${entry.request_id}_${entry.tournament_id}_${entry.amount}_${entry.created_at}"
    }
  }
  val serverJoinTournamentIds = distinctLedger
    .filter { !it.id.startsWith("local_join_") && !it.tournament_id.isNullOrBlank() && it.resolvedDirection() == "debit" }
    .mapNotNull { it.tournament_id?.trim()?.lowercase(Locale.US)?.takeIf(String::isNotEmpty) }
    .toSet()
  val remainingMatchRefundAmounts = distinctLedger
    .filter { isMatchRefundTransaction(it) }
    .map { abs(it.amount) }
    .toMutableList()

  val requestItems = distinctRequests.map { WalletHistoryItem.RequestItem(it) }
  val ledgerItems = distinctLedger
    .filter { entry ->
      val entryId = entry.id.trim()
      if (entryId.startsWith("local_withdraw_hold_")) {
        return@filter false
      }
      if (entryId.startsWith("local_join_")) {
        val tid = entry.tournament_id?.trim()?.lowercase(Locale.US).orEmpty()
        if (tid.isNotEmpty() && tid in serverJoinTournamentIds) {
          return@filter false
        }
      }

      val entryReqId = entry.request_id?.trim()?.lowercase(Locale.US).orEmpty()
      if (entryReqId.isNotEmpty() && entryReqId in allRequestIds) {
        return@filter false
      }

      val typeLower = entry.type.orEmpty().trim().lowercase(Locale.US)
      val statusLower = entry.status.orEmpty().trim().lowercase(Locale.US)
      val reasonLower = entry.resolvedTitle()?.lowercase(Locale.US).orEmpty()

      // Never render withdrawal escrow hold, withdrawal approval, or withdrawal-rejection refund rows as separate cards
      if (reasonLower.startsWith("withdrawal request held") ||
        reasonLower.contains("withdrawal rejected refund") ||
        reasonLower == "withdrawal approved" ||
        reasonLower.contains("withdrawal escrow")
      ) {
        return@filter false
      }

      if (typeLower == "withdrawal") {
        // Admin manual debit writes type='withdrawal', status='completed', request_id=null; keep only those.
        val isAdminManualDebit = entryReqId.isEmpty() &&
          statusLower == "completed" &&
          !reasonLower.startsWith("withdrawal")
        if (!isAdminManualDebit) {
          return@filter false
        }
      }

      val isMatchRefundDepositEcho = typeLower == "deposit" &&
        (statusLower.isEmpty() || statusLower == "completed") &&
        entryReqId.isEmpty() &&
        entry.tournament_id.isNullOrBlank() &&
        (
          (
            entry.utr_ref.isNullOrBlank() &&
              entry.title.isNullOrBlank() &&
              entry.reason.isNullOrBlank() &&
              entry.description.isNullOrBlank() &&
              entry.bucket.isNullOrBlank()
            ) ||
            reasonLower.startsWith("match refund") ||
            reasonLower.startsWith("refund for cancelled match")
          )
      if (isMatchRefundDepositEcho) {
        val matchedIndex = remainingMatchRefundAmounts.indexOfFirst { refundAmt ->
          abs(refundAmt - abs(entry.amount)) < 0.01
        }
        if (matchedIndex >= 0) {
          remainingMatchRefundAmounts.removeAt(matchedIndex)
          return@filter false
        }
      }

      if (typeLower == "refund") {
        val isTournamentRefund = !entry.tournament_id.isNullOrBlank() ||
          reasonLower.contains("match refund") ||
          reasonLower.contains("tournament refund")
        val matchesRejectedWithdrawal = entry.tournament_id.isNullOrBlank() &&
          rejectedWithdrawals.any { abs(it.amount - abs(entry.amount)) < 0.01 }
        if (!isTournamentRefund && (reasonLower.contains("withdrawal") || matchesRejectedWithdrawal)) {
          return@filter false
        }
      }

      if (reasonLower.startsWith("joined match") ||
        reasonLower.startsWith("joined tournament") ||
        !entry.tournament_id.isNullOrBlank()
      ) {
        return@filter true
      }

      val isExplicitAdminAdjust = reasonLower.startsWith("admin winnings credit") ||
        reasonLower.startsWith("admin deposit credit") ||
        reasonLower.startsWith("admin debit")
      if (isExplicitAdminAdjust) {
        return@filter true
      }

      val isDepositRequestEcho = typeLower == "deposit" &&
        statusLower in setOf("pending", "approved", "rejected") &&
        depositRequests.any { abs(it.amount - abs(entry.amount)) < 0.01 }
      val isDepositApproveEcho = reasonLower == "upi deposit approved" &&
        depositRequests.any {
          it.status.equals("approved", ignoreCase = true) &&
            abs(it.amount - entry.amount) < 0.01
        }
      val isWithdrawApproveEcho = reasonLower == "withdrawal approved" &&
        withdrawalRequests.any {
          it.status.equals("approved", ignoreCase = true) &&
            abs(it.amount - entry.amount) < 0.01
        }
      val isAdminNoteEcho = reasonLower.isNotEmpty() && reasonLower in approvedNotes
      !isDepositRequestEcho && !isDepositApproveEcho && !isWithdrawApproveEcho && !isAdminNoteEcho
    }
    .map { WalletHistoryItem.LedgerItem(it) }

  return (requestItems + ledgerItems).sortedWith(
    compareByDescending<WalletHistoryItem> { parseIsoToEpochMillis(it.createdAt) ?: 0L }
      .thenBy { it.stableKey }
  )
}

fun isJoinMatchTransaction(ledger: WalletLedgerEntry): Boolean {
  val titleLower = ledger.resolvedTitle().orEmpty().lowercase(Locale.US)
  val isJoinTitle = titleLower.startsWith("joined match") || titleLower.startsWith("joined tournament")
  val hasTournamentRef = !ledger.tournament_id.isNullOrBlank() && ledger.resolvedDirection() == "debit"
  return isJoinTitle || hasTournamentRef
}

fun isMatchRefundTransaction(ledger: WalletLedgerEntry): Boolean {
  val typeLower = ledger.type.orEmpty().trim().lowercase(Locale.US)
  val titleLower = ledger.resolvedTitle().orEmpty().trim().lowercase(Locale.US)
  if (titleLower.contains("withdrawal rejected refund") || !ledger.request_id.isNullOrBlank()) {
    return false
  }
  return typeLower == "refund" ||
    titleLower.startsWith("match refund") ||
    titleLower.startsWith("refund for cancelled match")
}

fun formatJoinTransactionTitle(ledger: WalletLedgerEntry): String {
  return normalizeJoinDebitTitle(ledger.resolvedTitle(), ledger.mode) ?: "Joined match : MATCH"
}

fun formatMatchRefundTitle(ledger: WalletLedgerEntry): String {
  val raw = ledger.resolvedTitle().orEmpty().trim()
  val suffix = when {
    raw.startsWith("Match refund", ignoreCase = true) ->
      raw.substringAfter(":", missingDelimiterValue = "").trim()
    raw.startsWith("Refund for cancelled match", ignoreCase = true) ->
      raw.substringAfter(":", missingDelimiterValue = "").trim()
    else -> ""
  }
  val modeSource = suffix.ifBlank { ledger.mode?.trim().orEmpty() }
  val modeUpper = if (modeSource.isNotBlank()) {
    normalizeModeLabel(modeSource).uppercase(Locale.US)
  } else {
    "MATCH"
  }
  return "Match refund: $modeUpper"
}

fun resolveJoinTransactionSubtitle(
  ledger: WalletLedgerEntry,
  tournamentsById: Map<String, Tournament> = emptyMap(),
): String {
  val tid = ledger.tournament_id?.trim()?.takeIf { it.isNotEmpty() }
  val linkedTournament = tid?.let { cleanId ->
    tournamentsById[cleanId]
      ?: tournamentsById.entries.firstOrNull { it.key.trim().equals(cleanId, ignoreCase = true) }?.value
  }
  val linkedStart = linkedTournament?.effectiveStartRaw?.trim()?.takeIf { it.isNotEmpty() }
  if (linkedStart != null) {
    return if (parseIsoToEpochMillis(linkedStart) != null) {
      formatIsoTimestamp(linkedStart)
    } else {
      linkedStart
    }
  }

  val explicitMatchTime = ledger.match_time?.trim()?.takeIf { it.isNotEmpty() }
  if (explicitMatchTime != null) {
    return if (parseIsoToEpochMillis(explicitMatchTime) != null) {
      formatIsoTimestamp(explicitMatchTime)
    } else {
      explicitMatchTime
    }
  }

  val explicitSubtitle = ledger.subtitle?.trim()?.takeIf { it.isNotEmpty() }
  if (explicitSubtitle != null) {
    return if (parseIsoToEpochMillis(explicitSubtitle) != null) {
      formatIsoTimestamp(explicitSubtitle)
    } else {
      explicitSubtitle
    }
  }

  return formatIsoTimestamp(ledger.created_at)
}

@Composable
private fun WalletLedgerRow(
  ledger: WalletLedgerEntry,
  tournamentsById: Map<String, Tournament> = emptyMap(),
) {
  val isCredit = ledger.resolvedDirection().equals("credit", ignoreCase = true)
  val isTournamentJoin = isJoinMatchTransaction(ledger)
  val isMatchRefund = isMatchRefundTransaction(ledger)
  val titleText = when {
    isTournamentJoin -> formatJoinTransactionTitle(ledger)
    isMatchRefund -> formatMatchRefundTitle(ledger)
    else -> ledger.resolvedTitle() ?: when (ledger.type?.trim()?.lowercase(Locale.US)) {
      "refund" -> "Match refund: MATCH"
      "prize" -> "Tournament Prize"
      else -> if (isCredit) "Wallet Credit" else "Wallet Debit"
    }
  }
  val subLabel = when {
    isTournamentJoin || isMatchRefund -> resolveJoinTransactionSubtitle(ledger, tournamentsById)
    !ledger.subtitle.isNullOrBlank() -> ledger.subtitle.trim()
    !ledger.bucket.isNullOrBlank() -> "${ledger.bucket.replaceFirstChar { it.uppercase() }} Adjustment"
    else -> "Wallet Ledger"
  }
  val explicitStatus = ledger.status?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() }
  val isAdminAdjust = titleText.startsWith("Admin ", ignoreCase = true)
  val (badgeText, badgeColor, badgeBg) = when {
    isTournamentJoin -> Triple("JOINED", ElectricCyanBright, DeepNeonBlueFill)
    isMatchRefund -> Triple("REFUNDED", ElectricCyanNeon, VerifiedBlueContainer)
    explicitStatus != null -> Triple(
      explicitStatus,
      if (isCredit) ElectricCyanNeon else AmberWarm,
      if (isCredit) VerifiedBlueContainer else AmberContainer,
    )
    isAdminAdjust && isCredit -> Triple("APPROVED", ElectricCyanNeon, VerifiedBlueContainer)
    isAdminAdjust -> Triple("COMPLETED", AmberWarm, AmberContainer)
    isCredit -> Triple("CREDIT", ElectricCyanNeon, VerifiedBlueContainer)
    else -> Triple("DEBIT", AmberWarm, AmberContainer)
  }
  val hasCyanGlowBadge = isMatchRefund || (isCredit && !isTournamentJoin)

  NeonGlowCard(
    cornerRadius = 14.dp,
    borderColor = ElectricCyanNeon.copy(alpha = if (isMatchRefund) 0.55f else 0.45f),
    outerGlowColor = NeonCardOuterGlow,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("wallet_ledger_row_${ledger.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = DeepNeonBlueFill,
        border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.35f)),
      ) {
        Icon(
          imageVector = if (isCredit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
          contentDescription = titleText,
          tint = if (isCredit) VerifiedBlue else AmberAccent,
          modifier = Modifier.padding(10.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = titleText,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subLabel,
          style = if (isTournamentJoin || isMatchRefund) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelMedium,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!isTournamentJoin && !isMatchRefund) {
          Text(
            text = formatIsoTimestamp(ledger.created_at),
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
          )
        }
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = "${if (isCredit) "+" else "-"}${formatCurrency(abs(ledger.amount))}",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (isCredit) VerifiedBlue else AmberWarm,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = badgeBg,
          border = if (hasCyanGlowBadge) BorderStroke(1.dp, VerifiedBlue.copy(alpha = 0.85f)) else null,
          modifier = if (hasCyanGlowBadge) {
            Modifier.neonOuterGlow(
              glowColor = VerifiedBlueGlow,
              cornerRadius = 6.dp,
              spread = 4.dp,
              layers = 2,
            )
          } else {
            Modifier
          },
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
