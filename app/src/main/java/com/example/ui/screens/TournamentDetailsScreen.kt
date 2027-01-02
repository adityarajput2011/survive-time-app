package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonCrystalBorderBrush
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.theme.ActionBlueEnd
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.CoralCredential
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.ElectricSkyCyan
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.NeonPurpleGlow
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueContainer
import com.example.ui.theme.VerifiedBlueGlow
import com.example.ui.viewmodel.MatchesUiState
import com.example.ui.viewmodel.computeRemainingBalanceAfterJoin
import com.example.ui.viewmodel.hasSufficientBalanceForJoin
import java.util.Locale

private val DETAILS_BG = PureBlack
private val RULE_LEADING_INDEX_REGEX = Regex("""^\d+[\.\)\:\-]\s*""")

fun buildStructuredTournamentRules(
  tournament: Tournament,
  adminRulesText: String? = null,
): List<String> {
  val normalizedMode = normalizeModeLabel(tournament.mode)
  val baseRules = mutableListOf(
    "\"HORSE\" / PANEL / HACK = Permanent Ban",
    "Join the custom room 10 minutes before match start using your registered IGN & UID only.",
    "Room ID & Password unlock right inside Tournament Credentials and My Matches once released.",
    "Do not share Room ID or Password with unregistered players — unverified players will be kicked.",
    "Teaming, wall/rooftop glitches, emulators, or third-party scripts lead to instant disqualification.",
    "PC / Controller players are strictly prohibited — mobile players only.",
  )

  val modeRules = when (normalizedMode) {
    "Survival" -> listOf(
      "Classic Battle Royale Survival scoring applies: Booyah + Top 3 podium positions share the prize pool.",
      "Minimum placement / survival tie-breakers are verified from in-game final scoreboard screenshots.",
      "Camp abuse outside safe-zone exploits or bug spots is strictly prohibited.",
    )
    "Per Kill" -> listOf(
      "Every verified elimination awards Per-Kill bounty plus Booyah bonus where listed.",
      "Final kill count from the official end-of-match scoreboard decides per-kill payouts.",
      "Intentional self-elimination or kill feeding between squads voids all payouts.",
    )
    "Lone Wolf Head 1v1", "Lone Wolf Head 2v2" -> listOf(
      "Lone Wolf Iron Cage Fair Headshot Only Combat — only headshot kills count.",
      "Body-shot elimination or deliberate weapon spam outside agreed headshot rules may forfeit the round.",
      "Grenade, flashbang, smoke, and prohibited character skill abuse are strictly disallowed.",
      "Winner takes 100% of the match prize pool after result verification.",
    )
    "Lone Wolf", "Lone Wolf 2v2" -> listOf(
      "Lone Wolf Iron Cage Fair Combat — stick strictly to lobby round & weapon limits.",
      "Grenade, flashbang, smoke, and prohibited character skill abuse are strictly disallowed.",
      "Match result is final once verified by Survive Time Admins via lobby scoreboard & recording.",
      "Winner takes 100% of the match prize pool.",
    )
    "Clash Squad Head 1v1/2v2" -> listOf(
      "Clash Squad Fair Headshot Only Combat — only headshot kills count unless room settings specify otherwise.",
      "No rooftop/box climbing glitches, grenade spam, or flashbang abuse.",
      "Do not quit mid-match — early exits forfeit your slot and entry fee.",
      "Winning player/duo claims 100% of the match prize pool.",
    )
    "Clash Squad 1v1/2v2" -> listOf(
      "Clash Squad Fair 1v1 / 2v2 Custom Room Combat.",
      "No rooftop glitches, grenade spam, or unauthorized character/loadout exploits.",
      "Do not quit mid-match — disconnects count as round loss unless room host restarts.",
      "Winning player/duo claims 100% of the match prize pool.",
    )
    else -> listOf(
      "Follow all room-host weapon and character skill restrictions announced before start.",
      "Winner claims the listed prize pool after automated & admin verification.",
    )
  }

  val combined = (baseRules + modeRules).toMutableList()
  val extraAdminRules = adminRulesText
    ?.lines()
    ?.map { it.trim().replace(RULE_LEADING_INDEX_REGEX, "").trim() }
    ?.filter { line ->
      line.isNotBlank() &&
        combined.none { existing -> existing.equals(line, ignoreCase = true) }
    }
    .orEmpty()
  combined.addAll(extraAdminRules)
  return combined.distinct()
}

private fun formatMapTileLabel(tournament: Tournament): String {
  val raw = resolveTournamentMap(tournament)
  return raw.lowercase(Locale.US)
    .split(" ")
    .joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }
}

fun formatJoinedConfirmedLabel(slotNumber: Int?): String {
  return "JOINED • SLOT #${slotNumber ?: 1} CONFIRMED"
}

data class ResolvedTournamentDetailsState(
  val joinedCount: Int,
  val spotsLeft: Int,
  val isFull: Boolean,
  val currentUserParticipant: TournamentEntry?,
  val mergedParticipants: List<TournamentEntry> = emptyList(),
  val isSyncingInitialSlots: Boolean = false,
)

fun resolveTournamentDetailsState(
  tournament: Tournament,
  participants: List<TournamentEntry>,
  candidateUserIds: Collection<String>,
  isLoadingDetails: Boolean,
  detailsError: String?,
  fallbackUserEntry: TournamentEntry?,
  fallbackSlotCount: Int?,
): ResolvedTournamentDetailsState {
  val maxSlots = tournament.max_slots.coerceAtLeast(1)
  val matchedParticipant = participants.firstOrNull { it.matchesAnyUserId(candidateUserIds) }
  val liveCompleted = !isLoadingDetails && detailsError == null
  val mergedParticipants = buildList {
    addAll(participants)
    if (fallbackUserEntry != null && matchedParticipant == null && !liveCompleted) {
      add(fallbackUserEntry)
    }
  }.distinctBy { entry ->
    entry.id.takeIf { it.isNotBlank() } ?: "${entry.resolvedUserId()}_${entry.slot_number ?: 0}"
  }.sortedWith(
    compareBy<TournamentEntry>({ it.slot_number ?: Int.MAX_VALUE }, { it.created_at ?: "" }, { it.id })
  )
  val isSyncingInitialSlots = isLoadingDetails && detailsError == null && mergedParticipants.isEmpty() && fallbackSlotCount == null
  val joinedCount = when {
    detailsError != null -> maxOf(mergedParticipants.size, fallbackSlotCount ?: 0)
    isLoadingDetails && mergedParticipants.isEmpty() -> fallbackSlotCount ?: 0
    else -> mergedParticipants.size
  }
  val currentUserParticipant = if (liveCompleted) {
    matchedParticipant
  } else {
    matchedParticipant ?: fallbackUserEntry
  }
  val spotsLeft = (maxSlots - joinedCount).coerceAtLeast(0)
  val isFull = tournament.max_slots > 0 && joinedCount >= tournament.max_slots
  return ResolvedTournamentDetailsState(
    joinedCount = joinedCount,
    spotsLeft = spotsLeft,
    isFull = isFull,
    currentUserParticipant = currentUserParticipant,
    mergedParticipants = mergedParticipants,
    isSyncingInitialSlots = isSyncingInitialSlots,
  )
}

@Composable
fun TournamentDetailsFullScreenDialog(
  state: MatchesUiState,
  currentUserId: String?,
  profileId: String? = null,
  playerIgn: String,
  walletBalance: Double,
  adminRulesText: String? = null,
  onEnsureLiveDetailsLoaded: (String) -> Unit = {},
  onRetryLoadDetails: (String) -> Unit = {},
  onClose: () -> Unit,
  onOpenConfirmJoin: (Tournament) -> Unit,
  onDismissConfirmJoin: () -> Unit,
  onConfirmAndJoin: () -> Unit,
  onShowFeedback: (String) -> Unit,
) {
  val tournament = state.selectedTournament ?: return
  val tid = tournament.resolvedId()
  val candidateUserIds = remember(currentUserId, profileId) {
    listOfNotNull(currentUserId, profileId).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
  }

  LaunchedEffect(tid, currentUserId, profileId) {
    if (tid.isNotBlank()) {
      onEnsureLiveDetailsLoaded(tid)
    }
  }

  val entries = state.selectedTournamentEntries
  val maxSlots = tournament.max_slots.coerceAtLeast(1)
  val fallbackUserEntry = remember(state.userEntriesByTournamentId, tid) {
    state.userEntriesByTournamentId[tid]
      ?: state.userEntriesByTournamentId.entries.firstOrNull { it.key.trim().equals(tid, ignoreCase = true) }?.value
  }
  val fallbackSlotCount = remember(state.slotCountsByTournamentId, tid) {
    (state.slotCountsByTournamentId[tid]
      ?: state.slotCountsByTournamentId.entries.firstOrNull { it.key.trim().equals(tid, ignoreCase = true) }?.value)?.toInt()
  }
  val detailsState = remember(
    tournament,
    entries,
    candidateUserIds,
    state.isLoadingDetails,
    state.detailsError,
    fallbackUserEntry,
    fallbackSlotCount,
  ) {
    resolveTournamentDetailsState(
      tournament = tournament,
      participants = entries,
      candidateUserIds = candidateUserIds,
      isLoadingDetails = state.isLoadingDetails,
      detailsError = state.detailsError,
      fallbackUserEntry = fallbackUserEntry,
      fallbackSlotCount = fallbackSlotCount,
    )
  }
  val userEntry = detailsState.currentUserParticipant
  val userEntryDisplaySlot = remember(userEntry, detailsState.mergedParticipants) {
    userEntry?.let { entry ->
      entry.slot_number ?: (
        detailsState.mergedParticipants.indexOfFirst {
          (it.id.isNotBlank() && it.id == entry.id) ||
            it.resolvedUserId().trim().lowercase() == entry.resolvedUserId().trim().lowercase()
        }.takeIf { it >= 0 }?.plus(1) ?: 1
        )
    }
  }
  val filledSlots = detailsState.joinedCount
  val isFull = detailsState.isFull
  val statusUpper = tournament.status.trim().uppercase(Locale.US).ifBlank { "UPCOMING" }
  val statusLower = statusUpper.lowercase(Locale.US)
  val isClosed = statusLower in setOf("completed", "finished", "cancelled", "archived")

  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val bannerFallback = painterResource(modeSpec?.bannerResId ?: R.drawable.img_mode_lone_wolf)
  val bannerModel: Any = tournament.banner_url?.takeIf {
    it.startsWith("http://") || it.startsWith("https://")
  } ?: modeSpec?.bannerModel(state.modeBannerUrls) ?: R.drawable.img_mode_lone_wolf

  val mapTitle = formatMapTileLabel(tournament)
  val scheduleText = formatIsoTimestamp(tournament.effectiveStartRaw)
  val formatBadge = resolveTournamentFormatBadge(tournament)
  val prizeSummary = resolveTournamentPrizeBadge(tournament)
  val rules = remember(tid, tournament.mode, adminRulesText) {
    buildStructuredTournamentRules(tournament, adminRulesText)
  }

  var selectedSubTab by rememberSaveable(tid) { mutableIntStateOf(0) }
  val clipboardManager = LocalClipboardManager.current

  Dialog(
    onDismissRequest = {
      if (state.confirmingJoinTournament == null) onClose()
    },
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    BackHandler {
      if (state.confirmingJoinTournament != null) {
        onDismissConfirmJoin()
      } else {
        onClose()
      }
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(DETAILS_BG)
        .statusBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 720.dp)
          .testTag("tournament_details_screen"),
      ) {
        if (isClosed) {
          CompletedMatchDetailsContent(
            tournament = tournament,
            entries = detailsState.mergedParticipants,
            userEntry = userEntry,
            candidateUserIds = candidateUserIds,
            playerIgn = playerIgn,
            modeBannerUrls = state.modeBannerUrls,
            adminRulesText = adminRulesText,
            isLoading = state.isLoadingDetails,
            detailsError = state.detailsError,
            onRetry = { onRetryLoadDetails(tid) },
            onClose = onClose,
          )
        } else {
        // Top Bar matching Screenshot 2
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            IconButton(
              onClick = onClose,
              modifier = Modifier
                .size(48.dp)
                .testTag("details_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Tournament",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
              )
              Text(
                text = "${tournament.title} • $mapTitle • $scheduleText",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyanBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          val statusBorder = when (statusLower) {
            "live", "ongoing", "active" -> VerifiedBlue.copy(alpha = 0.85f)
            "completed", "finished", "archived" -> TextMuted.copy(alpha = 0.55f)
            "cancelled" -> AmberWarm.copy(alpha = 0.65f)
            else -> ActionBlueEnd.copy(alpha = 0.85f)
          }
          val statusColor = when (statusLower) {
            "live", "ongoing", "active" -> ElectricCyanNeon
            "completed", "finished", "archived" -> TextMuted
            "cancelled" -> AmberWarm
            else -> TextPrimary
          }
          val isUpcomingBadge = statusLower !in setOf("live", "ongoing", "active", "completed", "finished", "archived", "cancelled")
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isUpcomingBadge) Color.Transparent else NeonCard,
            border = BorderStroke(1.dp, statusBorder),
            modifier = Modifier.padding(end = 8.dp),
          ) {
            Box(
              modifier = Modifier
                .then(
                  if (isUpcomingBadge) {
                    Modifier.background(Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd)))
                  } else {
                    Modifier
                  }
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Text(
                text = statusUpper,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.5.sp,
                  letterSpacing = 0.4.sp,
                ),
                color = statusColor,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }

        // Scrollable Body
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // 1. Banner Artwork Card
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = NeonCard,
              border = BorderStroke(1.2.dp, neonCrystalBorderBrush(cyanAlpha = 0.88f, purpleAlpha = 0.78f)),
              modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .neonOuterGlow(
                  glowColor = ElectricCyanNeon.copy(alpha = 0.28f),
                  cornerRadius = 14.dp,
                  spread = 2.5.dp,
                  layers = 2,
                  secondaryGlowColor = NeonPurpleGlow,
                ),
            ) {
              AsyncImage(
                model = bannerModel,
                contentDescription = "${tournament.title} Banner",
                placeholder = bannerFallback,
                error = bannerFallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }

          // 2. Action Feedback Banner (after join or error)
          if (!state.actionMessage.isNullOrBlank()) {
            item {
              val isSuccessMsg = state.actionMessage.startsWith("Joined", ignoreCase = true)
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSuccessMsg) DeepNeonBlueFill else AmberContainer,
                border = BorderStroke(
                  1.dp,
                  if (isSuccessMsg) ElectricCyanNeon.copy(alpha = 0.78f) else AmberWarm.copy(alpha = 0.65f),
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("details_action_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = if (isSuccessMsg) Icons.Filled.CheckCircle else Icons.Filled.Info,
                    contentDescription = null,
                    tint = if (isSuccessMsg) ElectricCyanBright else AmberWarm,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = state.actionMessage,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isSuccessMsg) ElectricCyanBright else AmberWarm,
                  )
                }
              }
            }
          }

          // 3. Tournament Credentials Card (coral/red key + Room ID + Password)
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = NeonCard,
              border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.82f, purpleAlpha = 0.70f)),
              modifier = Modifier
                .fillMaxWidth()
                .neonOuterGlow(
                  glowColor = NeonCardOuterGlow,
                  cornerRadius = 14.dp,
                  spread = 2.5.dp,
                  layers = 2,
                  secondaryGlowColor = NeonPurpleGlow,
                )
                .testTag("details_credentials_card"),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                      imageVector = Icons.Filled.Key,
                      contentDescription = "Tournament Credentials",
                      tint = CoralCredential,
                      modifier = Modifier.size(17.dp),
                    )
                    Text(
                      text = "Tournament Credentials",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = CoralCredential,
                    )
                  }

                  if (userEntry != null) {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = VerifiedBlueContainer,
                      border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.9f, purpleAlpha = 0.7f)),
                      modifier = Modifier
                        .neonOuterGlow(
                          glowColor = VerifiedBlueGlow,
                          cornerRadius = 8.dp,
                          spread = 2.5.dp,
                          layers = 2,
                          secondaryGlowColor = NeonPurpleGlow,
                        )
                        .testTag("details_credentials_slot_badge"),
                    ) {
                      Text(
                        text = "SLOT #${userEntryDisplaySlot ?: 1}",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Bold,
                          fontSize = 11.sp,
                        ),
                        color = ElectricCyanNeon,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                }

                val canSeeRoom = (userEntry != null || tournament.show_room_publicly == true) &&
                  !tournament.room_id.isNullOrBlank()
                val roomIdText = if (canSeeRoom) tournament.room_id.orEmpty() else "Not Available"
                val canSeePass = (userEntry != null || tournament.show_room_publicly == true) &&
                  !tournament.room_password.isNullOrBlank()
                val roomPassText = if (canSeePass) tournament.room_password.orEmpty() else "Not Available"

                CredentialFieldRow(
                  label = "Room ID:",
                  value = roomIdText,
                  isAvailable = canSeeRoom,
                  onCopy = if (canSeeRoom) {
                    {
                      clipboardManager.setText(AnnotatedString(roomIdText))
                      onShowFeedback("Room ID copied")
                    }
                  } else {
                    null
                  },
                )

                CredentialFieldRow(
                  label = "Password:",
                  value = roomPassText,
                  isAvailable = canSeePass,
                  onCopy = if (canSeePass) {
                    {
                      clipboardManager.setText(AnnotatedString(roomPassText))
                      onShowFeedback("Room Password copied")
                    }
                  } else {
                    null
                  },
                )
              }
            }
          }

          // 4. 3 Info Tiles: MAP | SCHEDULE | SLOTS
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              DetailsMetaTile(
                label = "MAP",
                value = mapTitle,
                modifier = Modifier.weight(1f),
              )
              DetailsMetaTile(
                label = "SCHEDULE",
                value = scheduleText,
                modifier = Modifier.weight(1.15f),
              )
              val slotsTileValue = if (detailsState.isSyncingInitialSlots && filledSlots == 0) {
                "•/$maxSlots"
              } else {
                "$filledSlots/$maxSlots"
              }
              DetailsMetaTile(
                label = "SLOTS",
                value = slotsTileValue,
                valueColor = if (userEntry != null) ElectricCyanBright else Color.White,
                modifier = Modifier
                  .weight(0.85f)
                  .testTag("details_slots_tile"),
              )
            }
          }

          // 5. Sub-tabs: Prize Pool | Players (count) | Rules
          item {
            val playersTabCount = if (detailsState.isSyncingInitialSlots && filledSlots == 0) null else filledSlots
            DetailsSubTabBar(
              selectedTab = selectedSubTab,
              playersCount = playersTabCount,
              onSelectTab = { selectedSubTab = it },
            )
          }

          // 6. Sub-tab Content
          when (selectedSubTab) {
            0 -> {
              item {
                PrizeDistributionCard(
                  tournament = tournament,
                  formatBadge = formatBadge,
                  prizeSummary = prizeSummary,
                )
              }
            }

            1 -> {
              val rosterEntries = detailsState.mergedParticipants
              if (state.isLoadingDetails && rosterEntries.isEmpty()) {
                item {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeonCard,
                    border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      CircularProgressIndicator(color = ElectricCyanNeon, strokeWidth = 2.5.dp)
                    }
                  }
                }
              } else if (!state.detailsError.isNullOrBlank() && rosterEntries.isEmpty()) {
                item {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberContainer,
                    border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.6f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("details_players_error"),
                  ) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text(
                        text = state.detailsError,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AmberWarm,
                        textAlign = TextAlign.Center,
                      )
                      OutlinedButton(
                        onClick = { onRetryLoadDetails(tid) },
                        border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.7f)),
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) {
                        Text("Retry Loading Players", color = ElectricCyanBright)
                      }
                    }
                  }
                }
              } else if (rosterEntries.isEmpty()) {
                item {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeonCard,
                    border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("details_players_empty"),
                  ) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = "No Players Registered Yet",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                      )
                      Text(
                        text = "Be the first survivor to claim Slot #1 in this lobby.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                      )
                    }
                  }
                }
              } else {
                itemsIndexed(rosterEntries, key = { idx, item -> item.id.ifBlank { "${item.resolvedUserId()}_$idx" } }) { idx, entry ->
                  val isCurrentUser = entry.matchesAnyUserId(candidateUserIds)
                  val displayIgn = entry.in_game_name?.takeIf { it.isNotBlank() }
                    ?: if (isCurrentUser && playerIgn.isNotBlank()) playerIgn else "Survivor #${entry.slot_number ?: (idx + 1)}"
                  PlayerRosterRowCard(
                    slotNumber = entry.slot_number ?: (idx + 1),
                    ign = displayIgn,
                    isCurrentUser = isCurrentUser,
                  )
                }
              }
            }

            else -> {
              item {
                ScreenRecordingNoticeBox()
              }
              item {
                NeonGlowCard(
                  cornerRadius = 16.dp,
                  containerColor = NeonCard,
                  borderBrush = neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.72f),
                  secondaryGlowColor = NeonPurpleGlow,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("details_rules_card"),
                ) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = "MATCH RULES & REGULATIONS",
                        style = MaterialTheme.typography.titleSmall.copy(
                          fontWeight = FontWeight.Bold,
                          letterSpacing = 0.5.sp,
                        ),
                        color = ElectricSkyCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                          .weight(1f)
                          .padding(end = 8.dp),
                      )
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DeepNeonBlueFill,
                        border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.75f, purpleAlpha = 0.65f)),
                      ) {
                        Text(
                          text = "${rules.size} Rules",
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = ElectricSkyCyan,
                          maxLines = 1,
                          softWrap = false,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                      }
                    }

                    HorizontalDivider(
                      thickness = 1.dp,
                      color = NeonCardBorder.copy(alpha = 0.35f),
                    )

                    rules.forEachIndexed { idx, ruleText ->
                      NumberedRuleRow(index = idx, ruleText = ruleText)
                      if (idx != rules.lastIndex) {
                        HorizontalDivider(
                          thickness = 0.8.dp,
                          color = NeonCardBorder.copy(alpha = 0.24f),
                          modifier = Modifier.padding(horizontal = 14.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          item {
            Spacer(modifier = Modifier.height(6.dp))
          }
        }

        // Sticky Bottom CTA Bar
        Surface(
          color = DETAILS_BG,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding(),
          ) {
            HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.45f))
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
              val isEnrolled = userEntry != null
              val isCheckingLiveSlots = detailsState.isSyncingInitialSlots
              val canJoin = !isEnrolled && !isCheckingLiveSlots && !isFull && !isClosed
              val ctaLabel = when {
                isEnrolled -> formatJoinedConfirmedLabel(userEntryDisplaySlot)
                isCheckingLiveSlots -> "SYNCING SLOTS..."
                isClosed -> "Tournament ${statusUpper.lowercase(Locale.US).replaceFirstChar { it.uppercase() }}"
                isFull -> "SLOT FULL"
                tournament.entry_fee <= 0.0 -> "Join - FREE"
                else -> "Join - ${formatCurrency(tournament.entry_fee)}"
              }
              val ctaBrush = when {
                isEnrolled -> Brush.horizontalGradient(listOf(VerifiedBlueContainer, DeepNeonBlueFill))
                canJoin -> Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd))
                else -> Brush.horizontalGradient(listOf(Color(0xFF1F2937), Color(0xFF111827)))
              }
              val ctaTextColor = when {
                isEnrolled -> ElectricCyanNeon
                canJoin -> TextPrimary
                else -> TextSecondary
              }

              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 50.dp)
                  .then(
                    if (canJoin) {
                      Modifier.neonOuterGlow(
                        glowColor = ActionBlueStart.copy(alpha = 0.30f),
                        cornerRadius = 12.dp,
                        spread = 2.5.dp,
                        layers = 2,
                        secondaryGlowColor = NeonPurpleGlow,
                      )
                    } else if (isEnrolled) {
                      Modifier.neonOuterGlow(
                        glowColor = VerifiedBlueGlow,
                        cornerRadius = 12.dp,
                        spread = 2.5.dp,
                        layers = 2,
                        secondaryGlowColor = NeonPurpleGlow,
                      )
                    } else {
                      Modifier
                    }
                  )
                  .clip(RoundedCornerShape(12.dp))
                  .background(ctaBrush)
                  .then(
                    if (isEnrolled) {
                      Modifier.border(
                        width = 1.dp,
                        color = VerifiedBlue.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(12.dp),
                      )
                    } else if (canJoin) {
                      Modifier.clickable { onOpenConfirmJoin(tournament) }
                    } else {
                      Modifier
                    }
                  )
                  .padding(horizontal = 16.dp, vertical = 13.dp)
                  .testTag("details_join_cta_button"),
                contentAlignment = Alignment.Center,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (isEnrolled) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = null,
                      tint = VerifiedBlue,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.5.sp,
                    ),
                    color = ctaTextColor,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
        }
      }

      // Render Confirm Match Entry Sheet inside the Dialog window so it sits above Details
      val confirmingTournament = state.confirmingJoinTournament
      if (confirmingTournament != null) {
        ConfirmMatchEntryBottomSheet(
          tournament = confirmingTournament,
          playerIgn = playerIgn,
          walletBalance = walletBalance,
          isJoining = state.isJoining,
          errorMessage = state.joinSheetError,
          onConfirmJoin = onConfirmAndJoin,
          onDismiss = onDismissConfirmJoin,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmMatchEntryBottomSheet(
  tournament: Tournament,
  playerIgn: String,
  walletBalance: Double,
  isJoining: Boolean,
  errorMessage: String?,
  onConfirmJoin: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val entryFee = tournament.entry_fee.coerceAtLeast(0.0)
  val remainingBalance = computeRemainingBalanceAfterJoin(walletBalance, entryFee)
  val hasEnough = hasSufficientBalanceForJoin(walletBalance, entryFee)
  val safeIgn = playerIgn.takeIf { it.isNotBlank() } ?: "SURVIVOR"

  ModalBottomSheet(
    onDismissRequest = { if (!isJoining) onDismiss() },
    sheetState = sheetState,
    containerColor = NeonSurface,
    contentColor = TextPrimary,
    dragHandle = null,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 18.dp, vertical = 20.dp)
        .testTag("confirm_match_entry_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = "CONFIRM MATCH ENTRY",
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp,
          ),
          color = Color.White,
        )
        Text(
          text = "IGN: $safeIgn",
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
          color = TextSecondary,
        )
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = NeonCard,
        border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          ConfirmBalanceRow(
            label = "Wallet Balance",
            value = formatCurrency(walletBalance),
            valueColor = Color.White,
          )
          ConfirmBalanceRow(
            label = "Entry Fee",
            value = formatCurrency(entryFee),
            valueColor = AmberAccent,
          )
          HorizontalDivider(color = NeonCardBorder.copy(alpha = 0.45f))
          ConfirmBalanceRow(
            label = "Remaining After Join",
            value = if (remainingBalance < 0) "-${formatCurrency(-remainingBalance)}" else formatCurrency(remainingBalance),
            valueColor = if (hasEnough) ElectricCyanBright else DangerText,
          )
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = CoralCredential.copy(alpha = 0.14f),
          border = BorderStroke(1.2.dp, DangerText.copy(alpha = 0.8f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("confirm_join_error_banner"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "JOIN FAILED",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
              ),
              color = DangerText,
            )
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = Color.White,
            )
          }
        }
      }

      val btnGradient = if (isJoining) {
        Brush.horizontalGradient(listOf(DeepNeonBlueFill, ActionBlueStart.copy(alpha = 0.5f)))
      } else {
        Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd))
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .neonOuterGlow(
            glowColor = ActionBlueStart.copy(alpha = 0.30f),
            cornerRadius = 12.dp,
            spread = 2.5.dp,
            layers = 2,
            secondaryGlowColor = NeonPurpleGlow,
          )
          .clip(RoundedCornerShape(12.dp))
          .background(btnGradient)
          .clickable(enabled = !isJoining, onClick = onConfirmJoin)
          .padding(horizontal = 16.dp, vertical = 13.dp)
          .testTag("confirm_and_join_button"),
        contentAlignment = Alignment.Center,
      ) {
        if (isJoining) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.2.dp,
              color = TextPrimary,
            )
            Text(
              text = "JOINING...",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = TextPrimary,
            )
          }
        } else {
          Text(
            text = if (entryFee <= 0.0) "CONFIRM & JOIN (FREE)" else "CONFIRM & JOIN (${formatCurrency(entryFee)})",
            style = MaterialTheme.typography.titleSmall.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.4.sp,
            ),
            color = TextPrimary,
            maxLines = 1,
          )
        }
      }

      OutlinedButton(
        onClick = { if (!isJoining) onDismiss() },
        enabled = !isJoining,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.5f)),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("confirm_join_cancel_button"),
      ) {
        Text(
          text = "Cancel",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
      }
    }
  }
}

@Composable
private fun ConfirmBalanceRow(
  label: String,
  value: String,
  valueColor: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = TextSecondary,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.ExtraBold),
      color = valueColor,
    )
  }
}

@Composable
private fun CredentialFieldRow(
  label: String,
  value: String,
  isAvailable: Boolean,
  onCopy: (() -> Unit)?,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = NeonInputFill,
    border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = if (onCopy != null) 4.dp else 12.dp, top = 6.dp, bottom = 6.dp)
        .heightIn(min = 34.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
        color = CoralCredential,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = value,
          style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (isAvailable) FontWeight.ExtraBold else FontWeight.Medium,
          ),
          color = if (isAvailable) ElectricCyanBright else TextMuted,
        )
        if (onCopy != null) {
          IconButton(
            onClick = onCopy,
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = "Copy $label",
              tint = ElectricCyanBright,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DetailsMetaTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  valueColor: Color = Color.White,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = NeonCard,
    border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.65f, purpleAlpha = 0.55f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.4.sp,
        ),
        color = TextMuted,
        maxLines = 1,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
        color = valueColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun DetailsSubTabBar(
  selectedTab: Int,
  playersCount: Int?,
  onSelectTab: (Int) -> Unit,
) {
  val playersLabel = if (playersCount == null) "Players (•)" else "Players ($playersCount)"
  val tabs = listOf(
    Triple(Icons.Filled.EmojiEvents, "Prize Pool", 1.06f),
    Triple(Icons.Filled.Group, playersLabel, 1.24f),
    Triple(Icons.Filled.Shield, "Rules", 0.78f),
  )
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    tabs.forEachIndexed { index, (icon, title, tabWeight) ->
      val selected = selectedTab == index
      Surface(
        onClick = { onSelectTab(index) },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DeepNeonBlueFill else NeonCard,
        border = if (selected) {
          BorderStroke(1.2.dp, neonCrystalBorderBrush(cyanAlpha = 0.92f, purpleAlpha = 0.78f))
        } else {
          BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.42f))
        },
        modifier = Modifier
          .weight(tabWeight)
          .heightIn(min = 48.dp)
          .then(
            if (selected) {
              Modifier.neonOuterGlow(
                glowColor = ElectricCyanNeon.copy(alpha = 0.22f),
                cornerRadius = 10.dp,
                spread = 2.dp,
                layers = 1,
                secondaryGlowColor = NeonPurpleGlow,
              )
            } else {
              Modifier
            }
          )
          .testTag("details_subtab_$index"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) ElectricCyanBright else TextSecondary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              fontSize = 11.5.sp,
            ),
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
          )
        }
      }
    }
  }
}

@Composable
private fun PrizeDistributionCard(
  tournament: Tournament,
  formatBadge: String,
  prizeSummary: String,
) {
  val prizeLabel = prizeSummary.lowercase(Locale.US)
    .split(" ")
    .joinToString(" ") { w -> w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() } }
  val entryBadgeText = if (tournament.entry_fee <= 0.0) "Entry FREE" else "Entry ${formatCurrency(tournament.entry_fee)}"

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = NeonCard,
    border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.78f, purpleAlpha = 0.68f)),
    modifier = Modifier
      .fillMaxWidth()
      .neonOuterGlow(
        glowColor = NeonCardOuterGlow,
        cornerRadius = 14.dp,
        spread = 2.5.dp,
        layers = 2,
        secondaryGlowColor = NeonPurpleGlow,
      )
      .testTag("details_prize_distribution_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .padding(end = 10.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = "Prize Distribution",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
          )
          Text(
            text = "Total Pool ${formatCurrency(tournament.prize_pool)} • $prizeLabel • $formatBadge",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = GoldPodium,
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
        ) {
          Text(
            text = entryBadgeText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanBright,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = AmberContainer,
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.72f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.EmojiEvents,
              contentDescription = "First Prize",
              tint = GoldPodium,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "#1",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = GoldPodium,
            )
          }
          Text(
            text = formatCurrency(tournament.prize_pool),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = AmberAccent,
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerRosterRowCard(
  slotNumber: Int,
  ign: String,
  isCurrentUser: Boolean,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = NeonCard,
    border = BorderStroke(
      width = 1.dp,
      color = if (isCurrentUser) ElectricCyanNeon.copy(alpha = 0.85f) else NeonCardBorder.copy(alpha = 0.38f),
    ),
    modifier = Modifier
      .fillMaxWidth()
      .then(
        if (isCurrentUser) {
          Modifier.neonOuterGlow(
            glowColor = ElectricCyanNeon.copy(alpha = 0.24f),
            cornerRadius = 12.dp,
            spread = 2.5.dp,
            layers = 2,
            secondaryGlowColor = NeonPurpleGlow,
          )
        } else {
          Modifier
        }
      )
      .testTag("details_player_row_$slotNumber"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        Surface(
          shape = CircleShape,
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.7f)),
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "#$slotNumber",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = ElectricCyanBright,
            )
          }
        }
        Text(
          text = ign.uppercase(Locale.US),
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      if (isCurrentUser) {
        Surface(
          shape = RoundedCornerShape(7.dp),
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.82f)),
        ) {
          Text(
            text = "YOU",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 10.sp,
            ),
            color = ElectricCyanBright,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      } else {
        Icon(
          imageVector = Icons.Filled.Person,
          contentDescription = null,
          tint = TextMuted,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun ScreenRecordingNoticeBox() {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFF1A1208),
    border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("details_screen_recording_notice"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Info,
          contentDescription = null,
          tint = AmberAccent,
          modifier = Modifier.size(17.dp),
        )
        Text(
          text = "Important Rule - Screen Recording Required",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = AmberAccent,
        )
      }
      Text(
        text = "• Start screen recording before entering the room.",
        style = MaterialTheme.typography.bodySmall,
        color = TextPrimary,
      )
      Text(
        text = "• If you get kicked and if the Management Team asks for your screen recording for any reason, you must provide it.",
        style = MaterialTheme.typography.bodySmall,
        color = TextPrimary,
      )
      Text(
        text = "No recording = No winning & No refund.",
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White,
      )
    }
  }
}

@Composable
private fun NumberedRuleRow(
  index: Int,
  ruleText: String,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(7.dp),
      color = NeonInputFill,
      border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.75f, purpleAlpha = 0.65f)),
      modifier = Modifier.size(28.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = index.toString(),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
          color = ElectricSkyCyan,
        )
      }
    }
    Box(
      modifier = Modifier
        .width(1.dp)
        .height(20.dp)
        .background(NeonCardBorder.copy(alpha = 0.28f)),
    )
    Text(
      text = ruleText,
      style = MaterialTheme.typography.bodySmall.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
      ),
      color = TextPrimary,
      modifier = Modifier.weight(1f),
    )
  }
}
