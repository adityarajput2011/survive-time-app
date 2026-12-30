package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.SpinningRefreshIconButton
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.normalizeModeLabel
import com.example.ui.theme.DeepNeonBlue
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonElevated
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MatchesUiState

@Composable
fun MyMatchesScreen(
  matchesState: MatchesUiState,
  onOpenTournamentDetail: (Tournament) -> Unit,
  onBrowseTournaments: () -> Unit,
  onRefresh: () -> Unit,
  onCopiedFeedback: (String) -> Unit,
) {
  val tournamentsById = matchesState.tournaments.associateBy { it.id }
  val entries = matchesState.userEntriesByTournamentId.values.toList()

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
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = "MY MATCHES",
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
            )
            Text(
              text = "Your active slots, room credentials, and payouts",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
            )
          }
          SpinningRefreshIconButton(
            isRefreshing = matchesState.isRefreshing,
            onClick = onRefresh,
            contentDescription = "Refresh my matches",
            tint = ElectricCyan,
            modifier = Modifier.testTag("my_matches_refresh_button"),
          )
        }
      }

      if (entries.isEmpty()) {
        item {
          NeonGlowCard(
            cornerRadius = 18.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.ConfirmationNumber,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text = "No Joined Matches Yet",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
              )
              Text(
                text = "Enter a Survival, Per Kill, or Free Match tournament to reserve your slot and unlock room details.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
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
      } else {
        items(items = entries, key = { it.id }) { entry ->
          val tournament = tournamentsById[entry.tournament_id]
          MyMatchEntryCard(
            entry = entry,
            tournament = tournament,
            onOpenDetail = { tournament?.let(onOpenTournamentDetail) },
            onCopiedFeedback = onCopiedFeedback,
          )
        }
      }
    }
  }
}

@Composable
private fun MyMatchEntryCard(
  entry: TournamentEntry,
  tournament: Tournament?,
  onOpenDetail: () -> Unit,
  onCopiedFeedback: (String) -> Unit,
) {
  val clipboardManager = LocalClipboardManager.current

  NeonGlowCard(
    onClick = onOpenDetail,
    enabled = tournament != null,
    cornerRadius = 16.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("my_match_card_${entry.id}"),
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
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = DeepNeonBlueFill,
          border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
        ) {
          Text(
            text = "SLOT #${entry.slot_number ?: "-"}",
            style = MaterialTheme.typography.labelMedium,
            color = ElectricCyanBright,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }

        if (tournament != null) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = EmeraldContainer,
          ) {
            Text(
              text = "${normalizeModeLabel(tournament.mode).uppercase()} • ${tournament.status.uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              color = EmeraldVerified,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Text(
        text = tournament?.title ?: "Tournament #${entry.tournament_id.take(8)}",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )

      if (tournament != null) {
        Text(
          text = "Starts: ${formatIsoTimestamp(tournament.starts_at)} • Prize Pool: ${formatCurrency(tournament.prize_pool)}",
          style = MaterialTheme.typography.bodySmall,
          color = TextSecondary,
        )

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = PureBlack,
          border = BorderStroke(1.dp, DeepNeonBlue),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.Key, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
              Column {
                Text(
                  text = "ROOM ID: ${tournament.room_id?.takeIf { it.isNotBlank() } ?: "Pending"}",
                  style = MaterialTheme.typography.labelMedium,
                  color = ElectricCyanBright,
                )
                Text(
                  text = "PASS: ${tournament.room_password?.takeIf { it.isNotBlank() } ?: "Pending"}",
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                )
              }
            }
            if (!tournament.room_id.isNullOrBlank()) {
              IconButton(
                onClick = {
                  clipboardManager.setText(
                    AnnotatedString("Room ID: ${tournament.room_id} | Pass: ${tournament.room_password.orEmpty()}")
                  )
                  onCopiedFeedback("Room credentials copied")
                }
              ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy room credentials", tint = ElectricCyan)
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Kills: ${entry.kills ?: 0}",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
        Text(
          text = "Rank: ${entry.rank?.let { "#$it" } ?: "-"}",
          style = MaterialTheme.typography.labelMedium,
          color = TextSecondary,
        )
        Text(
          text = "Payout: ${formatCurrency(entry.payout ?: 0.0)}",
          style = MaterialTheme.typography.labelMedium,
          color = if ((entry.payout ?: 0.0) > 0.0) EmeraldVerified else TextMuted,
        )
      }
    }
  }
}
