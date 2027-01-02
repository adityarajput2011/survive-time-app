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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.isUpcomingLobby
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonCrystalBorderBrush
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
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
import com.example.ui.theme.NeonSurface
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VerifiedBlue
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
  onJoinTournament: (Tournament) -> Unit = onOpenTournament,
) {
  val selectedMode = state.selectedModeFilter

  if (selectedMode == null) {
    AllTournamentGridView(
      modeBannerUrls = state.modeBannerUrls,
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
  val joinedIdsLower = remember(state.userEntriesByTournamentId, state.hiddenForMeIds) {
    (state.userEntriesByTournamentId.keys + state.hiddenForMeIds).map { it.trim().lowercase() }.toSet()
  }
  val openUpcomingTournaments = remember(state.tournaments, joinedIdsLower) {
    com.example.ui.components.sortTournamentsChronologically(
      state.tournaments.filter { tournament ->
        val tidLower = tournament.resolvedId().trim().lowercase()
        val alreadyJoined = tidLower.isNotBlank() && tidLower in joinedIdsLower
        tournament.isUpcomingLobby() && !alreadyJoined
      }
    )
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

  val modeHeaderTitle = activeModeSpec?.title ?: normalizeModeLabel(selectedMode).uppercase()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(PureBlack),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    CompactModeTopBar(
      modeUpper = modeHeaderTitle,
      onBackToModes = { onSelectMode(null) },
      onRefresh = onRefresh,
      isRefreshing = state.isRefreshing,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 720.dp),
    )

    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .widthIn(max = 720.dp)
        .testTag("matches_list"),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      if (supportsTeamSize) {
        item {
          TeamSizeFilterSelector(
            selectedTeamSize = state.selectedTeamSizeFilter,
            onSelectTeamSize = onSelectTeamSize,
          )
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
        items(
          items = displayedTournaments,
          key = { it.resolvedId().ifBlank { "${it.title}_${it.mode}_${it.starts_at}" } },
        ) { tournament ->
          val tid = tournament.resolvedId()
          val userEntry = state.userEntriesByTournamentId[tid]
            ?: state.userEntriesByTournamentId.entries.firstOrNull { it.key.trim().equals(tid, ignoreCase = true) }?.value
          val rawSlots = (state.slotCountsByTournamentId[tid]
            ?: state.slotCountsByTournamentId.entries.firstOrNull { it.key.trim().equals(tid, ignoreCase = true) }?.value)?.toInt()
            ?: tournament.resolvedJoinedCount()
          val filledSlots = maxOf(rawSlots, if (userEntry != null) 1 else 0)
          TournamentMatchCard(
            tournament = tournament,
            filledSlots = filledSlots,
            userEntry = userEntry,
            modeBannerUrls = state.modeBannerUrls,
            onClick = { onOpenTournament(tournament) },
            onJoinClick = { onJoinTournament(tournament) },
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
  modeBannerUrls: Map<String, String>,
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
                  imageVector = Icons.Filled.EmojiEvents,
                  contentDescription = "All Tournament",
                  tint = ElectricSkyCyan,
                  modifier = Modifier.size(21.dp),
                )
              }
            }
            Text(
              text = "ALL TOURNAMENT",
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
              ),
              color = TextPrimary,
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
            customBannerUrl = modeBannerUrls[pair.left.modeKey],
            onClick = { onSelectMode(pair.left.key) },
            modifier = Modifier.weight(1f),
          )
          ArenaModeGridCard(
            mode = pair.right,
            customBannerUrl = modeBannerUrls[pair.right.modeKey],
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
  modeBannerUrls: Map<String, String> = emptyMap(),
  totalCount: Long?,
  loadedCount: Int,
  onBackToModes: () -> Unit,
  onRefresh: () -> Unit,
  isRefreshing: Boolean = false,
) {
  val previewPainter = modeSpec?.let { painterResource(it.bannerResId) }
  val accentColor = modeSpec?.accentColor ?: VerifiedBlue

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
            model = modeSpec.bannerModel(modeBannerUrls),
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
private fun ArenaModesQuickSwitchRow(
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
      val selected = selectedMode.equals(mode.key, ignoreCase = true) ||
        normalizeModeLabel(selectedMode).equals(mode.key, ignoreCase = true)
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
          .testTag("filter_chip_${mode.modeKey}"),
      )
    }
  }
}



@Composable
private fun CompactModeTopBar(
  modeUpper: String,
  onBackToModes: () -> Unit,
  onRefresh: (() -> Unit)? = null,
  isRefreshing: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(PureBlack)
      .padding(horizontal = 6.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.weight(1f),
    ) {
      IconButton(
        onClick = onBackToModes,
        modifier = Modifier
          .size(48.dp)
          .testTag("mode_back_button"),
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


