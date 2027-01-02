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
  val modeKey: String,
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
) {
  /**
   * Returns a cache-busted remote Supabase Storage banner URL when available,
   * otherwise falls back to the bundled drawable resource ID.
   */
  fun bannerModel(customUrls: Map<String, String>): Any {
    return customUrls[modeKey]?.takeIf { it.isNotBlank() } ?: bannerResId
  }
}

data class ArenaModePair(
  val pairTitle: String,
  val left: ArenaModeSpec,
  val right: ArenaModeSpec,
)

object ArenaModeCatalog {
  const val ALL_MATCHES_BANNER_KEY = "all_matches"
  const val FREE_MATCH_BANNER_KEY = "free_match"

  val survival = ArenaModeSpec(
    key = "Survival",
    modeKey = "survival",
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
    modeKey = "per_kill",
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
    modeKey = "lone_wolf",
    title = "LONE WOLF",
    gridLabel = "LONE WOLF",
    badgeLabel = "1V1 DUEL",
    formatTag = "Iron Cage 1v1",
    prizeHighlight = "Winner Pool",
    prizeBreakdownFirst = "Match Winner: 100%",
    prizeBreakdownSecond = "1v1 Solo Room",
    ruleSummary = "Fast Iron Cage 1v1 duel where the solo match winner takes the full pool.",
    supportsTeamSizeFilter = false,
    bannerResId = R.drawable.img_mode_lone_wolf,
    accentColor = ElectricCyan,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.Person,
  )

  val loneWolf2v2 = ArenaModeSpec(
    key = "Lone Wolf 2v2",
    modeKey = "lone_wolf_2v2",
    title = "LONE WOLF 2V2",
    gridLabel = "LONE WOLF 2V2",
    badgeLabel = "2V2 DUEL",
    formatTag = "Iron Cage 2v2",
    prizeHighlight = "Winner Pool",
    prizeBreakdownFirst = "Winning Duo: 100%",
    prizeBreakdownSecond = "2v2 Duo Room",
    ruleSummary = "Team up for high-tempo 2v2 Iron Cage duels—winning duo takes the pool.",
    supportsTeamSizeFilter = false,
    bannerResId = R.drawable.img_mode_lone_wolf,
    accentColor = ElectricCyanBright,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.Groups,
  )

  val loneWolfHead1v1 = ArenaModeSpec(
    key = "Lone Wolf Head 1v1",
    modeKey = "lone_wolf_head_1v1",
    title = "LONE WOLF HEAD 1V1",
    gridLabel = "LONE WOLF HEAD 1V1",
    badgeLabel = "1V1 HEADSHOT",
    formatTag = "Headshot Only 1v1",
    prizeHighlight = "Headshot Win",
    prizeBreakdownFirst = "Winner Takes All",
    prizeBreakdownSecond = "1v1 Headshot Only",
    ruleSummary = "Pure headshot precision 1v1 duel inside Iron Cage—body kills are disqualified.",
    supportsTeamSizeFilter = false,
    bannerResId = R.drawable.img_mode_lone_wolf_head,
    accentColor = ElectricCyanBright,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.GpsFixed,
  )

  val loneWolfHead2v2 = ArenaModeSpec(
    key = "Lone Wolf Head 2v2",
    modeKey = "lone_wolf_head_2v2",
    title = "LONE WOLF HEAD 2V2",
    gridLabel = "LONE WOLF HEAD 2V2",
    badgeLabel = "2V2 HEADSHOT",
    formatTag = "Headshot Only 2v2",
    prizeHighlight = "Headshot Win",
    prizeBreakdownFirst = "Winning Duo: 100%",
    prizeBreakdownSecond = "2v2 Headshot Only",
    ruleSummary = "2v2 Iron Cage headshot-only clash—only clean one-tap eliminations count.",
    supportsTeamSizeFilter = false,
    bannerResId = R.drawable.img_mode_lone_wolf_head,
    accentColor = AmberAccent,
    badgeContainer = AmberContainer,
    icon = Icons.Filled.GpsFixed,
  )

  val clashSquad = ArenaModeSpec(
    key = "Clash Squad 1v1/2v2",
    modeKey = "clash_squad",
    title = "CLASH SQUAD 1V1/2V2",
    gridLabel = "CLASH SQUAD 1V1/2V2",
    badgeLabel = "1V1 / 2V2 CLASH",
    formatTag = "Custom Room",
    prizeHighlight = "Winner Pool",
    prizeBreakdownFirst = "Winning Side: 100%",
    prizeBreakdownSecond = "1v1 & 2v2 Custom",
    ruleSummary = "Tactical round-based Clash Squad custom room supporting 1v1 and 2v2 lobbies.",
    supportsTeamSizeFilter = true,
    bannerResId = R.drawable.img_mode_clash_squad,
    accentColor = AmberAccent,
    badgeContainer = AmberContainer,
    icon = Icons.Filled.Groups,
  )

  val clashSquadHead = ArenaModeSpec(
    key = "Clash Squad Head 1v1/2v2",
    modeKey = "clash_squad_head",
    title = "CLASH SQUAD HEAD 1V1/2V2",
    gridLabel = "CLASH SQUAD HEAD 1V1/2V2",
    badgeLabel = "1V1 / 2V2 HEADSHOT",
    formatTag = "Headshot Custom",
    prizeHighlight = "Headshot Win",
    prizeBreakdownFirst = "Winning Side: 100%",
    prizeBreakdownSecond = "1v1 & 2v2 One-Tap",
    ruleSummary = "Clash Squad custom room (1v1 or 2v2) enforcing strict headshot-only eliminations.",
    supportsTeamSizeFilter = true,
    bannerResId = R.drawable.img_mode_clash_squad_head,
    accentColor = ElectricCyan,
    badgeContainer = DeepNeonBlueFill,
    icon = Icons.Filled.Bolt,
  )

  /**
   * Exact 8-mode set divided into 4 rows — no legacy or duplicate modes shown.
   * 1. Survival | Per Kill
   * 2. Lone Wolf | Lone Wolf 2v2
   * 3. Lone Wolf Head 1v1 | Lone Wolf Head 2v2
   * 4. Clash Squad 1v1/2v2 | Clash Squad Head 1v1/2v2
   */
  val allModes: List<ArenaModeSpec> = listOf(
    survival,
    perKill,
    loneWolf,
    loneWolf2v2,
    loneWolfHead1v1,
    loneWolfHead2v2,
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
      right = loneWolf2v2,
    ),
    ArenaModePair(
      pairTitle = "row_3_lone_wolf_head",
      left = loneWolfHead1v1,
      right = loneWolfHead2v2,
    ),
    ArenaModePair(
      pairTitle = "row_4_clash_squad",
      left = clashSquad,
      right = clashSquadHead,
    ),
  )

  /**
   * Safely resolves canonical and legacy mode names/keys so historical matches never crash.
   */
  fun findByMode(mode: String?): ArenaModeSpec? {
    if (mode.isNullOrBlank()) return null
    val normalized = normalizeModeLabel(mode)
    return allModes.firstOrNull {
      it.key.equals(normalized, ignoreCase = true) ||
        it.modeKey.equals(mode.trim(), ignoreCase = true)
    }
  }

  fun findByModeKey(modeKey: String?): ArenaModeSpec? {
    if (modeKey.isNullOrBlank()) return null
    return allModes.firstOrNull { it.modeKey.equals(modeKey.trim(), ignoreCase = true) }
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
  customBannerUrl: String? = null,
) {
  val fallbackPainter = painterResource(mode.bannerResId)
  val model: Any = customBannerUrl?.takeIf { it.isNotBlank() } ?: mode.bannerResId

  NeonGlowCard(
    onClick = onClick,
    cornerRadius = 14.dp,
    containerColor = NeonCard,
    borderColor = NeonCardBorder,
    borderWidth = 1.dp,
    outerGlowColor = NeonCardOuterGlow,
    modifier = modifier.testTag("mode_card_${mode.modeKey}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 10f)
          .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
      ) {
        AsyncImage(
          model = model,
          contentDescription = "${mode.gridLabel} Banner",
          placeholder = fallbackPainter,
          error = fallbackPainter,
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
          .heightIn(min = 54.dp)
          .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DeepNeonBlueFill),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = mode.icon,
            contentDescription = null,
            tint = ElectricCyanBright,
            modifier = Modifier.size(15.dp),
          )
        }
        Text(
          text = mode.gridLabel,
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp,
            lineHeight = 14.5.sp,
            letterSpacing = 0.35.sp,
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
