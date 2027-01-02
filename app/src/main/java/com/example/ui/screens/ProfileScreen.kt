package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConfig
import com.example.data.model.DEFAULT_SUPPORT_EMAIL
import com.example.data.model.Profile
import com.example.ui.components.NeonDangerButton
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonOutlinedTextField
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.neonInputFieldColors
import com.example.ui.components.neonOuterGlow
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueContainer
import com.example.ui.theme.VerifiedBlueGlow
import coil.compose.AsyncImage
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.MatchesUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
  authState: AuthUiState,
  matchesState: MatchesUiState,
  savedPlayerName: String?,
  isAuthorizedAdmin: Boolean,
  appConfig: AppConfig = AppConfig.DEFAULT,
  onSaveProfile: (playerName: String, ign: String, uid: String, phone: String) -> Unit,
  onUploadAvatar: (bytes: ByteArray, mimeType: String, extension: String) -> Unit,
  onOpenAdminStats: () -> Unit,
  onSignOut: () -> Unit,
  onShowFeedback: (String) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val profile = authState.profile
  val clipboardManager = LocalClipboardManager.current
  val context = LocalContext.current
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val playerNameFocus = remember { FocusRequester() }

  val displayIgn = profile?.in_game_name?.takeIf { it.isNotBlank() } ?: "Survivor"
  val displayUid = profile?.free_fire_uid?.takeIf { it.isNotBlank() } ?: "Not set"
  val displayMobile = formatDisplayPhone(profile?.phone)
  val displayEmail = profile?.email?.takeIf { it.isNotBlank() } ?: authState.userEmail ?: "-"
  val referralCode = remember(profile?.id, authState.userId) {
    val rawId = (profile?.id ?: authState.userId ?: "000000").replace("-", "").take(6).uppercase()
    "ST-$rawId"
  }

  val userEntries = matchesState.userEntriesByTournamentId.values
  val matchesCount = userEntries.size
  val booyahsCount = userEntries.count { it.rank == 1 }
  val winningsTotal = userEntries.sumOf { it.payout ?: 0.0 }

  var playerNameInput by rememberSaveable(profile?.id) {
    mutableStateOf(savedPlayerName?.takeIf { it.isNotBlank() } ?: displayIgn)
  }
  var ignInput by rememberSaveable(profile?.id) { mutableStateOf(profile?.in_game_name.orEmpty()) }
  var uidInput by rememberSaveable(profile?.id) { mutableStateOf(profile?.free_fire_uid.orEmpty()) }

  var showSupportDialog by rememberSaveable { mutableStateOf(false) }

  var localPreviewUri by remember { mutableStateOf<Uri?>(null) }
  var uploadInFlight by remember { mutableStateOf(false) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri: Uri? ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val resolver = context.contentResolver
      val detectedMime = resolver.getType(uri)?.lowercase()
      if (detectedMime != null && !detectedMime.startsWith("image/")) {
        onShowFeedback("Please select a valid image file.")
        return@launch
      }
      val mimeType = detectedMime ?: "image/jpeg"
      val bytes = withContext(Dispatchers.IO) {
        resolver.openInputStream(uri)?.use { it.readBytes() }
      }
      if (bytes == null || bytes.isEmpty()) {
        onShowFeedback("Could not read selected image.")
        return@launch
      }
      if (bytes.size > 5 * 1024 * 1024) {
        onShowFeedback("Image exceeds the 5 MB size limit.")
        return@launch
      }
      val ext = MimeTypeMap.getSingleton()
        .getExtensionFromMimeType(mimeType)
        ?.lowercase()
        ?.takeIf { it.isNotBlank() }
        ?: "jpg"
      localPreviewUri = uri
      uploadInFlight = true
      onUploadAvatar(bytes, mimeType, ext)
    }
  }

  LaunchedEffect(authState.isUploadingAvatar, authState.errorMessage, profile?.avatar_url) {
    if (uploadInFlight && !authState.isUploadingAvatar) {
      if (authState.errorMessage != null) {
        localPreviewUri = null
      }
      uploadInFlight = false
    }
  }

  LaunchedEffect(savedPlayerName) {
    if (!savedPlayerName.isNullOrBlank() && playerNameInput.isBlank()) {
      playerNameInput = savedPlayerName
    }
  }

  LaunchedEffect(profile?.in_game_name, profile?.free_fire_uid) {
    if (profile != null) {
      if (ignInput.isBlank() && !profile.in_game_name.isNullOrBlank()) ignInput = profile.in_game_name
      if (uidInput.isBlank() && !profile.free_fire_uid.isNullOrBlank()) uidInput = profile.free_fire_uid
    }
  }

  Scaffold(
    containerColor = PureBlack,
    topBar = {
      Column {
        TopAppBar(
          title = {
            Text(
              text = "MY PROFILE",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          },
          navigationIcon = {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("profile_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = PureBlack),
        )
        HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.35f))
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(PureBlack)
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        state = listState,
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 720.dp)
          .testTag("profile_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // 1. Top Player Identity Card
        item {
          val avatarModel: Any? = localPreviewUri ?: profile?.avatar_url?.takeIf { it.isNotBlank() }
          NeonGlowCard(
            cornerRadius = 18.dp,
            borderColor = ElectricCyanNeon.copy(alpha = 0.65f),
            borderWidth = 1.dp,
            outerGlowColor = NeonCardOuterGlow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(66.dp)
                  .minimumInteractiveComponentSize()
                  .clickable(enabled = !authState.isUploadingAvatar) {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  }
                  .testTag("profile_avatar_edit_button"),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  shape = CircleShape,
                  color = DeepNeonBlueFill,
                  border = BorderStroke(2.dp, ElectricCyanNeon),
                  modifier = Modifier
                    .size(60.dp)
                    .neonOuterGlow(
                      glowColor = NeonCardOuterGlow,
                      cornerRadius = 30.dp,
                      spread = 3.5.dp,
                      layers = 2,
                    ),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    Text(
                      text = displayIgn.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                      color = ElectricCyanNeon,
                    )
                    if (avatarModel != null) {
                      AsyncImage(
                        model = avatarModel,
                        contentDescription = "Profile photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                          .fillMaxSize()
                          .clip(CircleShape),
                      )
                    }
                    if (authState.isUploadingAvatar) {
                      Box(
                        modifier = Modifier
                          .fillMaxSize()
                          .background(PureBlack.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                      ) {
                        CircularProgressIndicator(
                          modifier = Modifier.size(22.dp),
                          strokeWidth = 2.dp,
                          color = ElectricCyanNeon,
                        )
                      }
                    }
                  }
                }

                Surface(
                  shape = CircleShape,
                  color = NeonCard,
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.9f)),
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = "Change Profile Photo",
                      tint = Color.White,
                      modifier = Modifier.size(12.dp),
                    )
                  }
                }
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Text(
                  text = displayIgn.uppercase(),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "FF UID: $displayUid",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = ElectricCyanNeon,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "Mobile: $displayMobile",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // 2. Three Stat Cards Side-by-Side (Matches, Booyahs, Winnings)
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ProfileStatCard(
              value = matchesCount.toString(),
              label = "Matches",
              iconTint = ElectricCyanNeon,
              modifier = Modifier
                .weight(1f)
                .testTag("profile_stat_matches"),
            )
            ProfileStatCard(
              value = booyahsCount.toString(),
              label = "Booyahs",
              iconTint = AmberAccent,
              modifier = Modifier
                .weight(1f)
                .testTag("profile_stat_booyahs"),
            )
            ProfileStatCard(
              value = formatCurrency(winningsTotal),
              label = "Winnings",
              iconTint = VerifiedBlue,
              modifier = Modifier
                .weight(1f)
                .testTag("profile_stat_winnings"),
            )
          }
        }

        // 3. ESPORTS DETAILS Card
        item {
          NeonGlowCard(
            cornerRadius = 18.dp,
            borderColor = ElectricCyanNeon.copy(alpha = 0.6f),
            borderWidth = 1.dp,
            outerGlowColor = NeonCardOuterGlow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = "ESPORTS DETAILS",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ElectricCyanNeon,
              )

              AnimatedVisibility(visible = authState.errorMessage != null) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = AmberContainer,
                  border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.6f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = authState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarm,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              AnimatedVisibility(visible = authState.infoMessage != null) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = VerifiedBlueContainer,
                  border = BorderStroke(1.dp, VerifiedBlue.copy(alpha = 0.6f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = authState.infoMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricCyanNeon,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              NeonOutlinedTextField(
                value = playerNameInput,
                onValueChange = { playerNameInput = it },
                label = { Text("Player Name") },
                leadingIcon = {
                  Icon(Icons.Filled.Person, contentDescription = null, tint = ElectricCyanNeon)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .fillMaxWidth()
                  .focusRequester(playerNameFocus)
                  .testTag("profile_player_name_input"),
              )

              NeonOutlinedTextField(
                value = ignInput,
                onValueChange = { ignInput = it },
                label = { Text("Free Fire IGN") },
                leadingIcon = {
                  Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = ElectricCyanNeon)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("profile_ign_input"),
              )

              NeonOutlinedTextField(
                value = uidInput,
                onValueChange = { uidInput = it },
                label = { Text("Free Fire UID") },
                leadingIcon = {
                  Icon(Icons.Filled.Badge, contentDescription = null, tint = ElectricCyanNeon)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Number,
                  imeAction = ImeAction.Done,
                ),
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("profile_uid_input"),
              )

              // Locked Mobile Number
              LockedProfileField(
                label = "Mobile Number (Locked)",
                value = displayMobile,
                leadingIcon = Icons.Filled.PhoneAndroid,
                testTag = "profile_mobile_locked_input",
              )

              // Locked Registered Gmail
              LockedProfileField(
                label = "Registered Gmail (Locked)",
                value = displayEmail,
                leadingIcon = Icons.Filled.Email,
                testTag = "profile_gmail_locked_input",
              )

              // Your Referral Code Card
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = NeonInputFill,
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.58f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .neonOuterGlow(
                    glowColor = NeonCardOuterGlow,
                    cornerRadius = 14.dp,
                    spread = 3.dp,
                    layers = 2,
                  ),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.CardGiftcard,
                      contentDescription = null,
                      tint = ElectricCyanNeon,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Your Referral Code",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                  }

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Surface(
                      shape = RoundedCornerShape(12.dp),
                      color = PureBlack,
                      border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
                      modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    ) {
                      Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                      ) {
                        Text(
                          text = referralCode,
                          style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                          color = Color.White,
                          maxLines = 1,
                        )
                      }
                    }

                    Surface(
                      onClick = {
                        clipboardManager.setText(AnnotatedString(referralCode))
                        onShowFeedback("Referral code $referralCode copied")
                      },
                      shape = RoundedCornerShape(12.dp),
                      color = DeepNeonBlueFill.copy(alpha = 0.65f),
                      border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.8f)),
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .neonOuterGlow(
                          glowColor = NeonCardOuterGlow,
                          cornerRadius = 12.dp,
                          spread = 3.dp,
                          layers = 2,
                        )
                        .testTag("profile_copy_referral_button"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.ContentCopy,
                          contentDescription = "Copy referral code",
                          tint = ElectricCyanNeon,
                          modifier = Modifier.size(16.dp),
                        )
                        Text(
                          text = "Copy",
                          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                          color = ElectricCyanNeon,
                        )
                      }
                    }
                  }
                }
              }

              Spacer(modifier = Modifier.height(2.dp))

              NeonPrimaryCtaButton(
                onClick = {
                  onSaveProfile(
                    playerNameInput,
                    ignInput,
                    uidInput,
                    profile?.phone.orEmpty(),
                  )
                },
                enabled = !authState.isSubmitting,
                isLoading = authState.isSubmitting,
                cornerRadius = 14.dp,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("profile_save_button"),
              ) {
                Icon(Icons.Filled.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "SAVE PROFILE",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                )
              }
            }
          }
        }

        // 4. CUSTOMER SUPPORT Card with 3 Neon-Bordered Buttons (Blue, Green, Red)
        item {
          NeonGlowCard(
            cornerRadius = 18.dp,
            borderColor = ElectricCyanNeon.copy(alpha = 0.5f),
            borderWidth = 1.dp,
            outerGlowColor = NeonCardOuterGlow,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("profile_customer_support_card"),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = DeepNeonBlueFill,
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.6f)),
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.SupportAgent,
                      contentDescription = "Customer Support",
                      tint = ElectricCyanNeon,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "CUSTOMER SUPPORT",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                  )
                  Text(
                    text = "24/7 Official Support Desk • Room IDs, Prize Payouts & Ban Appeals",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                SupportChannelButton(
                  icon = Icons.AutoMirrored.Filled.Send,
                  contentDescription = "Telegram Support",
                  tint = ElectricCyanBright,
                  containerColor = Color(0xFF061322),
                  borderColor = ElectricCyanNeon.copy(alpha = 0.72f),
                  onClick = {
                    try {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appConfig.supportTelegram)))
                    } catch (_: Exception) {
                      showSupportDialog = true
                    }
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("profile_support_telegram_button"),
                )
                SupportChannelButton(
                  icon = Icons.AutoMirrored.Filled.Chat,
                  contentDescription = "WhatsApp Support",
                  tint = VerifiedBlue,
                  containerColor = VerifiedBlueContainer,
                  borderColor = VerifiedBlue.copy(alpha = 0.85f),
                  onClick = {
                    if (appConfig.supportWhatsapp.isNotBlank()) {
                      try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appConfig.supportWhatsapp)))
                      } catch (_: Exception) {
                        showSupportDialog = true
                      }
                    } else {
                      showSupportDialog = true
                    }
                  },
                  modifier = Modifier
                    .weight(1f)
                    .neonOuterGlow(
                      glowColor = VerifiedBlueGlow,
                      cornerRadius = 12.dp,
                      spread = 4.dp,
                      layers = 2,
                    )
                    .testTag("profile_support_chat_button"),
                )
                SupportChannelButton(
                  icon = Icons.Filled.PlayArrow,
                  contentDescription = "YouTube Channel",
                  tint = Color(0xFFEF4444),
                  containerColor = DangerBg,
                  borderColor = DangerBorder,
                  onClick = {
                    try {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appConfig.supportYoutube)))
                    } catch (_: Exception) {
                      showSupportDialog = true
                    }
                  },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("profile_support_video_button"),
                )
                if (appConfig.supportInstagram.isNotBlank()) {
                  SupportChannelButton(
                    icon = Icons.Filled.CameraAlt,
                    contentDescription = "Instagram Support",
                    tint = ElectricCyanBright,
                    containerColor = NeonCard,
                    borderColor = ElectricCyanNeon.copy(alpha = 0.65f),
                    onClick = {
                      try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(appConfig.supportInstagram)))
                      } catch (_: Exception) {
                        showSupportDialog = true
                      }
                    },
                    modifier = Modifier
                      .weight(1f)
                      .testTag("profile_support_instagram_button"),
                  )
                }
              }

              if (appConfig.shareLink.isNotBlank()) {
                Surface(
                  onClick = {
                    clipboardManager.setText(AnnotatedString(appConfig.shareLink))
                    onShowFeedback("App share link copied")
                  },
                  shape = RoundedCornerShape(12.dp),
                  color = NeonInputFill,
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("profile_share_app_button"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Share,
                      contentDescription = "Share Survive Time",
                      tint = ElectricCyanBright,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "SHARE SURVIVE TIME",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                      color = ElectricCyanBright,
                    )
                  }
                }
              }
            }
          }
        }

        // 5. ADMIN PANEL Card (Strictly rendered ONLY for authorized admin phone 6203098554 or role == "admin")
        if (isAuthorizedAdmin) {
          item {
            NeonGlowCard(
              onClick = onOpenAdminStats,
              cornerRadius = 16.dp,
              borderColor = ElectricCyanNeon.copy(alpha = 0.6f),
              borderWidth = 1.dp,
              outerGlowColor = NeonCardOuterGlow,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("open_admin_stats_button"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = DeepNeonBlueFill,
                  border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
                  modifier = Modifier.size(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.AdminPanelSettings,
                      contentDescription = "Admin Panel",
                      tint = ElectricCyanNeon,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "ADMIN PANEL",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                  )
                  Text(
                    text = "Manage Matches, Wallets & Players",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyanBright,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                  contentDescription = "Open Admin Panel",
                  tint = ElectricCyanNeon,
                )
              }
            }
          }
        }

        // 6. Bottom LOG OUT Button
        item {
          NeonDangerButton(
            onClick = onSignOut,
            cornerRadius = 14.dp,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("profile_sign_out_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ExitToApp,
              contentDescription = null,
              tint = DangerText,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "LOG OUT",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = DangerText,
            )
          }
        }
      }
    }
  }

  if (showSupportDialog) {
    val supportEmail = appConfig.supportEmail.ifBlank { DEFAULT_SUPPORT_EMAIL }
    AlertDialog(
      onDismissRequest = { showSupportDialog = false },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "24/7 Official Support Desk",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Contact Survive Time Support for Room IDs, Prize Payouts, UTR deposit verification, or Ban Appeals:",
            style = MaterialTheme.typography.bodyMedium,
          )
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = PureBlack,
            border = BorderStroke(1.dp, NeonCardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Official Support Email", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(supportEmail, style = MaterialTheme.typography.labelMedium, color = ElectricCyanNeon)
              }
              IconButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(supportEmail))
                  onShowFeedback("Support email copied")
                }
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy support email", tint = ElectricCyanNeon)
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { showSupportDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyanNeon),
        ) {
          Text("Done")
        }
      },
    )
  }
}

@Composable
private fun ProfileStatCard(
  value: String,
  label: String,
  iconTint: Color,
  modifier: Modifier = Modifier,
) {
  NeonGlowCard(
    cornerRadius = 14.dp,
    borderColor = ElectricCyanNeon.copy(alpha = 0.58f),
    borderWidth = 1.dp,
    outerGlowColor = NeonCardOuterGlow,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 12.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.EmojiEvents,
        contentDescription = label,
        tint = iconTint,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun LockedProfileField(
  label: String,
  value: String,
  leadingIcon: ImageVector,
  testTag: String,
) {
  OutlinedTextField(
    value = value,
    onValueChange = {},
    readOnly = true,
    enabled = false,
    singleLine = true,
    label = { Text(label) },
    leadingIcon = {
      Icon(imageVector = leadingIcon, contentDescription = null, tint = ElectricCyanNeon.copy(alpha = 0.78f))
    },
    trailingIcon = {
      Icon(imageVector = Icons.Filled.Lock, contentDescription = "Locked", tint = TextMuted)
    },
    shape = RoundedCornerShape(14.dp),
    colors = OutlinedTextFieldDefaults.colors(
      disabledTextColor = TextPrimary.copy(alpha = 0.85f),
      disabledLabelColor = TextSecondary,
      disabledBorderColor = ElectricCyanNeon.copy(alpha = 0.52f),
      disabledContainerColor = NeonInputFill,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .neonOuterGlow(
        glowColor = NeonCardOuterGlow,
        cornerRadius = 14.dp,
        spread = 3.dp,
        layers = 2,
      )
      .testTag(testTag),
  )
}

@Composable
private fun SupportChannelButton(
  icon: ImageVector,
  contentDescription: String,
  tint: Color,
  containerColor: Color,
  borderColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier
      .heightIn(min = 48.dp)
      .neonOuterGlow(
        glowColor = borderColor.copy(alpha = 0.2f),
        cornerRadius = 12.dp,
        spread = 2.5.dp,
        layers = 2,
      ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

private fun formatDisplayPhone(raw: String?): String {
  if (raw.isNullOrBlank()) return "-"
  val digits = raw.filter { it.isDigit() }
  return when {
    digits.length == 10 -> "+91$digits"
    digits.length == 12 && digits.startsWith("91") -> "+$digits"
    raw.startsWith("+") -> raw
    else -> raw
  }
}
