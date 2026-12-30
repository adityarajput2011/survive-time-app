package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Profile
import com.example.data.model.WalletRequest
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonInputFieldColors
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.WalletActionTab
import com.example.ui.viewmodel.WalletUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
  profile: Profile?,
  walletState: WalletUiState,
  onSelectTab: (WalletActionTab) -> Unit,
  onSubmitDeposit: (amount: String, utr: String, clearInputs: () -> Unit) -> Unit,
  onSubmitWithdrawal: (amount: String, upiId: String, clearInputs: () -> Unit) -> Unit,
  onRefresh: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var depositAmount by rememberSaveable { mutableStateOf("") }
  var utrReference by rememberSaveable { mutableStateOf("") }
  var withdrawAmount by rememberSaveable { mutableStateOf("") }
  var upiId by rememberSaveable { mutableStateOf("") }

  val currentBalance = profile?.wallet_balance ?: 0.0

  Scaffold(
    containerColor = PureBlack,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = "WALLET",
            style = MaterialTheme.typography.titleLarge,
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
            tint = ElectricCyan,
            modifier = Modifier.testTag("wallet_refresh_button"),
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = NeonSurface),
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          NeonGlowCard(
            cornerRadius = 18.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .background(
                  Brush.linearGradient(
                    colors = listOf(
                      DeepNeonBlueFill,
                      NeonCard,
                      PureBlack,
                    )
                  )
                )
                .padding(18.dp),
            ) {
              Column {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = "Wallet balance",
                    tint = ElectricCyan,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = "WALLET BALANCE",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = formatCurrency(currentBalance),
                  style = MaterialTheme.typography.displayLarge,
                  color = Color.White,
                  modifier = Modifier.testTag("wallet_balance_value"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Synced securely from server profile",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextMuted,
                )
              }
            }
          }
        }

        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = AmberContainer,
            border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.65f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("wallet_verification_banner"),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Manual verification notice",
                tint = AmberWarm,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = stringResource(R.string.wallet_verification_banner),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = AmberWarm,
              )
            }
          }
        }

        item {
          NeonGlowCard(
            cornerRadius = 16.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(PureBlack)
                  .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                WalletTabChip(
                  label = "Deposit",
                  icon = Icons.Filled.ArrowDownward,
                  selected = walletState.activeTab == WalletActionTab.DEPOSIT,
                  accentColor = ElectricCyan,
                  onClick = { onSelectTab(WalletActionTab.DEPOSIT) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_tab_deposit"),
                )
                WalletTabChip(
                  label = "Withdraw",
                  icon = Icons.Filled.ArrowUpward,
                  selected = walletState.activeTab == WalletActionTab.WITHDRAWAL,
                  accentColor = ElectricCyanBright,
                  onClick = { onSelectTab(WalletActionTab.WITHDRAWAL) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("wallet_tab_withdrawal"),
                )
              }

              AnimatedVisibility(visible = walletState.errorMessage != null) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = AmberContainer,
                  border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.6f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = walletState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarm,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              AnimatedVisibility(visible = walletState.successMessage != null) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = EmeraldContainer,
                  border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.6f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = walletState.successMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldVerified,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              if (walletState.activeTab == WalletActionTab.DEPOSIT) {
                NeonOutlinedTextField(
                  value = depositAmount,
                  onValueChange = { depositAmount = it },
                  label = { Text("Deposit Amount (₹)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                  ),
                  colors = neonInputFieldColors(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_deposit_amount_input"),
                )
                NeonOutlinedTextField(
                  value = utrReference,
                  onValueChange = { utrReference = it },
                  label = { Text("UTR / Transaction Reference") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  colors = neonInputFieldColors(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_utr_input"),
                )
                NeonPrimaryCtaButton(
                  onClick = {
                    onSubmitDeposit(depositAmount, utrReference) {
                      depositAmount = ""
                      utrReference = ""
                    }
                  },
                  enabled = !walletState.isSubmitting,
                  isLoading = walletState.isSubmitting,
                  cornerRadius = 12.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_submit_deposit_button"),
                ) {
                  Text(
                    text = "SUBMIT DEPOSIT REQUEST",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                  )
                }
              } else {
                NeonOutlinedTextField(
                  value = withdrawAmount,
                  onValueChange = { withdrawAmount = it },
                  label = { Text("Withdrawal Amount (₹)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                  ),
                  colors = neonInputFieldColors(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_withdraw_amount_input"),
                )
                NeonOutlinedTextField(
                  value = upiId,
                  onValueChange = { upiId = it },
                  label = { Text("Destination UPI ID (e.g. name@upi)") },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  colors = neonInputFieldColors(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_upi_input"),
                )
                NeonPrimaryCtaButton(
                  onClick = {
                    onSubmitWithdrawal(withdrawAmount, upiId) {
                      withdrawAmount = ""
                      upiId = ""
                    }
                  },
                  enabled = !walletState.isSubmitting,
                  isLoading = walletState.isSubmitting,
                  cornerRadius = 12.dp,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallet_submit_withdrawal_button"),
                ) {
                  Text(
                    text = "SUBMIT WITHDRAWAL REQUEST",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                  )
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                Text(
                  text = "All requests are created as pending and verified by admins.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextMuted,
                )
              }
            }
          }
        }

        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "REQUEST HISTORY",
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
            if (walletState.isLoading) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
            }
          }
        }

        if (!walletState.isLoading && walletState.requests.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = NeonCard,
              border = BorderStroke(1.dp, DeepNeonBlue),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                Text("No Wallet Requests Yet", style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(
                  text = "Your deposit and withdrawal requests will appear here.",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }
          }
        } else {
          items(items = walletState.requests, key = { it.id }) { request ->
            WalletRequestRow(request = request)
          }
        }
      }
    }
  }
}

@Composable
private fun WalletTabChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9.dp),
    color = if (selected) DeepNeonBlueFill else Color.Transparent,
    border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.8f)) else null,
    modifier = modifier.height(48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) accentColor else TextSecondary,
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.size(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = if (selected) Color.White else TextSecondary,
      )
    }
  }
}

@Composable
private fun WalletRequestRow(request: WalletRequest) {
  val isDeposit = request.type.lowercase() == "deposit"
  val (statusColor, statusBg) = when (request.status.lowercase()) {
    "approved" -> EmeraldVerified to EmeraldContainer
    "rejected" -> AmberWarm to AmberContainer
    else -> AmberAccent to AmberContainer
  }

  NeonGlowCard(
    cornerRadius = 14.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = DeepNeonBlueFill,
      ) {
        Icon(
          imageVector = if (isDeposit) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
          contentDescription = request.type,
          tint = if (isDeposit) ElectricCyan else ElectricCyanBright,
          modifier = Modifier.padding(10.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = if (isDeposit) "Deposit" else "Withdrawal",
          style = MaterialTheme.typography.titleSmall,
          color = Color.White,
        )
        val refLabel = if (isDeposit) {
          "UTR: ${request.utr_reference ?: "-"}"
        } else {
          "UPI: ${request.upi_id ?: "-"}"
        }
        Text(
          text = refLabel,
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
        Text(
          text = formatIsoTimestamp(request.created_at),
          style = MaterialTheme.typography.bodySmall,
          color = TextMuted,
        )
      }

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = "${if (isDeposit) "+" else "-"}${formatCurrency(request.amount)}",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (isDeposit) EmeraldVerified else Color.White,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = statusBg,
        ) {
          Text(
            text = request.status.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
