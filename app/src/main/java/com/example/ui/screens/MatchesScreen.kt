package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MatchesUiState
import com.example.ui.viewmodel.TeamSizeFilter

@Composable
fun MatchesScreen(
  state: MatchesUiState,
  onSelectMode: (String?) -> Unit,
  onSelectTeamSize: (TeamSizeFilter) -> Unit,
  onRefresh: () -> Unit,
  onLoadNextPage: () -> Unit,
  onOpenTournament: (Tournament) -> Unit,
) {
  val selectedMode = state.selectedModeFilter

  if (selectedMode == null) {
    AllTournamentGridView(
      onSelectMode = { mode -> onSelectMode(mode) },
      onRefresh = onRefresh,
      isRefreshing = state.isRefreshing,
    )
    return
  }

  BackHandler {
    onSelectMode(null)
  }

  val listState = rememberLazyListState()
  val activeModeSpec = ArenaModeCatalog.findByMode(selectedMode)
  val supportsTeamSize = activeModeSpec?.supportsTeamSizeFilter == true
  val openUpcomingTournaments = remember(state.tournaments) {
    state.tournaments.filter {
      it.status.trim().lowercase() !in setOf("completed", "finished", "cancelled")
    }
  }
  val displayedTournaments = remember(openUpcomingTournaments, state.selectedTeamSizeFilter, supportsTeamSize) {
    if (!supportsTeamSize || state.selectedTeamSizeFilter == TeamSizeFilter.ALL) {
      openUpcomingTournaments
    } else {
      openUpcomingTournaments.filter { ArenaModeCatalog.matchesTeamSize(it, state.selectedTeamSizeFilter) }
    }
  }

  // Clean full-screen empty state for ALL modes when there are 0 open/upcoming matches
  if (!state.isLoading && state.errorMessage == null && openUpcomingTournaments.isEmpty()) {
    val modeUpper = activeModeSpec?.key?.uppercase() ?: selectedMode.uppercase()
    ModeFullScreenEmptyState(
      modeUpper = modeUpper,
      onBackToModes = { onSelectMode(null) },
      onOpenFreeMatches = { onSelectMode("Free Match") },
    )
    return
  }

  val shouldLoadMore by remember {
    derivedStateOf {
      val layoutInfo = listState.layoutInfo
      val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      state.hasMore && !state.isLoadingMore && !state.isLoading &&
        layoutInfo.totalItemsCount > 0 && lastVisible >= layoutInfo.totalItemsCount - 4
    }
  }

  LaunchedEffect(shouldLoadMore) {
    if (shouldLoadMore) {
      onLoadNextPage()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(PureBlack),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 720.dp)
        .testTag("matches_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (state.isLoading && openUpcomingTournaments.isEmpty()) {
        item {
          CompactModeTopBar(
            modeUpper = activeModeSpec?.key?.uppercase() ?: selectedMode.uppercase(),
            onBackToModes = { onSelectMode(null) },
            onRefresh = onRefresh,
            isRefreshing = state.isRefreshing,
          )
        }
      } else {
        item {
          ModeDetailHeaderBanner(
            modeLabel = selectedMode,
            modeSpec = activeModeSpec,
            totalCount = state.totalCount,
            loadedCount = displayedTournaments.size,
            onBackToModes = { onSelectMode(null) },
            onRefresh = onRefresh,
            isRefreshing = state.isRefreshing,
          )
        }

        if (supportsTeamSize) {
          item {
            TeamSizeFilterSelector(
              selectedTeamSize = state.selectedTeamSizeFilter,
              onSelectTeamSize = onSelectTeamSize,
            )
          }
        }

        if (activeModeSpec != null) {
          item {
            SixModesQuickSwitchRow(
              selectedMode = selectedMode,
              onSelectMode = onSelectMode,
            )
          }
        }
      }

      if (state.errorMessage != null) {
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = AmberContainer,
            border = BorderStroke(1.dp, AmberWarm.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = AmberWarm,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(onClick = onRefresh) {
                Text("Retry", color = ElectricCyanBright)
              }
            }
          }
        }
      }

      if (state.isLoading && openUpcomingTournaments.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = ElectricCyan)
          }
        }
      } else if (!state.isLoading && displayedTournaments.isEmpty() && state.errorMessage == null) {
        item {
          val modeUpper = activeModeSpec?.key?.uppercase() ?: selectedMode.uppercase()
          val label = if (supportsTeamSize && state.selectedTeamSizeFilter != TeamSizeFilter.ALL) {
            "$modeUpper (${state.selectedTeamSizeFilter.label})"
          } else {
            modeUpper
          }
          EmptyMatchesCard(
            modeUpper = label,
            onBackToModes = { onSelectMode(null) },
            onOpenFreeMatches = { onSelectMode("Free Match") },
          )
        }
      } else {
        items(items = displayedTournaments, key = { it.id }) { tournament ->
          val userEntry = state.userEntriesByTournamentId[tournament.id]
          val filledSlots = state.slotCountsByTournamentId[tournament.id]?.toInt() ?: 0
          TournamentMatchCard(
            tournament = tournament,
            filledSlots = filledSlots,
            userEntry = userEntry,
            onClick = { onOpenTournament(tournament) },
          )
        }

        if (state.hasMore) {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              if (state.isLoadingMore) {
                CircularProgressIndicator(
                  color = ElectricCyan,
                  modifier = Modifier.size(28.dp),
                )
              } else {
                OutlinedButton(
                  onClick = onLoadNextPage,
                  border = BorderStroke(1.dp, NeonCardBorder),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("matches_load_more_button"),
                ) {
                  Text("Load Next 25 Matches", color = ElectricCyanBright)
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
private fun AllTournamentGridView(
  onSelectMode: (String) -> Unit,
  onRefresh: () -> Unit,
  isRefreshing: Boolean = false,
) {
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
        .testTag("all_matches_modes_grid"),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = DeepNeonBlueFill,
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.65f)),
              modifier = Modifier
                .size(40.dp)
                .neonOuterGlow(
                  glowColor = NeonCardOuterGlow,
                  cornerRadius = 12.dp,
                  spread = 3.dp,
                  layers = 2,
                ),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Filled.EmojiEvents,
                  contentDescription = "All Tournament",
                  tint = ElectricCyanNeon,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            Text(
              text = "ALL TOURNAMENT",
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }

          SpinningRefreshIconButton(
            isRefreshing = isRefreshing,
            onClick = onRefresh,
            contentDescription = "Refresh tournaments",
            tint = ElectricCyanNeon,
            modifier = Modifier.testTag("matches_refresh_button"),
          )
        }
      }

      items(items = ArenaModeCatalog.pairs, key = { it.pairTitle }) { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          ArenaModeGridCard(
            mode = pair.left,
            onClick = { onSelectMode(pair.left.key) },
            modifier = Modifier.weight(1f),
          )
          ArenaModeGridCard(
            mode = pair.right,
            onClick = { onSelectMode(pair.right.key) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun TeamSizeFilterSelector(
  selectedTeamSize: TeamSizeFilter,
  onSelectTeamSize: (TeamSizeFilter) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("team_size_filter_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    TeamSizeFilter.entries.forEach { option ->
      val selected = option == selectedTeamSize
      Surface(
        onClick = { onSelectTeamSize(option) },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) DeepNeonBlueFill else NeonCard,
        border = BorderStroke(
          width = if (selected) 1.3.dp else 1.dp,
          color = if (selected) ElectricCyanBright else NeonCardBorder.copy(alpha = 0.65f),
        ),
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("team_size_filter_${option.name.lowercase()}"),
      ) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = option.label,
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
            ),
            color = if (selected) ElectricCyanBright else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun ModeDetailHeaderBanner(
  modeLabel: String,
  modeSpec: ArenaModeSpec?,
  totalCount: Long?,
  loadedCount: Int,
  onBackToModes: () -> Unit,
  onRefresh: () -> Unit,
  isRefreshing: Boolean = false,
) {
  val previewPainter = if (LocalInspectionMode.current && modeSpec != null) {
    painterResource(modeSpec.bannerResId)
  } else {
    null
  }
  val accentColor = modeSpec?.accentColor ?: EmeraldVerified

  NeonGlowCard(
    cornerRadius = 18.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      if (modeSpec != null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 7.5f)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
        ) {
          AsyncImage(
            model = modeSpec.bannerResId,
            contentDescription = "${modeSpec.title} Banner",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    PureBlack.copy(alpha = 0.25f),
                    PureBlack.copy(alpha = 0.55f),
                    NeonCard.copy(alpha = 0.96f),
                  )
                )
              )
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.TopStart)
              .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = onBackToModes,
              shape = RoundedCornerShape(10.dp),
              color = PureBlack.copy(alpha = 0.84f),
              border = BorderStroke(1.dp, NeonCardBorder),
              modifier = Modifier.testTag("mode_back_to_all_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "All Modes",
                  tint = ElectricCyanBright,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "ALL TOURNAMENT",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
              }
            }

            SpinningRefreshIconButton(
              isRefreshing = isRefreshing,
              onClick = onRefresh,
              contentDescription = "Refresh matches",
              tint = ElectricCyanBright,
              boxed = true,
              boxColor = PureBlack.copy(alpha = 0.84f),
              boxBorderColor = NeonCardBorder,
              iconPadding = 8.dp,
              cornerRadius = 10.dp,
              modifier = Modifier.testTag("matches_refresh_button"),
            )
          }

          Surface(
            shape = RoundedCornerShape(7.dp),
            color = modeSpec.badgeContainer.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(horizontal = 16.dp, vertical = 8.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = modeSpec.icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = modeSpec.badgeLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (modeSpec == null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = onBackToModes,
              shape = RoundedCornerShape(10.dp),
              color = NeonInputFill,
              border = BorderStroke(1.dp, NeonCardBorder),
              modifier = Modifier.testTag("mode_back_to_all_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "All Modes",
                  tint = ElectricCyanBright,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "ALL TOURNAMENT",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
              }
            }
            SpinningRefreshIconButton(
              isRefreshing = isRefreshing,
              onClick = onRefresh,
              contentDescription = "Refresh matches",
              tint = ElectricCyanBright,
              modifier = Modifier.testTag("matches_refresh_button"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = modeSpec?.title ?: modeLabel.uppercase(),
              style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
            val countText = if (totalCount != null) {
              "$loadedCount of $totalCount lobbies • Page size 25"
            } else {
              "$loadedCount lobbies loaded • Page size 25"
            }
            Text(
              text = countText,
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
        }

        if (modeSpec != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeonInputFill,
            border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.EmojiEvents,
                  contentDescription = null,
                  tint = accentColor,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "PRIZE BREAKDOWN & FORMAT",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = accentColor,
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = modeSpec.prizeBreakdownFirst,
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                )
                Text(
                  text = modeSpec.prizeBreakdownSecond,
                  style = MaterialTheme.typography.labelMedium,
                  color = ElectricCyanBright,
                )
              }
              Text(
                text = modeSpec.ruleSummary,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SixModesQuickSwitchRow(
  selectedMode: String,
  onSelectMode: (String?) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ArenaModeCatalog.allModes.forEach { mode ->
      val selected = selectedMode.equals(mode.key, ignoreCase = true)
      FilterChip(
        selected = selected,
        onClick = { onSelectMode(mode.key) },
        label = {
          Text(
            text = mode.key,
            style = MaterialTheme.typography.labelLarge,
          )
        },
        colors = FilterChipDefaults.filterChipColors(
          containerColor = NeonCard,
          labelColor = TextSecondary,
          selectedContainerColor = DeepNeonBlueFill,
          selectedLabelColor = Color.White,
        ),
        border = FilterChipDefaults.filterChipBorder(
          enabled = true,
          selected = selected,
          borderColor = NeonCardBorder.copy(alpha = 0.6f),
          selectedBorderColor = mode.accentColor,
        ),
        modifier = Modifier
          .height(48.dp)
          .testTag("filter_chip_${mode.key.lowercase().replace(" ", "_")}"),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentDetailBottomSheet(
  state: MatchesUiState,
  onCloseTournament: () -> Unit,
  onJoinTournament: () -> Unit,
  onShowFeedback: (String) -> Unit,
) {
  val selectedTournament = state.selectedTournament ?: return
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onCloseTournament,
    sheetState = sheetState,
    containerColor = NeonSurface,
    contentColor = Color.White,
  ) {
    MatchDetailSheetContent(
      tournament = selectedTournament,
      entries = state.selectedTournamentEntries,
      userEntry = state.userEntriesByTournamentId[selectedTournament.id],
      isLoading = state.isLoadingDetails,
      isJoining = state.isJoining,
      actionMessage = state.actionMessage,
      onJoin = onJoinTournament,
      onCopied = onShowFeedback,
    )
  }
}

@Composable
fun TournamentMatchCard(
  tournament: Tournament,
  filledSlots: Int,
  userEntry: TournamentEntry?,
  onClick: () -> Unit,
) {
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val normalizedMode = modeSpec?.key ?: normalizeModeLabel(tournament.mode)
  val teamSizeTag = ArenaModeCatalog.detectTeamSizeTag(tournament)
  val badgeDisplayText = if (modeSpec?.supportsTeamSizeFilter == true && teamSizeTag != null) {
    "${normalizedMode.uppercase()} • $teamSizeTag"
  } else {
    normalizedMode.uppercase()
  }
  val modeColor = modeSpec?.accentColor ?: if (normalizedMode == "Free Match") EmeraldVerified else ElectricCyanBright
  val modeContainer = modeSpec?.badgeContainer ?: if (normalizedMode == "Free Match") EmeraldContainer else DeepNeonBlueFill
  val modeIcon = modeSpec?.icon ?: if (normalizedMode == "Free Match") Icons.Filled.Bolt else Icons.Filled.Shield

  val statusLower = tournament.status.trim().lowercase()
  val statusColor = when (statusLower) {
    "live", "ongoing", "active" -> EmeraldVerified
    "completed", "finished" -> TextMuted
    "cancelled" -> AmberWarm
    else -> ElectricCyanBright
  }

  val maxSlots = tournament.max_slots.coerceAtLeast(1)
  val clampedFilled = filledSlots.coerceIn(0, maxSlots)
  val progress = (clampedFilled.toFloat() / maxSlots.toFloat()).coerceIn(0f, 1f)
  val isFull = tournament.max_slots > 0 && clampedFilled >= tournament.max_slots

  val previewPainter = if (LocalInspectionMode.current && modeSpec != null) {
    painterResource(modeSpec.bannerResId)
  } else {
    null
  }

  NeonGlowCard(
    onClick = onClick,
    cornerRadius = 16.dp,
    borderColor = if (userEntry != null) EmeraldVerified.copy(alpha = 0.75f) else NeonCardBorder,
    borderWidth = if (userEntry != null) 1.3.dp else 1.dp,
    outerGlowColor = if (userEntry != null) EmeraldVerified.copy(alpha = 0.16f) else NeonCardOuterGlow,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("tournament_card_${tournament.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      if (modeSpec != null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
        ) {
          AsyncImage(
            model = modeSpec.bannerResId,
            contentDescription = "${modeSpec.title} Banner",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    PureBlack.copy(alpha = 0.12f),
                    PureBlack.copy(alpha = 0.48f),
                    NeonCard.copy(alpha = 0.96f),
                  )
                )
              )
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .align(Alignment.TopStart)
              .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = modeContainer.copy(alpha = 0.9f),
              border = BorderStroke(1.dp, modeColor.copy(alpha = 0.7f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = modeIcon,
                  contentDescription = normalizedMode,
                  tint = modeColor,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = badgeDisplayText,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = modeColor,
                )
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (userEntry != null) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = EmeraldContainer.copy(alpha = 0.92f),
                  border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.65f)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = "Joined",
                      tint = EmeraldVerified,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = "SLOT #${userEntry.slot_number ?: "-"}",
                      style = MaterialTheme.typography.labelSmall,
                      color = EmeraldVerified,
                    )
                  }
                }
              }

              Surface(
                shape = RoundedCornerShape(8.dp),
                color = PureBlack.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
              ) {
                Text(
                  text = tournament.status.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  color = statusColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }

      Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (modeSpec == null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = modeContainer,
              border = BorderStroke(1.dp, modeColor.copy(alpha = 0.7f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = modeIcon,
                  contentDescription = normalizedMode,
                  tint = modeColor,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = normalizedMode.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  color = modeColor,
                )
              }
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = statusColor.copy(alpha = 0.14f),
            ) {
              Text(
                text = tournament.status.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }

        Text(
          text = tournament.title,
          style = MaterialTheme.typography.titleLarge,
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NeonInputFill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          MetricColumn(
            label = "ENTRY FEE",
            value = if (tournament.entry_fee <= 0.0) "FREE" else formatCurrency(tournament.entry_fee),
            valueColor = if (tournament.entry_fee <= 0.0) EmeraldVerified else Color.White,
          )
          MetricColumn(
            label = "PRIZE POOL",
            value = formatCurrency(tournament.prize_pool),
            valueColor = ElectricCyanBright,
          )
          MetricColumn(
            label = "BREAKDOWN",
            value = modeSpec?.prizeHighlight ?: "Winner Pool",
            valueColor = modeColor,
          )
          MetricColumn(
            label = "STARTS AT",
            value = formatIsoTimestamp(tournament.starts_at),
            valueColor = TextSecondary,
            alignEnd = true,
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Group,
                contentDescription = "Slots",
                tint = TextSecondary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "$clampedFilled / ${tournament.max_slots} Slots Filled",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
              )
            }
            val remaining = (tournament.max_slots - clampedFilled).coerceAtLeast(0)
            Text(
              text = if (isFull) "FULL" else "$remaining left",
              style = MaterialTheme.typography.labelMedium,
              color = if (isFull) AmberWarm else ElectricCyan,
            )
          }
          LinearProgressIndicator(
            progress = { progress },
            color = if (isFull) AmberAccent else ElectricCyanBright,
            trackColor = PureBlack,
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
        }
      }
    }
  }
}

@Composable
private fun MetricColumn(
  label: String,
  value: String,
  valueColor: Color,
  alignEnd: Boolean = false,
) {
  Column(
    horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = TextMuted,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun CompactModeTopBar(
  modeUpper: String,
  onBackToModes: () -> Unit,
  onRefresh: (() -> Unit)? = null,
  isRefreshing: Boolean = false,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 4.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      IconButton(
        onClick = onBackToModes,
        modifier = Modifier.testTag("mode_empty_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back to All Modes",
          tint = Color.White,
        )
      }
      Text(
        text = modeUpper,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (onRefresh != null) {
      SpinningRefreshIconButton(
        isRefreshing = isRefreshing,
        onClick = onRefresh,
        contentDescription = "Refresh matches",
        tint = ElectricCyanNeon,
        modifier = Modifier.testTag("matches_refresh_button"),
      )
    }
  }
}

@Composable
private fun ModeFullScreenEmptyState(
  modeUpper: String,
  onBackToModes: () -> Unit,
  onOpenFreeMatches: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(PureBlack)
      .testTag("mode_full_empty_state"),
  ) {
    CompactModeTopBar(
      modeUpper = modeUpper,
      onBackToModes = onBackToModes,
    )

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .padding(horizontal = 24.dp),
      contentAlignment = Alignment.Center,
    ) {
      EmptyMatchesCard(
        modeUpper = modeUpper,
        onBackToModes = onBackToModes,
        onOpenFreeMatches = onOpenFreeMatches,
        modifier = Modifier.widthIn(max = 460.dp),
      )
    }
  }
}

@Composable
private fun EmptyMatchesCard(
  modeUpper: String,
  onBackToModes: () -> Unit,
  onOpenFreeMatches: () -> Unit,
  modifier: Modifier = Modifier,
) {
  NeonGlowCard(
    cornerRadius = 20.dp,
    containerColor = NeonCard,
    borderColor = ElectricCyanNeon.copy(alpha = 0.55f),
    borderWidth = 1.dp,
    outerGlowColor = NeonCardOuterGlow,
    modifier = modifier
      .fillMaxWidth()
      .testTag("mode_empty_state_card"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 22.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = DeepNeonBlueFill,
        border = BorderStroke(1.2.dp, ElectricCyanNeon.copy(alpha = 0.72f)),
        modifier = Modifier
          .size(54.dp)
          .neonOuterGlow(
            glowColor = NeonCardOuterGlow,
            cornerRadius = 14.dp,
            spread = 3.5.dp,
            layers = 2,
          ),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = ElectricCyanNeon,
            modifier = Modifier.size(26.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "No matches right now",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "No open upcoming $modeUpper matches available right now. Explore another tournament mode or check Free Matches.",
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(22.dp))

      NeonEmptyActionButton(
        label = "ALL MODES",
        textColor = Color.White,
        containerColor = DeepNeonBlueFill.copy(alpha = 0.75f),
        borderColor = ElectricCyanNeon.copy(alpha = 0.65f),
        onClick = onBackToModes,
        modifier = Modifier.testTag("empty_all_modes_button"),
      )

      Spacer(modifier = Modifier.height(12.dp))

      NeonEmptyActionButton(
        label = "FREE MATCHES",
        textColor = ElectricCyanNeon,
        containerColor = NeonInputFill,
        borderColor = ElectricCyanNeon.copy(alpha = 0.52f),
        onClick = onOpenFreeMatches,
        modifier = Modifier.testTag("empty_free_matches_button"),
      )
    }
  }
}

@Composable
private fun NeonEmptyActionButton(
  label: String,
  textColor: Color,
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
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .neonOuterGlow(
        glowColor = NeonCardOuterGlow,
        cornerRadius = 12.dp,
        spread = 3.dp,
        layers = 2,
      ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .padding(horizontal = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = textColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun MatchDetailSheetContent(
  tournament: Tournament,
  entries: List<TournamentEntry>,
  userEntry: TournamentEntry?,
  isLoading: Boolean,
  isJoining: Boolean,
  actionMessage: String?,
  onJoin: () -> Unit,
  onCopied: (String) -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val previewPainter = if (LocalInspectionMode.current && modeSpec != null) {
    painterResource(modeSpec.bannerResId)
  } else {
    null
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (modeSpec != null) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(110.dp)
          .clip(RoundedCornerShape(14.dp))
      ) {
        AsyncImage(
          model = modeSpec.bannerResId,
          contentDescription = modeSpec.title,
          placeholder = previewPainter,
          error = previewPainter,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Transparent, PureBlack.copy(alpha = 0.8f))
              )
            )
        )
        Surface(
          shape = RoundedCornerShape(7.dp),
          color = modeSpec.badgeContainer.copy(alpha = 0.9f),
          border = BorderStroke(1.dp, modeSpec.accentColor.copy(alpha = 0.7f)),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(10.dp),
        ) {
          Text(
            text = modeSpec.badgeLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = modeSpec.accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }
    }

    Text(
      text = tournament.title,
      style = MaterialTheme.typography.headlineSmall,
      color = Color.White,
    )

    Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Filled.Schedule, contentDescription = null, tint = ElectricCyanBright, modifier = Modifier.size(16.dp))
        Text(
          text = formatIsoTimestamp(tournament.starts_at),
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )
      }
      Text(
        text = "•  ${normalizeModeLabel(tournament.mode)}",
        style = MaterialTheme.typography.bodySmall,
        color = ElectricCyan,
      )
    }

    // Prize breakdown summary row
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = NeonInputFill,
      border = BorderStroke(1.dp, NeonCardBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        MetricColumn(
          label = "ENTRY",
          value = if (tournament.entry_fee <= 0.0) "FREE" else formatCurrency(tournament.entry_fee),
          valueColor = if (tournament.entry_fee <= 0.0) EmeraldVerified else Color.White,
        )
        MetricColumn(
          label = "PRIZE POOL",
          value = formatCurrency(tournament.prize_pool),
          valueColor = ElectricCyanBright,
        )
        MetricColumn(
          label = "PAYOUT",
          value = modeSpec?.prizeHighlight ?: "Winner Pool",
          valueColor = modeSpec?.accentColor ?: ElectricCyan,
          alignEnd = true,
        )
      }
    }

    if (actionMessage != null) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = NeonCard,
        border = BorderStroke(1.dp, NeonCardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = actionMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White,
          modifier = Modifier.padding(12.dp),
        )
      }
    }

    NeonGlowCard(
      cornerRadius = 14.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Key, contentDescription = "Room Details", tint = ElectricCyan, modifier = Modifier.size(18.dp))
          Text(
            text = "CUSTOM ROOM CREDENTIALS",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
          )
        }
        if (userEntry == null) {
          Text(
            text = "Join this match to unlock Room ID and Password once released.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        } else {
          val roomId = tournament.room_id?.takeIf { it.isNotBlank() } ?: "Pending release"
          val roomPass = tournament.room_password?.takeIf { it.isNotBlank() } ?: "Pending release"
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("ROOM ID: $roomId", style = MaterialTheme.typography.labelMedium, color = ElectricCyanBright)
              Text("PASSWORD: $roomPass", style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
            if (!tournament.room_id.isNullOrBlank()) {
              IconButton(
                onClick = {
                  clipboardManager.setText(
                    AnnotatedString("Room ID: ${tournament.room_id} | Pass: ${tournament.room_password.orEmpty()}")
                  )
                  onCopied("Room credentials copied")
                }
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy room credentials", tint = ElectricCyan)
              }
            }
          }
        }
      }
    }

    HorizontalDivider(color = NeonCardBorder.copy(alpha = 0.45f))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Registered Slots (${entries.size} / ${tournament.max_slots})",
        style = MaterialTheme.typography.titleSmall,
        color = Color.White,
      )
      if (isLoading) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
      }
    }

    if (userEntry != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = EmeraldContainer,
        border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldVerified)
          Column {
            Text(
              text = "You are registered in Slot #${userEntry.slot_number ?: "-"}",
              style = MaterialTheme.typography.titleSmall,
              color = EmeraldVerified,
            )
            if (userEntry.kills != null || userEntry.payout != null) {
              Text(
                text = "Kills: ${userEntry.kills ?: 0} • Rank: ${userEntry.rank ?: "-"} • Payout: ${formatCurrency(userEntry.payout ?: 0.0)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
              )
            }
          }
        }
      }
    } else {
      val isFull = tournament.max_slots > 0 && entries.size >= tournament.max_slots
      val feeText = if (tournament.entry_fee <= 0.0) "FREE" else formatCurrency(tournament.entry_fee)
      NeonPrimaryCtaButton(
        onClick = onJoin,
        enabled = !isJoining && !isLoading && !isFull,
        isLoading = isJoining,
        cornerRadius = 12.dp,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("match_join_button"),
      ) {
        Text(
          text = if (isFull) "LOBBY FULL" else "JOIN MATCH ($feeText)",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
      }
    }
  }
}
