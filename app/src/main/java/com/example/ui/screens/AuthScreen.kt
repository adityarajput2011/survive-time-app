package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.example.R
import com.example.data.model.AppConfig
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.neonInputFieldColors
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricSkyGlow
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AuthUiState

@Composable
fun AuthScreen(
  authState: AuthUiState,
  appConfig: AppConfig = AppConfig.DEFAULT,
  onSignIn: (mobileOrEmail: String, password: String) -> Unit,
  onSignUp: (
    phone: String,
    ign: String,
    uid: String,
    email: String,
    referralCode: String?,
    password: String,
  ) -> Unit,
  onForgotPassword: (emailOrMobile: String) -> Unit,
  onLookupMaskedEmail: (mobile: String) -> Unit,
  onChangePassword: (
    mobile: String,
    optionalEmail: String,
    currentPassword: String,
    newPassword: String,
    confirmPassword: String,
    onSuccess: () -> Unit,
  ) -> Unit,
  onCompleteRecovery: (
    newPassword: String,
    confirmPassword: String,
    onSuccess: () -> Unit,
  ) -> Unit,
  onCancelRecovery: () -> Unit,
  onClearMessages: () -> Unit,
) {
  var isSignUpMode by rememberSaveable { mutableStateOf(false) }
  var showForgotFlow by rememberSaveable { mutableStateOf(false) }

  // Login fields
  var loginMobile by rememberSaveable { mutableStateOf("") }
  var loginPassword by rememberSaveable { mutableStateOf("") }
  var loginPasswordVisible by rememberSaveable { mutableStateOf(false) }

  // Sign Up fields
  var signUpMobile by rememberSaveable { mutableStateOf("") }
  var signUpIgn by rememberSaveable { mutableStateOf("") }
  var signUpUid by rememberSaveable { mutableStateOf("") }
  var signUpEmail by rememberSaveable { mutableStateOf("") }
  var referralCode by rememberSaveable { mutableStateOf("") }
  var appliedReferralCode by rememberSaveable { mutableStateOf<String?>(null) }
  var referralFeedback by rememberSaveable { mutableStateOf<String?>(null) }
  var signUpPassword by rememberSaveable { mutableStateOf("") }
  var signUpPasswordVisible by rememberSaveable { mutableStateOf(false) }

  val previewLogoPainter = if (LocalInspectionMode.current) {
    painterResource(R.drawable.img_survive_time_logo)
  } else {
    null
  }

  val scrollState = rememberScrollState()
  LaunchedEffect(authState.errorMessage) {
    if (!authState.errorMessage.isNullOrBlank()) {
      scrollState.animateScrollTo(0)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(PureBlack)
      .drawBehind {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(
              ElectricCyan.copy(alpha = 0.11f),
              ElectricSkyGlow.copy(alpha = 0.05f),
              Color.Transparent,
            ),
            center = Offset(size.width / 2f, size.height * 0.16f),
            radius = size.width * 0.65f,
          ),
          center = Offset(size.width / 2f, size.height * 0.16f),
          radius = size.width * 0.65f,
        )
      }
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding()
        .verticalScroll(scrollState)
        .padding(horizontal = 20.dp, vertical = 22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.height(6.dp))

      // Centered rounded square dark-blue neon emblem card showing dragon shield logo
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(116.dp)
          .drawBehind {
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  ElectricCyan.copy(alpha = 0.14f),
                  Color.Transparent,
                )
              ),
              radius = size.minDimension * 0.62f,
            )
          },
      ) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color(0xFF060E19),
          border = BorderStroke(
            width = 1.dp,
            color = ElectricCyan.copy(alpha = 0.55f),
          ),
          modifier = Modifier
            .size(106.dp)
            .shadow(
              elevation = 4.dp,
              shape = RoundedCornerShape(24.dp),
              ambientColor = ElectricCyan.copy(alpha = 0.28f),
              spotColor = ElectricCyan.copy(alpha = 0.28f),
            )
            .testTag("auth_logo_card"),
        ) {
          AsyncImage(
            model = R.drawable.img_survive_time_logo,
            contentDescription = "Survive Time Dragon Shield Logo",
            placeholder = previewLogoPainter,
            error = previewLogoPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxSize()
              .clip(RoundedCornerShape(24.dp)),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "SURVIVE TIME",
        style = MaterialTheme.typography.headlineMedium.copy(
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 1.6.sp,
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = "PLAY • COMPETE • WIN",
        style = MaterialTheme.typography.labelLarge.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 2.6.sp,
        ),
        color = ElectricCyan,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = appConfig.tagline,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(22.dp))

      // Electric cyan neon-glow card container (#07111F + border + outer/inset glow)
      NeonGlowCard(
        cornerRadius = 22.dp,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 520.dp),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          when {
            !authState.recoveryAccessToken.isNullOrBlank() -> {
              ResetPasswordRecoveryCardContent(
                authState = authState,
                onSubmitNewPassword = { newPass, confirmPass, onDone ->
                  onCompleteRecovery(newPass, confirmPass) {
                    showForgotFlow = false
                    isSignUpMode = false
                    loginPassword = ""
                    onDone()
                  }
                },
                onCancelRecovery = {
                  showForgotFlow = false
                  onCancelRecovery()
                },
              )
            }
            showForgotFlow -> {
              ForgotChangePasswordCardContent(
                authState = authState,
                initialMobile = loginMobile,
                onBackToLogin = {
                  showForgotFlow = false
                  isSignUpMode = false
                  loginPassword = ""
                },
                onLookupMaskedEmail = onLookupMaskedEmail,
                onSendResetLink = onForgotPassword,
                onChangePassword = onChangePassword,
                onClearMessages = onClearMessages,
              )
            }
            else -> {
          // Segmented Tabs: LOGIN | SIGN UP with dark blue fill + cyan bottom indicator
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(PureBlack)
              .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            NeonAuthTabButton(
              label = "LOGIN",
              selected = !isSignUpMode,
              onClick = {
                isSignUpMode = false
                onClearMessages()
              },
              modifier = Modifier
                .weight(1f)
                .testTag("auth_tab_sign_in"),
            )
            NeonAuthTabButton(
              label = "SIGN UP",
              selected = isSignUpMode,
              onClick = {
                isSignUpMode = true
                onClearMessages()
              },
              modifier = Modifier
                .weight(1f)
                .testTag("auth_tab_sign_up"),
            )
          }

          AnimatedVisibility(visible = authState.errorMessage != null) {
            val errText = authState.errorMessage.orEmpty()
            val isBanError = errText.contains("ban", ignoreCase = true) ||
              errText.contains("restrict", ignoreCase = true) ||
              errText.contains("suspend", ignoreCase = true)
            val context = LocalContext.current
            val clipboard = LocalClipboardManager.current
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = AmberContainer,
              border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = errText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = AmberWarm,
                )
                if (isBanError) {
                  Text(
                    text = "Need help appealing a ban? Reach official support:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                  )
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    val links = listOfNotNull(
                      appConfig.supportTelegram.takeIf { it.isNotBlank() }?.let { "Telegram" to it },
                      appConfig.supportWhatsapp.takeIf { it.isNotBlank() }?.let { "WhatsApp" to it },
                      appConfig.supportYoutube.takeIf { it.isNotBlank() }?.let { "YouTube" to it },
                      appConfig.supportInstagram.takeIf { it.isNotBlank() }?.let { "Instagram" to it },
                    )
                    links.forEach { (label, url) ->
                      OutlinedButton(
                        onClick = {
                          runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("auth_ban_support_${label.lowercase()}"),
                      ) {
                        Text(label, color = ElectricCyanBright, fontSize = 11.sp)
                      }
                    }
                    if (appConfig.shareLink.isNotBlank()) {
                      OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(appConfig.shareLink)) },
                        border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("auth_ban_copy_share_link"),
                      ) {
                        Text("Copy App Link", color = AmberWarm, fontSize = 11.sp)
                      }
                    }
                  }
                }
              }
            }
          }

          AnimatedVisibility(visible = authState.infoMessage != null) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = EmeraldContainer,
              border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = authState.infoMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = EmeraldVerified,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          if (!isSignUpMode) {
            // LOGIN TAB
            NeonFieldLabel("MOBILE NUMBER")
            NeonOutlinedTextField(
              value = loginMobile,
              onValueChange = { loginMobile = it },
              placeholder = { Text("+91 98765 43210", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Phone,
                  contentDescription = "Mobile Number",
                  tint = ElectricCyan,
                )
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
              ),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_login_mobile_input"),
            )

            NeonFieldLabel("PASSWORD")
            NeonOutlinedTextField(
              value = loginPassword,
              onValueChange = { loginPassword = it },
              placeholder = { Text("Enter your password", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Lock,
                  contentDescription = "Password",
                  tint = ElectricCyan,
                )
              },
              trailingIcon = {
                IconButton(onClick = { loginPasswordVisible = !loginPasswordVisible }) {
                  Icon(
                    imageVector = if (loginPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (loginPasswordVisible) "Hide password" else "Show password",
                    tint = TextSecondary,
                  )
                }
              },
              singleLine = true,
              visualTransformation = if (loginPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
              ),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_password_input"),
            )

            Spacer(modifier = Modifier.height(2.dp))

            NeonPrimaryCtaButton(
              onClick = { onSignIn(loginMobile, loginPassword) },
              enabled = !authState.isSubmitting,
              isLoading = authState.isSubmitting,
              cornerRadius = 14.dp,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_submit_button"),
            ) {
              Text(
                text = "Login to Arena",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }

            // Right-aligned orange-amber "Forgot / Change Password?" link
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    onClearMessages()
                    showForgotFlow = true
                  }
                  .padding(horizontal = 8.dp, vertical = 12.dp)
                  .testTag("auth_forgot_password_link"),
                contentAlignment = Alignment.CenterEnd,
              ) {
                Text(
                  text = "Forgot / Change Password?",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = AmberWarm,
                )
              }
            }
          } else {
            // SIGN UP TAB
            NeonFieldLabel("MOBILE NUMBER")
            NeonOutlinedTextField(
              value = signUpMobile,
              onValueChange = { signUpMobile = it },
              placeholder = { Text("+91 98765 43210", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Phone,
                  contentDescription = "Mobile Number",
                  tint = ElectricCyan,
                )
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next,
              ),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_phone_input"),
            )

            NeonOutlinedTextField(
              value = signUpIgn,
              onValueChange = { signUpIgn = it },
              placeholder = { Text("Free Fire IGN (In-Game Name)", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Person,
                  contentDescription = "Free Fire IGN",
                  tint = ElectricCyan,
                )
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_ign_input"),
            )

            NeonOutlinedTextField(
              value = signUpUid,
              onValueChange = { signUpUid = it },
              placeholder = { Text("Free Fire Player UID (Optional)", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Badge,
                  contentDescription = "Free Fire Player UID",
                  tint = ElectricCyan,
                )
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
              ),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_uid_input"),
            )

            NeonOutlinedTextField(
              value = signUpEmail,
              onValueChange = { signUpEmail = it },
              placeholder = { Text("Register Gmail Address", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Email,
                  contentDescription = "Register Gmail Address",
                  tint = ElectricCyan,
                )
              },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
              ),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_email_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                NeonOutlinedTextField(
                  value = referralCode,
                  onValueChange = {
                    referralCode = it
                    if (appliedReferralCode != null && it.trim().uppercase() != appliedReferralCode) {
                      appliedReferralCode = null
                    }
                    referralFeedback = null
                  },
                  placeholder = { Text("Referral Code (Optional)", color = TextMuted) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.CardGiftcard,
                      contentDescription = "Referral Code",
                      tint = ElectricCyan,
                    )
                  },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                  colors = neonAuthFieldColors(),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("auth_referral_input"),
                )

                OutlinedButton(
                  onClick = {
                    val trimmed = referralCode.trim().uppercase()
                    if (trimmed.length < 3) {
                      appliedReferralCode = null
                      referralFeedback = "Enter a valid referral code (3+ characters)."
                    } else {
                      referralCode = trimmed
                      appliedReferralCode = trimmed
                      referralFeedback = "Code $trimmed applied!"
                    }
                  },
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(
                    1.2.dp,
                    if (appliedReferralCode != null) EmeraldVerified else NeonCardBorder,
                  ),
                  colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (appliedReferralCode != null) EmeraldContainer else DeepNeonBlueFill,
                    contentColor = if (appliedReferralCode != null) EmeraldVerified else ElectricCyanBright,
                  ),
                  contentPadding = PaddingValues(horizontal = 16.dp),
                  modifier = Modifier
                    .height(54.dp)
                    .testTag("auth_referral_apply_button"),
                ) {
                  if (appliedReferralCode != null) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = "Applied",
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                  }
                  Text(
                    text = if (appliedReferralCode != null) "Applied" else "Apply",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  )
                }
              }

              if (referralFeedback != null) {
                Text(
                  text = referralFeedback.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = if (appliedReferralCode != null) EmeraldVerified else AmberWarm,
                  modifier = Modifier.padding(start = 4.dp),
                )
              }
            }

            NeonFieldLabel("CREATE PASSWORD (MIN 6 CHARS)")
            NeonOutlinedTextField(
              value = signUpPassword,
              onValueChange = { signUpPassword = it },
              placeholder = { Text("Create password (6+ characters)", color = TextMuted) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Lock,
                  contentDescription = "Create Password",
                  tint = ElectricCyan,
                )
              },
              trailingIcon = {
                IconButton(onClick = { signUpPasswordVisible = !signUpPasswordVisible }) {
                  Icon(
                    imageVector = if (signUpPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (signUpPasswordVisible) "Hide password" else "Show password",
                    tint = TextSecondary,
                  )
                }
              },
              singleLine = true,
              visualTransformation = if (signUpPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
              ),
              colors = neonAuthFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_signup_password_input"),
            )

            Spacer(modifier = Modifier.height(2.dp))

            NeonPrimaryCtaButton(
              onClick = {
                onSignUp(
                  signUpMobile,
                  signUpIgn,
                  signUpUid,
                  signUpEmail,
                  appliedReferralCode ?: referralCode.trim().ifBlank { null },
                  signUpPassword,
                )
              },
              enabled = !authState.isSubmitting,
              isLoading = authState.isSubmitting,
              cornerRadius = 14.dp,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_submit_button"),
            ) {
              Text(
                text = "Create Account & Enter",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }
          }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))
    }
  }
}

@Composable
private fun NeonFieldLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelSmall.copy(
      fontWeight = FontWeight.Bold,
      letterSpacing = 0.9.sp,
    ),
    color = ElectricCyanBright,
  )
}

@Composable
private fun NeonAuthTabButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9.dp),
    color = if (selected) DeepNeonBlueFill else Color.Transparent,
    modifier = modifier.height(48.dp),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.9.sp,
        ),
        color = if (selected) Color.White else TextMuted,
        modifier = Modifier.align(Alignment.Center),
      )
      if (selected) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(3.dp)
            .background(ElectricCyan)
        )
      }
    }
  }
}

@Composable
private fun neonAuthFieldColors() = neonInputFieldColors()

@Composable
fun tacticalFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = ElectricCyanBright,
  unfocusedBorderColor = NeonCardBorder,
  focusedLabelColor = ElectricCyanBright,
  unfocusedLabelColor = TextSecondary,
  focusedTextColor = TextPrimary,
  unfocusedTextColor = TextPrimary,
  cursorColor = ElectricCyanBright,
  focusedContainerColor = com.example.ui.theme.NeonInputFill,
  unfocusedContainerColor = com.example.ui.theme.NeonInputFill,
)
