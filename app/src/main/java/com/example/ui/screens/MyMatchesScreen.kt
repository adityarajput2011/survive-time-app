package com.example.ui.screens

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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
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
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonCrystalBorderBrush
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.parseIsoToEpochMillis
import com.example.ui.theme.ActionBlueEnd
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.CoralCredential
import com.example.ui.theme.DangerText
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.ElectricSkyCyan
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.NeonPurpleGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueContainer
import com.example.ui.theme.VerifiedBlueGlow
import com.example.ui.viewmodel.MatchesUiState
import java.util.Locale

enum class MyMatchStatusTab(val label: String) {
  UPCOMING("Upcoming"),
  LIVE("Live"),
  COMPLETED("Match History"),
}

data class JoinedMatchItem(
  val entry: TournamentEntry,
  val tournament: Tournament,
  val statusTab: MyMatchStatusTab,
)

fun classifyMyMatchStatus(status: String?): MyMatchStatusTab {
  return when (status?.trim()?.lowercase(Locale.US).orEmpty()) {
    "live", "ongoing", "active", "running", "started" -> MyMatchStatusTab.LIVE
    "completed", "finished", "ended", "cancelled", "archived" -> MyMatchStatusTab.COMPLETED
    else -> MyMatchStatusTab.UPCOMING
  }
}

fun buildJoinedMatchesForTab(
  entries: Collection<TournamentEntry>,
  tournamentsById: Map<String, Tournament>,
  tab: MyMatchStatusTab,
): List<JoinedMatchItem> {
  val lowerMap = tournamentsById.entries.associate { (k, v) -> k.trim().lowercase(Locale.US) to v }
  return entries
    .mapNotNull { entry ->
      val tid = entry.tournament_id.trim()
      if (tid.isEmpty()) return@mapNotNull null
      val tournament = tournamentsById[tid] ?: lowerMap[tid.lowercase(Locale.US)]
        ?: return@mapNotNull null
      JoinedMatchItem(
        entry = entry,
        tournament = tournament,
        statusTab = classifyMyMatchStatus(tournament.status),
      )
    }
    .filter { it.statusTab == tab }
    .let { list ->
      if (tab == MyMatchStatusTab.COMPLETED) {
        list.sortedWith(
          compareByDescending<JoinedMatchItem> { item ->
            item.tournament.effectiveStartRaw?.let { parseIsoToEpochMillis(it) } ?: Long.MIN_VALUE
          }.thenByDescending { item ->
            parseIsoToEpochMillis(item.entry.created_at) ?: Long.MIN_VALUE
          }.thenByDescending { item -> item.entry.id }
        )
      } else {
        list.sortedWith(
          compareBy<JoinedMatchItem>(
            { item ->
              item.tournament.effectiveStartRaw?.let { parseIsoToEpochMillis(it) } ?: Long.MAX_VALUE
            },
            { item -> parseIsoToEpochMillis(item.entry.created_at) ?: Long.MAX_VALUE },
            { item -> item.entry.id },
          )
        )
      }
    }
}

@Composable
fun MyMatchesScreen(
  matchesState: MatchesUiState,
  onOpenTournamentDetail: (Tournament) -> Unit,
  onBrowseTournaments: () -> Unit,
  onRefresh: () -> Unit,
  onCopiedFeedback: (String) -> Unit,
  onBack: () -> Unit = onBrowseTournaments,
  onOpenNotifications: () -> Unit = {},
) {
  var selectedTab by rememberSaveable { mutableStateOf(MyMatchStatusTab.UPCOMING) }

  val tournamentsById = remember(matchesState.joinedTournamentsById) {
    matchesState.joinedTournamentsById
  }
  val allEntries = matchesState.userEntriesByTournamentId.values

  val upcomingMatchesCount = remember(allEntries, tournamentsById) {
    buildJoinedMatchesForTab(allEntries, tournamentsById, MyMatchStatusTab.UPCOMING).size
  }
  val liveMatchesCount = remember(allEntries, tournamentsById) {
    buildJoinedMatchesForTab(allEntries, tournamentsById, MyMatchStatusTab.LIVE).size
  }
  val completedMatchesCount = remember(allEntries, tournamentsById) {
    buildJoinedMatchesForTab(allEntries, tournamentsById, MyMatchStatusTab.COMPLETED).size
  }

  val displayedMatches = remember(matchesState.userEntriesByTournamentId, tournamentsById, selectedTab) {
    buildJoinedMatchesForTab(allEntries, tournamentsById, selectedTab)
  }

  val sectionHeaderTitle = when (selectedTab) {
    MyMatchStatusTab.UPCOMING -> "UPCOMING MATCHES"
    MyMatchStatusTab.LIVE -> "LIVE MATCHES"
    MyMatchStatusTab.COMPLETED -> "MATCH HISTORY"
  }
  val sectionCountLabel = when (selectedTab) {
    MyMatchStatusTab.UPCOMING -> "${displayedMatches.size} Upcoming"
    MyMatchStatusTab.LIVE -> "${displayedMatches.size} Live"
    MyMatchStatusTab.COMPLETED -> "${displayedMatches.size} Completed"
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
        .testTag("my_matches_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Header: Boxed icon + MY TOURNAMENTS + Bell
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = NeonCard,
              border = BorderStroke(
                1.1.dp,
                neonCrystalBorderBrush(cyanAlpha = 0.86f, purpleAlpha = 0.72f),
              ),
              modifier = Modifier
                .size(40.dp)
                .neonOuterGlow(
                  glowColor = NeonCardOuterGlow,
                  cornerRadius = 12.dp,
                  spread = 2.5.dp,
                  layers = 2,
                  secondaryGlowColor = NeonPurpleGlow,
                ),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  painter = painterResource(R.drawable.ic_nav_swords),
                  contentDescription = null,
                  tint = ElectricSkyCyan,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Text(
              text = "MY TOURNAMENTS",
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
              ),
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          IconButton(
            onClick = onOpenNotifications,
            modifier = Modifier
              .size(48.dp)
              .testTag("my_matches_notifications_button"),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = NeonCard,
              border = BorderStroke(
                1.1.dp,
                neonCrystalBorderBrush(cyanAlpha = 0.86f, purpleAlpha = 0.72f),
              ),
              modifier = Modifier
                .size(40.dp)
                .neonOuterGlow(
                  glowColor = NeonCardOuterGlow,
                  cornerRadius = 12.dp,
                  spread = 2.5.dp,
                  layers = 2,
                  secondaryGlowColor = NeonPurpleGlow,
                ),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Filled.Notifications,
                  contentDescription = "Arena Notices",
                  tint = ElectricSkyCyan,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }
        }
      }

      // Three Status Tabs: Upcoming (n) | Live (n) | Match History (n)
      item {
        MyMatchesStatusTabBar(
          selectedTab = selectedTab,
          upcomingCount = upcomingMatchesCount,
          liveCount = liveMatchesCount,
          completedCount = completedMatchesCount,
          onSelectTab = { newTab ->
            selectedTab = newTab
            onRefresh()
          },
        )
      }

      // Section Subheader for Upcoming / Live tabs
      if (selectedTab != MyMatchStatusTab.COMPLETED) {
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = sectionHeaderTitle,
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.5.sp,
                ),
                color = Color.White,
              )
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.Transparent,
              border = BorderStroke(1.dp, ActionBlueEnd.copy(alpha = 0.85f)),
              modifier = Modifier.testTag("my_matches_section_count_pill"),
            ) {
              Box(
                modifier = Modifier
                  .background(Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd)))
                  .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = sectionCountLabel,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = TextPrimary,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }

      val syncError = matchesState.myMatchesError
      if (!syncError.isNullOrBlank()) {
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = CoralCredential.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, CoralCredential.copy(alpha = 0.72f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("my_matches_sync_error_banner"),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "MATCH SYNC ERROR",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.6.sp,
                ),
                color = DangerText,
              )
              Text(
                text = syncError,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
              )
              TextButton(
                onClick = onRefresh,
                modifier = Modifier.align(Alignment.End),
              ) {
                Text(
                  text = "RETRY SYNC",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = ElectricSkyCyan,
                )
              }
            }
          }
        }
      }

      if (displayedMatches.isEmpty()) {
        if (matchesState.isLoadingUserEntries && syncError.isNullOrBlank()) {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp)
                .testTag("my_matches_loading_indicator"),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(
                color = ElectricSkyCyan,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(32.dp),
              )
            }
          }
        } else {
          item {
            MyMatchesEmptyStateCard(
              selectedTab = selectedTab,
              onBrowseTournaments = onBrowseTournaments,
            )
          }
        }
      } else {
        items(items = displayedMatches, key = { it.entry.id }) { item ->
          if (item.statusTab == MyMatchStatusTab.COMPLETED) {
            CompletedMatchHistoryCard(
              entry = item.entry,
              tournament = item.tournament,
              modeBannerUrls = matchesState.modeBannerUrls,
              onOpenDetail = { onOpenTournamentDetail(item.tournament) },
            )
          } else {
            MyMatchEntryCard(
              entry = item.entry,
              tournament = item.tournament,
              statusTab = item.statusTab,
              modeBannerUrls = matchesState.modeBannerUrls,
              onOpenDetail = { onOpenTournamentDetail(item.tournament) },
              onCopiedFeedback = onCopiedFeedback,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MyMatchesStatusTabBar(
  selectedTab: MyMatchStatusTab,
  upcomingCount: Int,
  liveCount: Int,
  completedCount: Int,
  onSelectTab: (MyMatchStatusTab) -> Unit,
) {
  val hasLiveMatches = liveCount > 0
  val infiniteTransition = rememberInfiniteTransition(label = "live_dot_transition")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 650, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_alpha",
  )
  val pulseScale by infiniteTransition.animateFloat(
    initialValue = 0.8f,
    targetValue = 1.2f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 650, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_scale",
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    MyMatchStatusTab.entries.forEach { tab ->
      val selected = selectedTab == tab
      val count = when (tab) {
        MyMatchStatusTab.UPCOMING -> upcomingCount
        MyMatchStatusTab.LIVE -> liveCount
        MyMatchStatusTab.COMPLETED -> completedCount
      }
      val weight = when (tab) {
        MyMatchStatusTab.UPCOMING -> 1.0f
        MyMatchStatusTab.LIVE -> 0.82f
        MyMatchStatusTab.COMPLETED -> 1.38f
      }
      val tabText = "${tab.label} ($count)"

      Surface(
        onClick = { onSelectTab(tab) },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DeepNeonBlueFill else NeonCard,
        border = if (selected) {
          BorderStroke(1.3.dp, neonCrystalBorderBrush(cyanAlpha = 0.92f, purpleAlpha = 0.78f))
        } else {
          BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f))
        },
        modifier = Modifier
          .weight(weight)
          .heightIn(min = 48.dp)
          .then(
            if (selected) {
              Modifier.neonOuterGlow(
                glowColor = NeonCardOuterGlow,
                cornerRadius = 10.dp,
                spread = 2.dp,
                layers = 2,
                secondaryGlowColor = NeonPurpleGlow,
              )
            } else {
              Modifier
            }
          )
          .testTag("my_matches_tab_${tab.name.lowercase(Locale.US)}"),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 11.dp),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (tab == MyMatchStatusTab.LIVE && hasLiveMatches) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                  }
                  .background(Color(0xFFEF4444), CircleShape)
                  .testTag("live_blinking_indicator"),
              )
              Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
              text = tabText,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
              ),
              color = if (selected) ElectricCyanBright else TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              softWrap = false,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MyMatchesEmptyStateCard(
  selectedTab: MyMatchStatusTab,
  onBrowseTournaments: () -> Unit,
) {
  val (title, subtitle) = when (selectedTab) {
    MyMatchStatusTab.UPCOMING ->
      "No Upcoming Matches" to "Join a Survival, Per Kill, Lone Wolf, or Clash Squad tournament to reserve your slot and unlock room details."
    MyMatchStatusTab.LIVE ->
      "No Live Matches Right Now" to "When an upcoming match you joined goes live, it automatically moves here with active room credentials."
    MyMatchStatusTab.COMPLETED ->
      "No Completed Matches Yet" to "Finished matches with your kills, final rank, and prize payouts will appear here."
  }

  NeonGlowCard(
    cornerRadius = 18.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("my_matches_empty_${selectedTab.name.lowercase(Locale.US)}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_nav_swords),
        contentDescription = null,
        tint = ElectricCyan,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
        textAlign = TextAlign.Center,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
        textAlign = TextAlign.Center,
      )
      if (selectedTab == MyMatchStatusTab.UPCOMING) {
        Spacer(modifier = Modifier.height(4.dp))
        NeonPrimaryCtaButton(
          onClick = onBrowseTournaments,
          cornerRadius = 12.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = "Browse Tournaments",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }
    }
  }
}

private fun formatTicketMapLabel(tournament: Tournament): String {
  val raw = resolveTournamentMap(tournament)
  return raw.lowercase(Locale.US)
    .split(" ")
    .joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }
}

@Composable
private fun CompletedMatchHistoryCard(
  entry: TournamentEntry,
  tournament: Tournament,
  modeBannerUrls: Map<String, String>,
  onOpenDetail: () -> Unit,
) {
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val bannerFallback = painterResource(modeSpec?.bannerResId ?: R.drawable.img_mode_lone_wolf)
  val bannerModel: Any = tournament.banner_url?.takeIf {
    it.startsWith("http://") || it.startsWith("https://")
  } ?: modeSpec?.bannerModel(modeBannerUrls) ?: R.drawable.img_mode_lone_wolf

  val matchTitle = tournament.title.takeIf { title -> title.isNotBlank() }
    ?: normalizeModeLabel(tournament.mode)
  val modeLabel = normalizeModeLabel(tournament.mode).uppercase(Locale.US)
  val mapLabel = formatTicketMapLabel(tournament)
  val scheduleText = tournament.effectiveStartRaw?.let { formatIsoTimestamp(it) } ?: "TBD"
  val subtitleText = "$modeLabel • $mapLabel • $scheduleText"

  val payoutAmount = entry.payout ?: 0.0
  val hasRank = entry.rank != null
  val hasWon = payoutAmount > 0.0
  val isPending = !hasRank && !hasWon

  NeonGlowCard(
    onClick = onOpenDetail,
    enabled = true,
    cornerRadius = 16.dp,
    borderWidth = 1.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("my_match_card_${entry.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top section: left thumbnail + right pills/title/subtitle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .width(92.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(NeonInputFill),
        ) {
          AsyncImage(
            model = bannerModel,
            contentDescription = "$matchTitle Thumbnail",
            placeholder = bannerFallback,
            error = bannerFallback,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = NeonInputFill,
              border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.5f)),
            ) {
              Text(
                text = "COMPLETED",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.4.sp,
                ),
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }

            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (hasRank) DeepNeonBlueFill else NeonInputFill,
              border = BorderStroke(
                width = 1.dp,
                color = if (hasRank) ElectricCyanNeon.copy(alpha = 0.8f) else NeonCardBorder.copy(alpha = 0.55f),
              ),
              modifier = Modifier.testTag("my_match_rank_badge_${entry.id}"),
            ) {
              Text(
                text = if (hasRank) "RANK #${entry.rank}" else "RANK PENDING",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.4.sp,
                ),
                color = if (hasRank) ElectricCyanBright else TextSecondary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }

          Text(
            text = matchTitle,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.28f))

      // Chips Row: Slot #n | Pool ₹... | Earnings Status
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = VerifiedBlueContainer,
          border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.85f, purpleAlpha = 0.7f)),
          modifier = Modifier
            .neonOuterGlow(
              glowColor = VerifiedBlueGlow,
              cornerRadius = 8.dp,
              spread = 2.5.dp,
              layers = 2,
              secondaryGlowColor = NeonPurpleGlow,
            )
            .testTag("my_match_slot_badge_${entry.id}"),
        ) {
          Text(
            text = "Slot #${entry.slot_number ?: 1}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
            ),
            color = ElectricCyanNeon,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = NeonInputFill,
          border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.48f)),
        ) {
          Text(
            text = "Pool ${formatCurrency(tournament.prize_pool)}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.sp,
            ),
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }

        Spacer(modifier = Modifier.weight(1f))

        when {
          hasWon -> {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = DeepNeonBlueFill,
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.72f)),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.EmojiEvents,
                  contentDescription = null,
                  tint = ElectricCyanBright,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = "WON ${formatCurrency(payoutAmount)}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.3.sp,
                  ),
                  color = ElectricCyanBright,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
          hasRank -> {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = NeonInputFill,
              border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.48f)),
            ) {
              Text(
                text = "NO PRIZE",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.5.sp,
                  letterSpacing = 0.3.sp,
                ),
                color = TextMuted,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
              )
            }
          }
          else -> {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = AmberContainer.copy(alpha = 0.35f),
              border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.55f)),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = null,
                  tint = AmberWarm,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = "EARNINGS PENDING",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.3.sp,
                  ),
                  color = AmberWarm,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }

      // Full-width footer action bar
      Surface(
        onClick = onOpenDetail,
        enabled = true,
        shape = RoundedCornerShape(12.dp),
        color = NeonInputFill,
        border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.38f)),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("my_match_summary_button_${entry.id}"),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          when {
            isPending -> {
              Text(
                text = "Result & Payout Pending",
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.sp,
                ),
                color = AmberWarm,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 8.dp),
              )
            }
            hasWon -> {
              Text(
                text = "Prize Credited ${formatCurrency(payoutAmount)}",
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.sp,
                ),
                color = ElectricCyanBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 8.dp),
              )
            }
            else -> {
              Text(
                text = "Final Standings Available",
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.Medium,
                  fontSize = 12.sp,
                ),
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 8.dp),
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Match Summary",
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
              ),
              color = ElectricCyanBright,
              maxLines = 1,
              softWrap = false,
            )
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Open Match Summary",
              tint = ElectricCyanBright,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MyMatchEntryCard(
  entry: TournamentEntry,
  tournament: Tournament,
  statusTab: MyMatchStatusTab,
  modeBannerUrls: Map<String, String>,
  onOpenDetail: () -> Unit,
  onCopiedFeedback: (String) -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val bannerFallback = painterResource(modeSpec?.bannerResId ?: R.drawable.img_mode_lone_wolf)
  val bannerModel: Any = tournament.banner_url?.takeIf {
    it.startsWith("http://") || it.startsWith("https://")
  } ?: modeSpec?.bannerModel(modeBannerUrls) ?: R.drawable.img_mode_lone_wolf

  val ticketTitle = (tournament.title.takeIf { title -> title.isNotBlank() }
    ?: normalizeModeLabel(tournament.mode)).uppercase(Locale.US)
  val mapLabel = formatTicketMapLabel(tournament)
  val scheduleText = tournament.effectiveStartRaw?.let { formatIsoTimestamp(it) } ?: "TBD"

  val roomIdText = tournament.room_id?.trim()?.takeIf { it.isNotEmpty() }
  val roomPassText = tournament.room_password?.trim()?.takeIf { it.isNotEmpty() }

  NeonGlowCard(
    onClick = onOpenDetail,
    enabled = true,
    cornerRadius = 16.dp,
    borderWidth = 1.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("my_match_card_${entry.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // 1. Top Banner Artwork with Survive Time Emblem, SLOT #N pill, and overlaid Title + Map/Time
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(174.dp)
          .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
      ) {
        AsyncImage(
          model = bannerModel,
          contentDescription = "$ticketTitle Banner",
          placeholder = bannerFallback,
          error = bannerFallback,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colorStops = arrayOf(
                  0.0f to PureBlack.copy(alpha = 0.22f),
                  0.45f to Color.Transparent,
                  0.78f to NeonCard.copy(alpha = 0.72f),
                  1.0f to NeonCard.copy(alpha = 0.96f),
                )
              )
            )
        )

        // Top-right Neon Electric Blue SLOT #n badge
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = VerifiedBlueContainer,
          border = BorderStroke(1.dp, neonCrystalBorderBrush(cyanAlpha = 0.92f, purpleAlpha = 0.65f)),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(12.dp)
            .neonOuterGlow(
              glowColor = VerifiedBlueGlow,
              cornerRadius = 999.dp,
              spread = 2.5.dp,
              layers = 2,
              secondaryGlowColor = NeonPurpleGlow,
            )
            .testTag("my_match_slot_badge_${entry.id}"),
        ) {
          Text(
            text = "SLOT #${entry.slot_number ?: 1}",
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 11.5.sp,
              letterSpacing = 0.4.sp,
            ),
            color = ElectricCyanNeon,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
          )
        }

        // Bottom-left Title, Map, Date & Time
        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = ticketTitle,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.3.sp,
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Map,
                contentDescription = null,
                tint = ElectricCyanBright,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = mapLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 1,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = ElectricCyanBright,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = scheduleText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // 2. Custom Room Credentials Section
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Key,
            contentDescription = null,
            tint = ElectricCyanBright,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "CUSTOM ROOM CREDENTIALS",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.5.sp,
            ),
            color = ElectricCyanBright,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RoomCredentialTile(
            label = "ROOM ID",
            value = roomIdText ?: "Not Available",
            isAvailable = roomIdText != null,
            onCopy = roomIdText?.let { idVal ->
              {
                clipboardManager.setText(AnnotatedString(idVal))
                onCopiedFeedback("Room ID copied")
              }
            },
            modifier = Modifier.weight(1f),
          )
          RoomCredentialTile(
            label = "PASSWORD",
            value = roomPassText ?: "Not Available",
            isAvailable = roomPassText != null,
            onCopy = roomPassText?.let { passVal ->
              {
                clipboardManager.setText(AnnotatedString(passVal))
                onCopiedFeedback("Room Password copied")
              }
            },
            modifier = Modifier.weight(1f),
          )
        }

        if (statusTab == MyMatchStatusTab.COMPLETED ||
          (entry.kills ?: 0) > 0 ||
          entry.rank != null ||
          (entry.payout ?: 0.0) > 0.0
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Kills: ${entry.kills ?: 0}",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
            Text(
              text = "Rank: ${entry.rank?.let { "#$it" } ?: "-"}",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
            Text(
              text = "Payout: ${formatCurrency(entry.payout ?: 0.0)}",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if ((entry.payout ?: 0.0) > 0.0) ElectricCyanBright else TextMuted,
            )
          }
        }
      }

      // 3. Ticket Footer Prompt
      HorizontalDivider(thickness = 1.dp, color = NeonCardBorder.copy(alpha = 0.35f))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Tap ticket for Prize Distribution, Rules & Roster",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = "Open Tournament Details",
          tint = ElectricCyanBright,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun RoomCredentialTile(
  label: String,
  value: String,
  isAvailable: Boolean,
  onCopy: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = NeonInputFill,
    border = BorderStroke(
      width = 1.dp,
      color = if (isAvailable) ElectricCyanNeon.copy(alpha = 0.45f) else NeonCardBorder.copy(alpha = 0.38f),
    ),
    modifier = modifier
      .heightIn(min = 54.dp)
      .then(if (onCopy != null) Modifier.clickable(onClick = onCopy) else Modifier),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 11.dp, vertical = 9.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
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
          style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isAvailable) FontWeight.ExtraBold else FontWeight.Medium,
          ),
          color = if (isAvailable) ElectricCyanBright else TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (isAvailable && onCopy != null) {
        Icon(
          imageVector = Icons.Filled.ContentCopy,
          contentDescription = "Copy $label",
          tint = ElectricCyanBright,
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}
