package com.example.ui.components

import java.text.NumberFormat
import java.text.SimpleDateFormat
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

fun formatIsoTimestamp(iso: String?): String {
  if (iso.isNullOrBlank()) return "TBD"
  val inputFormats = listOf(
    "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    "yyyy-MM-dd'T'HH:mm:ssXXX",
    "yyyy-MM-dd'T'HH:mm:ss'Z'",
    "yyyy-MM-dd HH:mm:ss",
  )
  for (pattern in inputFormats) {
    try {
      val sdf = SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
      val parsed = sdf.parse(iso)
      if (parsed != null) {
        val out = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return out.format(parsed)
      }
    } catch (_: Exception) {
      // Try next pattern
    }
  }
  return iso.take(16).replace("T", " ")
}

fun normalizeModeLabel(mode: String): String {
  val cleaned = mode.trim()
    .lowercase(Locale.US)
    .replace("_", " ")
    .replace("-", " ")
    .replace(Regex("\\s+"), " ")
  val base = cleaned
    .replace(Regex("\\b(1v1|2v2|1 v 1|2 v 2)\\b"), "")
    .replace(Regex("\\s+"), " ")
    .trim()
  return when (base.ifBlank { cleaned }) {
    "survival" -> "Survival"
    "per kill", "perkill" -> "Per Kill"
    "lone wolf", "lonewolf" -> "Lone Wolf"
    "lone wolf head", "lonewolf head", "lonewolfhead" -> "Lone Wolf Head"
    "clash squad", "clashsquad" -> "Clash Squad"
    "clash squad head", "clashsquad head", "clashsquadhead" -> "Clash Squad Head"
    "free match", "freematch", "free" -> "Free Match"
    else -> mode.replace("_", " ").split(" ").joinToString(" ") { word ->
      word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }
  }
}
