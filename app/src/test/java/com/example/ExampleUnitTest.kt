package com.example

import com.example.data.model.Tournament
import com.example.ui.components.normalizeModeLabel
import com.example.ui.screens.ArenaModeCatalog
import com.example.ui.viewmodel.TeamSizeFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun arenaModeCatalog_hasStrictlyThreeExactRowsAndExactLabels() {
    assertEquals(3, ArenaModeCatalog.pairs.size)
    assertEquals(6, ArenaModeCatalog.allModes.size)

    assertEquals("SURVIVAL", ArenaModeCatalog.pairs[0].left.gridLabel)
    assertEquals("PER KILL", ArenaModeCatalog.pairs[0].right.gridLabel)

    assertEquals("LONE WOLF 1V1/2V2", ArenaModeCatalog.pairs[1].left.gridLabel)
    assertEquals("LONE WOLF HEAD 1V1/2V2", ArenaModeCatalog.pairs[1].right.gridLabel)

    assertEquals("CLASH SQUAD 1V1/2V2", ArenaModeCatalog.pairs[2].left.gridLabel)
    assertEquals("CLASH SQUAD HEAD 1V1/2V2", ArenaModeCatalog.pairs[2].right.gridLabel)

    assertFalse(ArenaModeCatalog.survival.supportsTeamSizeFilter)
    assertFalse(ArenaModeCatalog.perKill.supportsTeamSizeFilter)
    assertTrue(ArenaModeCatalog.loneWolf.supportsTeamSizeFilter)
    assertTrue(ArenaModeCatalog.loneWolfHead.supportsTeamSizeFilter)
    assertTrue(ArenaModeCatalog.clashSquad.supportsTeamSizeFilter)
    assertTrue(ArenaModeCatalog.clashSquadHead.supportsTeamSizeFilter)

    val distinctBanners = ArenaModeCatalog.allModes.map { it.bannerResId }.toSet()
    assertEquals(6, distinctBanners.size)
    assertEquals(R.drawable.img_mode_survival, ArenaModeCatalog.survival.bannerResId)
    assertEquals(R.drawable.img_mode_per_kill, ArenaModeCatalog.perKill.bannerResId)
    assertEquals(R.drawable.img_mode_lone_wolf, ArenaModeCatalog.loneWolf.bannerResId)
    assertEquals(R.drawable.img_mode_lone_wolf_head, ArenaModeCatalog.loneWolfHead.bannerResId)
    assertEquals(R.drawable.img_mode_clash_squad, ArenaModeCatalog.clashSquad.bannerResId)
    assertEquals(R.drawable.img_mode_clash_squad_head, ArenaModeCatalog.clashSquadHead.bannerResId)
  }

  @Test
  fun normalizeModeLabel_andTeamSizeMatching_workFor1v1And2v2() {
    assertEquals("Survival", normalizeModeLabel("survival"))
    assertEquals("Per Kill", normalizeModeLabel("per_kill"))
    assertEquals("Lone Wolf", normalizeModeLabel("lone_wolf_1v1"))
    assertEquals("Lone Wolf", normalizeModeLabel("Lone Wolf 2v2"))
    assertEquals("Lone Wolf Head", normalizeModeLabel("lone_wolf_head_1v1"))
    assertEquals("Clash Squad", normalizeModeLabel("clash_squad_2v2"))
    assertEquals("Clash Squad Head", normalizeModeLabel("clash-squad-head-1v1"))

    val room1v1 = Tournament(id = "1", title = "Lone Wolf 1v1 Cash", mode = "lone_wolf_1v1", max_slots = 2)
    val room2v2 = Tournament(id = "2", title = "Clash Squad 2v2 Cup", mode = "clash_squad", max_slots = 4)

    assertTrue(ArenaModeCatalog.matchesTeamSize(room1v1, TeamSizeFilter.ALL))
    assertTrue(ArenaModeCatalog.matchesTeamSize(room1v1, TeamSizeFilter.ONE_V_ONE))
    assertFalse(ArenaModeCatalog.matchesTeamSize(room1v1, TeamSizeFilter.TWO_V_TWO))

    assertTrue(ArenaModeCatalog.matchesTeamSize(room2v2, TeamSizeFilter.ALL))
    assertFalse(ArenaModeCatalog.matchesTeamSize(room2v2, TeamSizeFilter.ONE_V_ONE))
    assertTrue(ArenaModeCatalog.matchesTeamSize(room2v2, TeamSizeFilter.TWO_V_TWO))
    assertNull(ArenaModeCatalog.findByMode("Free Match"))
  }
}
