package com.example

import com.example.data.model.Tournament
import com.example.ui.components.defaultTodayAt8PmMillis
import com.example.ui.components.effectiveStartRaw
import com.example.ui.components.epochMillisToIsoUtc
import com.example.ui.components.formatMatchDateTimeLocal
import com.example.ui.components.parseIsoToEpochMillis
import com.example.ui.components.sortTournamentsChronologically
import com.example.ui.screens.ADMIN_TOURNAMENT_MODE_OPTIONS
import com.example.ui.screens.defaultRulesForMode
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentScheduleSortTest {

  @Test
  fun createTournamentModeSelectorHasExactlyEightUniqueModes() {
    val keys = ADMIN_TOURNAMENT_MODE_OPTIONS.map { it.key }
    assertEquals(8, keys.size)
    assertEquals(8, keys.distinct().size)
    assertTrue("Survival" in keys)
    assertTrue("Per Kill" in keys)
    assertTrue("Lone Wolf" in keys)
    assertTrue("Lone Wolf 2v2" in keys)
    assertTrue("Lone Wolf Head 1v1" in keys)
    assertTrue("Lone Wolf Head 2v2" in keys)
    assertTrue("Clash Squad 1v1/2v2" in keys)
    assertTrue("Clash Squad Head 1v1/2v2" in keys)
  }

  @Test
  fun defaultTodayAt8PmUsesCurrentLocalDateAtTwentyHundred() {
    val ist = TimeZone.getTimeZone("Asia/Kolkata")
    val morning = Calendar.getInstance(ist).apply {
      set(2026, Calendar.DECEMBER, 30, 9, 15, 42)
      set(Calendar.MILLISECOND, 123)
    }.timeInMillis

    val defaultMillis = defaultTodayAt8PmMillis(nowMillis = morning, timeZone = ist)
    val out = Calendar.getInstance(ist).apply { timeInMillis = defaultMillis }

    assertEquals(2026, out.get(Calendar.YEAR))
    assertEquals(Calendar.DECEMBER, out.get(Calendar.MONTH))
    assertEquals(30, out.get(Calendar.DAY_OF_MONTH))
    assertEquals(20, out.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, out.get(Calendar.MINUTE))
    assertEquals(0, out.get(Calendar.SECOND))
    assertEquals(0, out.get(Calendar.MILLISECOND))
    assertEquals("30 Dec, 8:00 PM", formatMatchDateTimeLocal(defaultMillis, ist))
  }

  @Test
  fun isoRoundTripAndMicrosecondParsingPreserveExactInstant() {
    val ist = TimeZone.getTimeZone("Asia/Kolkata")
    val cal = Calendar.getInstance(ist).apply {
      set(2026, Calendar.DECEMBER, 30, 20, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val iso = epochMillisToIsoUtc(cal.timeInMillis)
    assertEquals(cal.timeInMillis, parseIsoToEpochMillis(iso, cal.timeInMillis, ist))

    val microIso = "2026-12-30T14:30:00.123456+00:00"
    val microParsed = parseIsoToEpochMillis(microIso, cal.timeInMillis, ist)
    assertNotNull(microParsed)
    assertEquals(cal.timeInMillis + 123L, microParsed)
  }

  @Test
  fun sortTournamentsChronologicallyOrdersByEpochWithDeterministicTieBreakers() {
    val utc = TimeZone.getTimeZone("UTC")
    val refNow = parseIsoToEpochMillis("2026-12-30T12:00:00Z", 0L, utc)!!

    val list = listOf(
      Tournament(
        id = "null-b",
        title = "No Time B",
        mode = "Survival",
        starts_at = null,
        created_at = "2026-12-30T10:00:00Z",
      ),
      Tournament(
        id = "next-day",
        title = "Next Day",
        mode = "Per Kill",
        starts_at = "2026-12-31T14:30:00Z",
        created_at = "2026-12-30T08:00:00Z",
      ),
      Tournament(
        id = "tie-z",
        title = "Tie Same Created Z",
        mode = "Lone Wolf",
        starts_at = "2026-12-30T14:30:00Z",
        created_at = "2026-12-30T09:00:00Z",
      ),
      Tournament(
        id = "tie-a",
        title = "Tie Same Created A",
        mode = "Lone Wolf",
        starts_at = "2026-12-30T14:30:00Z",
        created_at = "2026-12-30T09:00:00Z",
      ),
      Tournament(
        id = "earlier-created",
        title = "Tie Earlier Created",
        mode = "Lone Wolf 2v2",
        starts_at = "2026-12-30T14:30:00Z",
        created_at = "2026-12-30T08:30:00Z",
      ),
      Tournament(
        id = "earliest",
        title = "Earliest Today",
        mode = "Clash Squad 1v1/2v2",
        starts_at = "2026-12-30T12:00:00Z",
        created_at = "2026-12-30T11:00:00Z",
      ),
    )

    val sortedIds = sortTournamentsChronologically(list, refNow, utc).map { it.id }
    assertEquals(
      listOf("earliest", "earlier-created", "tie-a", "tie-z", "next-day", "null-b"),
      sortedIds,
    )
  }

  @Test
  fun legacyDisplayDatesSortChronologicallyInsteadOfLexically() {
    val utc = TimeZone.getTimeZone("UTC")
    val refNow = parseIsoToEpochMillis("2026-12-01T00:00:00Z", 0L, utc)!!

    val list = listOf(
      Tournament(id = "dec30", title = "30 Dec", mode = "Survival", starts_at = "30 Dec, 8:00 PM"),
      Tournament(id = "dec02", title = "2 Dec", mode = "Survival", starts_at = "2 Dec, 8:00 PM"),
      Tournament(id = "dec30early", title = "30 Dec Early", mode = "Survival", starts_at = "30 Dec, 6:00 PM"),
    )

    val sortedIds = sortTournamentsChronologically(list, refNow, utc).map { it.id }
    assertEquals(listOf("dec02", "dec30early", "dec30"), sortedIds)
  }

  @Test
  fun defaultRulesProvidedForAllEightModes() {
    ADMIN_TOURNAMENT_MODE_OPTIONS.forEach { spec ->
      assertTrue(defaultRulesForMode(spec.key).isNotBlank())
    }
  }

  @Test
  fun cardBindingResolvesSupabaseFieldsAndFallbacks() {
    val explicit = Tournament(
      id = "lw-exp",
      title = "Evening Match",
      mode = "Lone Wolf Head 1v1",
      entry_fee = 5.0,
      prize_pool = 8.0,
      max_slots = 2,
      map = "Bermuda",
      format = "1V1",
      scheduled_at = "2026-12-30T08:15:00Z",
    )
    assertEquals("BERMUDA", com.example.ui.screens.resolveTournamentMap(explicit))
    assertEquals("1V1", com.example.ui.screens.resolveTournamentFormatBadge(explicit))
    assertEquals("WINNER TAKES ALL", com.example.ui.screens.resolveTournamentPrizeBadge(explicit))
    assertEquals("2026-12-30T08:15:00Z", explicit.effectiveStartRaw)

    val fallback = Tournament(
      id = "lw-fb",
      title = "Lone Wolf Head • IRON CAGE",
      mode = "lone_wolf_hs_1v1",
      entry_fee = 5.0,
      prize_pool = 8.0,
      max_slots = 2,
      match_time = "30 Dec, 1:45 PM",
    )
    assertEquals("IRON CAGE", com.example.ui.screens.resolveTournamentMap(fallback))
    assertEquals("SOLO", com.example.ui.screens.resolveTournamentFormatBadge(fallback))
    assertEquals("Lone Wolf Head 1v1", com.example.ui.components.normalizeModeLabel(fallback.mode))
    assertEquals("Lone Wolf", com.example.ui.components.normalizeModeLabel("lone_wolf_solo"))
    assertEquals("Lone Wolf 2v2", com.example.ui.components.normalizeModeLabel("lone_wolf_duo"))
    assertEquals("Lone Wolf Head 2v2", com.example.ui.components.normalizeModeLabel("lone_wolf_hs_2v2"))

    val survival = Tournament(id = "sv-1", title = "Classic Match", mode = "Survival", max_slots = 48)
    assertEquals("BERMUDA", com.example.ui.screens.resolveTournamentMap(survival))
    assertEquals("BOOYAH + TOP 3", com.example.ui.screens.resolveTournamentPrizeBadge(survival))
  }
}
