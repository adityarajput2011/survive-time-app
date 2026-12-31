package com.example

import com.example.data.model.Tournament
import com.example.ui.components.normalizeModeKey
import com.example.ui.components.normalizeModeLabel
import com.example.ui.screens.ArenaModeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArenaModeCatalogTest {

  @Test
  fun catalog_containsExactFourRowsAndEightModes() {
    assertEquals(4, ArenaModeCatalog.pairs.size)
    assertEquals(8, ArenaModeCatalog.allModes.size)

    val rowPairs = ArenaModeCatalog.pairs.map { it.left.key to it.right.key }
    assertEquals(
      listOf(
        "Survival" to "Per Kill",
        "Lone Wolf" to "Lone Wolf 2v2",
        "Lone Wolf Head 1v1" to "Lone Wolf Head 2v2",
        "Clash Squad 1v1/2v2" to "Clash Squad Head 1v1/2v2",
      ),
      rowPairs,
    )

    // Ensure no duplicates and no deprecated Free Match entry in the catalog
    assertEquals(8, ArenaModeCatalog.allModes.map { it.key }.distinct().size)
    assertEquals(8, ArenaModeCatalog.allModes.map { it.modeKey }.distinct().size)
    assertFalse(ArenaModeCatalog.allModes.any { it.key.contains("Free", ignoreCase = true) })
  }

  @Test
  fun legacyModes_mapSafelyToCanonicalLabelsAndKeys() {
    val cases = listOf(
      "survival" to ("Survival" to "survival"),
      "per_kill" to ("Per Kill" to "per_kill"),
      "Lone Wolf 1V1" to ("Lone Wolf" to "lone_wolf"),
      "lone_wolf" to ("Lone Wolf" to "lone_wolf"),
      "Lone Wolf 2V2" to ("Lone Wolf 2v2" to "lone_wolf_2v2"),
      "Lone Wolf Head" to ("Lone Wolf Head 1v1" to "lone_wolf_head_1v1"),
      "lone_wolf_head_1v1" to ("Lone Wolf Head 1v1" to "lone_wolf_head_1v1"),
      "Lone Wolf Head 2V2" to ("Lone Wolf Head 2v2" to "lone_wolf_head_2v2"),
      "Clash Squad 1V1" to ("Clash Squad 1v1/2v2" to "clash_squad"),
      "Clash Squad 2V2" to ("Clash Squad 1v1/2v2" to "clash_squad"),
      "clash_squad" to ("Clash Squad 1v1/2v2" to "clash_squad"),
      "Clash Squad Head 1V1" to ("Clash Squad Head 1v1/2v2" to "clash_squad_head"),
      "Clash Squad Head 2V2" to ("Clash Squad Head 1v1/2v2" to "clash_squad_head"),
      "clash_squad_head" to ("Clash Squad Head 1v1/2v2" to "clash_squad_head"),
    )

    for ((raw, expected) in cases) {
      assertEquals("label for '$raw'", expected.first, normalizeModeLabel(raw))
      assertEquals("key for '$raw'", expected.second, normalizeModeKey(raw))
      val resolved = ArenaModeCatalog.findByMode(raw)
      assertNotNull("catalog match for '$raw'", resolved)
      assertEquals(expected.second, resolved?.modeKey)
    }

    // Legacy Free Match stays displayable without crashing
    assertEquals("Free Match", normalizeModeLabel("free_match"))
    assertEquals("free_match", normalizeModeKey("Free Match"))
  }

  @Test
  fun bannerModel_prefersCustomCacheBustedUrlAndFallsBackToDrawable() {
    val mode = ArenaModeCatalog.loneWolf2v2
    assertEquals(mode.bannerResId, mode.bannerModel(emptyMap()))
    assertEquals(mode.bannerResId, mode.bannerModel(mapOf(mode.modeKey to "   ")))

    val remoteUrl = "https://example.supabase.co/storage/v1/object/public/banners/lone_wolf_2v2/banner.png?v=1735555555"
    assertEquals(remoteUrl, mode.bannerModel(mapOf(mode.modeKey to remoteUrl)))
  }

  @Test
  fun teamSizeDetection_onlyEnabledOnCombinedClashSquadModes() {
    assertFalse(ArenaModeCatalog.loneWolf.supportsTeamSizeFilter)
    assertFalse(ArenaModeCatalog.loneWolf2v2.supportsTeamSizeFilter)
    assertFalse(ArenaModeCatalog.loneWolfHead1v1.supportsTeamSizeFilter)
    assertFalse(ArenaModeCatalog.loneWolfHead2v2.supportsTeamSizeFilter)
    assertTrue(ArenaModeCatalog.clashSquad.supportsTeamSizeFilter)
    assertTrue(ArenaModeCatalog.clashSquadHead.supportsTeamSizeFilter)

    val cs1v1 = Tournament(id = "t1", title = "CS Match", mode = "Clash Squad 1V1", max_slots = 2)
    assertEquals("1V1", ArenaModeCatalog.detectTeamSizeTag(cs1v1))
  }
}
