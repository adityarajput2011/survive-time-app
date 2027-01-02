package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppConfig
import com.example.data.model.DEFAULT_SUPPORT_EMAIL
import com.example.data.model.Profile
import com.example.data.model.isFreeMatch
import com.example.data.model.isUpcomingLobby
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.neonCrystalBorderBrush
import com.example.ui.components.neonOuterGlow
import com.example.ui.theme.ActionBlueEnd
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.ElectricSkyCyan
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.NeonPurpleGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueContainer
import com.example.ui.theme.VerifiedBlueGlow
import com.example.ui.viewmodel.MatchesUiState

private data class PollOptionItem(
  val id: String,
  val label: String,
  val baseVotes: Int,
)

private val HOME_POLL_OPTIONS = listOf(
  PollOptionItem("bermuda_survival", "Bermuda • Survival", 42),
  PollOptionItem("purgatory_per_kill", "Purgatory • Per Kill", 35),
  PollOptionItem("lone_wolf_2v2", "Iron Cage • Lone Wolf 2v2", 23),
)

@Composable
fun HomeScreen(
  profile: Profile?,
  matchesState: MatchesUiState,
  selectedPollOption: String?,
  noticeText: String? = null,
  appConfig: AppConfig = AppConfig.DEFAULT,
  onVotePoll: (String) -> Unit,
  onOpenAllMatches: () -> Unit,
  onOpenFreeMatches: () -> Unit,
  onRefresh: () -> Unit,
  onShowFeedback: (String) -> Unit,
  isRefreshing: Boolean = false,
) {
  var showSupportDialog by rememberSaveable { mutableStateOf(false) }
  var showNoticesDialog by rememberSaveable { mutableStateOf(false) }
  val clipboardManager = LocalClipboardManager.current

  val previewAllMatchesPainter = if (LocalInspectionMode.current) {
    painterResource(R.drawable.img_all_matches_banner)
  } else {
    null
  }

  val availableTournaments = remember(matchesState.tournaments, matchesState.joinedTournamentIds) {
    val joinedLower = matchesState.joinedTournamentIds.map { it.trim().lowercase() }.toSet()
    matchesState.tournaments.filter {
      it.isUpcomingLobby() && it.resolvedId().trim().lowercase() !in joinedLower
    }
  }
  val totalTournaments = if (matchesState.selectedModeFilter == null) {
    availableTournaments.size
  } else {
    matchesState.activeLobbyCount
  }
  val freeMatchesCount = if (matchesState.selectedModeFilter == null) {
    availableTournaments.count { it.isFreeMatch() }
  } else {
    matchesState.activeFreeLobbyCount
  }
  val noticesList = remember(
    matchesState.notices,
    noticeText,
    freeMatchesCount,
    totalTournaments,
  ) {
    buildList {
      val liveNoticeTexts = matchesState.notices
        .filter { it.active != false }
        .mapNotNull { it.displayText() }
      if (liveNoticeTexts.isNotEmpty()) {
        addAll(liveNoticeTexts)
      }
      if (freeMatchesCount > 0) {
        add("Free Match Added! Join now ($freeMatchesCount free lobby open)")
      }
      if (liveNoticeTexts.isEmpty()) {
        val customItems = noticeText
          ?.split("•", "\n")
          ?.map { it.trim() }
          ?.filter { it.isNotEmpty() }
          .orEmpty()
        if (customItems.isNotEmpty()) {
          addAll(customItems)
        } else {
          add("Join tournaments early — Room ID & Password unlock 15 min prior.")
          add("Deposits & withdrawals are manually verified via UTR.")
        }
      }
    }.distinct()
  }
  val primaryHeadline = matchesState.notices
    .firstOrNull { it.active != false }
    ?.displayText()
    ?: if (freeMatchesCount > 0) {
      "Free Match Added! Join now"
    } else {
      noticesList.firstOrNull() ?: "Welcome to Survive Time! Join now"
    }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(PureBlack),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp)
        .testTag("home_screen"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. NOTICE Bar (Speaker icon + NOTICE (N) pill + non-clipping marquee + > chevron)
      item {
        NeonGlowCard(
          onClick = { showNoticesDialog = true },
          cornerRadius = 14.dp,
          containerColor = NeonCard,
          borderBrush = neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.72f),
          borderWidth = 1.dp,
          outerGlowColor = NeonCardOuterGlow,
          secondaryGlowColor = NeonPurpleGlow,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_notice_ticker"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = DeepNeonBlueFill,
              border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.78f, purpleAlpha = 0.62f)),
            ) {
              Icon(
                imageVector = Icons.Filled.Campaign,
                contentDescription = "Notice",
                tint = ElectricSkyCyan,
                modifier = Modifier
                  .padding(6.dp)
                  .size(16.dp),
              )
            }

            Surface(
              shape = RoundedCornerShape(999.dp),
              color = PureBlack,
              border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.88f, purpleAlpha = 0.74f)),
            ) {
              Text(
                text = "NOTICE (${noticesList.size})",
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 11.5.sp,
                  letterSpacing = 0.5.sp,
                ),
                color = ElectricSkyCyan,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              )
            }

            Text(
              text = primaryHeadline,
              style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
              ),
              color = TextPrimary,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Clip,
              modifier = Modifier
                .weight(1f)
                .basicMarquee(
                  iterations = Int.MAX_VALUE,
                  initialDelayMillis = 700,
                  velocity = 34.dp,
                ),
            )

            Icon(
              imageVector = Icons.Filled.ChevronRight,
              contentDescription = "View Notices",
              tint = ElectricSkyCyan,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      // 2. PLAY & COMPETE Header with Trophy icon & Refresh Button
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.EmojiEvents,
              contentDescription = null,
              tint = ElectricCyanNeon,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "PLAY & COMPETE",
              style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
              ),
              color = TextPrimary,
              maxLines = 1,
            )
          }

          SpinningRefreshIconButton(
            isRefreshing = isRefreshing,
            onClick = onRefresh,
            contentDescription = "Refresh Home",
            tint = ElectricCyanNeon,
            boxed = false,
            modifier = Modifier.testTag("home_refresh_button"),
          )
        }
      }

      // 3. Large Banner Card: ALL MATCHES
      item {
        val bannerToneFilter = remember {
          val satMatrix = ColorMatrix().apply { setToSaturation(0.95f) }
          val scale = 0.92f * 0.98f
          val translate = (1f - 0.98f) * 0.5f * 255f
          val bcMatrix = ColorMatrix(
            floatArrayOf(
              scale, 0f, 0f, 0f, translate,
              0f, scale, 0f, 0f, translate,
              0f, 0f, scale, 0f, translate,
              0f, 0f, 0f, 1f, 0f,
            )
          )
          bcMatrix.timesAssign(satMatrix)
          ColorFilter.colorMatrix(bcMatrix)
        }

        NeonGlowCard(
          onClick = onOpenAllMatches,
          cornerRadius = 20.dp,
          containerColor = NeonCard,
          borderBrush = neonCrystalBorderBrush(cyanAlpha = 0.82f, purpleAlpha = 0.70f),
          borderWidth = 1.dp,
          outerGlowColor = NeonCardOuterGlow,
          secondaryGlowColor = NeonPurpleGlow,
          modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .testTag("home_all_matches_card"),
        ) {
          Column(modifier = Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
            ) {
              val customAllMatchesUrl = matchesState.modeBannerUrls[ArenaModeCatalog.ALL_MATCHES_BANNER_KEY]
                ?.takeIf { it.isNotBlank() }
              val allMatchesFallback = previewAllMatchesPainter ?: painterResource(R.drawable.img_all_matches_banner)
              AsyncImage(
                model = customAllMatchesUrl ?: R.drawable.img_all_matches_banner,
                contentDescription = "All Matches Arena Banner",
                placeholder = allMatchesFallback,
                error = allMatchesFallback,
                contentScale = ContentScale.Crop,
                colorFilter = bannerToneFilter,
                modifier = Modifier.fillMaxSize(),
              )

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to NeonCard.copy(alpha = 0.85f),
                      )
                    )
                  )
              )

              Surface(
                shape = RoundedCornerShape(999.dp),
                color = PureBlack.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.78f, purpleAlpha = 0.65f)),
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(14.dp),
              ) {
                Text(
                  text = "$totalTournaments LOBBIES",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.5.sp,
                  ),
                  color = TextSecondary,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                )
              }
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(NeonCard)
                .padding(horizontal = 16.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = DeepNeonBlueFill,
                  border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.68f, purpleAlpha = 0.55f)),
                ) {
                  Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = null,
                    tint = ElectricSkyCyan,
                    modifier = Modifier
                      .padding(8.dp)
                      .size(18.dp),
                  )
                }
                Text(
                  text = "ALL MATCHES",
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                  ),
                  color = TextPrimary,
                  maxLines = 1,
                )
              }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.62f)),
                modifier = Modifier.neonOuterGlow(
                  glowColor = ActionBlueStart.copy(alpha = 0.30f),
                  cornerRadius = 12.dp,
                  spread = 2.dp,
                  layers = 2,
                  secondaryGlowColor = NeonPurpleGlow,
                ),
              ) {
                Box(
                  modifier = Modifier
                    .background(
                      Brush.horizontalGradient(
                        colors = listOf(ActionBlueStart, ActionBlueEnd)
                      )
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = "OPEN MODES",
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp,
                      ),
                      color = TextPrimary,
                      maxLines = 1,
                      softWrap = false,
                    )
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                      contentDescription = "Open Modes",
                      tint = TextPrimary,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 4. Large Banner Card: FREE MATCH
      item {
        val bannerToneFilter = remember {
          val satMatrix = ColorMatrix().apply { setToSaturation(0.95f) }
          val scale = 0.92f * 0.98f
          val translate = (1f - 0.98f) * 0.5f * 255f
          val bcMatrix = ColorMatrix(
            floatArrayOf(
              scale, 0f, 0f, 0f, translate,
              0f, scale, 0f, 0f, translate,
              0f, 0f, scale, 0f, translate,
              0f, 0f, 0f, 1f, 0f,
            )
          )
          bcMatrix.timesAssign(satMatrix)
          ColorFilter.colorMatrix(bcMatrix)
        }

        NeonGlowCard(
          onClick = onOpenFreeMatches,
          cornerRadius = 20.dp,
          containerColor = NeonCard,
          borderBrush = neonCrystalBorderBrush(cyanAlpha = 0.82f, purpleAlpha = 0.70f),
          borderWidth = 1.dp,
          outerGlowColor = NeonCardOuterGlow,
          secondaryGlowColor = NeonPurpleGlow,
          modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .testTag("home_free_match_card"),
        ) {
          Column(modifier = Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
            ) {
              val freeMatchFallback = painterResource(R.drawable.img_free_match_banner)
              val customFreeMatchUrl = matchesState.modeBannerUrls[ArenaModeCatalog.FREE_MATCH_BANNER_KEY]
                ?.takeIf { it.isNotBlank() }
              AsyncImage(
                model = customFreeMatchUrl ?: R.drawable.img_free_match_banner,
                contentDescription = "Free Match Banner",
                placeholder = freeMatchFallback,
                error = freeMatchFallback,
                contentScale = ContentScale.Crop,
                colorFilter = bannerToneFilter,
                modifier = Modifier.fillMaxSize(),
              )

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colorStops = arrayOf(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to NeonCard.copy(alpha = 0.85f),
                      )
                    )
                  )
              )

              if (freeMatchesCount > 0) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = PureBlack.copy(alpha = 0.80f),
                  border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.78f, purpleAlpha = 0.65f)),
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                ) {
                  Text(
                    text = "$freeMatchesCount AVAILABLE",
                    style = MaterialTheme.typography.labelMedium.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.5.sp,
                      letterSpacing = 0.5.sp,
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                  )
                }
              }
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(NeonCard)
                .padding(horizontal = 16.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = VerifiedBlueContainer,
                  border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.78f, purpleAlpha = 0.62f)),
                  modifier = Modifier.neonOuterGlow(
                    glowColor = VerifiedBlueGlow,
                    cornerRadius = 10.dp,
                    spread = 2.dp,
                    layers = 2,
                    secondaryGlowColor = NeonPurpleGlow,
                  ),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CardGiftcard,
                    contentDescription = null,
                    tint = ElectricSkyCyan,
                    modifier = Modifier
                      .padding(8.dp)
                      .size(18.dp),
                  )
                }
                Text(
                  text = "FREE MATCH",
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                  ),
                  color = TextPrimary,
                  maxLines = 1,
                )
              }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.62f)),
                modifier = Modifier.neonOuterGlow(
                  glowColor = ActionBlueStart.copy(alpha = 0.30f),
                  cornerRadius = 12.dp,
                  spread = 2.dp,
                  layers = 2,
                  secondaryGlowColor = NeonPurpleGlow,
                ),
              ) {
                Box(
                  modifier = Modifier
                    .background(
                      Brush.horizontalGradient(
                        colors = listOf(ActionBlueStart, ActionBlueEnd)
                      )
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = "VIEW FREE",
                      style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp,
                      ),
                      color = TextPrimary,
                      maxLines = 1,
                      softWrap = false,
                    )
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                      contentDescription = "View Free Matches",
                      tint = TextPrimary,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 5. Interactive Poll Card
      item {
        HomePollCard(
          selectedOptionId = selectedPollOption,
          onVote = onVotePoll,
        )
      }

      // 6. CUSTOMER SUPPORT Card
      item {
        NeonGlowCard(
          cornerRadius = 18.dp,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_customer_support_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, NeonCardBorder),
              ) {
                Icon(
                  imageVector = Icons.Filled.SupportAgent,
                  contentDescription = "Customer Support",
                  tint = ElectricCyanBright,
                  modifier = Modifier.padding(10.dp).size(24.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "CUSTOMER SUPPORT",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = TextPrimary,
                )
                Text(
                  text = "Need help with deposits, room IDs, or disputes?",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }

            NeonPrimaryCtaButton(
              onClick = { showSupportDialog = true },
              cornerRadius = 12.dp,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("home_support_button"),
            ) {
              Text(
                text = "CONTACT SUPPORT",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
              )
            }
          }
        }
      }
    }
  }

  if (showSupportDialog) {
    val supportEmail = appConfig.supportEmail.ifBlank { DEFAULT_SUPPORT_EMAIL }
    val shareLink = appConfig.shareLink
    val playerUidText = profile?.id?.take(12) ?: "-"
    AlertDialog(
      onDismissRequest = { showSupportDialog = false },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Customer Support",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "For manual deposit/withdrawal verification, custom room issues, or account support, reach out with your Player ID & UTR reference:",
            style = MaterialTheme.typography.bodyMedium,
          )
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = PureBlack,
            border = BorderStroke(1.dp, DeepNeonBlue),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Support Email", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(supportEmail, style = MaterialTheme.typography.labelMedium, color = ElectricCyanBright)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Player Ref: $playerUidText", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
              }
              IconButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(supportEmail))
                  onShowFeedback("Support email copied")
                }
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy support email", tint = ElectricCyan)
              }
            }
          }
          if (shareLink.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = PureBlack,
              border = BorderStroke(1.dp, DeepNeonBlue),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Share Survive Time", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                  Text(shareLink, style = MaterialTheme.typography.labelMedium, color = ElectricCyanBright, maxLines = 1)
                }
                IconButton(
                  onClick = {
                    clipboardManager.setText(AnnotatedString(shareLink))
                    onShowFeedback("Share link copied")
                  },
                  modifier = Modifier.testTag("home_copy_share_link_button"),
                ) {
                  Icon(Icons.Filled.ContentCopy, contentDescription = "Copy share link", tint = ElectricCyan)
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { showSupportDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyan),
        ) {
          Text("Done")
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            clipboardManager.setText(AnnotatedString(profile?.id ?: ""))
            onShowFeedback("Player ID copied")
          }
        ) {
          Text("Copy ID", color = ElectricCyanBright)
        }
      },
    )
  }

  if (showNoticesDialog) {
    AlertDialog(
      onDismissRequest = { showNoticesDialog = false },
      containerColor = NeonElevated,
      titleContentColor = Color.White,
      textContentColor = TextSecondary,
      title = {
        Text(
          text = "Arena Notices (${noticesList.size})",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          noticesList.forEach { noticeItem ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = PureBlack,
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = noticeItem,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { showNoticesDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = DeepNeonBlue, contentColor = Color.White),
          border = BorderStroke(1.dp, ElectricCyanNeon),
        ) {
          Text("Got It")
        }
      },
    )
  }
}

@Composable
private fun HomePollCard(
  selectedOptionId: String?,
  onVote: (String) -> Unit,
) {
  val totalVotes = HOME_POLL_OPTIONS.sumOf { option ->
    option.baseVotes + if (selectedOptionId == option.id) 1 else 0
  }

  NeonGlowCard(
    cornerRadius = 18.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("home_poll_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.HowToVote,
            contentDescription = "Poll",
            tint = ElectricCyan,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "ARENA POLL",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanBright,
          )
        }
        Text(
          text = "$totalVotes votes",
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
        )
      }

      Text(
        text = "Which custom room mode should open tonight?",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HOME_POLL_OPTIONS.forEach { option ->
          val isSelected = selectedOptionId == option.id
          val votes = option.baseVotes + if (isSelected) 1 else 0
          val fraction = (votes.toFloat() / totalVotes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
          val animatedFraction by animateFloatAsState(
            targetValue = if (selectedOptionId != null) fraction else 0f,
            label = "poll_bar_${option.id}",
          )
          val pct = ((votes.toFloat() / totalVotes.coerceAtLeast(1)) * 100).toInt()

          Surface(
            onClick = { onVote(option.id) },
            shape = RoundedCornerShape(12.dp),
            color = PureBlack,
            border = BorderStroke(
              width = if (isSelected) 1.4.dp else 1.dp,
              color = if (isSelected) ElectricCyan else DeepNeonBlue,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("home_poll_option_${option.id}"),
          ) {
            Box(modifier = Modifier.fillMaxSize()) {
              if (selectedOptionId != null) {
                Box(
                  modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedFraction)
                    .background(
                      if (isSelected) ElectricCyan.copy(alpha = 0.24f)
                      else DeepNeonBlueFill.copy(alpha = 0.5f)
                    )
                )
              }

              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = "Voted",
                      tint = ElectricCyanBright,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                  Text(
                    text = option.label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else TextSecondary,
                  )
                }

                if (selectedOptionId != null) {
                  Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) ElectricCyanBright else TextMuted,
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
