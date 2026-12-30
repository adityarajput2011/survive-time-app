package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LeaderboardEntry
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.formatPoints
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.BronzePodium
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.GoldPodium
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SilverPodium
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.LeaderboardUiState

@Composable
fun LeaderboardScreen(
  state: LeaderboardUiState,
  currentUserId: String?,
  onSelectPeriod: (String) -> Unit,
  onRefresh: () -> Unit,
) {
  val periods = if (state.availablePeriods.isNotEmpty()) {
    listOf("all") + state.availablePeriods
  } else {
    listOf("all", "daily", "weekly", "season")
  }

  val topThree = state.entries.filter { it.rank in 1..3 }.sortedBy { it.rank }
  val remaining = state.entries.filter { it.rank > 3 }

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
        .testTag("leaderboard_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "TOP 50 SURVIVORS",
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
            )
            Text(
              text = "Official standings from leaderboard_top50",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
          SpinningRefreshIconButton(
            isRefreshing = state.isRefreshing,
            onClick = onRefresh,
            contentDescription = "Refresh leaderboard",
            tint = ElectricCyan,
            modifier = Modifier.testTag("leaderboard_refresh_button"),
          )
        }
      }

      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          periods.distinct().forEach { period ->
            val selected = state.selectedPeriod == period
            val label = if (period == "all") "All Periods" else period.replace("_", " ").replaceFirstChar { it.uppercase() }
            FilterChip(
              selected = selected,
              onClick = { onSelectPeriod(period) },
              label = { Text(label, style = MaterialTheme.typography.labelLarge) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = NeonElevated,
                labelColor = TextSecondary,
                selectedContainerColor = DeepNeonBlueFill,
                selectedLabelColor = Color.White,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = DeepNeonBlue,
                selectedBorderColor = ElectricCyan,
              ),
              modifier = Modifier.height(48.dp),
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

      if (state.isLoading && state.entries.isEmpty()) {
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
      } else if (!state.isLoading && state.entries.isEmpty()) {
        item {
          NeonGlowCard(
            cornerRadius = 16.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = GoldPodium,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text = "Leaderboard Updating",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
              )
              Text(
                text = "No ranked entries are published for this period yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
            }
          }
        }
      } else {
        if (topThree.isNotEmpty()) {
          items(items = topThree, key = { "${it.period}_${it.rank}_${it.user_id}" }) { entry ->
            TopThreePodiumCard(
              entry = entry,
              isCurrentUser = entry.user_id == currentUserId,
            )
          }
        }

        items(items = remaining, key = { "${it.period}_${it.rank}_${it.user_id}" }) { entry ->
          StandardRankRow(
            entry = entry,
            isCurrentUser = entry.user_id == currentUserId,
          )
        }
      }
    }
  }
}

@Composable
private fun TopThreePodiumCard(
  entry: LeaderboardEntry,
  isCurrentUser: Boolean,
) {
  val accentColor = when (entry.rank) {
    1 -> GoldPodium
    2 -> SilverPodium
    else -> BronzePodium
  }
  val medalLabel = when (entry.rank) {
    1 -> "APEX GOLD • #1"
    2 -> "VANGUARD SILVER • #2"
    else -> "STRIKER BRONZE • #3"
  }

  NeonGlowCard(
    cornerRadius = 16.dp,
    borderColor = accentColor.copy(alpha = 0.78f),
    borderWidth = 1.4.dp,
    outerGlowColor = accentColor.copy(alpha = 0.24f),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("leaderboard_top_card_${entry.rank}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.horizontalGradient(
            colors = listOf(
              accentColor.copy(alpha = 0.16f),
              NeonCard,
              NeonElevated,
            )
          )
        )
        .padding(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier = Modifier.size(56.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
              color = accentColor.copy(alpha = 0.2f),
              radius = size.minDimension * 0.48f,
              center = center,
            )
            drawCircle(
              brush = Brush.sweepGradient(
                colors = listOf(accentColor, ElectricCyan.copy(alpha = 0.85f), accentColor)
              ),
              radius = size.minDimension * 0.44f,
              center = center,
              style = Stroke(width = 3.dp.toPx()),
            )
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
              imageVector = Icons.Filled.LocalFireDepartment,
              contentDescription = medalLabel,
              tint = accentColor,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "#${entry.rank}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = accentColor,
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = medalLabel,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = entry.in_game_name?.takeIf { it.isNotBlank() } ?: "Player ${entry.user_id.take(6)}",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isCurrentUser) {
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, ElectricCyan),
              ) {
                Text(
                  text = "YOU",
                  style = MaterialTheme.typography.labelSmall,
                  color = ElectricCyanBright,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = "${entry.period.uppercase()} • Updated ${formatIsoTimestamp(entry.updated_at)}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = formatPoints(entry.points),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = accentColor,
          )
          Text(
            text = "PTS",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
          )
        }
      }
    }
  }
}

@Composable
private fun StandardRankRow(
  entry: LeaderboardEntry,
  isCurrentUser: Boolean,
) {
  NeonGlowCard(
    cornerRadius = 12.dp,
    containerColor = if (isCurrentUser) DeepNeonBlueFill else NeonCard,
    borderColor = if (isCurrentUser) ElectricCyanBright else NeonCardBorder,
    outerGlowColor = if (isCurrentUser) NeonCardOuterGlow.copy(alpha = 0.32f) else NeonCardOuterGlow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(CircleShape)
          .background(PureBlack),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "#${entry.rank}",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.in_game_name?.takeIf { it.isNotBlank() } ?: "Player ${entry.user_id.take(6)}",
          style = MaterialTheme.typography.titleSmall,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = entry.period.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = TextMuted,
        )
      }

      Text(
        text = "${formatPoints(entry.points)} PTS",
        style = MaterialTheme.typography.labelLarge,
        color = ElectricCyan,
      )
    }
  }
}
