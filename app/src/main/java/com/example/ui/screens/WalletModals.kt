package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PendingDepositDraft
import com.example.data.model.AppConfig
import com.example.data.model.DEFAULT_FALLBACK_UPI
import com.example.data.repository.WalletRules
import com.example.data.repository.WithdrawMethod
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.neonOuterGlow
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun WithdrawWinningsModal(
  withdrawableBalance: Double,
  method: WithdrawMethod,
  amountText: String,
  upiId: String,
  deliveryEmail: String,
  minWithdrawInr: Int = WalletRules.WITHDRAW_MIN_INR,
  maxWithdrawInr: Int = WalletRules.WITHDRAW_MAX_INR,
  isSubmitting: Boolean,
  errorMessage: String?,
  onSelectMethod: (WithdrawMethod) -> Unit,
  onAmountChange: (String) -> Unit,
  onUpiIdChange: (String) -> Unit,
  onEmailChange: (String) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnBackPress = true,
      dismissOnClickOutside = true,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.78f))
        .clickable(
          indication = null,
          interactionSource = remember { MutableInteractionSource() },
          onClick = onDismiss,
        )
        .padding(horizontal = 20.dp, vertical = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      NeonGlowCard(
        cornerRadius = 18.dp,
        borderColor = ElectricCyanNeon.copy(alpha = 0.75f),
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 420.dp)
          .clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = {},
          )
          .testTag("withdraw_modal"),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Withdraw Winnings",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
            Text(
              text = "Withdrawable Winning Balance: ${formatCurrency(withdrawableBalance)}",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = GoldPodium,
              modifier = Modifier.testTag("withdraw_withdrawable_balance"),
            )
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "WITHDRAWAL METHOD",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = ElectricCyanBright,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              WithdrawMethodCard(
                label = "UPI",
                icon = Icons.Filled.Payments,
                selected = method == WithdrawMethod.UPI,
                accentColor = ElectricCyanNeon,
                selectedFill = DeepNeonBlueFill,
                glowColor = ElectricCyanNeon.copy(alpha = 0.35f),
                onClick = { onSelectMethod(WithdrawMethod.UPI) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("withdraw_method_upi"),
              )
              WithdrawMethodCard(
                label = "Redeem",
                icon = Icons.Filled.ConfirmationNumber,
                selected = method == WithdrawMethod.REDEEM,
                accentColor = AmberAccent,
                selectedFill = AmberContainer.copy(alpha = 0.85f),
                glowColor = AmberAccent.copy(alpha = 0.38f),
                onClick = { onSelectMethod(WithdrawMethod.REDEEM) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("withdraw_method_redeem"),
              )
            }
          }

          NeonOutlinedTextField(
            value = amountText,
            onValueChange = onAmountChange,
            label = { Text("Amount (Min ₹$minWithdrawInr - Max ₹$maxWithdrawInr)") },
            placeholder = { Text(minWithdrawInr.toString()) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Decimal,
              imeAction = ImeAction.Next,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("withdraw_amount_input"),
          )

          if (method == WithdrawMethod.UPI) {
            NeonOutlinedTextField(
              value = upiId,
              onValueChange = onUpiIdChange,
              placeholder = { Text("UPI ID (e.g. player@upi)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("withdraw_upi_input"),
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              NeonOutlinedTextField(
                value = deliveryEmail,
                onValueChange = onEmailChange,
                placeholder = { Text("Delivery Email for Redeem Code") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Email,
                    contentDescription = null,
                    tint = AmberAccent,
                    modifier = Modifier.size(18.dp),
                  )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Email,
                  imeAction = ImeAction.Done,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("withdraw_redeem_email_input"),
              )
              Text(
                text = "Redeem code is sent here & visible in Wallet once approved.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 2.dp),
              )
            }
          }

          AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = AmberContainer,
              border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("withdraw_modal_error"),
            ) {
              Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = AmberWarm,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = onDismiss,
              enabled = !isSubmitting,
              shape = RoundedCornerShape(10.dp),
              color = Color.Transparent,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("withdraw_cancel_button"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
              ) {
                Text(
                  text = "Cancel",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = Color.White,
                )
              }
            }

            Spacer(modifier = Modifier.size(10.dp))

            Surface(
              onClick = onConfirm,
              enabled = !isSubmitting,
              shape = RoundedCornerShape(10.dp),
              color = DeepNeonBlueFill,
              border = BorderStroke(1.2.dp, ElectricCyanNeon),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .neonOuterGlow(
                  glowColor = ElectricCyanNeon.copy(alpha = 0.34f),
                  cornerRadius = 10.dp,
                  spread = 3.5.dp,
                  layers = 2,
                )
                .testTag("withdraw_confirm_button"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
              ) {
                if (isSubmitting) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = ElectricCyanNeon,
                  )
                } else {
                  Text(
                    text = "Confirm",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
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

@Composable
private fun WithdrawMethodCard(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  accentColor: Color,
  selectedFill: Color,
  glowColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (selected) selectedFill else NeonInputFill,
    border = BorderStroke(
      width = if (selected) 1.2.dp else 1.dp,
      color = if (selected) accentColor else NeonCardBorder.copy(alpha = 0.45f),
    ),
    modifier = modifier
      .heightIn(min = 48.dp)
      .then(
        if (selected) {
          Modifier.neonOuterGlow(
            glowColor = glowColor,
            cornerRadius = 10.dp,
            spread = 3.5.dp,
            layers = 2,
          )
        } else {
          Modifier
        }
      ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Start,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) accentColor else ElectricCyanBright.copy(alpha = 0.72f),
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.size(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        ),
        color = if (selected) Color.White else TextSecondary,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun QrDepositModal(
  draft: PendingDepositDraft,
  appConfig: AppConfig = AppConfig.DEFAULT,
  isSubmitting: Boolean,
  errorMessage: String?,
  onLast4Change: (String) -> Unit,
  onRefreshTimer: () -> Unit,
  onSubmit: () -> Unit,
  onCopiedUpi: (String) -> Unit,
  onDismissKeepDraft: () -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current
  val activeSlots = appConfig.activeQrSlots
  var selectedSlotIndex by remember(activeSlots.size) { mutableStateOf(0) }
  val selectedSlot = activeSlots.getOrNull(selectedSlotIndex.coerceIn(0, (activeSlots.size - 1).coerceAtLeast(0)))
  val effectiveUpiId = selectedSlot?.upiId?.trim()?.takeIf { it.contains("@") && it.length >= 5 }
    ?: appConfig.effectiveUpiId.ifBlank { DEFAULT_FALLBACK_UPI }
  val effectiveQrImageUrl = selectedSlot?.imageUrl.orEmpty()
  val effectivePayeeTitle = selectedSlot?.label?.takeIf { it.isNotBlank() } ?: WalletRules.DEPOSIT_PAYEE_NAME
  var copiedRecently by remember { mutableStateOf(false) }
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

  LaunchedEffect(copiedRecently) {
    if (copiedRecently) {
      delay(2000L)
      copiedRecently = false
    }
  }

  val minutes = remainingSeconds / 60L
  val seconds = remainingSeconds % 60L
  val timerLabel = String.format("%d:%02d", minutes, seconds)
  val isExpired = remainingSeconds <= 0L
  val last4Digits = draft.last4Digits.filter(Char::isDigit).take(4)
  val canSubmit = last4Digits.length == 4 && !isSubmitting

  Dialog(
    onDismissRequest = onDismissKeepDraft,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnBackPress = true,
      dismissOnClickOutside = true,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.82f))
        .clickable(
          indication = null,
          interactionSource = remember { MutableInteractionSource() },
          onClick = onDismissKeepDraft,
        )
        .padding(horizontal = 16.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      NeonGlowCard(
        cornerRadius = 20.dp,
        borderColor = ElectricCyanNeon.copy(alpha = 0.78f),
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 460.dp)
          .clickable(
            indication = null,
            interactionSource = remember { MutableInteractionSource() },
            onClick = {},
          )
          .testTag("qr_deposit_modal"),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
              ) {
                Icon(
                  imageVector = Icons.Filled.QrCode2,
                  contentDescription = null,
                  tint = ElectricCyanNeon,
                  modifier = Modifier
                    .padding(8.dp)
                    .size(20.dp),
                )
              }
              Column {
                Text(
                  text = effectivePayeeTitle,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "UPI QR Deposit",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextSecondary,
                )
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Surface(
                onClick = { if (isExpired) onRefreshTimer() },
                shape = RoundedCornerShape(10.dp),
                color = if (isExpired) AmberContainer else DeepNeonBlueFill,
                border = BorderStroke(
                  1.dp,
                  if (isExpired) AmberWarm.copy(alpha = 0.7f) else ElectricCyanNeon.copy(alpha = 0.65f),
                ),
                modifier = Modifier.testTag("qr_deposit_timer"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = "Payment timer",
                    tint = if (isExpired) AmberWarm else ElectricCyanNeon,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = if (isExpired) "0:00" else timerLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isExpired) AmberWarm else ElectricCyanBright,
                  )
                }
              }

              IconButton(
                onClick = onDismissKeepDraft,
                modifier = Modifier.testTag("qr_deposit_close_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Close and save deposit draft",
                  tint = Color.White,
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeonInputFill,
            border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Scan to pay ₹${draft.amount}",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = ElectricCyanNeon,
              textAlign = TextAlign.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 12.dp)
                .testTag("qr_deposit_amount_title"),
            )
          }

          if (activeSlots.size > 1) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              activeSlots.forEachIndexed { index, slot ->
                val isSelected = index == selectedSlotIndex
                Surface(
                  onClick = { selectedSlotIndex = index },
                  shape = RoundedCornerShape(10.dp),
                  color = if (isSelected) DeepNeonBlueFill else NeonInputFill,
                  border = BorderStroke(
                    width = if (isSelected) 1.4.dp else 1.dp,
                    color = if (isSelected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.5f),
                  ),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("qr_slot_chip_$index"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  ) {
                    Text(
                      text = slot.label,
                      style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                      ),
                      color = if (isSelected) ElectricCyanBright else TextSecondary,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }

          // Live Firestore QR slot image when configured, otherwise bundled QR scanner graphic
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 248.dp)
              .aspectRatio(267f / 274f)
              .clip(RoundedCornerShape(16.dp))
              .background(Color(0xFF02070E))
              .padding(2.dp),
            contentAlignment = Alignment.Center,
          ) {
            if (effectiveQrImageUrl.isNotBlank()) {
              AsyncImage(
                model = effectiveQrImageUrl,
                contentDescription = "UPI QR scanner code for $effectivePayeeTitle",
                placeholder = painterResource(id = R.drawable.img_deposit_qr),
                error = painterResource(id = R.drawable.img_deposit_qr),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(14.dp))
                  .testTag("qr_deposit_image"),
              )
            } else {
              Image(
                painter = painterResource(id = R.drawable.img_deposit_qr),
                contentDescription = "UPI QR scanner code for $effectivePayeeTitle",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(14.dp))
                  .testTag("qr_deposit_image"),
              )
            }
          }

          // Copyable UPI ID row below the QR card
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeonInputFill,
            border = BorderStroke(1.dp, NeonCardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "UPI ID",
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                )
                Text(
                  text = effectiveUpiId,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("qr_deposit_upi_id"),
                )
              }

              Surface(
                onClick = {
                  clipboardManager.setText(AnnotatedString(effectiveUpiId))
                  copiedRecently = true
                  onCopiedUpi("UPI ID copied: $effectiveUpiId")
                },
                shape = RoundedCornerShape(10.dp),
                color = if (copiedRecently) EmeraldContainer else DeepNeonBlueFill,
                border = BorderStroke(
                  1.dp,
                  if (copiedRecently) EmeraldVerified.copy(alpha = 0.7f) else ElectricCyanNeon.copy(alpha = 0.75f),
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("qr_deposit_copy_upi_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = if (copiedRecently) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = "Copy UPI ID",
                    tint = if (copiedRecently) EmeraldVerified else ElectricCyanNeon,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = if (copiedRecently) "Copied" else "Copy",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (copiedRecently) EmeraldVerified else ElectricCyanBright,
                  )
                }
              }
            }
          }

          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Last 4 Digits of Transaction ID",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (last4Digits.length == 4) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "4 digits entered",
                    tint = EmeraldVerified,
                    modifier = Modifier.size(14.dp),
                  )
                }
                Text(
                  text = "${last4Digits.length}/4 digits",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (last4Digits.length == 4) EmeraldVerified else ElectricCyanBright,
                  modifier = Modifier.testTag("qr_deposit_digit_counter"),
                )
              }
            }
            NeonOutlinedTextField(
              value = last4Digits,
              onValueChange = onLast4Change,
              placeholder = { Text("Enter 4 digits (e.g. 4821)") },
              trailingIcon = if (last4Digits.length == 4) {
                {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Valid transaction digits",
                    tint = EmeraldVerified,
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
                .testTag("qr_deposit_last4_input"),
            )
          }

          if (isExpired) {
            Surface(
              onClick = onRefreshTimer,
              shape = RoundedCornerShape(10.dp),
              color = AmberContainer,
              border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.6f)),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("qr_deposit_restart_timer_button"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                Text(
                  text = "QR session expired • Tap to start a fresh 5:00 timer",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = AmberWarm,
                  textAlign = TextAlign.Center,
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
                .testTag("qr_deposit_error"),
            ) {
              Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = AmberWarm,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          NeonPrimaryCtaButton(
            onClick = onSubmit,
            enabled = canSubmit,
            isLoading = isSubmitting,
            cornerRadius = 12.dp,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("qr_deposit_submit_button"),
          ) {
            Text(
              text = "Submit Deposit",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.VerifiedUser,
              contentDescription = null,
              tint = TextMuted,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Closing this window keeps your ₹${draft.amount} deposit draft saved.",
              style = MaterialTheme.typography.bodySmall,
              color = TextMuted,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }
  }
}
