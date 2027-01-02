package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.TournamentEntry
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatIsoTimestamp
import com.example.ui.components.neonOuterGlow
import com.example.ui.components.normalizeModeLabel
import com.example.ui.theme.ActionBlueEnd
import com.example.ui.theme.ActionBlueStart
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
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
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedBlueGlow
import java.util.Locale

private val KNOWN_MAPS = listOf(
  "IRON CAGE",
  "BERMUDA",
  "KALAHARI",
  "PURGATORY",
  "ALPINE",
  "NEXTERRA",
)

fun resolveTournamentMap(tournament: Tournament): String {
  tournament.map?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.uppercase(Locale.US) }
  val titleUpper = tournament.title.uppercase(Locale.US)
  KNOWN_MAPS.firstOrNull { titleUpper.contains(it) }?.let { return it }
  val normalizedMode = normalizeModeLabel(tournament.mode)
  return if (normalizedMode.startsWith("Lone Wolf", ignoreCase = true)) "IRON CAGE" else "BERMUDA"
}

fun resolveTournamentFormatBadge(tournament: Tournament): String {
  tournament.format?.trim()?.takeIf { it.isNotEmpty() }?.let { return it.uppercase(Locale.US) }
  val modeUpper = normalizeModeLabel(tournament.mode).uppercase(Locale.US)
  val combined = "${tournament.mode} ${tournament.title}".uppercase(Locale.US)
  return when {
    modeUpper == "LONE WOLF" || modeUpper == "LONE WOLF HEAD 1V1" -> "SOLO"
    modeUpper == "LONE WOLF 2V2" || modeUpper == "LONE WOLF HEAD 2V2" -> "DUO"
    combined.contains("1V1") -> "1V1"
    combined.contains("2V2") -> "2V2"
    modeUpper == "SURVIVAL" || modeUpper == "PER KILL" -> if (tournament.max_slots >= 24) "SOLO" else "SQUAD"
    tournament.max_slots == 2 -> "SOLO"
    tournament.max_slots == 4 -> "DUO"
    else -> "CUSTOM"
  }
}

fun resolveTournamentPrizeBadge(tournament: Tournament): String {
  return when (normalizeModeLabel(tournament.mode)) {
    "Survival" -> "BOOYAH + TOP 3"
    "Per Kill" -> "PER KILL + BOOYAH"
    else -> "WINNER TAKES ALL"
  }
}

fun resolveTournamentFirstPrizeLabel(tournament: Tournament): String {
  return when (normalizeModeLabel(tournament.mode)) {
    "Survival" -> "BOOYAH POOL"
    "Per Kill" -> "KILL BOUNTY POOL"
    else -> "#1 WINNER"
  }
}

fun computeSlotProgressFraction(joinedCount: Int, maxSlots: Int): Float {
  if (maxSlots <= 0) return 0f
  return (joinedCount.toFloat() / maxSlots.toFloat()).coerceIn(0f, 1f)
}

@Composable
fun TournamentMatchCard(
  tournament: Tournament,
  filledSlots: Int,
  userEntry: TournamentEntry?,
  modeBannerUrls: Map<String, String> = emptyMap(),
  onClick: () -> Unit,
  onJoinClick: () -> Unit = onClick,
) {
  val modeSpec = ArenaModeCatalog.findByMode(tournament.mode)
  val normalizedMode = modeSpec?.key ?: normalizeModeLabel(tournament.mode)
  val topModePillText = normalizedMode.uppercase(Locale.US)
  val formatBadgeText = resolveTournamentFormatBadge(tournament)
  val mapLabel = resolveTournamentMap(tournament)
  val timeLabel = formatIsoTimestamp(tournament.effectiveStartRaw)
  val prizePillText = resolveTournamentPrizeBadge(tournament)
  val firstPrizeLabel = resolveTournamentFirstPrizeLabel(tournament)

  val statusUpper = tournament.status.trim().uppercase(Locale.US).ifBlank { "UPCOMING" }
  val statusLower = statusUpper.lowercase(Locale.US)
  val statusColor = when (statusLower) {
    "live", "ongoing", "active" -> VerifiedBlue
    "completed", "finished" -> TextMuted
    "cancelled" -> AmberWarm
    else -> TextPrimary
  }
  val statusBg = when (statusLower) {
    "live", "ongoing", "active" -> PureBlack.copy(alpha = 0.84f)
    "completed", "finished" -> PureBlack.copy(alpha = 0.84f)
    "cancelled" -> PureBlack.copy(alpha = 0.84f)
    else -> null // Uses Action Blue gradient pill for UPCOMING
  }
  val statusBorder = when (statusLower) {
    "live", "ongoing", "active" -> VerifiedBlue.copy(alpha = 0.8f)
    "completed", "finished" -> TextMuted.copy(alpha = 0.5f)
    "cancelled" -> AmberWarm.copy(alpha = 0.6f)
    else -> ActionBlueEnd.copy(alpha = 0.85f)
  }

  val maxSlots = tournament.max_slots.coerceAtLeast(1)
  val joinedCount = filledSlots.coerceIn(0, maxSlots)
  val spotsLeft = (maxSlots - joinedCount).coerceAtLeast(0)
  val isFull = tournament.max_slots > 0 && joinedCount >= tournament.max_slots
  val isCompleted = statusLower in setOf("completed", "finished", "cancelled")

  val bannerFallback = painterResource(modeSpec?.bannerResId ?: R.drawable.img_mode_lone_wolf)
  val bannerModel: Any = tournament.banner_url?.takeIf {
    it.startsWith("http://") || it.startsWith("https://")
  } ?: modeSpec?.bannerModel(modeBannerUrls) ?: R.drawable.img_mode_lone_wolf

  val ctaLabel = when {
    userEntry != null -> "JOINED"
    isCompleted -> "VIEW DETAILS"
    isFull -> "SLOT FULL"
    tournament.entry_fee <= 0.0 -> "JOIN - FREE"
    else -> "JOIN - ${formatCurrency(tournament.entry_fee)}"
  }

  NeonGlowCard(
    onClick = onClick,
    cornerRadius = 18.dp,
    borderColor = if (userEntry != null) VerifiedBlue.copy(alpha = 0.85f) else NeonCardBorder.copy(alpha = 0.75f),
    borderWidth = if (userEntry != null) 1.3.dp else 1.dp,
    outerGlowColor = if (userEntry != null) VerifiedBlueGlow else NeonCardOuterGlow,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("tournament_card_${tournament.id}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Banner artwork with overlaid top metadata pills, pulse reticle emblem, and 3 bottom info pills
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(196.dp)
          .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
      ) {
        AsyncImage(
          model = bannerModel,
          contentDescription = "${tournament.title} Banner",
          placeholder = bannerFallback,
          error = bannerFallback,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        // Subtle dark gradient for crisp overlay legibility
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  PureBlack.copy(alpha = 0.56f),
                  Color.Transparent,
                  Color.Transparent,
                  NeonCard.copy(alpha = 0.90f),
                )
              )
            )
        )

        // Top metadata row: lightning + mode pill, format badge, status pill
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .padding(horizontal = 10.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = PureBlack.copy(alpha = 0.80f),
              border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.55f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Bolt,
                  contentDescription = null,
                  tint = AmberAccent,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = topModePillText,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.3.sp,
                  ),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = DeepNeonBlueFill.copy(alpha = 0.88f),
              border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.65f)),
            ) {
              Text(
                text = formatBadgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = ElectricCyanBright,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = statusBg ?: Color.Transparent,
            border = BorderStroke(1.dp, statusBorder),
          ) {
            Box(
              modifier = Modifier
                .then(
                  if (statusBg == null) {
                    Modifier.background(Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd)))
                  } else {
                    Modifier
                  }
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
              Text(
                text = statusUpper,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.4.sp,
                ),
                color = statusColor,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }

        // Bottom row: 3 compact dark pills (Map, Date & Time, Slots)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(horizontal = 10.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BannerMetaPill(
            icon = {
              Icon(
                imageVector = Icons.Filled.Map,
                contentDescription = "Map",
                tint = ElectricCyanBright,
                modifier = Modifier.size(12.dp),
              )
            },
            label = mapLabel,
          )
          BannerMetaPill(
            icon = {
              Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = "Match Time",
                tint = TextPrimary,
                modifier = Modifier.size(12.dp),
              )
            },
            label = timeLabel,
            modifier = Modifier.weight(1f, fill = false),
          )
          BannerMetaPill(
            icon = {
              Icon(
                imageVector = Icons.Filled.Group,
                contentDescription = "Total Slots",
                tint = ElectricCyanBright,
                modifier = Modifier.size(12.dp),
              )
            },
            label = "$maxSlots Slots",
          )
        }
      }

      // Lower card body: Prize Pool Box + Capacity Row + Glowing Cyan CTA Button
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Prize Pool inset container
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = NeonInputFill,
          border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.EmojiEvents,
                  contentDescription = "Prize Pool Trophy",
                  tint = GoldPodium,
                  modifier = Modifier.size(24.dp),
                )
                Column {
                  Text(
                    text = "PRIZE POOL",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.6.sp,
                    ),
                    color = TextSecondary,
                  )
                  Text(
                    text = formatCurrency(tournament.prize_pool),
                    style = MaterialTheme.typography.titleLarge.copy(
                      fontWeight = FontWeight.Bold,
                    ),
                    color = GoldPodium,
                  )
                }
              }

              Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.45f)),
              ) {
                Text(
                  text = prizePillText,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                  ),
                  color = ElectricCyanBright,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }

            // #1 WINNER sub-row (Gold/Amber highlight)
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = AmberContainer,
              border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = firstPrizeLabel,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                  ),
                  color = GoldPodium,
                )
                Text(
                  text = formatCurrency(tournament.prize_pool),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = GoldPodium,
                )
              }
            }
          }
        }

        // Capacity row: Spots Left (cyan) | Joined/Max Slots Joined
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = when {
              isFull -> "0 Spots Left"
              spotsLeft == 1 -> "1 Spot Left"
              else -> "$spotsLeft Spots Left"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = if (isFull) AmberWarm else ElectricCyan,
          )
          Text(
            text = "$joinedCount/$maxSlots Slots Joined",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = TextPrimary,
          )
        }

        // Thin glowing blue/cyan horizontal slot progress bar
        val slotFraction = computeSlotProgressFraction(joinedCount = joinedCount, maxSlots = maxSlots)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(NeonInputFill)
            .testTag("tournament_slot_progress_${tournament.resolvedId().ifBlank { tournament.id }}"),
        ) {
          if (slotFraction > 0f) {
            Box(
              modifier = Modifier
                .fillMaxWidth(slotFraction)
                .height(6.dp)
                .neonOuterGlow(
                  glowColor = if (isFull) AmberWarm.copy(alpha = 0.45f) else ElectricCyanNeon.copy(alpha = 0.48f),
                  cornerRadius = 999.dp,
                  spread = 2.5.dp,
                  layers = 2,
                )
                .clip(RoundedCornerShape(999.dp))
                .background(
                  if (isFull) {
                    Brush.horizontalGradient(listOf(AmberWarm, AmberAccent))
                  } else {
                    Brush.horizontalGradient(listOf(ActionBlueStart, ElectricCyanBright))
                  }
                ),
            )
          }
        }

        // Full-width Action Blue CTA button (disabled when SLOT FULL)
        val isSlotFullDisabled = isFull && userEntry == null && !isCompleted
        val ctaGradient = if (isSlotFullDisabled) {
          Brush.horizontalGradient(listOf(Color(0xFF1F2937), Color(0xFF111827)))
        } else {
          Brush.horizontalGradient(listOf(ActionBlueStart, ActionBlueEnd))
        }
        val ctaTextColor = if (isSlotFullDisabled) TextMuted else TextPrimary

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .neonOuterGlow(
              glowColor = if (isSlotFullDisabled) Color.Transparent else ActionBlueStart.copy(alpha = 0.30f),
              cornerRadius = 12.dp,
              spread = 2.5.dp,
              layers = 2,
              secondaryGlowColor = if (isSlotFullDisabled) null else NeonPurpleGlow,
            )
            .clip(RoundedCornerShape(12.dp))
            .background(ctaGradient)
            .clickable(enabled = !isSlotFullDisabled, onClick = onJoinClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("tournament_join_cta_${tournament.resolvedId().ifBlank { tournament.id }}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = ctaLabel,
            style = MaterialTheme.typography.labelLarge.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.6.sp,
            ),
            color = ctaTextColor,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun BannerMetaPill(
  icon: @Composable () -> Unit,
  label: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(7.dp),
    color = PureBlack.copy(alpha = 0.82f),
    border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.42f)),
    modifier = modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      icon()
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
        ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
      )
    }
  }
}
