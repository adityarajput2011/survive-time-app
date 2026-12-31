package com.example.ui.components

import com.example.data.model.Tournament
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun formatCurrency(amount: Double): String {
  val format = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
  format.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
  return format.format(amount)
}

fun formatPoints(points: Double): String {
  return if (points % 1.0 == 0.0) {
    NumberFormat.getIntegerInstance(Locale.US).format(points.toLong())
  } else {
    String.format(Locale.US, "%.1f", points)
  }
}

private val FRACTIONAL_SECONDS_REGEX = Regex("""(\.\d{3})\d+""")
private val SHORT_DISPLAY_DATE_REGEX = Regex("""^\d{1,2}\s+[A-Za-z]{3},\s+\d{1,2}:\d{2}\s+[AaPp][Mm]$""")

/**
 * Parses ISO-8601 UTC/offset timestamps (including microsecond precision) or
 * display strings like "30 Dec, 8:00 PM" into epoch milliseconds for consistent
 * chronological sorting and display.
 */
fun parseIsoToEpochMillis(
  raw: String?,
  referenceNowMillis: Long = System.currentTimeMillis(),
  localTimeZone: TimeZone = TimeZone.getDefault(),
): Long? {
  val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
  // Truncate >3 fractional second digits so SimpleDateFormat parses milliseconds accurately.
  val normalized = value.replace(FRACTIONAL_SECONDS_REGEX, "$1")

  val utcPatterns = listOf(
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    "yyyy-MM-dd'T'HH:mm:ss.SSS",
    "yyyy-MM-dd'T'HH:mm:ss",
    "yyyy-MM-dd HH:mm:ss.SSS",
    "yyyy-MM-dd HH:mm:ss",
    "yyyy-MM-dd HH:mm",
  )
  for (pattern in utcPatterns) {
    try {
      val sdf = SimpleDateFormat(pattern, Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
      }
      val parsed = sdf.parse(normalized)
      if (parsed != null) return parsed.time
    } catch (_: Exception) {
      // Try next pattern
    }
  }

  // Fallback for legacy display-formatted dates like "30 Dec, 8:00 PM" (assume reference year).
  if (SHORT_DISPLAY_DATE_REGEX.matches(normalized)) {
    val refCal = Calendar.getInstance(localTimeZone).apply { timeInMillis = referenceNowMillis }
    val currentYear = refCal.get(Calendar.YEAR)
    val displayPatterns = listOf("d MMM, h:mm a yyyy", "dd MMM, hh:mm a yyyy")
    for (pattern in displayPatterns) {
      try {
        val sdf = SimpleDateFormat(pattern, Locale.US).apply {
          isLenient = false
          timeZone = localTimeZone
        }
        val parsed = sdf.parse("$normalized $currentYear")
        if (parsed != null) return parsed.time
      } catch (_: Exception) {
        // Try next pattern
      }
    }
  }
  return null
}

fun epochMillisToIsoUtc(epochMillis: Long): String {
  val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }
  return sdf.format(Date(epochMillis))
}

fun formatMatchDateTimeLocal(
  epochMillis: Long,
  timeZone: TimeZone = TimeZone.getDefault(),
): String {
  val sdf = SimpleDateFormat("d MMM, h:mm a", Locale.US).apply {
    this.timeZone = timeZone
  }
  return sdf.format(Date(epochMillis))
}

/**
 * Returns the current local calendar date at 8:00 PM (20:00:00.000).
 */
fun defaultTodayAt8PmMillis(
  nowMillis: Long = System.currentTimeMillis(),
  timeZone: TimeZone = TimeZone.getDefault(),
): Long {
  return Calendar.getInstance(timeZone).apply {
    timeInMillis = nowMillis
    set(Calendar.HOUR_OF_DAY, 20)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
  }.timeInMillis
}

val Tournament.effectiveStartRaw: String?
  get() = starts_at?.takeIf { it.isNotBlank() }
    ?: scheduled_at?.takeIf { it.isNotBlank() }
    ?: match_time?.takeIf { it.isNotBlank() }

/**
 * Sorts tournaments chronologically ascending by start timestamp (earliest match first,
 * missing/unparseable start timestamps last), with created_at ascending and id ascending
 * as deterministic tie-breakers.
 */
fun sortTournamentsChronologically(
  tournaments: List<Tournament>,
  referenceNowMillis: Long = System.currentTimeMillis(),
  localTimeZone: TimeZone = TimeZone.getDefault(),
): List<Tournament> {
  return tournaments.sortedWith(
    compareBy<Tournament>(
      { parseIsoToEpochMillis(it.effectiveStartRaw, referenceNowMillis, localTimeZone) ?: Long.MAX_VALUE },
      { parseIsoToEpochMillis(it.created_at, referenceNowMillis, localTimeZone) ?: Long.MAX_VALUE },
      { it.id },
    )
  )
}

fun formatIsoTimestamp(iso: String?): String {
  if (iso.isNullOrBlank()) return "TBD"
  val epoch = parseIsoToEpochMillis(iso)
  return if (epoch != null) {
    formatMatchDateTimeLocal(epoch)
  } else {
    iso.take(16).replace("T", " ")
  }
}

private fun cleanModeToken(mode: String): String {
  return mode.trim()
    .lowercase(Locale.US)
    .replace("_", " ")
    .replace("-", " ")
    .replace("/", " ")
    .replace(Regex("\\s+"), " ")
    .trim()
}

fun normalizeModeLabel(mode: String): String {
  val cleaned = cleanModeToken(mode)
  return when (cleaned) {
    "survival" -> "Survival"
    "per kill", "perkill" -> "Per Kill"
    "lone wolf", "lonewolf", "lone wolf 1v1", "lone wolf 1 v 1", "lonewolf 1v1", "lone wolf solo", "lonewolf solo" -> "Lone Wolf"
    "lone wolf 2v2", "lone wolf 2 v 2", "lonewolf 2v2", "lone wolf duo", "lonewolf duo" -> "Lone Wolf 2v2"
    "lone wolf head", "lonewolf head", "lonewolfhead",
    "lone wolf head 1v1", "lone wolf head 1 v 1", "lonewolf head 1v1",
    "lone wolf hs", "lone wolf hs 1v1", "lonewolf hs 1v1" -> "Lone Wolf Head 1v1"
    "lone wolf head 2v2", "lone wolf head 2 v 2", "lonewolf head 2v2",
    "lone wolf hs 2v2", "lonewolf hs 2v2" -> "Lone Wolf Head 2v2"
    "clash squad", "clashsquad",
    "clash squad 1v1", "clash squad 2v2", "clash squad 1 v 1", "clash squad 2 v 2",
    "clash squad 1v1 2v2", "clashsquad 1v1 2v2" -> "Clash Squad 1v1/2v2"
    "clash squad head", "clashsquad head", "clashsquadhead",
    "clash squad head 1v1", "clash squad head 2v2", "clash squad head 1 v 1", "clash squad head 2 v 2",
    "clash squad head 1v1 2v2", "clashsquad head 1v1 2v2" -> "Clash Squad Head 1v1/2v2"
    "free match", "freematch", "free" -> "Free Match"
    else -> mode.replace("_", " ").split(" ").joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }
  }
}

fun normalizeModeKey(mode: String): String {
  return when (normalizeModeLabel(mode)) {
    "Survival" -> "survival"
    "Per Kill" -> "per_kill"
    "Lone Wolf" -> "lone_wolf"
    "Lone Wolf 2v2" -> "lone_wolf_2v2"
    "Lone Wolf Head 1v1" -> "lone_wolf_head_1v1"
    "Lone Wolf Head 2v2" -> "lone_wolf_head_2v2"
    "Clash Squad 1v1/2v2" -> "clash_squad"
    "Clash Squad Head 1v1/2v2" -> "clash_squad_head"
    "Free Match" -> "free_match"
    else -> cleanModeToken(mode).replace(" ", "_").ifBlank { "survival" }
  }
}

