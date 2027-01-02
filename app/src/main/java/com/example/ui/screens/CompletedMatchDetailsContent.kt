package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.neonCrystalBorderBrush
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.parseIsoToEpochMillis
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.ElectricSkyCyan
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.NeonPurpleGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val COMPLETED_DETAILS_BG = PureBlack

private fun formatCompletedSubtitle(tournament: Tournament): String {
  val epoch = parseIsoToEpochMillis(tournament.effectiveStartRaw)
  val datePart = if (epoch != null) {
    SimpleDateFormat("d MMM", Locale.US).format(Date(epoch))
  } else {
    null
  }
  val timePart = if (epoch != null) {
    SimpleDateFormat("h:mm a", Locale.US).format(Date(epoch))
  } else {
    null
  }
  val modePart = normalizeModeLabel(tournament.mode).takeIf { it.isNotBlank() }
  val mapPart = tournament.map?.trim()?.takeIf { it.isNotEmpty() }
    ?.lowercase(Locale.US)
    ?.split(" ")
    ?.joinToString(" ") { w -> w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() } }

  return listOfNotNull(datePart, timePart, modePart, mapPart)
    .joinToString(" • ")
    .ifBlank { "Match Ended" }
}

private fun buildCompletedPrizeBreakdown(tournament: Tournament): List<Pair<Int, Double>> {
  val pool = tournament.prize_pool.coerceAtLeast(0.0)
  val modeLabel = normalizeModeLabel(tournament.mode)
  val isWinnerTakesAll = modeLabel.startsWith("Lone Wolf", ignoreCase = true) ||
    modeLabel.startsWith("Clash Squad", ignoreCase = true) ||
    tournament.max_slots <= 4

  if (isWinnerTakesAll || pool <= 0.0) {
    return listOf(1 to pool)
  }

  return if (modeLabel.equals("Per Kill", ignoreCase = true)) {
    val first = Math.round(pool * 0.40).toDouble()
    val second = Math.round(pool * 0.25).toDouble()
    val third = Math.round(pool * 0.20).toDouble()
    val fourth = (pool - first - second - third).coerceAtLeast(0.0)
    listOf(1 to first, 2 to second, 3 to third, 4 to fourth).filter { it.second > 0.0 }
  } else {
    // Survival / Battle Royale podium distribution summing to total pool
    val first = Math.round(pool * 0.45).toDouble()
    val second = Math.round(pool * 0.30).toDouble()
    val third = Math.round(pool * 0.15).toDouble()
    val fourth = (pool - first - second - third).coerceAtLeast(0.0)
    listOf(1 to first, 2 to second, 3 to third, 4 to fourth).filter { it.second > 0.0 }
  }
}

private fun resolveDisplayPlayerName(
  entry: TournamentEntry,
  index: Int,
  isCurrentUser: Boolean,
  playerIgn: String,
): String {
  return entry.in_game_name?.trim()?.takeIf { it.isNotEmpty() }
    ?: if (isCurrentUser && playerIgn.isNotBlank()) playerIgn.trim()
    else "Player ${entry.slot_number ?: (index + 1)}"
}

@Composable
fun CompletedMatchDetailsContent(
  tournament: Tournament,
  entries: List<TournamentEntry>,
  userEntry: TournamentEntry?,
  candidateUserIds: Collection<String>,
  playerIgn: String,
  modeBannerUrls: Map<String, String>,
  adminRulesText: String?,
  isLoading: Boolean,
  detailsError: String?,
  onRetry: () -> Unit,
  onClose: () -> Unit,
) {
  val tid = tournament.resolvedId()
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val bannerFallback = painterResource(modeSpec?.bannerResId ?: R.drawable.img_mode_lone_wolf)
  val bannerModel: Any = tournament.banner_url?.takeIf {
    it.startsWith("http://") || it.startsWith("https://")
  } ?: modeSpec?.bannerModel(modeBannerUrls) ?: R.drawable.img_mode_lone_wolf

  val subtitle = remember(tournament) { formatCompletedSubtitle(tournament) }
  val prizeRows = remember(tournament) { buildCompletedPrizeBreakdown(tournament) }
  val rules = remember(tid, tournament.mode, adminRulesText) {
    buildStructuredTournamentRules(tournament, adminRulesText)
  }
  val winnerRows = remember(entries) {
    entries.sortedWith(
      compareBy<TournamentEntry>(
        { it.rank ?: Int.MAX_VALUE },
        { -(it.payout ?: 0.0) },
        { -(it.kills ?: 0) },
        { it.slot_number ?: Int.MAX_VALUE },
      )
    )
  }

  var selectedTab by rememberSaveable(tid) { mutableIntStateOf(0) }
  val tabLabels = listOf("Winners", "Prizes", "Players", "Rules")

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(COMPLETED_DETAILS_BG)
      .navigationBarsPadding()
      .testTag("completed_match_details_screen"),
  ) {
    // Top Header: Circular dark-blue back button + "Match Details"
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier
          .size(48.dp)
          .testTag("details_back_button"),
      ) {
        Surface(
          shape = CircleShape,
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = Color.White,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }
      Text(
        text = "Match Details",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )
    }

    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 1. Top Match Summary Card
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = NeonCard,
          border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.78f, purpleAlpha = 0.68f)),
          modifier = Modifier
            .fillMaxWidth()
            .neonOuterGlow(
              glowColor = NeonCardOuterGlow,
              cornerRadius = 16.dp,
              spread = 2.5.dp,
              layers = 2,
              secondaryGlowColor = NeonPurpleGlow,
            )
            .testTag("completed_summary_card"),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              AsyncImage(
                model = bannerModel,
                contentDescription = "${tournament.title} Thumbnail",
                placeholder = bannerFallback,
                error = bannerFallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(64.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .border(1.dp, NeonCardBorder.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
              )

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.Top,
                ) {
                  Text(
                    text = tournament.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                      .weight(1f)
                      .padding(end = 8.dp),
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = DeepNeonBlueFill,
                    border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.42f)),
                  ) {
                    Text(
                      text = "ENDED",
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 0.5.sp,
                      ),
                      color = TextSecondary,
                      maxLines = 1,
                      softWrap = false,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
                Text(
                  text = subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.35f))

            // Bottom row: ENTRY FEE & PRIZE POOL only (no MATCH ID)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(28.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "ENTRY FEE",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                  ),
                  color = TextMuted,
                )
                Text(
                  text = if (tournament.entry_fee <= 0.0) "FREE" else formatCurrency(tournament.entry_fee),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                )
              }
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "PRIZE POOL",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                  ),
                  color = TextMuted,
                )
                Text(
                  text = formatCurrency(tournament.prize_pool),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = AmberAccent,
                )
              }
            }
          }
        }
      }

      // 2. Personal Result Banner (Electric Cyan theme with outer glow aura)
      if (userEntry != null) {
        item {
          val payout = (userEntry.payout ?: 0.0).coerceAtLeast(0.0)
          val rankDisplay = userEntry.rank?.takeIf { it > 0 }?.toString()
            ?: userEntry.slot_number?.toString()
            ?: "—"
          val killsDisplay = (userEntry.kills ?: 0).coerceAtLeast(0)

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = NeonCard,
            border = BorderStroke(1.2.dp, neonCrystalBorderBrush(cyanAlpha = 0.90f, purpleAlpha = 0.75f)),
            modifier = Modifier
              .fillMaxWidth()
              .neonOuterGlow(
                glowColor = ElectricCyanNeon.copy(alpha = 0.30f),
                cornerRadius = 16.dp,
                spread = 2.5.dp,
                layers = 2,
                secondaryGlowColor = NeonPurpleGlow,
              )
              .testTag("completed_personal_result_banner"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = ElectricCyanNeon.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.5f)),
                modifier = Modifier.size(44.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Your Result",
                    tint = ElectricCyanBright,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "You won ${formatCurrency(payout)}",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = ElectricCyanBright,
                )
                Text(
                  text = "Position #$rankDisplay • $killsDisplay kills",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
            }
          }
        }
      }

      // 3. Four Equal-Width Underline Tabs: Winners | Prizes | Players | Rules
      item {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.fillMaxWidth()) {
            tabLabels.forEachIndexed { index, label ->
              val isSelected = selectedTab == index
              Box(
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .clickable { selectedTab = index }
                  .testTag("completed_tab_${label.lowercase(Locale.US)}"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  color = if (isSelected) ElectricCyanBright else TextMuted,
                  maxLines = 1,
                )
                Box(
                  modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(if (isSelected) 2.5.dp else 1.dp)
                    .background(
                      if (isSelected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.35f)
                    ),
                )
              }
            }
          }
        }
      }

      // 4. Tab Body
      when (selectedTab) {
        0 -> {
          // Winners table
          item {
            CompletedWinnersCard(
              winnerRows = winnerRows,
              candidateUserIds = candidateUserIds,
              playerIgn = playerIgn,
              isLoading = isLoading,
              detailsError = detailsError,
              onRetry = onRetry,
            )
          }
        }

        1 -> {
          // Prizes breakdown
          item {
            CompletedPrizesCard(
              totalPool = tournament.prize_pool,
              prizeRows = prizeRows,
            )
          }
        }

        2 -> {
          // Players list (no UIDs, no YOU badge)
          item {
            CompletedPlayersCard(
              entries = entries,
              candidateUserIds = candidateUserIds,
              playerIgn = playerIgn,
              isLoading = isLoading,
              detailsError = detailsError,
              onRetry = onRetry,
            )
          }
        }

        else -> {
          // Rules
          item {
            CompletedRulesCard(rules = rules)
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

@Composable
private fun CompletedWinnersCard(
  winnerRows: List<TournamentEntry>,
  candidateUserIds: Collection<String>,
  playerIgn: String,
  isLoading: Boolean,
  detailsError: String?,
  onRetry: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = NeonCard,
    border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.75f, purpleAlpha = 0.65f)),
    modifier = Modifier
      .fillMaxWidth()
      .neonOuterGlow(
        glowColor = NeonCardOuterGlow,
        cornerRadius = 14.dp,
        spread = 2.5.dp,
        layers = 2,
        secondaryGlowColor = NeonPurpleGlow,
      )
      .testTag("completed_winners_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Header row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "#",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = TextMuted,
          modifier = Modifier.width(34.dp),
        )
        Text(
          text = "PLAYER",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = TextMuted,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = "KILLS",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = TextMuted,
          textAlign = TextAlign.Center,
          modifier = Modifier.width(56.dp),
        )
        Text(
          text = "PRIZE",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = TextMuted,
          textAlign = TextAlign.End,
          modifier = Modifier.width(72.dp),
        )
      }
      HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.35f))

      when {
        isLoading && winnerRows.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = ElectricCyanNeon, strokeWidth = 2.5.dp)
          }
        }
        !detailsError.isNullOrBlank() && winnerRows.isEmpty() -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = detailsError,
              style = MaterialTheme.typography.bodySmall,
              color = AmberWarm,
              textAlign = TextAlign.Center,
            )
            OutlinedButton(
              onClick = onRetry,
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.7f)),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Retry", color = ElectricCyanBright)
            }
          }
        }
        winnerRows.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "No results recorded yet.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }
        else -> {
          winnerRows.forEachIndexed { idx, entry ->
            val rankVal = entry.rank?.takeIf { it > 0 } ?: (idx + 1)
            val isCurrentUser = entry.matchesAnyUserId(candidateUserIds)
            val playerName = resolveDisplayPlayerName(entry, idx, isCurrentUser, playerIgn)
            val killsVal = (entry.kills ?: 0).coerceAtLeast(0)
            val prizeVal = (entry.payout ?: 0.0).coerceAtLeast(0.0)

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.CenterStart) {
                if (rankVal == 1) {
                  Icon(
                    imageVector = Icons.Filled.EmojiEvents,
                    contentDescription = "Rank 1",
                    tint = GoldPodium,
                    modifier = Modifier.size(18.dp),
                  )
                } else {
                  Text(
                    text = rankVal.toString(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = TextSecondary,
                  )
                }
              }
              Text(
                text = playerName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = killsVal.toString(),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(56.dp),
              )
              Text(
                text = formatCurrency(prizeVal),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = if (prizeVal > 0.0) ElectricCyanBright else TextMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(72.dp),
              )
            }
            if (idx != winnerRows.lastIndex) {
              HorizontalDivider(
                thickness = 0.7.dp,
                color = NeonCardBorder.copy(alpha = 0.22f),
                modifier = Modifier.padding(horizontal = 14.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompletedPrizesCard(
  totalPool: Double,
  prizeRows: List<Pair<Int, Double>>,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = NeonCard,
    border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.75f, purpleAlpha = 0.65f)),
    modifier = Modifier
      .fillMaxWidth()
      .neonOuterGlow(
        glowColor = NeonCardOuterGlow,
        cornerRadius = 14.dp,
        spread = 2.5.dp,
        layers = 2,
        secondaryGlowColor = NeonPurpleGlow,
      )
      .testTag("completed_prizes_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = AmberAccent,
            modifier = Modifier.size(19.dp),
          )
          Text(
            text = "Prize breakdown",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
        Text(
          text = formatCurrency(totalPool),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = AmberAccent,
        )
      }

      HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.32f))

      prizeRows.forEachIndexed { idx, (rank, amount) ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 13.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (rank == 1) {
              Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "1st Prize",
                tint = GoldPodium,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Text(
                text = rank.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = TextSecondary,
                modifier = Modifier.width(18.dp),
                textAlign = TextAlign.Center,
              )
            }
            Text(
              text = "#$rank",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = Color.White,
            )
          }
          Text(
            text = formatCurrency(amount),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = if (rank == 1) AmberAccent else ElectricCyanBright,
          )
        }
        if (idx != prizeRows.lastIndex) {
          HorizontalDivider(
            thickness = 0.7.dp,
            color = NeonCardBorder.copy(alpha = 0.22f),
            modifier = Modifier.padding(horizontal = 14.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun CompletedPlayersCard(
  entries: List<TournamentEntry>,
  candidateUserIds: Collection<String>,
  playerIgn: String,
  isLoading: Boolean,
  detailsError: String?,
  onRetry: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = NeonCard,
    border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.75f, purpleAlpha = 0.65f)),
    modifier = Modifier
      .fillMaxWidth()
      .neonOuterGlow(
        glowColor = NeonCardOuterGlow,
        cornerRadius = 14.dp,
        spread = 2.5.dp,
        layers = 2,
        secondaryGlowColor = NeonPurpleGlow,
      )
      .testTag("completed_players_card"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Person,
            contentDescription = null,
            tint = ElectricCyanBright,
            modifier = Modifier.size(19.dp),
          )
          Text(
            text = "Participants",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
        ) {
          Text(
            text = "${entries.size} players",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = ElectricCyanBright,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.32f))

      when {
        isLoading && entries.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = ElectricCyanNeon, strokeWidth = 2.5.dp)
          }
        }
        !detailsError.isNullOrBlank() && entries.isEmpty() -> {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = detailsError,
              style = MaterialTheme.typography.bodySmall,
              color = AmberWarm,
              textAlign = TextAlign.Center,
            )
            OutlinedButton(
              onClick = onRetry,
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.7f)),
              modifier = Modifier.heightIn(min = 48.dp),
            ) {
              Text("Retry", color = ElectricCyanBright)
            }
          }
        }
        entries.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 28.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "No participants recorded.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }
        else -> {
          entries.forEachIndexed { idx, entry ->
            val isCurrentUser = entry.matchesAnyUserId(candidateUserIds)
            val playerName = resolveDisplayPlayerName(entry, idx, isCurrentUser, playerIgn)
            val initial = playerName.firstOrNull()?.uppercaseChar()?.toString() ?: "P"

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = (idx + 1).toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = TextMuted,
                modifier = Modifier.width(22.dp),
              )
              Surface(
                shape = CircleShape,
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.5f)),
                modifier = Modifier.size(34.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = initial,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = ElectricCyanBright,
                  )
                }
              }
              Text(
                text = playerName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
            }
            if (idx != entries.lastIndex) {
              HorizontalDivider(
                thickness = 0.7.dp,
                color = NeonCardBorder.copy(alpha = 0.22f),
                modifier = Modifier.padding(horizontal = 14.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompletedRulesCard(rules: List<String>) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Important Rule - Screen Recording Required notice
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = AmberContainer,
      border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.65f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = AmberAccent,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Important Rule - Screen Recording Required",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = AmberAccent,
          )
        }
        Text(
          text = "• Start screen recording before entering the room.",
          style = MaterialTheme.typography.bodySmall,
          color = TextPrimary,
        )
        Text(
          text = "• Provide recording if requested by the Management Team. No recording = No winning & No refund.",
          style = MaterialTheme.typography.bodySmall,
          color = TextPrimary,
        )
      }
    }

    NeonGlowCard(
      cornerRadius = 16.dp,
      containerColor = NeonCard,
      borderBrush = neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.72f),
      secondaryGlowColor = NeonPurpleGlow,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("completed_rules_card"),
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
                  text = idx.toString(),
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
