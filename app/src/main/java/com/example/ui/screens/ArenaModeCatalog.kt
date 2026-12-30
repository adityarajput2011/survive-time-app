package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Tournament
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.normalizeModeLabel
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonCardOuterGlow
import com.example.ui.theme.PureBlack
import com.example.ui.viewmodel.TeamSizeFilter
import java.util.Locale

data class ArenaModeSpec(
  val key: String,
  val title: String,
  val gridLabel: String,
  val badgeLabel: String,
  val formatTag: String,
  val prizeHighlight: String,
  val prizeBreakdownFirst: String,
  val prizeBreakdownSecond: String,
  val ruleSummary: String,
  val supportsTeamSizeFilter: Boolean = false,
  @DrawableRes val bannerResId: Int,
  val accentColor: Color,
  val badgeContainer: Color,
  val icon: ImageVector,
)

data class ArenaModePair(
  val pairTitle: String,
  val left: ArenaModeSpec,
  val right: ArenaModeSpec,
)

object ArenaModeCatalog {
  val survival = ArenaModeSpec(
    key = "Survival",
    title = "SURVIVAL",
    gridLabel = "SURVIVAL",
    badgeLabel = "BR • SURVIVAL",
    formatTag = "Full Map Classic",
    prizeHighlight = "Booyah + Top 3",
    prizeBreakdownFirst = "1st Booyah: 60%",
    prizeBreakdownSecond = "2nd–3rd Rank: 40%",
    ruleSummary = "Classic Battle Royale placement scoring with Booyah and top-placement payouts.",
    supportsTeamSizeFilter = false,
    bannerResId = R.drawable.img_mode_survival,
    accentColor = ElectricCyanBright,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.Shield,
  )

  val perKill = ArenaModeSpec(
    key = "Per Kill",
    title = "PER KILL",
    gridLabel = "PER KILL",
    badgeLabel = "BR • PER KILL",
    formatTag = "Kill Bounty",
    prizeHighlight = "₹/Kill + Booyah",
    prizeBreakdownFirst = "Per Elimination Bounty",
    prizeBreakdownSecond = "Booyah Bonus Included",
    ruleSummary = "Every elimination earns instant prize share plus a final Booyah bonus.",
    supportsTeamSizeFilter = false,
    bannerResId = R.drawable.img_mode_per_kill,
    accentColor = AmberAccent,
    badgeContainer = AmberContainer,
    icon = Icons.Filled.GpsFixed,
  )

  val loneWolf = ArenaModeSpec(
    key = "Lone Wolf",
    title = "LONE WOLF 1V1/2V2",
    gridLabel = "LONE WOLF 1V1/2V2",
    badgeLabel = "1V1 / 2V2 DUEL",
    formatTag = "Iron Cage",
    prizeHighlight = "Winner Pool",
    prizeBreakdownFirst = "Match Winner: 100%",
    prizeBreakdownSecond = "1V1 & 2V2 Rooms",
    ruleSummary = "Fast Iron Cage duel in 1V1 or 2V2 format where the match winner takes the pool.",
    supportsTeamSizeFilter = true,
    bannerResId = R.drawable.img_mode_lone_wolf,
    accentColor = ElectricCyan,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.Person,
  )

  val loneWolfHead = ArenaModeSpec(
    key = "Lone Wolf Head",
    title = "LONE WOLF HEAD 1V1/2V2",
    gridLabel = "LONE WOLF HEAD 1V1/2V2",
    badgeLabel = "1V1 / 2V2 HEADSHOT",
    formatTag = "Headshot Only",
    prizeHighlight = "Headshot Win",
    prizeBreakdownFirst = "Winner Takes All",
    prizeBreakdownSecond = "1V1 & 2V2 Headshot",
    ruleSummary = "Pure headshot precision duel inside Iron Cage (1V1 or 2V2)—body kills are disqualified.",
    supportsTeamSizeFilter = true,
    bannerResId = R.drawable.img_mode_lone_wolf_head,
    accentColor = ElectricCyanBright,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.GpsFixed,
  )

  val clashSquad = ArenaModeSpec(
    key = "Clash Squad",
    title = "CLASH SQUAD 1V1/2V2",
    gridLabel = "CLASH SQUAD 1V1/2V2",
    badgeLabel = "1V1 / 2V2 CLASH",
    formatTag = "Custom Room",
    prizeHighlight = "Winner Pool",
    prizeBreakdownFirst = "Winning Side: 100%",
    prizeBreakdownSecond = "1V1 & 2V2 Custom",
    ruleSummary = "Tactical round-based Clash Squad custom room supporting 1V1 and 2V2 lobbies.",
    supportsTeamSizeFilter = true,
    bannerResId = R.drawable.img_mode_clash_squad,
    accentColor = AmberAccent,
    badgeContainer = AmberContainer,
    icon = Icons.Filled.Groups,
  )

  val clashSquadHead = ArenaModeSpec(
    key = "Clash Squad Head",
    title = "CLASH SQUAD HEAD 1V1/2V2",
    gridLabel = "CLASH SQUAD HEAD 1V1/2V2",
    badgeLabel = "1V1 / 2V2 HEADSHOT",
    formatTag = "Headshot Custom",
    prizeHighlight = "Headshot Win",
    prizeBreakdownFirst = "Winning Side: 100%",
    prizeBreakdownSecond = "1V1 & 2V2 One-Tap",
    ruleSummary = "Clash Squad custom room (1V1 or 2V2) enforcing strict headshot-only eliminations.",
    supportsTeamSizeFilter = true,
    bannerResId = R.drawable.img_mode_clash_squad_head,
    accentColor = ElectricCyan,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.Bolt,
  )

  // Strictly 6 modes divided into 3 exact rows — no other modes shown
  val allModes: List<ArenaModeSpec> = listOf(
    survival,
    perKill,
    loneWolf,
    loneWolfHead,
    clashSquad,
    clashSquadHead,
  )

  val pairs: List<ArenaModePair> = listOf(
    ArenaModePair(
      pairTitle = "row_1_survival_per_kill",
      left = survival,
      right = perKill,
    ),
    ArenaModePair(
      pairTitle = "row_2_lone_wolf",
      left = loneWolf,
      right = loneWolfHead,
    ),
    ArenaModePair(
      pairTitle = "row_3_clash_squad",
      left = clashSquad,
      right = clashSquadHead,
    ),
  )

  fun findByMode(mode: String?): ArenaModeSpec? {
    if (mode.isNullOrBlank()) return null
    val normalized = normalizeModeLabel(mode)
    return allModes.firstOrNull { it.key.equals(normalized, ignoreCase = true) }
  }

  fun detectTeamSizeTag(tournament: Tournament): String? {
    val combined = "${tournament.mode} ${tournament.title}"
      .lowercase(Locale.US)
      .replace("_", " ")
      .replace("-", " ")
    return when {
      Regex("\\b1\\s*v\\s*1\\b").containsMatchIn(combined) -> "1V1"
      Regex("\\b2\\s*v\\s*2\\b").containsMatchIn(combined) -> "2V2"
      tournament.max_slots == 2 -> "1V1"
      tournament.max_slots == 4 -> "2V2"
      else -> null
    }
  }

  fun matchesTeamSize(tournament: Tournament, filter: TeamSizeFilter): Boolean {
    return when (filter) {
      TeamSizeFilter.ALL -> true
      TeamSizeFilter.ONE_V_ONE -> detectTeamSizeTag(tournament) == "1V1"
      TeamSizeFilter.TWO_V_TWO -> detectTeamSizeTag(tournament) == "2V2"
    }
  }
}

@Composable
fun ArenaModeGridCard(
  mode: ArenaModeSpec,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val previewPainter = if (LocalInspectionMode.current) {
    painterResource(mode.bannerResId)
  } else {
    null
  }

  NeonGlowCard(
    onClick = onClick,
    cornerRadius = 14.dp,
    containerColor = NeonCard,
    borderColor = NeonCardBorder,
    borderWidth = 1.dp,
    outerGlowColor = NeonCardOuterGlow,
    modifier = modifier.testTag("mode_card_${mode.key.lowercase().replace(" ", "_")}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 10f)
          .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
      ) {
        AsyncImage(
          model = mode.bannerResId,
          contentDescription = "${mode.gridLabel} Banner",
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
                  Color.Transparent,
                  Color.Transparent,
                  PureBlack.copy(alpha = 0.28f),
                  NeonCard.copy(alpha = 0.96f),
                )
              )
            )
        )
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(NeonCard)
          .heightIn(min = 50.dp)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Icon(
          imageVector = mode.icon,
          contentDescription = null,
          tint = ElectricCyanBright,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = mode.gridLabel,
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.2.sp,
          ),
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = Icons.Filled.ChevronRight,
          contentDescription = "Open ${mode.gridLabel}",
          tint = ElectricCyanBright,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}
