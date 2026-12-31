package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Tournament
import com.example.ui.components.NeonGlowCard
import com.example.ui.components.NeonPrimaryCtaButton
import com.example.ui.components.defaultTodayAt8PmMillis
import com.example.ui.components.epochMillisToIsoUtc
import com.example.ui.components.formatMatchDateTimeLocal
import com.example.ui.components.neonInputFieldColors
import com.example.ui.components.normalizeModeLabel
import com.example.ui.components.parseIsoToEpochMillis
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.DeepNeonBlueFill
import com.example.ui.theme.ElectricCyanBright
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.NeonCard
import com.example.ui.theme.NeonCardBorder
import com.example.ui.theme.NeonInputFill
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val FORM_OBSIDIAN_BG = Color(0xFF04070C)
private val FORM_MAPS = listOf("IRON CAGE", "Bermuda")
private val FORM_STATUSES = listOf("upcoming" to "UPCOMING", "live" to "LIVE", "completed" to "COMPLETED")

/**
 * Exact 8 selectable tournament modes shown inside Create/Edit Tournament.
 */
val ADMIN_TOURNAMENT_MODE_OPTIONS: List<ArenaModeSpec> = ArenaModeCatalog.allModes

private const val DEFAULT_SCREEN_RECORDING_NOTICE =
  "• Start screen recording before entering the room.\n" +
    "• If you get kicked and if the Management Team asks for the recording for any case, you must provide it."

fun defaultRulesForMode(mode: String): String {
  return when (normalizeModeLabel(mode)) {
    "Survival" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Classic Battle Royale Survival scoring — Booyah + Top 3 payouts",
      "2. No teaming, hacking, or emulator abuse allowed",
      "3. Join only your registered Free Fire IGN & UID",
      "4. Screen recording proof is mandatory for any dispute",
    ).joinToString("\n")
    "Per Kill" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Every verified elimination earns instant Per-Kill bounty",
      "2. Booyah bonus included on top of kill rewards",
      "3. No teaming, hacking, or emulator abuse allowed",
      "4. Screen recording proof is mandatory for any dispute",
    ).joinToString("\n")
    "Lone Wolf Head 1v1" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Lone Wolf Iron Cage Fair 1v1 Headshot Only Combat",
      "2. Only Headshot kills count — body kills disallowed",
      "3. Grenade / Smoke / Flash / Character Skill abuse restricted if noted",
      "4. Winner takes 100% of match prize pool",
    ).joinToString("\n")
    "Lone Wolf Head 2v2" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Lone Wolf Iron Cage Fair 2v2 Headshot Only Combat",
      "2. Only Headshot kills count — body kills disallowed",
      "3. Grenade / Smoke / Flash / Character Skill abuse restricted if noted",
      "4. Winning duo shares 100% of match prize pool",
    ).joinToString("\n")
    "Lone Wolf 2v2" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Lone Wolf Iron Cage Fair 2v2 Combat",
      "2. Headshot Mode Matches: Only Headshot kills count where specified",
      "3. Grenade / Smoke / Flash / Character Skill abuse restricted if noted in room",
      "4. Winning duo takes 100% of match prize pool",
    ).joinToString("\n")
    "Clash Squad 1v1/2v2" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Clash Squad Fair 1v1 / 2v2 Custom Room Combat",
      "2. No rooftop glitch, grenade spam, or emulator abuse",
      "3. Join only your registered Free Fire IGN & UID",
      "4. Winning player/duo takes 100% of match prize pool",
    ).joinToString("\n")
    "Clash Squad Head 1v1/2v2" -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Clash Squad Fair 1v1 / 2v2 Headshot Only Combat",
      "2. Headshot Mode Matches: Only Headshot kills count",
      "3. Grenade / Smoke / Flash / Character Skill abuse restricted if noted in room",
      "4. Winning player/duo takes 100% of match prize pool",
    ).joinToString("\n")
    else -> listOf(
      "0. \"HORSE\" / PANEL / HACK = Permanent Ban",
      "1. Lone Wolf Iron Cage Fair 1v1 / 2v2 Combat",
      "2. Headshot Mode Matches: Only Headshot kills count where specified",
      "3. Grenade / Smoke / Flash / Character Skill abuse restricted if noted in room",
      "4. Winner takes 100% of match prize pool",
    ).joinToString("\n")
  }
}

private fun defaultMapForMode(mode: String): String {
  val label = normalizeModeLabel(mode)
  return if (label.startsWith("Lone Wolf", ignoreCase = true)) "IRON CAGE" else "Bermuda"
}

private fun defaultSlotsForMode(mode: String): String {
  return when (normalizeModeLabel(mode)) {
    "Survival", "Per Kill" -> "48"
    "Lone Wolf 2v2", "Lone Wolf Head 2v2", "Clash Squad 1v1/2v2", "Clash Squad Head 1v1/2v2" -> "4"
    else -> "2"
  }
}

data class AdminTournamentFormPayload(
  val title: String,
  val mode: String,
  val entryFee: Double,
  val prizePool: Double,
  val maxSlots: Int,
  val startsAtIsoUtc: String,
  val status: String,
  val roomId: String?,
  val roomPassword: String?,
)

@Composable
fun AdminTournamentFormDialog(
  titleText: String,
  initial: Tournament?,
  modeBannerUrls: Map<String, String>,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onUploadModeBanner: (modeKey: String, modeLabel: String, bytes: ByteArray, mimeType: String, extension: String) -> Unit = { _, _, _, _, _ -> },
  onFeedback: (String) -> Unit = {},
  onSubmit: (AdminTournamentFormPayload) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val formKey = initial?.id ?: "new_tournament"

  val initialCanonicalMode = remember(formKey, initial?.mode) {
    val raw = initial?.mode
    if (raw.isNullOrBlank()) {
      "Lone Wolf"
    } else {
      val mapped = normalizeModeLabel(raw)
      ADMIN_TOURNAMENT_MODE_OPTIONS.firstOrNull { it.key.equals(mapped, ignoreCase = true) }?.key ?: "Lone Wolf"
    }
  }

  val initialStartsAtMillis = remember(formKey, initial?.starts_at) {
    parseIsoToEpochMillis(initial?.starts_at) ?: defaultTodayAt8PmMillis()
  }

  var mode by rememberSaveable(formKey) { mutableStateOf(initialCanonicalMode) }
  var selectedMap by rememberSaveable(formKey) { mutableStateOf(defaultMapForMode(initialCanonicalMode)) }
  var title by rememberSaveable(formKey) { mutableStateOf(initial?.title.orEmpty()) }
  var selectedStartsAtMillis by rememberSaveable(formKey) { mutableLongStateOf(initialStartsAtMillis) }
  var status by rememberSaveable(formKey) {
    mutableStateOf(
      initial?.status?.trim()?.lowercase()?.takeIf { it in setOf("upcoming", "live", "completed") }
        ?: "upcoming"
    )
  }
  var entryFee by rememberSaveable(formKey) {
    mutableStateOf(
      initial?.entry_fee?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "10"
    )
  }
  var prizePool by rememberSaveable(formKey) {
    mutableStateOf(
      initial?.prize_pool?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "1000"
    )
  }
  var maxSlots by rememberSaveable(formKey) {
    mutableStateOf(initial?.max_slots?.toString() ?: defaultSlotsForMode(initialCanonicalMode))
  }
  var roomId by rememberSaveable(formKey) { mutableStateOf(initial?.room_id.orEmpty()) }
  var roomPassword by rememberSaveable(formKey) { mutableStateOf(initial?.room_password.orEmpty()) }
  var shareRoomPublicly by rememberSaveable(formKey) { mutableStateOf(false) }
  var customBannerUrl by rememberSaveable(formKey) { mutableStateOf("") }
  var pickedBannerUriString by rememberSaveable(formKey) { mutableStateOf<String?>(null) }
  var screenRecordingNotice by rememberSaveable(formKey) { mutableStateOf(DEFAULT_SCREEN_RECORDING_NOTICE) }
  var rulesText by rememberSaveable(formKey) { mutableStateOf(defaultRulesForMode(initialCanonicalMode)) }
  var rulesEditedManually by rememberSaveable(formKey) { mutableStateOf(false) }

  var pendingGalleryBanner by remember { mutableStateOf<PendingBannerUpload?>(null) }

  val galleryPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri == null) return@rememberLauncherForActivityResult
    scope.launch {
      val mimeType = context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
      val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.lowercase() ?: "jpg"
      val bytes = withContext(Dispatchers.IO) {
        runCatching {
          context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
      }
      if (bytes == null || bytes.isEmpty()) {
        onFeedback("Could not read selected image.")
        return@launch
      }
      if (bytes.size > 5 * 1024 * 1024) {
        onFeedback("Banner image must be 5 MB or smaller.")
        return@launch
      }
      val spec = ArenaModeCatalog.findByMode(mode)
      pickedBannerUriString = uri.toString()
      pendingGalleryBanner = PendingBannerUpload(
        modeKey = spec?.modeKey ?: "lone_wolf",
        modeLabel = spec?.gridLabel ?: mode.uppercase(Locale.US),
        uri = uri,
        bytes = bytes,
        mimeType = mimeType,
        extension = ext,
      )
    }
  }

  val activeModeSpec = remember(mode) { ArenaModeCatalog.findByMode(mode) }
  val bannerFallback = painterResource(activeModeSpec?.bannerResId ?: R.drawable.img_mode_lone_wolf)
  val previewBannerModel: Any = remember(pickedBannerUriString, customBannerUrl, mode, modeBannerUrls) {
    val picked = pickedBannerUriString?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    val typedUrl = customBannerUrl.trim().takeIf { it.startsWith("http://") || it.startsWith("https://") }
    picked ?: typedUrl ?: activeModeSpec?.bannerModel(modeBannerUrls) ?: R.drawable.img_mode_lone_wolf
  }
  val isCustomPreview = pickedBannerUriString != null || customBannerUrl.trim().startsWith("http")
  val prizeNote = remember(mode) {
    when (normalizeModeLabel(mode)) {
      "Survival" -> "Booyah + Top 3 Payout"
      "Per Kill" -> "Per-Kill Bounty + Booyah Bonus"
      else -> "1st Prize (Winner Takes All)"
    }
  }

  fun openDateTimePicker() {
    val cal = Calendar.getInstance().apply { timeInMillis = selectedStartsAtMillis }
    DatePickerDialog(
      context,
      { _, year, month, dayOfMonth ->
        val timeCal = Calendar.getInstance().apply {
          timeInMillis = selectedStartsAtMillis
          set(Calendar.YEAR, year)
          set(Calendar.MONTH, month)
          set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
        TimePickerDialog(
          context,
          { _, hourOfDay, minute ->
            timeCal.set(Calendar.HOUR_OF_DAY, hourOfDay)
            timeCal.set(Calendar.MINUTE, minute)
            timeCal.set(Calendar.SECOND, 0)
            timeCal.set(Calendar.MILLISECOND, 0)
            selectedStartsAtMillis = timeCal.timeInMillis
          },
          timeCal.get(Calendar.HOUR_OF_DAY),
          timeCal.get(Calendar.MINUTE),
          false,
        ).show()
      },
      cal.get(Calendar.YEAR),
      cal.get(Calendar.MONTH),
      cal.get(Calendar.DAY_OF_MONTH),
    ).show()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    Surface(
      color = FORM_OBSIDIAN_BG,
      modifier = Modifier
        .fillMaxSize()
        .testTag("admin_tournament_form_dialog"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .imePadding(),
      ) {
        // Header bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = titleText,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .size(48.dp)
              .testTag("admin_tournament_form_close"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = "Close tournament form",
              tint = TextSecondary,
            )
          }
        }
        HorizontalDivider(color = NeonCardBorder.copy(alpha = 0.22f))

        // Scrollable form body
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // 1. Banner preview, badge, URL & gallery picker card
          NeonGlowCard(cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              AsyncImage(
                model = previewBannerModel,
                contentDescription = "Tournament banner preview for $mode",
                placeholder = bannerFallback,
                error = bannerFallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(156.dp)
                  .clip(RoundedCornerShape(10.dp)),
              )

              Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeepNeonBlueFill,
                border = BorderStroke(1.dp, ElectricCyanNeon.copy(alpha = 0.55f)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = ElectricCyanBright,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = if (isCustomPreview) {
                      "Custom Banner Preview (${mode.uppercase(Locale.US)})"
                    } else {
                      "Default: ${mode.uppercase(Locale.US)} Banner (Theme-Matched)"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ElectricCyanBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              OutlinedTextField(
                value = customBannerUrl,
                onValueChange = {
                  customBannerUrl = it
                  if (it.isNotBlank()) {
                    pickedBannerUriString = null
                    pendingGalleryBanner = null
                  }
                },
                label = { Text("Custom Banner Image URL (optional https://...)") },
                leadingIcon = {
                  Icon(Icons.Filled.Image, contentDescription = null, tint = ElectricCyanBright)
                },
                singleLine = true,
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("admin_form_banner_url_input"),
              )

              Surface(
                onClick = {
                  galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                shape = RoundedCornerShape(10.dp),
                color = NeonInputFill,
                border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.5f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("admin_form_pick_gallery_button"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = ElectricCyanBright,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Pick Gallery Image",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                  )
                }
              }
            }
          }

          // 2. Free Fire Map pills
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "FREE FIRE MAP",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
              ),
              color = ElectricCyanBright,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FORM_MAPS.forEach { mapName ->
                val selected = selectedMap.equals(mapName, ignoreCase = true)
                FormSelectorPill(
                  label = mapName,
                  selected = selected,
                  onClick = { selectedMap = mapName },
                  testTag = "admin_form_map_${mapName.lowercase(Locale.US).replace(" ", "_")}",
                )
              }
            }
          }

          // 3. Tournament Mode selector (strictly 8 available modes)
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "TOURNAMENT MODE (${ADMIN_TOURNAMENT_MODE_OPTIONS.size} MODES)",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
              ),
              color = ElectricCyanBright,
              modifier = Modifier.testTag("admin_form_mode_header"),
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              ADMIN_TOURNAMENT_MODE_OPTIONS.forEach { option ->
                val selected = mode.equals(option.key, ignoreCase = true)
                FormSelectorPill(
                  label = option.gridLabel,
                  selected = selected,
                  onClick = {
                    if (!mode.equals(option.key, ignoreCase = true)) {
                      mode = option.key
                      // Never overwrite manually chosen Match Date & Time when switching modes!
                      if (initial == null && !rulesEditedManually) {
                        rulesText = defaultRulesForMode(option.key)
                      }
                      if (initial == null) {
                        selectedMap = defaultMapForMode(option.key)
                        maxSlots = defaultSlotsForMode(option.key)
                      }
                      pendingGalleryBanner = pendingGalleryBanner?.copy(
                        modeKey = option.modeKey,
                        modeLabel = option.gridLabel,
                      )
                    }
                  },
                  testTag = "admin_form_mode_${option.modeKey}",
                )
              }
            }
          }

          // Optional custom match title (defaults cleanly on publish if blank)
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Match Title (optional)") },
            placeholder = { Text("$mode • $selectedMap") },
            singleLine = true,
            colors = neonInputFieldColors(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_form_title_input"),
          )

          // 4. Match Date & Time picker (defaults to today at 8:00 PM local)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Match Date & Time (e.g., 30 Dec, 8:00 PM)",
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = NeonInputFill,
              border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.5f)),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = ::openDateTimePicker)
                .testTag("admin_form_datetime_picker"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = "Select match date and time",
                  tint = ElectricCyanNeon,
                  modifier = Modifier.size(20.dp),
                )
                Text(
                  text = formatMatchDateTimeLocal(selectedStartsAtMillis),
                  style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                  ),
                )
              }
            }
          }

          // 5. Match Status pills
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "MATCH STATUS",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
              ),
              color = ElectricCyanBright,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FORM_STATUSES.forEach { (key, label) ->
                FormSelectorPill(
                  label = label,
                  selected = status == key,
                  onClick = { status = key },
                  testTag = "admin_form_status_$key",
                )
              }
            }
          }

          // 6. Prize Pool & Fees (₹)
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "PRIZE POOL & FEES (₹)",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
              ),
              color = AmberAccent,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedTextField(
                value = entryFee,
                onValueChange = { entryFee = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Entry ₹") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = neonInputFieldColors(),
                modifier = Modifier
                  .weight(1f)
                  .testTag("admin_form_entry_fee_input"),
              )
              Column(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                  value = prizePool,
                  onValueChange = { prizePool = it.filter { ch -> ch.isDigit() || ch == '.' } },
                  label = { Text("Total Pool ₹") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  singleLine = true,
                  colors = neonInputFieldColors(),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_form_prize_pool_input"),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = prizeNote,
                  style = MaterialTheme.typography.labelSmall,
                  color = TextMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          // 7. Max Slots
          OutlinedTextField(
            value = maxSlots,
            onValueChange = { maxSlots = it.filter(Char::isDigit) },
            label = { Text("Max Slots") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = neonInputFieldColors(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_form_max_slots_input"),
          )

          // 8. Custom Room ID & Room Pass
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = roomId,
              onValueChange = { roomId = it },
              label = { Text("Custom Room ID") },
              leadingIcon = {
                Icon(Icons.Filled.Key, contentDescription = null, tint = ElectricCyanNeon)
              },
              singleLine = true,
              colors = neonInputFieldColors(),
              modifier = Modifier
                .weight(1f)
                .testTag("admin_form_room_id_input"),
            )
            OutlinedTextField(
              value = roomPassword,
              onValueChange = { roomPassword = it },
              label = { Text("Room Pass") },
              singleLine = true,
              colors = neonInputFieldColors(),
              modifier = Modifier
                .weight(1f)
                .testTag("admin_form_room_pass_input"),
            )
          }

          // 9. Share Room ID & Pass Publicly toggle
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = NeonCard,
            border = BorderStroke(1.dp, NeonCardBorder.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                  text = "Share Room ID & Pass Publicly",
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                  ),
                )
                Text(
                  text = "OFF = Only joined players & Admin see credentials",
                  style = MaterialTheme.typography.bodySmall,
                  color = TextSecondary,
                )
              }
              Switch(
                checked = shareRoomPublicly,
                onCheckedChange = { shareRoomPublicly = it },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = ElectricCyanNeon,
                  uncheckedThumbColor = TextSecondary,
                  uncheckedTrackColor = PureBlack,
                ),
                modifier = Modifier.testTag("admin_form_public_room_toggle"),
              )
            }
          }

          // 10. Rules & Screen Recording Notice + Load Mode Default
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "RULES & SCREEN RECORDING NOTICE",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.8.sp,
                ),
                color = AmberAccent,
                modifier = Modifier.weight(1f),
              )
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    screenRecordingNotice = DEFAULT_SCREEN_RECORDING_NOTICE
                    rulesText = defaultRulesForMode(mode)
                    rulesEditedManually = false
                    onFeedback("Loaded default rules for $mode.")
                  }
                  .padding(horizontal = 8.dp, vertical = 6.dp)
                  .testTag("admin_form_load_mode_default"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Load Mode Default",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = ElectricCyanNeon,
                  ),
                )
              }
            }

            OutlinedTextField(
              value = screenRecordingNotice,
              onValueChange = { screenRecordingNotice = it },
              label = { Text("Important Rule - Screen Recording Banner") },
              singleLine = false,
              colors = neonInputFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp)
                .testTag("admin_form_screen_recording_notice"),
            )

            OutlinedTextField(
              value = rulesText,
              onValueChange = {
                rulesText = it
                rulesEditedManually = true
              },
              label = { Text("Detailed Rules & Regulations (1 per line)") },
              singleLine = false,
              colors = neonInputFieldColors(),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 136.dp)
                .testTag("admin_form_detailed_rules"),
            )
          }

          Spacer(modifier = Modifier.height(6.dp))
        }

        // Sticky PUBLISH TOURNAMENT footer
        HorizontalDivider(color = NeonCardBorder.copy(alpha = 0.25f))
        Surface(color = FORM_OBSIDIAN_BG, modifier = Modifier.fillMaxWidth()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            NeonPrimaryCtaButton(
              onClick = {
                val resolvedTitle = title.trim().ifBlank { "$mode • $selectedMap" }
                pendingGalleryBanner?.let { pending ->
                  onUploadModeBanner(
                    pending.modeKey,
                    pending.modeLabel,
                    pending.bytes,
                    pending.mimeType,
                    pending.extension,
                  )
                }
                onSubmit(
                  AdminTournamentFormPayload(
                    title = resolvedTitle,
                    mode = mode,
                    entryFee = entryFee.toDoubleOrNull() ?: 0.0,
                    prizePool = prizePool.toDoubleOrNull() ?: 0.0,
                    maxSlots = maxSlots.toIntOrNull()?.coerceAtLeast(2) ?: 2,
                    startsAtIsoUtc = epochMillisToIsoUtc(selectedStartsAtMillis),
                    status = status,
                    roomId = roomId.trim().ifBlank { null },
                    roomPassword = roomPassword.trim().ifBlank { null },
                  )
                )
              },
              enabled = !isMutating,
              cornerRadius = 12.dp,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("admin_form_publish_button"),
            ) {
              Text(
                text = if (initial == null) "PUBLISH TOURNAMENT" else "SAVE TOURNAMENT",
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.6.sp,
                ),
                color = Color.White,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FormSelectorPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (selected) ElectricCyanNeon else NeonCard,
    border = BorderStroke(
      width = 1.dp,
      color = if (selected) ElectricCyanNeon else NeonCardBorder.copy(alpha = 0.45f),
    ),
    modifier = Modifier
      .heightIn(min = 48.dp)
      .testTag(testTag),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.ExtraBold,
        ),
        color = if (selected) PureBlack else TextPrimary,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}
