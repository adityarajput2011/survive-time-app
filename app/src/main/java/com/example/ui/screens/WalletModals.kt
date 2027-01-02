package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.ActionBlueEnd
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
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
  val parsedAmount = amountText.trim().toDoubleOrNull()
  val isAmountValid = parsedAmount != null &&
    parsedAmount.isFinite() &&
    WalletRules.isValidWithdrawAmount(parsedAmount, minWithdrawInr, maxWithdrawInr) &&
    parsedAmount <= withdrawableBalance + 0.001
  val canConfirm = !isSubmitting && isAmountValid

  Dialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      dismissOnBackPress = !isSubmitting,
      dismissOnClickOutside = !isSubmitting,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.78f))
        .clickable(
          enabled = !isSubmitting,
          indication = null,
          interactionSource = remember { MutableInteractionSource() },
          onClick = { if (!isSubmitting) onDismiss() },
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
            Text(
              text = "Amount is held from your Winnings balance immediately and refunded automatically if rejected.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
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
                onClick = { if (!isSubmitting) onSelectMethod(WithdrawMethod.UPI) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("withdraw_method_upi"),
              )
              WithdrawMethodCard(
                label = "Redeem",
                icon = Icons.Filled.CardGiftcard,
                selected = method == WithdrawMethod.REDEEM,
                accentColor = AmberAccent,
                selectedFill = AmberContainer.copy(alpha = 0.85f),
                glowColor = AmberAccent.copy(alpha = 0.38f),
                onClick = { if (!isSubmitting) onSelectMethod(WithdrawMethod.REDEEM) },
                darkIconBadge = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("withdraw_method_redeem"),
              )
            }
          }

          NeonOutlinedTextField(
            value = amountText,
            onValueChange = { if (!isSubmitting) onAmountChange(it) },
            enabled = !isSubmitting,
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
              onValueChange = { if (!isSubmitting) onUpiIdChange(it) },
              enabled = !isSubmitting,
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
                onValueChange = { if (!isSubmitting) onEmailChange(it) },
                enabled = !isSubmitting,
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
              onClick = { if (canConfirm) onConfirm() },
              enabled = canConfirm,
              shape = RoundedCornerShape(10.dp),
              color = if (canConfirm) DeepNeonBlueFill else DeepNeonBlueFill.copy(alpha = 0.45f),
              border = BorderStroke(1.2.dp, if (canConfirm) ElectricCyanNeon else ElectricCyanNeon.copy(alpha = 0.35f)),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .neonOuterGlow(
                  glowColor = ElectricCyanNeon.copy(alpha = if (canConfirm) 0.34f else 0.10f),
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
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      strokeWidth = 2.dp,
                      color = ElectricCyanNeon,
                    )
                    Text(
                      text = "Submitting...",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                  }
                } else {
                  Text(
                    text = "Confirm",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (canConfirm) Color.White else TextSecondary,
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
  darkIconBadge: Boolean = false,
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
            spread = 2.5.dp,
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
      if (darkIconBadge) {
        Surface(
          shape = RoundedCornerShape(7.dp),
          color = if (selected) GoldPodium else ElectricCyanNeon.copy(alpha = 0.85f),
          border = BorderStroke(
            width = 1.dp,
            color = if (selected) AmberAccent else ElectricCyanNeon,
          ),
          modifier = Modifier.size(24.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = label,
              tint = PureBlack,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      } else {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = if (selected) accentColor else ElectricCyanBright.copy(alpha = 0.72f),
          modifier = Modifier.size(17.dp),
        )
      }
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
  val payeeInitial = effectivePayeeTitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

  // Locked palette tokens for the #040D14 / #081A26 & #00D8FF QR deposit modal
  val modalBg = PureBlack
  val qrCardBg = NeonCard
  val recessedBg = NeonInputFill
  val cyanAccent = ElectricCyanNeon
  val cyanMuted = cyanAccent.copy(alpha = 0.28f)
  val dividerColor = cyanAccent.copy(alpha = 0.16f)

  var copiedRecently by remember { mutableStateOf(false) }
  var isInputFocused by remember { mutableStateOf(false) }
  var remainingMs by remember(draft.expiresAtEpochMs) {
    mutableLongStateOf((draft.expiresAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L))
  }

  LaunchedEffect(draft.expiresAtEpochMs) {
    while (true) {
      val diffMs = (draft.expiresAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
      remainingMs = diffMs
      if (diffMs <= 0L) break
      delay(500L)
    }
  }

  LaunchedEffect(copiedRecently) {
    if (copiedRecently) {
      delay(2000L)
      copiedRecently = false
    }
  }

  val remainingSeconds = remainingMs / 1000L
  val minutes = remainingSeconds / 60L
  val seconds = remainingSeconds % 60L
  val timerLabel = String.format("%02d:%02d", minutes, seconds)
  val isExpired = remainingMs <= 0L
  val rawProgress = (remainingMs.toFloat() / WalletRules.DEPOSIT_SESSION_DURATION_MS.toFloat()).coerceIn(0f, 1f)
  val animatedProgress by animateFloatAsState(
    targetValue = rawProgress,
    animationSpec = tween(durationMillis = 450, easing = LinearEasing),
    label = "deposit_timer_progress",
  )

  val last4Digits = draft.last4Digits.filter(Char::isDigit).take(4)
  val isValidDigits = last4Digits.length == 4
  val canSubmit = isValidDigits && !isSubmitting

  Dialog(
    onDismissRequest = onDismissKeepDraft,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
      dismissOnBackPress = true,
      dismissOnClickOutside = true,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.88f))
        .imePadding()
        .clickable(
          indication = null,
          interactionSource = remember { MutableInteractionSource() },
          onClick = onDismissKeepDraft,
        )
        .padding(horizontal = 16.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 430.dp)
          .neonOuterGlow(
            glowColor = cyanAccent.copy(alpha = 0.24f),
            cornerRadius = 24.dp,
            spread = 4.dp,
            layers = 3,
          )
          .clip(RoundedCornerShape(24.dp))
          .background(modalBg)
          .border(1.dp, cyanAccent.copy(alpha = 0.62f), RoundedCornerShape(24.dp))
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
            .padding(horizontal = 20.dp, vertical = 18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          // 1. Payee Header Bar
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(CircleShape)
                  .background(cyanAccent.copy(alpha = 0.14f))
                  .border(1.dp, cyanAccent.copy(alpha = 0.58f), CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = payeeInitial,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                  ),
                  color = cyanAccent,
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                  text = "PAYEE NAME",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                  ),
                  color = TextSecondary,
                  maxLines = 1,
                )
                Text(
                  text = effectivePayeeTitle,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                  ),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            IconButton(
              onClick = onDismissKeepDraft,
              modifier = Modifier
                .size(48.dp)
                .testTag("qr_deposit_close_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close and save deposit draft",
                tint = TextSecondary,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          HorizontalDivider(thickness = 1.dp, color = dividerColor)

          // 2. Amount & Countdown Timer Row + Thin Cyan Progress Bar
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = buildAnnotatedString {
                  withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
                    append("Scan to pay ")
                  }
                  withStyle(
                    SpanStyle(
                      color = cyanAccent,
                      fontWeight = FontWeight.ExtraBold,
                      fontFeatureSettings = "tnum",
                    )
                  ) {
                    append("₹${draft.amount}")
                  }
                },
                style = MaterialTheme.typography.titleLarge.copy(
                  fontSize = 21.sp,
                  fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 8.dp)
                  .testTag("qr_deposit_amount_title"),
              )

              Surface(
                onClick = { if (isExpired) onRefreshTimer() },
                shape = RoundedCornerShape(999.dp),
                color = if (isExpired) AmberContainer else cyanAccent.copy(alpha = 0.12f),
                border = BorderStroke(
                  width = 1.dp,
                  color = if (isExpired) AmberWarm.copy(alpha = 0.72f) else cyanAccent.copy(alpha = 0.72f),
                ),
                modifier = Modifier
                  .neonOuterGlow(
                    glowColor = if (isExpired) AmberWarm.copy(alpha = 0.22f) else cyanAccent.copy(alpha = 0.28f),
                    cornerRadius = 999.dp,
                    spread = 2.5.dp,
                    layers = 2,
                  )
                  .testTag("qr_deposit_timer"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = "Payment timer",
                    tint = if (isExpired) AmberWarm else cyanAccent,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = if (isExpired) "00:00" else timerLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.sp,
                      fontFeatureSettings = "tnum",
                      letterSpacing = 0.4.sp,
                    ),
                    color = if (isExpired) AmberWarm else cyanAccent,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
            }

            // Thin electric cyan countdown progress bar
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(3.5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(cyanAccent.copy(alpha = 0.14f)),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxHeight()
                  .fillMaxWidth(fraction = if (isExpired) 1f else animatedProgress)
                  .clip(RoundedCornerShape(999.dp))
                  .background(
                    if (isExpired) AmberWarm.copy(alpha = 0.72f) else cyanAccent
                  ),
              )
            }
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
                  color = if (isSelected) cyanAccent.copy(alpha = 0.14f) else qrCardBg,
                  border = BorderStroke(
                    width = if (isSelected) 1.3.dp else 1.dp,
                    color = if (isSelected) cyanAccent else cyanMuted,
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
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      ),
                      color = if (isSelected) cyanAccent else TextSecondary,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }

          // 3. Elevated Dark QR Card (high-contrast white QR container + copyable UPI ID box)
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = qrCardBg,
            border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.30f)),
            modifier = Modifier
              .fillMaxWidth()
              .neonOuterGlow(
                glowColor = cyanAccent.copy(alpha = 0.12f),
                cornerRadius = 18.dp,
                spread = 2.5.dp,
                layers = 2,
              ),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              // Crisp white QR code container bordered in electric cyan for reliable scanning
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.84f)
                  .widthIn(max = 228.dp)
                  .aspectRatio(1f)
                  .neonOuterGlow(
                    glowColor = cyanAccent.copy(alpha = 0.18f),
                    cornerRadius = 16.dp,
                    spread = 2.5.dp,
                    layers = 2,
                  )
                  .clip(RoundedCornerShape(16.dp))
                  .background(Color.White)
                  .border(1.5.dp, cyanAccent.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                  .padding(12.dp),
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
                      .testTag("qr_deposit_image"),
                  )
                } else {
                  Image(
                    painter = painterResource(id = R.drawable.img_deposit_qr),
                    contentDescription = "UPI QR scanner code for $effectivePayeeTitle",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                      .fillMaxSize()
                      .testTag("qr_deposit_image"),
                  )
                }
              }

              // Recessed copyable UPI ID row
              Surface(
                onClick = {
                  clipboardManager.setText(AnnotatedString(effectiveUpiId))
                  copiedRecently = true
                  onCopiedUpi("UPI ID copied: $effectiveUpiId")
                },
                shape = RoundedCornerShape(12.dp),
                color = recessedBg,
                border = BorderStroke(
                  width = 1.dp,
                  color = if (copiedRecently) cyanAccent else cyanAccent.copy(alpha = 0.28f),
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 56.dp)
                  .testTag("qr_deposit_copy_upi_button"),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    Text(
                      text = "UPI ID",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                      ),
                      color = TextSecondary,
                      maxLines = 1,
                    )
                    Text(
                      text = effectiveUpiId,
                      style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                      ),
                      color = cyanAccent,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.testTag("qr_deposit_upi_id"),
                    )
                  }

                  Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = if (copiedRecently) Icons.Filled.Check else Icons.Filled.ContentCopy,
                      contentDescription = "Copy UPI ID",
                      tint = cyanAccent,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }

          // 4. Recessed Transaction Last-4 Digits Input + Helper Caption
          Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val inputBorderColor = when {
              isValidDigits -> cyanAccent.copy(alpha = 0.85f)
              isInputFocused -> cyanAccent.copy(alpha = 0.72f)
              else -> cyanAccent.copy(alpha = 0.28f)
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = qrCardBg,
              border = BorderStroke(1.dp, inputBorderColor),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.ReceiptLong,
                  contentDescription = null,
                  tint = cyanAccent,
                  modifier = Modifier.size(22.dp),
                )

                Box(
                  modifier = Modifier.weight(1f),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  if (last4Digits.isEmpty()) {
                    Text(
                      text = "Last 4 Digits of Transaction ID",
                      style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                      ),
                      color = TextSecondary,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  BasicTextField(
                    value = last4Digits,
                    onValueChange = { raw ->
                      onLast4Change(raw.filter(Char::isDigit).take(4))
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                      color = Color.White,
                      fontSize = 17.sp,
                      fontWeight = FontWeight.Bold,
                      fontFeatureSettings = "tnum",
                      letterSpacing = 1.6.sp,
                    ),
                    cursorBrush = SolidColor(cyanAccent),
                    keyboardOptions = KeyboardOptions(
                      keyboardType = KeyboardType.Number,
                      imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier
                      .fillMaxWidth()
                      .onFocusChanged { isInputFocused = it.isFocused }
                      .testTag("qr_deposit_last4_input"),
                  )
                }

                if (isValidDigits) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "4 digits entered",
                    tint = cyanAccent,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }

            Text(
              text = "${last4Digits.length}/4 digits • Exact submission date & time recorded on submit.",
              style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                fontFeatureSettings = "tnum",
              ),
              color = if (isValidDigits) cyanAccent else TextSecondary,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .testTag("qr_deposit_digit_counter"),
            )
          }

          // Expired Timer Retry Banner
          if (isExpired) {
            Surface(
              onClick = onRefreshTimer,
              shape = RoundedCornerShape(12.dp),
              color = AmberContainer,
              border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("qr_deposit_restart_timer_button"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
              shape = RoundedCornerShape(12.dp),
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

          // 5. Full-width Action Blue Glow Primary CTA
          val ctaBrush = if (canSubmit) {
            Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd))
          } else {
            Brush.horizontalGradient(listOf(NeonCard, NeonInputFill))
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .then(
                if (canSubmit) {
                  Modifier.neonOuterGlow(
                    glowColor = ActionBlueStart.copy(alpha = 0.34f),
                    cornerRadius = 14.dp,
                    spread = 4.dp,
                    layers = 2,
                  )
                } else {
                  Modifier
                }
              )
              .clip(RoundedCornerShape(14.dp))
              .background(ctaBrush)
              .border(
                width = 1.dp,
                color = if (canSubmit) ActionBlueEnd else cyanAccent.copy(alpha = 0.18f),
                shape = RoundedCornerShape(14.dp),
              )
              .clickable(enabled = canSubmit, onClick = onSubmit)
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag("qr_deposit_submit_button"),
            contentAlignment = Alignment.Center,
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.2.dp,
                color = cyanAccent,
              )
            } else {
              Text(
                text = "Submit Deposit",
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.5.sp,
                  letterSpacing = 0.3.sp,
                ),
                color = if (canSubmit) TextPrimary else TextMuted,
              )
            }
          }

          // 6. Footer Note
          Text(
            text = "Closing this window keeps your ₹${draft.amount} deposit form ready in My Wallet.",
            style = MaterialTheme.typography.bodySmall.copy(
              fontSize = 12.sp,
              lineHeight = 17.sp,
              fontFeatureSettings = "tnum",
            ),
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
          )
        }
      }
    }
  }
}
