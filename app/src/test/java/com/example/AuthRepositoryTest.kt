package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionStore
import com.example.data.model.Profile
import com.example.data.remote.SupabaseClient
import com.example.data.repository.AdminStatsRepository
import com.example.data.repository.AdminVerifyMode
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChangePasswordResult
import com.example.data.repository.RepoResult
import com.example.data.repository.isAuthorizedAdminProfile
import com.example.data.repository.maskEmailAddress
import com.example.data.repository.normalizePhone10
import com.example.ui.viewmodel.AdminStatsViewModel
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthRepositoryTest {

  private data class RecordedRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: String,
  )

  private lateinit var serverSocket: ServerSocket
  private val requests = ConcurrentLinkedQueue<RecordedRequest>()
  private val responses = ConcurrentLinkedQueue<Pair<Int, String>>()
  private var serverRunning = true

  private lateinit var sessionStore: SessionStore
  private lateinit var authRepository: AuthRepository

  @Before
  fun setUp() {
    serverSocket = ServerSocket(0)
    val port = serverSocket.localPort
    thread(isDaemon = true) {
      while (serverRunning && !serverSocket.isClosed) {
        try {
          val socket = serverSocket.accept()
          handleSocket(socket)
        } catch (_: Exception) {
          break
        }
      }
    }

    val context = ApplicationProvider.getApplicationContext<Context>()
    sessionStore = SessionStore(context)
    val client = SupabaseClient(
      sessionStore = sessionStore,
      baseUrl = "http://127.0.0.1:$port/",
    )
    authRepository = AuthRepository(client, sessionStore)
  }

  @After
  fun tearDown() {
    serverRunning = false
    runCatching { serverSocket.close() }
  }

  private fun handleSocket(socket: Socket) {
    socket.use { client ->
      val reader = BufferedReader(InputStreamReader(client.getInputStream()))
      val requestLine = reader.readLine() ?: return
      val parts = requestLine.split(" ")
      val method = parts.getOrElse(0) { "GET" }
      val path = parts.getOrElse(1) { "/" }
      var contentLength = 0
      val reqHeaders = mutableMapOf<String, String>()
      while (true) {
        val line = reader.readLine() ?: break
        if (line.isEmpty()) break
        val colonIdx = line.indexOf(':')
        if (colonIdx > 0) {
          val name = line.substring(0, colonIdx).trim().lowercase()
          val value = line.substring(colonIdx + 1).trim()
          reqHeaders[name] = value
          if (name == "content-length") {
            contentLength = value.toIntOrNull() ?: 0
          }
        }
      }
      val bodyChars = CharArray(contentLength)
      var read = 0
      while (read < contentLength) {
        val count = reader.read(bodyChars, read, contentLength - read)
        if (count == -1) break
        read += count
      }
      requests.add(RecordedRequest(method, path, reqHeaders, String(bodyChars, 0, read)))

      val (status, respBody) = responses.poll() ?: (500 to """{"message":"No mock response queued"}""")
      val bytes = respBody.toByteArray(Charsets.UTF_8)
      val out = client.getOutputStream()
      val statusText = if (status in 200..299) "OK" else "ERROR"
      val headers = "HTTP/1.1 $status $statusText\r\n" +
        "Content-Type: application/json\r\n" +
        "Content-Length: ${bytes.size}\r\n" +
        "Connection: close\r\n\r\n"
      out.write(headers.toByteArray(Charsets.UTF_8))
      if (method != "HEAD") {
        out.write(bytes)
      }
      out.flush()
    }
  }

  @Test
  fun `normalizeIndianDigits10 handles Indian formats consistently`() {
    assertEquals("9876543210", authRepository.normalizeIndianDigits10("+91 98765 43210"))
    assertEquals("9876543210", authRepository.normalizeIndianDigits10("919876543210"))
    assertEquals("9876543210", authRepository.normalizeIndianDigits10("09876543210"))
    assertEquals("9876543210", authRepository.normalizeIndianDigits10("9876543210"))
    assertEquals("919876543210", authRepository.formatIndianPhoneWith91("+91 98765 43210"))
  }

  @Test
  fun `parseLookupEmailResponse supports JSON scalar, object, array, and null`() {
    assertEquals("hero@gmail.com", authRepository.parseLookupEmailResponse("\"hero@gmail.com\""))
    assertEquals("hero@gmail.com", authRepository.parseLookupEmailResponse("""{"email":"hero@gmail.com"}"""))
    assertEquals("hero@gmail.com", authRepository.parseLookupEmailResponse("""[{"email":"hero@gmail.com"}]"""))
    assertNull(authRepository.parseLookupEmailResponse("null"))
    assertNull(authRepository.parseLookupEmailResponse(""))
  }

  @Test
  fun `mobile login calls lookup_auth_email_by_phone with 10 digits then signs in with email`() = runTest {
    responses.add(200 to "\"player@gmail.com\"")
    responses.add(
      200 to """{"access_token":"tok_123","refresh_token":"ref_123","expires_in":3600,"user":{"id":"user_1","email":"player@gmail.com"}}"""
    )
    responses.add(
      200 to """[{"id":"user_1","email":"player@gmail.com","phone":"919876543210","in_game_name":"DragonIGN","free_fire_uid":"123456","wallet_balance":50.0}]"""
    )

    val result = authRepository.signInWithMobileOrEmail("+91 98765 43210", "secret123")
    assertTrue(result is RepoResult.Success)
    val profile = (result as RepoResult.Success).data
    assertEquals("user_1", profile.id)
    assertEquals("DragonIGN", profile.in_game_name)

    val recorded = requests.toList()
    assertEquals(3, recorded.size)
    assertEquals("POST", recorded[0].method)
    assertEquals("/rest/v1/rpc/lookup_auth_email_by_phone", recorded[0].path)
    assertTrue(recorded[0].body.contains(""""p_phone":"9876543210""""))

    assertEquals("POST", recorded[1].method)
    assertTrue(recorded[1].path.startsWith("/auth/v1/token"))
    assertTrue(recorded[1].body.contains(""""email":"player@gmail.com""""))
    assertTrue(recorded[1].body.contains(""""password":"secret123""""))
  }

  @Test
  fun `signUp always upserts profile with 91 prefix and exposes exact Supabase error on failure`() = runTest {
    sessionStore.clearSession()
    // Pre-signup phone lookup returns null across 10-digit, 91, and +91 variants (no existing account)
    responses.add(200 to "null")
    responses.add(200 to "null")
    responses.add(200 to "null")
    responses.add(
      200 to """{"access_token":"tok_new","refresh_token":"ref_new","expires_in":3600,"user":{"id":"user_99","email":"new@gmail.com"}}"""
    )
    // Pre-upsert getProfile check returns empty list (no existing profile yet)
    responses.add(200 to "[]")
    responses.add(
      403 to """{"code":"42501","message":"new row violates row-level security policy for table \"profiles\""}"""
    )

    val result = authRepository.signUp(
      email = "new@gmail.com",
      password = "password123",
      inGameName = "BlazeFF",
      freeFireUid = "99887766",
      phone = "+91 98765 43210",
    )

    assertTrue(result is RepoResult.Error)
    val errorMsg = (result as RepoResult.Error).message
    assertTrue(
      "Expected exact Supabase RLS error, got: $errorMsg",
      errorMsg.contains("new row violates row-level security policy")
    )

    val recorded = requests.toList()
    assertEquals(6, recorded.size)
    assertEquals("/rest/v1/rpc/lookup_auth_email_by_phone", recorded[0].path)
    assertEquals("/auth/v1/signup", recorded[3].path)
    assertTrue(recorded[4].path.startsWith("/rest/v1/profiles?id=eq.user_99"))
    assertEquals("/rest/v1/profiles?on_conflict=id", recorded[5].path)
    assertTrue(recorded[5].body.contains(""""id":"user_99""""))
    assertTrue(recorded[5].body.contains(""""phone":"919876543210""""))
    assertTrue(recorded[5].body.contains(""""email":"new@gmail.com""""))
    assertTrue(recorded[5].body.contains(""""in_game_name":"BlazeFF""""))
    assertTrue(recorded[5].body.contains(""""free_fire_uid":"99887766""""))

    // Session must NOT be persisted when profile upsert fails
    assertFalse(sessionStore.getCurrentSession().isAuthenticated)
  }

  @Test
  fun `phone lookup checks 91 and +91 variants and distinguishes RLS error from account not found`() = runTest {
    assertEquals("9876543210", authRepository.normalizeIndianDigits10("0091 98765-43210"))
    assertEquals("9876543210", authRepository.normalizeIndianDigits10("0919876543210"))

    // Variant fallback: 10-digit returns null, 91-prefixed returns email
    responses.add(200 to "null")
    responses.add(200 to "\"mapped@gmail.com\"")
    val ok = authRepository.lookupMaskedEmailByPhone("9876543210")
    assertTrue(ok is RepoResult.Success)
    assertEquals("m***@gmail.com", (ok as RepoResult.Success).data)
    assertTrue(requests.toList()[1].body.contains(""""p_phone":"919876543210""""))

    // RLS 403 must NOT say "No registered account found"
    requests.clear()
    responses.add(403 to """{"code":"42501","message":"permission denied for function lookup_auth_email_by_phone"}""")
    val rlsErr = authRepository.lookupMaskedEmailByPhone("9876543210")
    assertTrue(rlsErr is RepoResult.Error)
    val msg = (rlsErr as RepoResult.Error).message
    assertFalse("Should not falsely report not found: $msg", msg.contains("No registered account found", ignoreCase = true))
    assertTrue("Expected permission/RLS wording, got: $msg", msg.contains("RLS", ignoreCase = true))
  }

  @Test
  fun `signUp blocks duplicate phone registration before creating account`() = runTest {
    responses.add(200 to "\"existing@gmail.com\"")
    val res = authRepository.signUp(
      email = "another@gmail.com",
      password = "password123",
      inGameName = "DupPlayer",
      freeFireUid = "11223344",
      phone = "+91 98765 43210",
    )
    assertTrue(res is RepoResult.Error)
    val msg = (res as RepoResult.Error).message
    assertTrue("Expected duplicate warning, got: $msg", msg.contains("already registered", ignoreCase = true))
    assertEquals(1, requests.size)
  }

  @Test
  fun `refreshSessionIfNeeded preserves stored session on transient 503 error`() = runTest {
    sessionStore.saveSession(
      accessToken = "old_tok",
      refreshToken = "valid_ref",
      expiresAtEpochSec = 100L, // expired
      userId = "user_persist",
      userEmail = "persist@gmail.com",
    )
    responses.add(503 to """{"message":"Service temporarily unavailable"}""")

    val refreshed = authRepository.refreshSessionIfNeeded()
    assertFalse(refreshed)
    val stored = sessionStore.getCurrentSession()
    assertTrue(stored.hasRefreshableSession)
    assertEquals("user_persist", stored.userId)
    assertEquals("valid_ref", stored.refreshToken)
  }

  @Test
  fun `uploadProfileAvatar rejects non-image and oversized files`() = runTest {
    val nonImage = authRepository.uploadProfileAvatar(
      bytes = byteArrayOf(1, 2, 3),
      mimeType = "application/pdf",
      extension = "pdf",
    )
    assertTrue(nonImage is RepoResult.Error)

    val oversized = authRepository.uploadProfileAvatar(
      bytes = ByteArray(5 * 1024 * 1024 + 1),
      mimeType = "image/png",
      extension = "png",
    )
    assertTrue(oversized is RepoResult.Error)
  }

  @Test
  fun `uploadProfileAvatar uploads to avatars bucket with upsert and updates profiles avatar_url`() = runTest {
    sessionStore.saveSession(
      accessToken = "tok_avatar",
      refreshToken = "ref_avatar",
      expiresAtEpochSec = 9999999999L,
      userId = "user_42",
      userEmail = "avatar@gmail.com",
    )
    // 1. Storage upload response
    responses.add(200 to """{"Key":"avatars/user_42/avatar.png"}""")
    // 2. HEAD check on public URL returns 200 OK
    responses.add(200 to "")
    // 3. PATCH /rest/v1/profiles returns updated profile with avatar_url
    responses.add(
      200 to """[{"id":"user_42","email":"avatar@gmail.com","in_game_name":"IQOOADITYA","avatar_url":"http://127.0.0.1/storage/v1/object/public/avatars/user_42/avatar.png?v=1","wallet_balance":0.0}]"""
    )

    val result = authRepository.uploadProfileAvatar(
      bytes = byteArrayOf(10, 20, 30, 40),
      mimeType = "image/png",
      extension = "png",
    )
    assertTrue(result is RepoResult.Success)
    val updatedProfile = (result as RepoResult.Success).data
    assertTrue(updatedProfile.avatar_url?.contains("user_42/avatar.png") == true)

    val recorded = requests.toList()
    assertEquals(3, recorded.size)
    assertEquals("POST", recorded[0].method)
    assertEquals("/storage/v1/object/avatars/user_42/avatar.png", recorded[0].path)
    assertEquals("true", recorded[0].headers["x-upsert"])
    assertEquals("image/png", recorded[0].headers["content-type"])

    assertEquals("HEAD", recorded[1].method)
    assertEquals("/storage/v1/object/public/avatars/user_42/avatar.png", recorded[1].path)

    assertEquals("PATCH", recorded[2].method)
    assertTrue(recorded[2].path.startsWith("/rest/v1/profiles"))
    assertTrue(recorded[2].body.contains("avatar_url"))
    assertTrue(recorded[2].body.contains("user_42/avatar.png"))
  }

  @Test
  fun `updateProfileDetails preserves existing avatar_url when saving profile`() = runTest {
    sessionStore.saveSession(
      accessToken = "tok_save",
      refreshToken = "ref_save",
      expiresAtEpochSec = 9999999999L,
      userId = "user_42",
      userEmail = "avatar@gmail.com",
    )
    val existingAvatar = "https://example.supabase.co/storage/v1/object/public/avatars/user_42/avatar.png?v=123"
    responses.add(
      200 to """[{"id":"user_42","email":"avatar@gmail.com","phone":"916203098554","in_game_name":"IQOOADITYA","free_fire_uid":"3009347139","avatar_url":"$existingAvatar","wallet_balance":0.0}]"""
    )

    val result = authRepository.updateProfileDetails(
      inGameName = "IQOOADITYA",
      freeFireUid = "3009347139",
      phone = "+916203098554",
      avatarUrl = existingAvatar,
    )
    assertTrue(result is RepoResult.Success)
    assertEquals(existingAvatar, (result as RepoResult.Success).data.avatar_url)

    val recorded = requests.toList()
    assertEquals(1, recorded.size)
    assertEquals("PATCH", recorded[0].method)
    assertTrue(recorded[0].body.contains(existingAvatar))
  }

  @Test
  fun `admin verification gate starts locked, rejects unauthorized phone, unlocks with 6203098554, and resets on lock`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val localStore = SessionStore(context)
    localStore.saveSession(
      accessToken = "tok_admin",
      refreshToken = "ref_admin",
      expiresAtEpochSec = 9999999999L,
      userId = "user_admin",
      userEmail = "admin@gmail.com",
    )
    val port = serverSocket.localPort
    val client = SupabaseClient(
      sessionStore = localStore,
      baseUrl = "http://127.0.0.1:$port/",
    )
    val authRepo = AuthRepository(client, localStore)
    val adminRepo = AdminStatsRepository(client, authRepo)
    val vm = AdminStatsViewModel(adminRepo, null)

    // Always starts locked
    assertFalse(vm.uiState.value.isAdminUnlocked)
    assertEquals(5, vm.uiState.value.attemptsLeft)

    // Wrong phone is rejected immediately without unlocking
    val denied = adminRepo.verifyAdminGate(AdminVerifyMode.PHONE, "9999999999")
    assertTrue(denied is RepoResult.Error)

    // Authorized phone verifies against Supabase profile and unlocks
    responses.add(
      200 to """[{"id":"user_admin","email":"admin@gmail.com","phone":"916203098554","in_game_name":"AdminHero","wallet_balance":0.0}]"""
    )
    val granted = adminRepo.verifyAdminGate(AdminVerifyMode.PHONE, "6203098554")
    assertTrue(granted is RepoResult.Success)

    // Locking resets isAdminUnlocked = false
    vm.lockAdmin()
    assertFalse(vm.uiState.value.isAdminUnlocked)
    vm.resetGateOnAccountSwitch()
    assertFalse(vm.uiState.value.isAdminUnlocked)
    assertEquals(5, vm.uiState.value.attemptsLeft)
  }

  @Test
  fun `normalizePhone10 and isAuthorizedAdminProfile enforce strict admin check`() {
    assertEquals("6203098554", normalizePhone10("+91 6203098554"))
    assertEquals("6203098554", normalizePhone10("916203098554"))
    assertEquals("6203098554", normalizePhone10("06203098554"))
    assertEquals("6203098554", normalizePhone10("6203098554"))

    assertFalse(isAuthorizedAdminProfile(null))
    assertFalse(
      isAuthorizedAdminProfile(
        Profile(id = "u1", phone = "919876543210", role = "player")
      )
    )
    assertTrue(
      isAuthorizedAdminProfile(
        Profile(id = "u2", phone = "916203098554", role = "player")
      )
    )
    assertTrue(
      isAuthorizedAdminProfile(
        Profile(id = "u3", phone = "6203098554")
      )
    )
    assertFalse(
      isAuthorizedAdminProfile(
        Profile(id = "u4", phone = "919876543210", role = "admin")
      )
    )
  }

  @Test
  fun `verifyAdminGate and fetchAdminDashboard reject non-admin signed-in player profile`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val localStore = SessionStore(context)
    localStore.saveSession(
      accessToken = "tok_player",
      refreshToken = "ref_player",
      expiresAtEpochSec = 9999999999L,
      userId = "user_player",
      userEmail = "player@gmail.com",
    )
    val port = serverSocket.localPort
    val client = SupabaseClient(
      sessionStore = localStore,
      baseUrl = "http://127.0.0.1:$port/",
    )
    val authRepo = AuthRepository(client, localStore)
    val adminRepo = AdminStatsRepository(client, authRepo)

    // Non-admin player profile returned from Supabase
    responses.add(
      200 to """[{"id":"user_player","email":"player@gmail.com","phone":"919876543210","in_game_name":"CasualPlayer","role":"player","wallet_balance":0.0}]"""
    )
    val gateResult = adminRepo.verifyAdminGate(AdminVerifyMode.PHONE, "6203098554")
    assertTrue(gateResult is RepoResult.Error)
    assertTrue((gateResult as RepoResult.Error).message.contains("Access denied", ignoreCase = true))

    responses.add(
      200 to """[{"id":"user_player","email":"player@gmail.com","phone":"919876543210","in_game_name":"CasualPlayer","role":"player","wallet_balance":0.0}]"""
    )
    val dashboardResult = adminRepo.fetchAdminDashboard()
    assertTrue(dashboardResult is RepoResult.Error)
    assertTrue((dashboardResult as RepoResult.Error).message.contains("Access denied", ignoreCase = true))
  }

  @Test
  fun `maskEmailAddress and lookupMaskedEmailByPhone never expose full email publicly`() = runTest {
    assertEquals("a***@gmail.com", maskEmailAddress("adityakumar28yt@gmail.com"))
    assertEquals("***@gmail.com", maskEmailAddress("a@gmail.com"))
    assertEquals("***", maskEmailAddress("not-an-email"))

    responses.add(200 to "\"adityakumar28yt@gmail.com\"")
    val res = authRepository.lookupMaskedEmailByPhone("+91 62030 98554")
    assertTrue(res is RepoResult.Success)
    val masked = (res as RepoResult.Success).data
    assertEquals("a***@gmail.com", masked)
    assertFalse(masked.contains("adityakumar"))
  }

  @Test
  fun `recoverPassword includes redirect_to and returns masked confirmation only`() = runTest {
    responses.add(200 to "\"playerhero@gmail.com\"")
    responses.add(200 to "{}")

    val res = authRepository.recoverPassword("9876543210")
    assertTrue(res is RepoResult.Success)
    val msg = (res as RepoResult.Success).data
    assertTrue(msg.contains("p***@gmail.com"))
    assertFalse(msg.contains("playerhero"))

    val recorded = requests.toList()
    assertEquals(2, recorded.size)
    assertEquals("/rest/v1/rpc/lookup_auth_email_by_phone", recorded[0].path)
    assertTrue(recorded[1].path.startsWith("/auth/v1/recover"))
    assertTrue(recorded[1].path.contains("redirect_to="))
    assertTrue(recorded[1].path.contains("reset-password"))
  }

  @Test
  fun `changePasswordWithCurrentPassword distinguishes wrong password and updates password on valid re-auth`() = runTest {
    // 1. Wrong current password -> returns WrongCurrentPassword
    responses.add(200 to "\"userhero@gmail.com\"")
    responses.add(400 to """{"error":"invalid_grant","error_description":"Invalid login credentials"}""")

    val wrongRes = authRepository.changePasswordWithCurrentPassword(
      mobile = "9876543210",
      optionalEmail = "",
      currentPassword = "wrong_password",
      newPassword = "new_password_123",
    )
    assertTrue(wrongRes is ChangePasswordResult.WrongCurrentPassword)

    // 2. Correct current password -> re-auth then PUT /auth/v1/user then signOut
    requests.clear()
    responses.add(200 to "\"userhero@gmail.com\"")
    responses.add(
      200 to """{"access_token":"tok_reauth","refresh_token":"ref_reauth","expires_in":3600,"user":{"id":"u1","email":"userhero@gmail.com"}}"""
    )
    responses.add(200 to """{"id":"u1","email":"userhero@gmail.com"}""")
    responses.add(204 to "")

    val okRes = authRepository.changePasswordWithCurrentPassword(
      mobile = "+91 98765 43210",
      optionalEmail = "",
      currentPassword = "old_correct_password",
      newPassword = "new_password_123",
    )
    assertTrue(okRes is ChangePasswordResult.Success)
    assertFalse(sessionStore.getCurrentSession().isAuthenticated)

    val recorded = requests.toList()
    assertEquals(4, recorded.size)
    assertEquals("/rest/v1/rpc/lookup_auth_email_by_phone", recorded[0].path)
    assertTrue(recorded[1].path.startsWith("/auth/v1/token"))
    assertEquals("PUT", recorded[2].method)
    assertEquals("/auth/v1/user", recorded[2].path)
    assertEquals("Bearer tok_reauth", recorded[2].headers["authorization"])
    assertTrue(recorded[2].body.contains("new_password_123"))
  }

  @Test
  fun `updatePasswordWithRecoveryToken updates user password with recovery bearer token`() = runTest {
    responses.add(200 to """{"id":"u_rec","email":"rec@gmail.com"}""")
    val res = authRepository.updatePasswordWithRecoveryToken("rec_tok_999", "strongPass123")
    assertTrue(res is RepoResult.Success)

    val recorded = requests.toList()
    assertEquals(1, recorded.size)
    assertEquals("PUT", recorded[0].method)
    assertEquals("/auth/v1/user", recorded[0].path)
    assertEquals("Bearer rec_tok_999", recorded[0].headers["authorization"])
    assertTrue(recorded[0].body.contains("strongPass123"))
  }
}
