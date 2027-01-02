package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.neonInputFieldColors
import com.example.ui.components.neonOuterGlow
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueContainer
import com.example.ui.theme.VerifiedBlueGlow
import com.example.ui.viewmodel.AuthUiState
import kotlinx.coroutines.delay

enum class PasswordRecoveryTab {
  GMAIL_RESET,
  CHANGE_PASSWORD,
}

@Composable
fun ForgotChangePasswordCardContent(
  authState: AuthUiState,
  initialMobile: String,
  onBackToLogin: () -> Unit,
  onLookupMaskedEmail: (mobile: String) -> Unit,
  onSendResetLink: (mobileOrEmail: String) -> Unit,
  onChangePassword: (
    mobile: String,
    optionalEmail: String,
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    onSuccess: () -> Unit,
  ) -> Unit,
  onClearMessages: () -> Unit,
) {
  BackHandler(onBack = onBackToLogin)

  var activeTab by rememberSaveable { mutableStateOf(PasswordRecoveryTab.GMAIL_RESET) }
  var mobileInput by rememberSaveable { mutableStateOf(initialMobile) }
  var currentPassword by rememberSaveable { mutableStateOf("") }
  var optionalEmail by rememberSaveable { mutableStateOf("") }
  var newPassword by rememberSaveable { mutableStateOf("") }
  var confirmPassword by rememberSaveable { mutableStateOf("") }
  var showCurrentPassword by rememberSaveable { mutableStateOf(false) }
  var showNewPassword by rememberSaveable { mutableStateOf(false) }
  var localValidationError by rememberSaveable { mutableStateOf<String?>(null) }

  val digits10 = mobileInput.filter(Char::isDigit).let {
    when {
      it.length == 12 && it.startsWith("91") -> it.drop(2)
      it.length == 11 && it.startsWith("0") -> it.drop(1)
      it.length > 10 -> it.takeLast(10)
      else -> it
    }
  }

  // Debounced masked email lookup whenever a valid 10-digit mobile number is entered
  LaunchedEffect(digits10) {
    delay(320L)
    onLookupMaskedEmail(digits10)
  }

  Column(
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("forgot_password_card"),
  ) {
    // Header Row: amber icon + "FORGOT / CHANGE PASSWORD" + "<- Login"
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = Icons.Filled.History,
          contentDescription = null,
          tint = AmberWarm,
          modifier = Modifier.size(19.dp),
        )
        Text(
          text = "FORGOT / CHANGE PASSWORD",
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
          ),
          color = AmberWarm,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable {
            onClearMessages()
            onBackToLogin()
          }
          .padding(horizontal = 6.dp, vertical = 10.dp)
          .testTag("forgot_back_to_login_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back to Login",
          tint = ElectricCyanNeon,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = "Login",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = ElectricCyanNeon,
        )
      }
    }

    // Shared Mobile Number Input
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(
        text = "MOBILE NUMBER",
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.9.sp,
        ),
        color = Color.White,
      )
      NeonOutlinedTextField(
        value = mobileInput,
        onValueChange = { next ->
          mobileInput = next
          localValidationError = null
        },
        placeholder = { Text("98765  43210", color = TextMuted) },
        leadingIcon = {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Smartphone,
              contentDescription = "Mobile Number",
              tint = ElectricCyanNeon,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "+91",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = Color.White,
            )
          }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
          keyboardType = KeyboardType.Phone,
          imeAction = ImeAction.Next,
        ),
        colors = neonInputFieldColors(),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("forgot_mobile_input"),
      )
    }

    // 2-Tab Segmented Switcher: GMAIL RESET | CHANGE PASSWORD
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(NeonInputFill)
        .padding(3.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      RecoveryTabSegment(
        label = "GMAIL RESET",
        selected = activeTab == PasswordRecoveryTab.GMAIL_RESET,
        onClick = {
          activeTab = PasswordRecoveryTab.GMAIL_RESET
          localValidationError = null
          onClearMessages()
        },
        modifier = Modifier
          .weight(1f)
          .testTag("recovery_tab_gmail_reset"),
      )
      RecoveryTabSegment(
        label = "CHANGE PASSWORD",
        selected = activeTab == PasswordRecoveryTab.CHANGE_PASSWORD,
        onClick = {
          activeTab = PasswordRecoveryTab.CHANGE_PASSWORD
          localValidationError = null
          onClearMessages()
        },
        modifier = Modifier
          .weight(1f)
          .testTag("recovery_tab_change_password"),
      )
    }

    // Inline Feedback Banners
    val activeError = localValidationError ?: authState.errorMessage
    AnimatedVisibility(visible = activeError != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = activeError.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = AmberWarm,
          )
          if (authState.showResetViaGmailShortcut && activeTab == PasswordRecoveryTab.CHANGE_PASSWORD) {
            OutlinedButton(
              onClick = {
                activeTab = PasswordRecoveryTab.GMAIL_RESET
                localValidationError = null
                onClearMessages()
                if (digits10.length == 10) {
                  onLookupMaskedEmail(digits10)
                }
              },
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, ElectricCyanNeon),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("shortcut_reset_via_gmail_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Email,
                contentDescription = null,
                tint = ElectricCyanNeon,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Reset via Gmail Link",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ElectricCyanNeon,
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(visible = authState.infoMessage != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = VerifiedBlueContainer,
        border = BorderStroke(1.dp, VerifiedBlue.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = authState.infoMessage.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = VerifiedBlue,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    if (activeTab == PasswordRecoveryTab.GMAIL_RESET) {
      // Info box with live masked Gmail preview
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = NeonInputFill,
        border = BorderStroke(1.dp, NeonCardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Enter your 10-digit mobile number above. We automatically match your registered Gmail and send a password reset link.",
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
            color = TextSecondary,
          )
          when {
            authState.isLookingUpEmail -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 2.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(14.dp),
                  strokeWidth = 2.dp,
                  color = ElectricCyanNeon,
                )
                Text(
                  text = "Checking registered Gmail...",
                  style = MaterialTheme.typography.labelSmall,
                  color = ElectricCyanBright,
                )
              }
            }
            !authState.maskedMatchedEmail.isNullOrBlank() -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                  .padding(top = 2.dp)
                  .testTag("matched_masked_email_preview"),
              ) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "Matched",
                  tint = VerifiedBlue,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Matched Gmail: ${authState.maskedMatchedEmail}",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = VerifiedBlue,
                )
              }
            }
            digits10.length == 10 && !authState.emailLookupError.isNullOrBlank() -> {
              Text(
                text = authState.emailLookupError,
                style = MaterialTheme.typography.labelSmall,
                color = AmberWarm,
                modifier = Modifier.padding(top = 2.dp),
              )
            }
          }
        }
      }

      // Amber-Gold CTA: "Find Gmail & Send Reset Link"
      val amberBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFFFAD155), Color(0xFFF5B83D))
      )
      Surface(
        onClick = {
          localValidationError = null
          if (digits10.length != 10) {
            localValidationError = "Enter a valid 10-digit Indian mobile number."
          } else {
            onSendResetLink(digits10)
          }
        },
        enabled = !authState.isSubmitting,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color(0xFFFDE68A).copy(alpha = 0.65f)),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .neonOuterGlow(
            glowColor = AmberWarm.copy(alpha = 0.25f),
            cornerRadius = 14.dp,
            spread = 4.dp,
            layers = 2,
          )
          .testTag("send_gmail_reset_button"),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(amberBrush)
            .padding(horizontal = 16.dp, vertical = 12.dp),
          contentAlignment = Alignment.Center,
        ) {
          if (authState.isSubmitting) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = Color.White,
              strokeWidth = 2.2.dp,
            )
          } else {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Email,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Find Gmail & Send Reset Link",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
              )
            }
          }
        }
      }
    } else {
      // CHANGE PASSWORD TAB inside crisp 1px cyan sub-card
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = NeonCard,
        border = BorderStroke(1.dp, NeonCardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          val maskedPhoneDisplay = if (digits10.length == 10) {
            "+91 ${digits10.take(2)}••••••${digits10.takeLast(2)}"
          } else {
            "+91 ••••••••••"
          }
          Text(
            text = "Update password directly & sync your Gmail for $maskedPhoneDisplay",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
          )

          // Current Password
          NeonOutlinedTextField(
            value = currentPassword,
            onValueChange = {
              currentPassword = it
              localValidationError = null
            },
            placeholder = { Text("Current Password", color = TextMuted) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Current Password",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(18.dp),
              )
            },
            trailingIcon = {
              IconButton(onClick = { showCurrentPassword = !showCurrentPassword }) {
                Icon(
                  imageVector = if (showCurrentPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (showCurrentPassword) "Hide password" else "Show password",
                  tint = TextSecondary,
                )
              }
            },
            singleLine = true,
            visualTransformation = if (showCurrentPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Next,
            ),
            colors = neonInputFieldColors(
              focusedContainerColor = PureBlack,
              unfocusedContainerColor = PureBlack,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("change_current_password_input"),
          )

          // Registered Gmail (Optional if linked)
          NeonOutlinedTextField(
            value = optionalEmail,
            onValueChange = {
              optionalEmail = it
              localValidationError = null
            },
            placeholder = {
              Text(
                text = authState.maskedMatchedEmail?.let { "Linked: $it (Optional)" }
                  ?: "Registered Gmail (Optional if linked)",
                color = TextMuted,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Email,
                contentDescription = "Registered Gmail",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(18.dp),
              )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Next,
            ),
            colors = neonInputFieldColors(
              focusedContainerColor = PureBlack,
              unfocusedContainerColor = PureBlack,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("change_email_optional_input"),
          )

          // Create New Password
          NeonOutlinedTextField(
            value = newPassword,
            onValueChange = {
              newPassword = it
              localValidationError = null
            },
            placeholder = { Text("Create New Password", color = TextMuted) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Create New Password",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(18.dp),
              )
            },
            trailingIcon = {
              IconButton(onClick = { showNewPassword = !showNewPassword }) {
                Icon(
                  imageVector = if (showNewPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                  contentDescription = if (showNewPassword) "Hide password" else "Show password",
                  tint = TextSecondary,
                )
              }
            },
            singleLine = true,
            visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Next,
            ),
            colors = neonInputFieldColors(
              focusedContainerColor = PureBlack,
              unfocusedContainerColor = PureBlack,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("change_new_password_input"),
          )

          // Confirm New Password
          NeonOutlinedTextField(
            value = confirmPassword,
            onValueChange = {
              confirmPassword = it
              localValidationError = null
            },
            placeholder = { Text("Confirm New Password", color = TextMuted) },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Confirm New Password",
                tint = ElectricCyanNeon,
                modifier = Modifier.size(18.dp),
              )
            },
            singleLine = true,
            visualTransformation = if (showNewPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done,
            ),
            colors = neonInputFieldColors(
              focusedContainerColor = PureBlack,
              unfocusedContainerColor = PureBlack,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("change_confirm_password_input"),
          )

          // Electric Blue CTA Button: "Save New Password & Return to Login"
          val verifiedBlueBrush = Brush.horizontalGradient(
            colors = listOf(ActionBlueStart, VerifiedBlue)
          )
          Surface(
            onClick = {
              localValidationError = null
              when {
                digits10.length != 10 -> localValidationError = "Enter a valid 10-digit Indian mobile number."
                currentPassword.isBlank() -> localValidationError = "Enter your current password."
                newPassword.length < 6 -> localValidationError = "New password must be at least 6 characters."
                newPassword != confirmPassword -> localValidationError = "New password and Confirm password do not match."
                else -> {
                  onChangePassword(
                    digits10,
                    optionalEmail,
                    currentPassword,
                    newPassword,
                    confirmPassword,
                  ) {
                    onBackToLogin()
                  }
                }
              }
            },
            enabled = !authState.isSubmitting,
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.72f)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 52.dp)
              .neonOuterGlow(
                glowColor = VerifiedBlueGlow,
                cornerRadius = 14.dp,
                spread = 5.dp,
                layers = 3,
              )
              .testTag("change_password_submit_button"),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(verifiedBlueBrush)
                .padding(horizontal = 16.dp, vertical = 12.dp),
              contentAlignment = Alignment.Center,
            ) {
              if (authState.isSubmitting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  color = Color.White,
                  strokeWidth = 2.2.dp,
                )
              } else {
                Text(
                  text = "Save New Password & Return to Login",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ResetPasswordRecoveryCardContent(
  authState: AuthUiState,
  onSubmitNewPassword: (newPassword: String, confirmPassword: String, onSuccess: () -> Unit) -> Unit,
  onCancelRecovery: () -> Unit,
) {
  BackHandler(onBack = onCancelRecovery)

  var newPassword by rememberSaveable { mutableStateOf("") }
  var confirmPassword by rememberSaveable { mutableStateOf("") }
  var showPassword by rememberSaveable { mutableStateOf(false) }
  var localError by rememberSaveable { mutableStateOf<String?>(null) }

  Column(
    verticalArrangement = Arrangement.spacedBy(14.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("recovery_reset_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.LockReset,
          contentDescription = null,
          tint = ElectricCyanNeon,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "SET NEW PASSWORD",
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
          ),
          color = ElectricCyanNeon,
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable(onClick = onCancelRecovery)
          .padding(horizontal = 6.dp, vertical = 10.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back to Login",
          tint = TextSecondary,
          modifier = Modifier.size(15.dp),
        )
        Text("Login", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
      }
    }

    val errorMsg = localError ?: authState.errorMessage
    AnimatedVisibility(visible = errorMsg != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = errorMsg.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = AmberWarm,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    AnimatedVisibility(visible = authState.infoMessage != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = VerifiedBlueContainer,
        border = BorderStroke(1.dp, VerifiedBlue.copy(alpha = 0.8f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = authState.infoMessage.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = VerifiedBlue,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    NeonOutlinedTextField(
      value = newPassword,
      onValueChange = {
        newPassword = it
        localError = null
      },
      placeholder = { Text("Create New Password (6+ chars)", color = TextMuted) },
      leadingIcon = {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = "New Password",
          tint = ElectricCyanNeon,
          modifier = Modifier.size(18.dp),
        )
      },
      trailingIcon = {
        IconButton(onClick = { showPassword = !showPassword }) {
          Icon(
            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            contentDescription = if (showPassword) "Hide password" else "Show password",
            tint = TextSecondary,
          )
        }
      },
      singleLine = true,
      visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
      keyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        imeAction = ImeAction.Next,
      ),
      colors = neonInputFieldColors(focusedContainerColor = PureBlack, unfocusedContainerColor = PureBlack),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("recovery_new_password_input"),
    )

    NeonOutlinedTextField(
      value = confirmPassword,
      onValueChange = {
        confirmPassword = it
        localError = null
      },
      placeholder = { Text("Confirm New Password", color = TextMuted) },
      leadingIcon = {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = "Confirm New Password",
          tint = ElectricCyanNeon,
          modifier = Modifier.size(18.dp),
        )
      },
      singleLine = true,
      visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
      keyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Password,
        imeAction = ImeAction.Done,
      ),
      colors = neonInputFieldColors(focusedContainerColor = PureBlack, unfocusedContainerColor = PureBlack),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("recovery_confirm_password_input"),
    )

    val verifiedBlueBrush = Brush.horizontalGradient(
      colors = listOf(ActionBlueStart, VerifiedBlue)
    )
    Surface(
      onClick = {
        localError = null
        when {
          newPassword.length < 6 -> localError = "New password must be at least 6 characters."
          newPassword != confirmPassword -> localError = "New password and Confirm password do not match."
          else -> {
            onSubmitNewPassword(newPassword, confirmPassword) {
              newPassword = ""
              confirmPassword = ""
            }
          }
        }
      },
      enabled = !authState.isSubmitting,
      shape = RoundedCornerShape(14.dp),
      color = Color.Transparent,
      border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.72f)),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .neonOuterGlow(
          glowColor = VerifiedBlueGlow,
          cornerRadius = 14.dp,
          spread = 5.dp,
          layers = 3,
        )
        .testTag("recovery_submit_button"),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(verifiedBlueBrush)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (authState.isSubmitting) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = Color.White,
            strokeWidth = 2.2.dp,
          )
        } else {
          Text(
            text = "Update Password & Return to Login",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }
      }
    }
  }
}

@Composable
private fun RecoveryTabSegment(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9.dp),
    color = if (selected) DeepNeonBlueFill else Color.Transparent,
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 0.4.sp,
        ),
        color = if (selected) Color.White else TextMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .align(Alignment.Center)
          .padding(horizontal = 6.dp),
      )
      if (selected) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(2.5.dp)
            .background(ElectricCyan)
        )
      }
    }
  }
}
