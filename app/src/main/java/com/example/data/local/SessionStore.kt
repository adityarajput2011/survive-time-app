package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "survive_time_session"
)

data class PendingDepositDraft(
  val amount: Int,
  val last4Digits: String = "",
  val expiresAtEpochMs: Long = 0L,
)

data class StoredSession(
  val accessToken: String? = null,
  val refreshToken: String? = null,
  val expiresAtEpochSec: Long = 0L,
  val userId: String? = null,
  val userEmail: String? = null,
  val pendingIgn: String? = null,
  val pendingUid: String? = null,
  val pendingPhone: String? = null,
) {
  val isAuthenticated: Boolean
    get() = !accessToken.isNullOrBlank() && !userId.isNullOrBlank()

  val hasRefreshableSession: Boolean
    get() = !refreshToken.isNullOrBlank() && !userId.isNullOrBlank()
}

class SessionStore(private val context: Context) {

  private object Keys {
    val ACCESS_TOKEN = stringPreferencesKey("access_token")
    val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
    val EXPIRES_AT = longPreferencesKey("expires_at")
    val USER_ID = stringPreferencesKey("user_id")
    val USER_EMAIL = stringPreferencesKey("user_email")
    val PENDING_IGN = stringPreferencesKey("pending_ign")
    val PENDING_UID = stringPreferencesKey("pending_uid")
    val PENDING_PHONE = stringPreferencesKey("pending_phone")
  }

  val sessionFlow: Flow<StoredSession> = context.sessionDataStore.data.map { prefs ->
    StoredSession(
      accessToken = prefs[Keys.ACCESS_TOKEN],
      refreshToken = prefs[Keys.REFRESH_TOKEN],
      expiresAtEpochSec = prefs[Keys.EXPIRES_AT] ?: 0L,
      userId = prefs[Keys.USER_ID],
      userEmail = prefs[Keys.USER_EMAIL],
      pendingIgn = prefs[Keys.PENDING_IGN],
      pendingUid = prefs[Keys.PENDING_UID],
      pendingPhone = prefs[Keys.PENDING_PHONE],
    )
  }

  suspend fun getCurrentSession(): StoredSession = sessionFlow.first()

  suspend fun saveSession(
    accessToken: String,
    refreshToken: String?,
    expiresAtEpochSec: Long,
    userId: String,
    userEmail: String?,
  ) {
    context.sessionDataStore.edit { prefs ->
      prefs[Keys.ACCESS_TOKEN] = accessToken
      if (refreshToken != null) {
        prefs[Keys.REFRESH_TOKEN] = refreshToken
      }
      prefs[Keys.EXPIRES_AT] = expiresAtEpochSec
      prefs[Keys.USER_ID] = userId
      if (userEmail != null) {
        prefs[Keys.USER_EMAIL] = userEmail
      }
    }
  }

  suspend fun savePendingProfileMetadata(
    inGameName: String?,
    freeFireUid: String?,
    phone: String?,
  ) {
    context.sessionDataStore.edit { prefs ->
      if (!inGameName.isNullOrBlank()) prefs[Keys.PENDING_IGN] = inGameName.trim()
      else prefs.remove(Keys.PENDING_IGN)

      if (!freeFireUid.isNullOrBlank()) prefs[Keys.PENDING_UID] = freeFireUid.trim()
      else prefs.remove(Keys.PENDING_UID)

      if (!phone.isNullOrBlank()) prefs[Keys.PENDING_PHONE] = phone.trim()
      else prefs.remove(Keys.PENDING_PHONE)
    }
  }

  suspend fun clearPendingProfileMetadata() {
    context.sessionDataStore.edit { prefs ->
      prefs.remove(Keys.PENDING_IGN)
      prefs.remove(Keys.PENDING_UID)
      prefs.remove(Keys.PENDING_PHONE)
    }
  }

  suspend fun savePhoneEmailMapping(normalizedPhone: String, email: String) {
    val digits = normalizedPhone.filter { it.isDigit() }
    val cleanEmail = email.trim()
    if (digits.isBlank() || cleanEmail.isBlank()) return
    val last10 = when {
      digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
      digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
      digits.length == 13 && digits.startsWith("091") -> digits.drop(3)
      digits.length == 14 && digits.startsWith("0091") -> digits.drop(4)
      digits.length > 10 -> digits.takeLast(10)
      else -> digits
    }
    context.sessionDataStore.edit { prefs ->
      prefs[stringPreferencesKey("phone_email_$digits")] = cleanEmail
      if (last10.length == 10) {
        prefs[stringPreferencesKey("phone_email_$last10")] = cleanEmail
        prefs[stringPreferencesKey("phone_email_91$last10")] = cleanEmail
      }
    }
  }

  suspend fun getEmailForPhone(normalizedPhone: String): String? {
    val digits = normalizedPhone.filter { it.isDigit() }
    if (digits.isBlank()) return null
    val last10 = when {
      digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
      digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
      digits.length == 13 && digits.startsWith("091") -> digits.drop(3)
      digits.length == 14 && digits.startsWith("0091") -> digits.drop(4)
      digits.length > 10 -> digits.takeLast(10)
      else -> digits
    }
    val prefs = context.sessionDataStore.data.first()
    return prefs[stringPreferencesKey("phone_email_$digits")]
      ?: prefs[stringPreferencesKey("phone_email_91$last10")]
      ?: prefs[stringPreferencesKey("phone_email_$last10")]
  }

  val pollVoteFlow: Flow<String?> = context.sessionDataStore.data.map { prefs ->
    prefs[stringPreferencesKey("home_poll_vote")]
  }

  suspend fun savePollVote(optionId: String) {
    context.sessionDataStore.edit { prefs ->
      prefs[stringPreferencesKey("home_poll_vote")] = optionId
    }
  }

  fun playerNameFlow(userId: String?): Flow<String?> = context.sessionDataStore.data.map { prefs ->
    if (userId.isNullOrBlank()) null else prefs[stringPreferencesKey("player_name_$userId")]
  }

  suspend fun savePlayerName(userId: String, playerName: String) {
    if (userId.isBlank()) return
    context.sessionDataStore.edit { prefs ->
      val clean = playerName.trim()
      if (clean.isNotEmpty()) {
        prefs[stringPreferencesKey("player_name_$userId")] = clean
      } else {
        prefs.remove(stringPreferencesKey("player_name_$userId"))
      }
    }
  }

  val adminRulesFlow: Flow<String?> = context.sessionDataStore.data.map { prefs ->
    prefs[stringPreferencesKey("admin_tournament_rules")]
  }

  suspend fun saveAdminRules(rulesText: String) {
    context.sessionDataStore.edit { prefs ->
      val clean = rulesText.trim()
      if (clean.isNotEmpty()) {
        prefs[stringPreferencesKey("admin_tournament_rules")] = clean
      } else {
        prefs.remove(stringPreferencesKey("admin_tournament_rules"))
      }
    }
  }

  val adminNoticeFlow: Flow<String?> = context.sessionDataStore.data.map { prefs ->
    prefs[stringPreferencesKey("admin_home_notice")]
  }

  suspend fun saveAdminNotice(noticeText: String) {
    context.sessionDataStore.edit { prefs ->
      val clean = noticeText.trim()
      if (clean.isNotEmpty()) {
        prefs[stringPreferencesKey("admin_home_notice")] = clean
      } else {
        prefs.remove(stringPreferencesKey("admin_home_notice"))
      }
    }
  }

  val subAdminPhonesFlow: Flow<List<String>> = context.sessionDataStore.data.map { prefs ->
    prefs[stringPreferencesKey("admin_sub_phones")]
      ?.split(",")
      ?.map { it.trim() }
      ?.filter { it.isNotEmpty() }
      ?: emptyList()
  }

  suspend fun saveSubAdminPhones(phones: List<String>) {
    context.sessionDataStore.edit { prefs ->
      val cleaned = phones.map { it.filter(Char::isDigit).takeLast(10) }
        .filter { it.length == 10 }
        .distinct()
      if (cleaned.isNotEmpty()) {
        prefs[stringPreferencesKey("admin_sub_phones")] = cleaned.joinToString(",")
      } else {
        prefs.remove(stringPreferencesKey("admin_sub_phones"))
      }
    }
  }

  fun pendingDepositDraftFlow(userId: String?): Flow<PendingDepositDraft?> =
    context.sessionDataStore.data.map { prefs ->
      if (userId.isNullOrBlank()) {
        null
      } else {
        val amountStr = prefs[stringPreferencesKey("wallet_draft_amount_$userId")]
        val amount = amountStr?.toIntOrNull()
        if (amount == null || amount <= 0) {
          null
        } else {
          PendingDepositDraft(
            amount = amount,
            last4Digits = prefs[stringPreferencesKey("wallet_draft_last4_$userId")].orEmpty(),
            expiresAtEpochMs = prefs[longPreferencesKey("wallet_draft_expires_$userId")] ?: 0L,
          )
        }
      }
    }

  suspend fun getPendingDepositDraft(userId: String): PendingDepositDraft? {
    if (userId.isBlank()) return null
    return pendingDepositDraftFlow(userId).first()
  }

  suspend fun savePendingDepositDraft(userId: String, draft: PendingDepositDraft) {
    if (userId.isBlank()) return
    context.sessionDataStore.edit { prefs ->
      prefs[stringPreferencesKey("wallet_draft_amount_$userId")] = draft.amount.toString()
      prefs[stringPreferencesKey("wallet_draft_last4_$userId")] =
        draft.last4Digits.filter(Char::isDigit).take(4)
      prefs[longPreferencesKey("wallet_draft_expires_$userId")] = draft.expiresAtEpochMs
    }
  }

  suspend fun clearPendingDepositDraft(userId: String) {
    if (userId.isBlank()) return
    context.sessionDataStore.edit { prefs ->
      prefs.remove(stringPreferencesKey("wallet_draft_amount_$userId"))
      prefs.remove(stringPreferencesKey("wallet_draft_last4_$userId"))
      prefs.remove(longPreferencesKey("wallet_draft_expires_$userId"))
    }
  }

  val modeBannerUrlsFlow: Flow<Map<String, String>> = context.sessionDataStore.data.map { prefs ->
    val prefix = "mode_banner_url_"
    prefs.asMap()
      .entries
      .mapNotNull { (key, value) ->
        val name = key.name
        val url = value as? String
        if (name.startsWith(prefix) && !url.isNullOrBlank()) {
          name.removePrefix(prefix) to url
        } else {
          null
        }
      }
      .toMap()
  }

  suspend fun saveModeBannerUrl(modeKey: String, url: String) {
    val cleanKey = modeKey.trim().lowercase()
    val cleanUrl = url.trim()
    if (cleanKey.isBlank() || cleanUrl.isBlank()) return
    context.sessionDataStore.edit { prefs ->
      prefs[stringPreferencesKey("mode_banner_url_$cleanKey")] = cleanUrl
    }
  }

  suspend fun saveModeBannerUrls(urls: Map<String, String>) {
    if (urls.isEmpty()) return
    context.sessionDataStore.edit { prefs ->
      urls.forEach { (rawKey, rawUrl) ->
        val cleanKey = rawKey.trim().lowercase()
        val cleanUrl = rawUrl.trim()
        if (cleanKey.isNotBlank() && cleanUrl.isNotBlank()) {
          prefs[stringPreferencesKey("mode_banner_url_$cleanKey")] = cleanUrl
        }
      }
    }
  }

  suspend fun clearSession() {
    context.sessionDataStore.edit { prefs ->
      prefs.remove(Keys.ACCESS_TOKEN)
      prefs.remove(Keys.REFRESH_TOKEN)
      prefs.remove(Keys.EXPIRES_AT)
      prefs.remove(Keys.USER_ID)
      prefs.remove(Keys.USER_EMAIL)
    }
  }
}
