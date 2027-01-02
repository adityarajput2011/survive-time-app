package com.example

import com.example.data.model.Tournament
import com.example.data.model.TournamentEntry
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WalletRequest
import com.example.data.repository.RepoResult
import com.example.data.repository.TournamentRepository
import com.example.ui.screens.MyMatchStatusTab
import com.example.ui.screens.WalletHistoryItem
import com.example.ui.screens.buildJoinedMatchesForTab
import com.example.ui.screens.buildStructuredTournamentRules
import com.example.ui.screens.buildUnifiedWalletHistory
import com.example.ui.screens.classifyMyMatchStatus
import com.example.ui.screens.computeSlotProgressFraction
import com.example.ui.screens.formatJoinTransactionTitle
import com.example.ui.screens.formatJoinedConfirmedLabel
import com.example.ui.screens.isJoinMatchTransaction
import com.example.ui.screens.resolveJoinTransactionSubtitle
import com.example.ui.screens.resolveTournamentDetailsState
import com.example.ui.viewmodel.MatchesUiState
import com.example.ui.viewmodel.computeRemainingBalanceAfterJoin
import com.example.ui.viewmodel.formatJoinedTournamentHistoryTitle
import com.example.ui.viewmodel.hasSufficientBalanceForJoin
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinEntryFlowTest {

  private val sampleTournamentUuid = "11111111-2222-3333-4444-555555555555"
  private val sampleUserUuid = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
  private val sampleEntryUuid = "99999999-8888-7777-6666-555555555555"

  @Test
  fun balanceValidationAndRemainingCalculationHandleExactSurplusAndDeficit() {
    assertTrue(hasSufficientBalanceForJoin(walletBalance = 110.0, entryFee = 5.0))
    assertEquals(105.0, computeRemainingBalanceAfterJoin(110.0, 5.0), 0.001)

    assertTrue(hasSufficientBalanceForJoin(walletBalance = 5.0, entryFee = 5.0))
    assertEquals(0.0, computeRemainingBalanceAfterJoin(5.0, 5.0), 0.001)

    assertFalse(hasSufficientBalanceForJoin(walletBalance = 4.0, entryFee = 5.0))
    assertEquals(-1.0, computeRemainingBalanceAfterJoin(4.0, 5.0), 0.001)

    assertTrue(hasSufficientBalanceForJoin(walletBalance = 0.0, entryFee = 0.0))
    assertEquals(0.0, computeRemainingBalanceAfterJoin(0.0, 0.0), 0.001)
  }

  @Test
  fun tournamentEntryDeserializesParticipantIgnAndUid() {
    val json = """
      [
        {
          "id": "entry-1",
          "tournament_id": "tourney-1",
          "user_id": "user-1",
          "slot_number": 1,
          "kills": 0,
          "rank": null,
          "payout": 0,
          "created_at": "2026-12-30T10:00:00Z",
          "in_game_name": "IQOOADITYA",
          "free_fire_uid": "1234567890"
        }
      ]
    """.trimIndent()

    val moshi = Moshi.Builder().build()
    val listType = Types.newParameterizedType(List::class.java, TournamentEntry::class.java)
    val adapter = moshi.adapter<List<TournamentEntry>>(listType)
    val parsed = adapter.fromJson(json).orEmpty()

    assertEquals(1, parsed.size)
    assertEquals(1, parsed[0].slot_number)
    assertEquals("IQOOADITYA", parsed[0].in_game_name)
    assertEquals("1234567890", parsed[0].free_fire_uid)
  }

  @Test
  fun tournamentUuidResolutionRejectsUndefinedAndUsesFallbacks() {
    assertTrue(TournamentRepository.isValidUuid("  $sampleTournamentUuid  "))
    assertFalse(TournamentRepository.isValidUuid(""))
    assertFalse(TournamentRepository.isValidUuid("undefined"))
    assertFalse(TournamentRepository.isValidUuid("null"))
    assertFalse(TournamentRepository.isValidUuid("not-a-uuid"))

    val withTournamentIdFallback = Tournament(
      id = "   ",
      tournament_id = " $sampleTournamentUuid ",
      title = "Lone Wolf 1v1",
      mode = "Lone Wolf",
    )
    assertEquals(sampleTournamentUuid, withTournamentIdFallback.resolvedId())
    assertEquals(sampleTournamentUuid, TournamentRepository.resolveValidTournamentId(withTournamentIdFallback))

    val withUndefinedIdAndValidFallback = Tournament(
      id = "undefined",
      tournament_id = null,
      title = "Lone Wolf 1v1",
      mode = "Lone Wolf",
    )
    assertNull(TournamentRepository.resolveValidTournamentId(withUndefinedIdAndValidFallback))
    assertEquals(
      sampleTournamentUuid,
      TournamentRepository.resolveValidTournamentId(withUndefinedIdAndValidFallback, fallbackId = sampleTournamentUuid),
    )
  }

  @Test
  fun parseJoinTournamentRpcPayloadHandlesMissingIdWrappedAndErrorShapes() {
    val moshi = Moshi.Builder().build()

    // 1) Object missing top-level "id" (uses "entry_id") -> must NOT fail with "Required value 'id' missing at $"
    val entryIdOnlyJson = """
      {
        "entry_id": "$sampleEntryUuid",
        "tournament_id": "$sampleTournamentUuid",
        "user_id": "$sampleUserUuid",
        "slot_number": 2
      }
    """.trimIndent()
    val res1 = TournamentRepository.parseJoinTournamentRpcPayload(
      moshi = moshi,
      rawJson = entryIdOnlyJson,
      tournamentId = sampleTournamentUuid,
      userId = sampleUserUuid,
    )
    assertTrue(res1 is RepoResult.Success)
    val e1 = (res1 as RepoResult.Success).data
    assertEquals(sampleEntryUuid, e1.id)
    assertEquals(sampleTournamentUuid, e1.tournament_id)
    assertEquals(2, e1.slot_number)

    // 2) Wrapped { "success": true, "entry": { ... } }
    val wrappedJson = """
      {
        "success": true,
        "entry": {
          "tournament_id": "$sampleTournamentUuid",
          "user_id": "$sampleUserUuid",
          "slot": 1,
          "in_game_name": "IQOOADITYA"
        }
      }
    """.trimIndent()
    val res2 = TournamentRepository.parseJoinTournamentRpcPayload(
      moshi = moshi,
      rawJson = wrappedJson,
      tournamentId = sampleTournamentUuid,
      userId = sampleUserUuid,
    )
    assertTrue(res2 is RepoResult.Success)
    val e2 = (res2 as RepoResult.Success).data
    assertEquals("rpc_${sampleTournamentUuid}_${sampleUserUuid}", e2.id)
    assertEquals(1, e2.slot_number)
    assertEquals("IQOOADITYA", e2.in_game_name)

    // 3) Array response from RETURNS TABLE(...)
    val arrayJson = """
      [
        {
          "id": "$sampleEntryUuid",
          "tournament_id": "$sampleTournamentUuid",
          "user_id": "$sampleUserUuid",
          "slot_number": 4
        }
      ]
    """.trimIndent()
    val res3 = TournamentRepository.parseJoinTournamentRpcPayload(
      moshi = moshi,
      rawJson = arrayJson,
      tournamentId = sampleTournamentUuid,
      userId = sampleUserUuid,
    )
    assertTrue(res3 is RepoResult.Success)
    assertEquals(4, (res3 as RepoResult.Success).data.slot_number)

    // 4) Error payload embedded in 200 JSON
    val errJson = """
      {
        "success": false,
        "code": "P0001",
        "message": "Insufficient wallet balance"
      }
    """.trimIndent()
    val res4 = TournamentRepository.parseJoinTournamentRpcPayload(
      moshi = moshi,
      rawJson = errJson,
      tournamentId = sampleTournamentUuid,
      userId = sampleUserUuid,
    )
    assertTrue(res4 is RepoResult.Error)
    assertTrue((res4 as RepoResult.Error).message.contains("Insufficient wallet balance"))

    // 5) Empty payload
    val res5 = TournamentRepository.parseJoinTournamentRpcPayload(
      moshi = moshi,
      rawJson = "   ",
      tournamentId = sampleTournamentUuid,
      userId = sampleUserUuid,
    )
    assertTrue(res5 is RepoResult.Error)
  }

  @Test
  fun structuredRulesLeadWithZeroIndexAndDeduplicateAdminLines() {
    val tournament = Tournament(
      id = "lw-head-1",
      title = "Lone Wolf Headshot 1v1",
      mode = "Lone Wolf Head 1v1",
      entry_fee = 5.0,
      prize_pool = 8.0,
      max_slots = 2,
    )
    val adminNotes = """
      0. "HORSE" / PANEL / HACK = Permanent Ban
      1. Custom admin rule: Do not emote after round win
      2. Ping spike pauses are not allowed
    """.trimIndent()

    val rules = buildStructuredTournamentRules(tournament, adminNotes)
    assertTrue(rules.first().contains("HORSE"))
    assertFalse(rules.any { it.startsWith("0.") || it.startsWith("1.") })
    assertTrue(rules.any { it.contains("Do not emote after round win") })
    assertEquals(rules.distinct().size, rules.size)
  }

  @Test
  fun myMatchesTabsClassifyAndSortJoinedMatchesChronologically() {
    assertEquals(MyMatchStatusTab.UPCOMING, classifyMyMatchStatus("upcoming"))
    assertEquals(MyMatchStatusTab.UPCOMING, classifyMyMatchStatus(null))
    assertEquals(MyMatchStatusTab.LIVE, classifyMyMatchStatus("live"))
    assertEquals(MyMatchStatusTab.LIVE, classifyMyMatchStatus("ongoing"))
    assertEquals(MyMatchStatusTab.COMPLETED, classifyMyMatchStatus("completed"))
    assertEquals(MyMatchStatusTab.COMPLETED, classifyMyMatchStatus("finished"))

    val tLate = Tournament(
      id = "t-late",
      title = "Late Match",
      mode = "Survival",
      status = "upcoming",
      starts_at = "2026-12-30T16:00:00Z",
    )
    val tEarly = Tournament(
      id = "t-early",
      title = "Early Match",
      mode = "Lone Wolf",
      status = "upcoming",
      starts_at = "2026-12-30T14:00:00Z",
    )
    val tLive = Tournament(
      id = "t-live",
      title = "Live Clash",
      mode = "Clash Squad 1v1/2v2",
      status = "live",
      starts_at = "2026-12-30T13:00:00Z",
    )
    val tDone = Tournament(
      id = "t-done",
      title = "Done Match",
      mode = "Per Kill",
      status = "completed",
      starts_at = "2026-12-29T18:00:00Z",
    )

    val entries = listOf(
      TournamentEntry(id = "e1", tournament_id = "t-late", user_id = "u1", slot_number = 2),
      TournamentEntry(id = "e2", tournament_id = "t-early", user_id = "u1", slot_number = 1),
      TournamentEntry(id = "e3", tournament_id = "t-live", user_id = "u1", slot_number = 1),
      TournamentEntry(id = "e4", tournament_id = "t-done", user_id = "u1", slot_number = 4),
      TournamentEntry(id = "e-ghost", tournament_id = "64f7356a-0000-0000-0000-000000000000", user_id = "u1", slot_number = 1),
    )
    val byId = listOf(tLate, tEarly, tLive, tDone).associateBy { it.id }

    val upcoming = buildJoinedMatchesForTab(entries, byId, MyMatchStatusTab.UPCOMING)
    assertEquals(listOf("t-early", "t-late"), upcoming.map { it.entry.tournament_id })

    val live = buildJoinedMatchesForTab(entries, byId, MyMatchStatusTab.LIVE)
    assertEquals(listOf("t-live"), live.map { it.entry.tournament_id })

    val completed = buildJoinedMatchesForTab(entries, byId, MyMatchStatusTab.COMPLETED)
    assertEquals(listOf("t-done"), completed.map { it.entry.tournament_id })
  }

  @Test
  fun walletHistoryFormatsJoinedMatchTitleAndMatchScheduleSubtitle() {
    assertEquals("Joined match : LONE WOLF", formatJoinedTournamentHistoryTitle("lone_wolf"))
    assertEquals("Joined match : LONE WOLF 2V2", formatJoinedTournamentHistoryTitle("Lone Wolf 2v2"))
    assertEquals("Joined match : SURVIVAL", formatJoinedTournamentHistoryTitle("Survival"))
    assertEquals("Joined match : PER KILL", formatJoinedTournamentHistoryTitle("per_kill"))

    val linkedTournament = Tournament(
      id = sampleTournamentUuid,
      title = "Lone Wolf Night #1",
      mode = "Lone Wolf 2v2",
      entry_fee = 10.0,
      starts_at = "2026-12-30T16:30:00Z",
    )

    val requests = listOf(
      WalletRequest(
        id = "req-1",
        user_id = "u1",
        type = "deposit",
        amount = 100.0,
        status = "approved",
        created_at = "2026-12-30T10:00:00Z",
      )
    )
    val ledger = listOf(
      WalletLedgerEntry(
        id = "led-dup",
        user_id = "u1",
        direction = "credit",
        amount = 100.0,
        reason = "UPI Deposit Approved",
        created_at = "2026-12-30T10:01:00Z",
      ),
      WalletLedgerEntry(
        id = "tx-join",
        user_id = "u1",
        type = "debit",
        amount = 10.0,
        title = "Joined Tournament : LONE WOLF 2V2",
        tournament_id = sampleTournamentUuid,
        created_at = "2026-12-30T12:30:00Z",
      ),
    )

    val merged = buildUnifiedWalletHistory(requests, ledger)
    assertEquals(2, merged.size)
    val joinItem = merged[0] as WalletHistoryItem.LedgerItem
    assertTrue(isJoinMatchTransaction(joinItem.ledger))
    assertEquals("Joined match : LONE WOLF 2V2", formatJoinTransactionTitle(joinItem.ledger))

    val subtitleFromLinkedMatch = resolveJoinTransactionSubtitle(
      ledger = joinItem.ledger,
      tournamentsById = mapOf(sampleTournamentUuid to linkedTournament),
    )
    assertTrue(subtitleFromLinkedMatch.isNotBlank() && subtitleFromLinkedMatch != "TBD")
    assertTrue(merged[1] is WalletHistoryItem.RequestItem)
  }

  @Test
  fun matchesUiStateExposesJoinedTournamentIdsFromEntriesMap() {
    val state = MatchesUiState(
      userEntriesByTournamentId = mapOf(
        sampleTournamentUuid to TournamentEntry(
          id = sampleEntryUuid,
          tournament_id = sampleTournamentUuid,
          user_id = sampleUserUuid,
          slot_number = 1,
        )
      )
    )
    assertTrue(sampleTournamentUuid in state.joinedTournamentIds)
    assertEquals(1, state.joinedTournamentIds.size)
  }

  @Test
  fun slotProgressFractionMyMatchLabelsAndConfirmedFooterMatchSpec() {
    assertEquals(0f, computeSlotProgressFraction(0, 32), 0.0001f)
    assertEquals(0.1875f, computeSlotProgressFraction(6, 32), 0.0001f)
    assertEquals(1f, computeSlotProgressFraction(2, 2), 0.0001f)
    assertEquals(1f, computeSlotProgressFraction(50, 32), 0.0001f)
    assertEquals(0f, computeSlotProgressFraction(3, 0), 0.0001f)

    assertEquals("Upcoming", MyMatchStatusTab.UPCOMING.label)
    assertEquals("Live", MyMatchStatusTab.LIVE.label)
    assertEquals("Match History", MyMatchStatusTab.COMPLETED.label)

    assertEquals("JOINED • SLOT #1 CONFIRMED", formatJoinedConfirmedLabel(1))
    assertEquals("JOINED • SLOT #4 CONFIRMED", formatJoinedConfirmedLabel(4))
    assertEquals("JOINED • SLOT #1 CONFIRMED", formatJoinedConfirmedLabel(null))
  }

  @Test
  fun liveTournamentDetailsDerivesJoinedCountSpotsAndCurrentUserAcrossUserIdAliases() {
    val tournament = Tournament(
      id = sampleTournamentUuid,
      title = "Lone Wolf Head 1v1",
      mode = "Lone Wolf Head 1v1",
      max_slots = 2,
      joined_slots = 0, // stale tournament header value
    )
    val ownEntryByProfileAlias = TournamentEntry(
      id = sampleEntryUuid,
      tournament_id = sampleTournamentUuid,
      user_id = "",
      profile_id = sampleUserUuid.uppercase(),
      slot_number = 1,
      in_game_name = "IQOOADITYA",
    )
    assertTrue(ownEntryByProfileAlias.matchesAnyUserId(listOf(sampleUserUuid)))

    // Live fetch completed: must derive joinedCount=1, spotsLeft=1, and own participant even if fallbackUserEntry was null
    val resolvedJoined = resolveTournamentDetailsState(
      tournament = tournament,
      participants = listOf(ownEntryByProfileAlias),
      candidateUserIds = listOf(sampleUserUuid),
      isLoadingDetails = false,
      detailsError = null,
      fallbackUserEntry = null,
      fallbackSlotCount = 0,
    )
    assertEquals(1, resolvedJoined.joinedCount)
    assertEquals(1, resolvedJoined.spotsLeft)
    assertFalse(resolvedJoined.isFull)
    assertEquals(ownEntryByProfileAlias, resolvedJoined.currentUserParticipant)

    // Full lobby joined by two other users -> isFull=true, currentUserParticipant=null -> SLOT FULL
    val other1 = TournamentEntry(id = "e-other-1", tournament_id = sampleTournamentUuid, user_id = "user-other-1", slot_number = 1)
    val other2 = TournamentEntry(id = "e-other-2", tournament_id = sampleTournamentUuid, user_id = "user-other-2", slot_number = 2)
    val resolvedFull = resolveTournamentDetailsState(
      tournament = tournament,
      participants = listOf(other1, other2),
      candidateUserIds = listOf(sampleUserUuid),
      isLoadingDetails = false,
      detailsError = null,
      fallbackUserEntry = null,
      fallbackSlotCount = 0,
    )
    assertEquals(2, resolvedFull.joinedCount)
    assertEquals(0, resolvedFull.spotsLeft)
    assertTrue(resolvedFull.isFull)
    assertNull(resolvedFull.currentUserParticipant)

    // Transient error preserves fallback instead of resetting slots to 0
    val resolvedOnError = resolveTournamentDetailsState(
      tournament = tournament.copy(joined_slots = 1),
      participants = emptyList(),
      candidateUserIds = listOf(sampleUserUuid),
      isLoadingDetails = false,
      detailsError = "Network timeout",
      fallbackUserEntry = ownEntryByProfileAlias,
      fallbackSlotCount = 1,
    )
    assertEquals(1, resolvedOnError.joinedCount)
    assertEquals(1, resolvedOnError.spotsLeft)
    assertEquals(ownEntryByProfileAlias, resolvedOnError.currentUserParticipant)
    assertEquals(listOf(ownEntryByProfileAlias), resolvedOnError.mergedParticipants)
    assertFalse(resolvedOnError.isSyncingInitialSlots)
  }

  @Test
  fun tournamentDetailsHidesZeroSlotsWhileLoadingAndMergesMyParticipationsImmediately() {
    val tournament = Tournament(
      id = sampleTournamentUuid,
      title = "Lone Wolf Head 1v1",
      mode = "Lone Wolf Head 1v1",
      max_slots = 2,
      joined_slots = 0,
    )

    // 1. Opening details before live query returns and with no cached participation -> isSyncingInitialSlots must be true
    val whileLoadingEmpty = resolveTournamentDetailsState(
      tournament = tournament,
      participants = emptyList(),
      candidateUserIds = listOf(sampleUserUuid),
      isLoadingDetails = true,
      detailsError = null,
      fallbackUserEntry = null,
      fallbackSlotCount = null,
    )
    assertTrue(whileLoadingEmpty.isSyncingInitialSlots)
    assertTrue(whileLoadingEmpty.mergedParticipants.isEmpty())
    assertNull(whileLoadingEmpty.currentUserParticipant)

    // 2. Opening details when user already joined (myParticipations has fallbackUserEntry) while live query is in flight
    val ownEntry = TournamentEntry(
      id = sampleEntryUuid,
      tournament_id = sampleTournamentUuid,
      user_id = sampleUserUuid,
      slot_number = 1,
      in_game_name = "IQOOADITYA",
    )
    val whileLoadingWithParticipation = resolveTournamentDetailsState(
      tournament = tournament,
      participants = emptyList(),
      candidateUserIds = listOf(sampleUserUuid),
      isLoadingDetails = true,
      detailsError = null,
      fallbackUserEntry = ownEntry,
      fallbackSlotCount = 1,
    )
    assertFalse(whileLoadingWithParticipation.isSyncingInitialSlots)
    assertEquals(listOf(ownEntry), whileLoadingWithParticipation.mergedParticipants)
    assertEquals(1, whileLoadingWithParticipation.joinedCount)
    assertEquals(ownEntry, whileLoadingWithParticipation.currentUserParticipant)
  }

  @Test
  fun myMatchesResolvesJoinedTournamentCaseInsensitively() {
    val tLower = Tournament(
      id = sampleTournamentUuid.lowercase(),
      title = "Lone Wolf Night",
      mode = "Lone Wolf",
      status = "upcoming",
      starts_at = "2026-12-30T15:00:00Z",
    )
    val entryUpperTid = TournamentEntry(
      id = sampleEntryUuid,
      tournament_id = sampleTournamentUuid.uppercase(),
      user_id = sampleUserUuid,
      slot_number = 1,
    )
    val upcoming = buildJoinedMatchesForTab(
      entries = listOf(entryUpperTid),
      tournamentsById = mapOf(tLower.id to tLower),
      tab = MyMatchStatusTab.UPCOMING,
    )
    assertEquals(1, upcoming.size)
    assertEquals(tLower, upcoming.first().tournament)
  }

  @Test
  fun hiddenForMeIdsAndStaleJoinedSlotsAreHandledStrictly() {
    val state = MatchesUiState(
      hiddenForMeIds = setOf(sampleTournamentUuid),
    )
    assertTrue(sampleTournamentUuid in state.joinedTournamentIds)

    val staleTournament = Tournament(
      id = sampleTournamentUuid,
      title = "Lone Wolf 1v1",
      mode = "Lone Wolf",
      max_slots = 2,
      joined_slots = 99,
    )
    val singleRow = TournamentEntry(
      id = sampleEntryUuid,
      tournament_id = sampleTournamentUuid,
      user_id = sampleUserUuid,
      slot_number = 1,
      in_game_name = "IQOOADITYA",
    )
    val resolved = resolveTournamentDetailsState(
      tournament = staleTournament,
      participants = listOf(singleRow),
      candidateUserIds = listOf(sampleUserUuid),
      isLoadingDetails = false,
      detailsError = null,
      fallbackUserEntry = null,
      fallbackSlotCount = 99,
    )
    assertEquals(1, resolved.joinedCount)
    assertEquals(1, resolved.mergedParticipants.size)
    assertEquals(singleRow, resolved.currentUserParticipant)
    assertFalse(resolved.isSyncingInitialSlots)
  }

  @Test
  fun slotCountHelpersDeduplicateAndIgnoreStaleTournamentFields() {
    val tidLower = sampleTournamentUuid.lowercase()
    val tidUpper = sampleTournamentUuid.uppercase()
    val uidLower = sampleUserUuid.lowercase()
    val uidUpper = sampleUserUuid.uppercase()

    // Duplicate participant rows (e.g. merged from table + RPC or mixed case UUIDs) count as 1
    val rows = listOf(
      TournamentEntry(id = "e1", tournament_id = tidLower, user_id = uidLower, slot_number = 1),
      TournamentEntry(id = "e2", tournament_id = tidUpper, user_id = uidUpper, slot_number = 1),
      TournamentEntry(id = "e3", tournament_id = tidLower, user_id = "22222222-2222-4222-8222-222222222222", slot_number = 2),
    )
    val counts = TournamentRepository.countUniqueParticipantsByTournament(rows)
    assertEquals(2L, counts[tidLower])
    assertEquals(2L, TournamentRepository.findSlotCount(counts, tidUpper))
    assertNull(TournamentRepository.findSlotCount(counts, "99999999-9999-4999-8999-999999999999"))

    // Missing column detection handles PostgREST PGRST204 and Postgres 42703
    assertTrue(TournamentRepository.isMissingColumnError(400, """{"code":"42703","message":"column tournament_participants.in_game_name does not exist"}"""))
    assertTrue(TournamentRepository.isMissingColumnError(400, """{"code":"PGRST204","message":"Could not find the 'in_game_name' column"}"""))
    assertFalse(TournamentRepository.isMissingColumnError(401, "42703 column does not exist"))

    // Details state on error NEVER falls back to stale tournament.joined_slots
    val staleTournament = Tournament(
      id = tidLower,
      title = "Lone Wolf 1v1",
      mode = "Lone Wolf",
      max_slots = 2,
      joined_slots = 99,
    )
    val onErrorWithoutFallback = resolveTournamentDetailsState(
      tournament = staleTournament,
      participants = emptyList(),
      candidateUserIds = listOf(uidLower),
      isLoadingDetails = false,
      detailsError = "Network error",
      fallbackUserEntry = null,
      fallbackSlotCount = null,
    )
    assertEquals(0, onErrorWithoutFallback.joinedCount)

    // While loading with live fallbackSlotCount = 1 from list card, Details shows 1/2 immediately instead of flashing 0/2
    val loadingWithListCount = resolveTournamentDetailsState(
      tournament = staleTournament,
      participants = emptyList(),
      candidateUserIds = listOf(uidLower),
      isLoadingDetails = true,
      detailsError = null,
      fallbackUserEntry = null,
      fallbackSlotCount = 1,
    )
    assertEquals(1, loadingWithListCount.joinedCount)
    assertEquals(1, loadingWithListCount.spotsLeft)
    assertFalse(loadingWithListCount.isSyncingInitialSlots)
  }

  @Test
  fun alreadyJoinedDetectionAndSlotParsingHandleP0001Messages() {
    assertTrue(TournamentRepository.isAlreadyJoinedError("[P0001] Already joined this tournament (HTTP 400)"))
    assertTrue(TournamentRepository.isAlreadyJoinedError("[P0001] You have already joined this tournament (Slot #2). (HTTP 400)"))
    assertTrue(TournamentRepository.isAlreadyJoinedError("[23505] duplicate key value violates unique constraint"))
    assertFalse(TournamentRepository.isAlreadyJoinedError("[P0001] Insufficient wallet balance. Available: ₹5, Entry Fee: ₹10."))
    assertFalse(TournamentRepository.isAlreadyJoinedError("SLOT FULL (2/2 slots joined)"))

    assertEquals(2, TournamentRepository.parseSlotFromAlreadyJoinedError("You have already joined this tournament (Slot #2)."))
    assertEquals(1, TournamentRepository.parseSlotFromAlreadyJoinedError("Already joined slot 1"))
    assertNull(TournamentRepository.parseSlotFromAlreadyJoinedError("Already joined this tournament"))
  }
}
