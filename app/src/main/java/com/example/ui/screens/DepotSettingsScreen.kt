package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FirebaseConfig
import com.example.model.AppUser
import com.example.model.DepotConfig
import com.example.model.UserRole
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RolePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.viewmodel.AppUiState

@Composable
fun DepotSettingsScreen(
  state: AppUiState,
  onSelectActiveDepot: (DepotConfig) -> Unit,
  onSaveDepot: (DepotConfig, Boolean, Boolean) -> Unit,
  onDeleteDepot: (DepotConfig) -> Unit,
  onTestConnection: (String) -> Unit,
  onClearTestResult: () -> Unit,
  onFilterDepotChanged: (String) -> Unit,
  onSaveDepotUser: (DepotConfig, String?, String, String, String, String, String, String, UserRole, String) -> Unit,
  onToggleUserActive: (DepotConfig, AppUser) -> Unit,
  onDeleteUser: (DepotConfig, AppUser) -> Unit,
) {
  val currentUser = state.currentUser ?: return
  val isSystemAdmin = currentUser.role == UserRole.SYSTEMADMIN || currentUser.role == UserRole.ADMIN
  val selectableRoles = remember { UserRole.entries.filter { it != UserRole.SYSTEMADMIN } }

  val context = LocalContext.current

  // Depot CRUD form state (System Admin & DIC)
  var editingDepotId by remember { mutableStateOf<String?>(null) }
  var editingIsDefault by remember { mutableStateOf(false) }
  var editingCreatedAt by remember { mutableStateOf(0L) }
  var dCode by remember { mutableStateOf("") }
  var dName by remember { mutableStateOf("") }
  var dAddress by remember { mutableStateOf("") }
  var dApiKey by remember { mutableStateOf("") }
  var dAuthDomain by remember { mutableStateOf("") }
  var dUrl by remember { mutableStateOf("") }
  var dProjectId by remember { mutableStateOf("") }
  var dStorageBucket by remember { mutableStateOf("") }
  var dMessagingSenderId by remember { mutableStateOf("") }
  var dAppId by remember { mutableStateOf("") }
  var dMeasurementId by remember { mutableStateOf("") }
  var dAttDbUrl by remember { mutableStateOf("") }
  var dDmgDbUrl by remember { mutableStateOf("") }
  var dDccDbUrl by remember { mutableStateOf("") }
  var dHonDbUrl by remember { mutableStateOf("") }
  var importTarget by remember { mutableStateOf("Main Depot DB (All Modules)") }
  var dActive by remember { mutableStateOf(true) }
  var depotErr by remember { mutableStateOf<String?>(null) }
  var importStatus by remember { mutableStateOf<String?>(null) }
  var showPasteDialog by remember { mutableStateOf(false) }
  var pasteText by remember { mutableStateOf("") }
  var deleteDepotTarget by remember { mutableStateOf<DepotConfig?>(null) }

  fun populateDepotForm(depot: DepotConfig) {
    editingDepotId = depot.id
    editingIsDefault = depot.isDefault
    editingCreatedAt = depot.createdAt
    dCode = depot.code
    dName = depot.name
    dAddress = depot.address
    dApiKey = depot.apiKey
    dAuthDomain = depot.authDomain
    dUrl = depot.databaseUrl
    dProjectId = depot.projectId
    dStorageBucket = depot.storageBucket
    dMessagingSenderId = depot.messagingSenderId
    dAppId = depot.appId
    dMeasurementId = depot.measurementId
    dAttDbUrl = depot.attendanceDbUrl
    dDmgDbUrl = depot.damageDbUrl
    dDccDbUrl = depot.dccDbUrl
    dHonDbUrl = depot.honorariumDbUrl
    dActive = depot.isActive
    depotErr = null
    importStatus = null
  }

  fun applyImportedConfig(rawText: String) {
    val res = FirebaseConfig.parseFirebaseConfigText(rawText)
    res.onSuccess { cfg ->
      when {
        importTarget.startsWith("Attendance") -> {
          if (cfg.databaseUrl.isNotBlank()) dAttDbUrl = cfg.databaseUrl
        }
        importTarget.startsWith("Damage") -> {
          if (cfg.databaseUrl.isNotBlank()) dDmgDbUrl = cfg.databaseUrl
        }
        importTarget.startsWith("DCC") -> {
          if (cfg.databaseUrl.isNotBlank()) dDccDbUrl = cfg.databaseUrl
        }
        importTarget.startsWith("Doctor Honorarium") -> {
          if (cfg.databaseUrl.isNotBlank()) dHonDbUrl = cfg.databaseUrl
        }
        else -> {
          if (cfg.apiKey.isNotBlank()) dApiKey = cfg.apiKey
          if (cfg.authDomain.isNotBlank()) dAuthDomain = cfg.authDomain
          if (cfg.databaseUrl.isNotBlank()) dUrl = cfg.databaseUrl
          if (cfg.projectId.isNotBlank()) dProjectId = cfg.projectId
          if (cfg.storageBucket.isNotBlank()) dStorageBucket = cfg.storageBucket
          if (cfg.messagingSenderId.isNotBlank()) dMessagingSenderId = cfg.messagingSenderId
          if (cfg.appId.isNotBlank()) dAppId = cfg.appId
          if (cfg.measurementId.isNotBlank()) dMeasurementId = cfg.measurementId
        }
      }
      depotErr = null
      importStatus = if (cfg.databaseUrl.isBlank()) {
        "Imported from ${cfg.sourceType}. Please also enter Database URL."
      } else {
        "Imported into $importTarget from ${cfg.sourceType}"
      }
    }.onFailure { err ->
      importStatus = null
      depotErr = err.message ?: "Failed to parse Firebase config JSON"
    }
  }

  val jsonImportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      val readRes = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          ?: throw IllegalStateException("Could not read selected file")
      }
      readRes.onSuccess { content ->
        applyImportedConfig(content)
      }.onFailure { err ->
        importStatus = null
        depotErr = "File read error: ${err.message}"
      }
    }
  }

  fun resetDepotForm() {
    editingDepotId = null
    editingIsDefault = false
    editingCreatedAt = 0L
    dCode = ""
    dName = ""
    dAddress = ""
    dApiKey = ""
    dAuthDomain = ""
    dUrl = ""
    dProjectId = ""
    dStorageBucket = ""
    dMessagingSenderId = ""
    dAppId = ""
    dMeasurementId = ""
    dAttDbUrl = ""
    dDmgDbUrl = ""
    dDccDbUrl = ""
    dHonDbUrl = ""
    importTarget = "Main Depot DB (All Modules)"
    dActive = true
    depotErr = null
    importStatus = null
    onClearTestResult()
  }

  // Depot-wise user management state
  val selectedDepot = remember(state.depots, state.selectedDepotFilterId, state.activeDepot, isSystemAdmin) {
    if (isSystemAdmin) {
      state.depots.firstOrNull { it.id == state.selectedDepotFilterId } ?: state.activeDepot
    } else {
      state.activeDepot
    }
  }
  var editingUserKey by remember { mutableStateOf<String?>(null) }
  var uId by remember { mutableStateOf("") }
  var uName by remember { mutableStateOf("") }
  var uPhone by remember { mutableStateOf("") }
  var uUsername by remember { mutableStateOf("") }
  var uEmail by remember { mutableStateOf("") }
  var uPassword by remember { mutableStateOf("") }
  var uRole by remember { mutableStateOf(UserRole.USER) }
  var uPhotoUrl by remember { mutableStateOf("") }
  var userErr by remember { mutableStateOf<String?>(null) }
  var deleteUserTarget by remember { mutableStateOf<AppUser?>(null) }

  fun resetUserForm() {
    editingUserKey = null
    uId = ""
    uName = ""
    uPhone = ""
    uUsername = ""
    uEmail = ""
    uPassword = ""
    uRole = UserRole.USER
    uPhotoUrl = ""
    userErr = null
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // ---- SECTION 1: DEPOT & DATABASE MANAGEMENT ----
    item {
      SectionHeader(
        title = if (isSystemAdmin) "Depot & Database Management" else "Assigned Depot",
        icon = Icons.Rounded.Storage,
        accent = NavyPrimary,
      )
    }

    if (isSystemAdmin) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = TealAccent, modifier = Modifier.size(20.dp))
                Text(
                  if (editingDepotId == null) "Add Depot Database" else "Edit Depot Database",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = NavyPrimary,
                )
              }
              if (editingDepotId != null) {
                OutlinedButton(
                  onClick = ::resetDepotForm,
                  modifier = Modifier.testTag("depot_cancel_edit_btn"),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Cancel")
                }
              }
            }
            Text(
              "Choose a depot to configure, then import google-services.json or paste config. Any database uploaded for a depot is automatically routed whenever that depot is active or signed in.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DropdownField(
              label = "Upload For Depot",
              selected = editingDepotId?.let { id ->
                state.depots.firstOrNull { it.id == id }?.let { "${it.name} (${it.code})" }
              } ?: "+ New Depot Database",
              options = listOf("+ New Depot Database") + state.depots.map { "${it.name} (${it.code})" },
              onSelected = { lbl ->
                if (lbl == "+ New Depot Database") {
                  resetDepotForm()
                } else {
                  state.depots.firstOrNull { "${it.name} (${it.code})" == lbl }?.let(::populateDepotForm)
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("depot_upload_for_dropdown"),
            )
            DropdownField(
              label = "Database Target",
              selected = importTarget,
              options = listOf(
                "Main Depot DB (All Modules)",
                "Attendance Module DB",
                "Damage & Repacking DB",
                "DCC Application DB",
                "Doctor Honorarium DB",
              ),
              onSelected = { importTarget = it },
              modifier = Modifier.fillMaxWidth().testTag("depot_target_dropdown"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                modifier = Modifier.weight(1.3f).height(48.dp).testTag("depot_import_json_btn"),
              ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = "Import google-services.json", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import JSON", maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  pasteText = ""
                  showPasteDialog = true
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("depot_paste_config_btn"),
              ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste Firebase config", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Paste", maxLines = 1)
              }
            }
            if (!importStatus.isNullOrBlank()) {
              val warn = importStatus!!.contains("Please also enter")
              StatusPill(
                text = importStatus!!,
                bg = if (warn) MaterialTheme.colorScheme.tertiaryContainer else EmeraldSoft,
                fg = if (warn) AmberWarn else EmeraldOk,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = dCode,
                onValueChange = { dCode = it.uppercase() },
                label = { Text("Code *") },
                placeholder = { Text("DK") },
                singleLine = true,
                modifier = Modifier.weight(0.75f).testTag("depot_code_input"),
              )
              OutlinedTextField(
                value = dName,
                onValueChange = { dName = it },
                label = { Text("Depot Name *") },
                placeholder = { Text("Dhaka") },
                singleLine = true,
                modifier = Modifier.weight(1.4f).testTag("depot_name_input"),
              )
            }
            OutlinedTextField(
              value = dAddress,
              onValueChange = { dAddress = it },
              label = { Text("Address") },
              placeholder = { Text("Depot street / area") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_address_input"),
            )
            OutlinedTextField(
              value = dApiKey,
              onValueChange = { dApiKey = it },
              label = { Text("apiKey") },
              placeholder = { Text("AIza...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_apikey_input"),
            )
            OutlinedTextField(
              value = dAuthDomain,
              onValueChange = { dAuthDomain = it },
              label = { Text("authDomain") },
              placeholder = { Text("my-depot.firebaseapp.com") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_authdomain_input"),
            )
            OutlinedTextField(
              value = dUrl,
              onValueChange = { dUrl = it },
              label = { Text("databaseURL *") },
              placeholder = { Text("https://my-depot-default-rtdb.firebaseio.com") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_url_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = dProjectId,
                onValueChange = { dProjectId = it },
                label = { Text("projectId") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("depot_project_input"),
              )
              OutlinedTextField(
                value = dMessagingSenderId,
                onValueChange = { dMessagingSenderId = it },
                label = { Text("messagingSenderId") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("depot_sender_input"),
              )
            }
            OutlinedTextField(
              value = dStorageBucket,
              onValueChange = { dStorageBucket = it },
              label = { Text("storageBucket") },
              placeholder = { Text("my-depot.firebasestorage.app") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_bucket_input"),
            )
            OutlinedTextField(
              value = dAppId,
              onValueChange = { dAppId = it },
              label = { Text("appId") },
              placeholder = { Text("1:123456:android:abcdef") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_appid_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(
                value = dMeasurementId,
                onValueChange = { dMeasurementId = it },
                label = { Text("measurementId") },
                placeholder = { Text("G-XXXXXXX") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("depot_measurement_input"),
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                  checked = if (editingIsDefault) true else dActive,
                  onCheckedChange = { if (!editingIsDefault) dActive = it },
                  enabled = !editingIsDefault,
                )
                Text("Active", style = MaterialTheme.typography.bodySmall)
              }
            }

            OutlinedTextField(
              value = dAttDbUrl,
              onValueChange = { dAttDbUrl = it },
              label = { Text("Attendance DB URL (optional)") },
              placeholder = { Text("Auto uses main databaseURL") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_att_url_input"),
            )
            OutlinedTextField(
              value = dDmgDbUrl,
              onValueChange = { dDmgDbUrl = it },
              label = { Text("Damage & Repacking DB URL (optional)") },
              placeholder = { Text("Auto uses main databaseURL") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_dmg_url_input"),
            )
            OutlinedTextField(
              value = dDccDbUrl,
              onValueChange = { dDccDbUrl = it },
              label = { Text("DCC Application DB URL (optional)") },
              placeholder = { Text("Auto uses main databaseURL") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_dcc_url_input"),
            )
            OutlinedTextField(
              value = dHonDbUrl,
              onValueChange = { dHonDbUrl = it },
              label = { Text("Doctor Honorarium DB URL (optional)") },
              placeholder = { Text("Auto uses main databaseURL") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_hon_url_input"),
            )

            if (!depotErr.isNullOrBlank()) {
              Text(depotErr!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
            }
            if (!state.depotTestResult.isNullOrBlank()) {
              val ok = state.depotTestResult.startsWith("Connected")
              StatusPill(
                text = state.depotTestResult,
                bg = if (ok) EmeraldSoft else CrimsonSoft,
                fg = if (ok) EmeraldOk else CrimsonErr,
              )
            }

            fun validateAndSubmit(activateNow: Boolean) {
              val normalized = FirebaseConfig.normalizeDatabaseUrl(dUrl)
              if (dCode.isBlank() || dName.isBlank()) {
                depotErr = "Enter Depot Code and Depot Name"
                return
              }
              if (!FirebaseConfig.isValidFirebaseRtdbUrl(normalized)) {
                depotErr = "Database URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"
                return
              }
              val modUrls = listOf(dAttDbUrl, dDmgDbUrl, dDccDbUrl, dHonDbUrl)
                .map { FirebaseConfig.normalizeDatabaseUrl(it) }
              if (modUrls.any { it.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(it) }) {
                depotErr = "Optional module DB URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"
                return
              }
              depotErr = null
              val cfg = DepotConfig(
                id = editingDepotId.orEmpty(),
                code = dCode.trim().uppercase(),
                name = dName.trim(),
                address = dAddress.trim(),
                apiKey = dApiKey.trim(),
                authDomain = dAuthDomain.trim(),
                databaseUrl = normalized,
                projectId = dProjectId.trim(),
                storageBucket = dStorageBucket.trim(),
                messagingSenderId = dMessagingSenderId.trim(),
                appId = dAppId.trim(),
                measurementId = dMeasurementId.trim(),
                attendanceDbUrl = modUrls[0],
                damageDbUrl = modUrls[1],
                dccDbUrl = modUrls[2],
                honorariumDbUrl = modUrls[3],
                isDefault = editingIsDefault,
                isActive = if (editingIsDefault) true else dActive,
                createdAt = editingCreatedAt,
              )
              onSaveDepot(cfg, editingDepotId != null, activateNow)
              resetDepotForm()
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  val normalized = FirebaseConfig.normalizeDatabaseUrl(dUrl)
                  if (!FirebaseConfig.isValidFirebaseRtdbUrl(normalized)) {
                    depotErr = "Enter a valid https://*.firebasedatabase.app or https://*.firebaseio.com URL"
                    return@OutlinedButton
                  }
                  depotErr = null
                  onTestConnection(normalized)
                },
                enabled = !state.isTestingDepot && dUrl.isNotBlank(),
                modifier = Modifier.weight(0.9f).height(48.dp).testTag("depot_test_btn"),
              ) {
                if (state.isTestingDepot) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                  Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text("Test")
              }
              Button(
                onClick = { validateAndSubmit(false) },
                enabled = !state.isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.weight(1.1f).height(48.dp).testTag("depot_save_btn"),
              ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (editingDepotId == null) "Save" else "Update", maxLines = 1)
              }
              Button(
                onClick = { validateAndSubmit(true) },
                enabled = !state.isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
                modifier = Modifier.weight(1.25f).height(48.dp).testTag("depot_save_use_btn"),
              ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save & Use", maxLines = 1)
              }
            }
          }
        }
      }

      // Depot list
      items(state.depots, key = { "depot_${it.id}" }) { depot ->
        val isActiveDb = depot.id == state.activeDepot.id
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isActiveDb) EmeraldSoft.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = if (isActiveDb) 1.5.dp else 1.dp,
            color = if (isActiveDb) EmeraldOk else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  "${depot.name} (${depot.code})",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = NavyPrimary,
                )
                if (depot.address.isNotBlank()) {
                  Text(depot.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                  depot.databaseUrl,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val modLabels = listOfNotNull(
                  if (depot.attendanceDbUrl.isNotBlank()) "Att DB" else null,
                  if (depot.damageDbUrl.isNotBlank()) "Dmg DB" else null,
                  if (depot.dccDbUrl.isNotBlank()) "DCC DB" else null,
                  if (depot.honorariumDbUrl.isNotBlank()) "Hon DB" else null,
                )
                if (modLabels.isNotEmpty()) {
                  Spacer(Modifier.height(4.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    modLabels.forEach { badge ->
                      StatusPill(badge, MaterialTheme.colorScheme.secondaryContainer, NavyPrimary)
                    }
                  }
                }
              }
              Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isActiveDb) {
                  StatusPill("Active DB", EmeraldSoft, EmeraldOk)
                } else if (depot.isDefault) {
                  StatusPill("Default", MaterialTheme.colorScheme.primaryContainer, NavyPrimary)
                }
                if (!depot.isActive) {
                  StatusPill("Disabled", CrimsonSoft, CrimsonErr)
                }
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (!isActiveDb) {
                OutlinedButton(
                  onClick = { onSelectActiveDepot(depot) },
                  modifier = Modifier.height(48.dp).testTag("depot_use_${depot.id}"),
                ) {
                  Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Use")
                }
              } else {
                StatusPill("Loaded", EmeraldSoft, EmeraldOk)
              }
              Spacer(Modifier.weight(1f))
              IconButton(
                onClick = { onTestConnection(depot.databaseUrl) },
                modifier = Modifier.testTag("depot_test_${depot.id}"),
              ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = "Test depot connection", tint = TealAccent)
              }
              IconButton(
                onClick = { populateDepotForm(depot) },
                modifier = Modifier.testTag("depot_edit_${depot.id}"),
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit depot", tint = AmberWarn)
              }
              if (!depot.isDefault && depot.id != FirebaseConfig.DEFAULT_DEPOT_ID) {
                IconButton(
                  onClick = { deleteDepotTarget = depot },
                  modifier = Modifier.testTag("depot_delete_${depot.id}"),
                ) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete depot", tint = CrimsonErr)
                }
              }
            }
          }
        }
      }
    } else {
      // Read-only assigned depot card for Admin / Super Admin
      item {
        val dep = state.activeDepot
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(20.dp))
              Text(
                "${dep.name} Depot (${dep.code})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary,
              )
            }
            if (dep.address.isNotBlank()) {
              Text(dep.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
              "Connected strictly to your assigned depot database. Only System Admin or DIC can add, edit, or switch depot databases.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusPill("Isolated Depot Data", EmeraldSoft, EmeraldOk)
          }
        }
      }
    }

    // ---- SECTION 2: DEPOT-WISE USER MANAGEMENT ----
    item {
      Spacer(Modifier.height(4.dp))
      SectionHeader(
        title = "Depot-Wise Users (${state.depotUsers.size})",
        icon = Icons.Rounded.People,
        accent = TealAccent,
      )
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (isSystemAdmin && state.depots.isNotEmpty()) {
            DropdownField(
              label = "Target Depot Database",
              selected = "${selectedDepot.name} (${selectedDepot.code})",
              options = state.depots.map { "${it.name} (${it.code})" },
              onSelected = { lbl ->
                val chosen = state.depots.firstOrNull { "${it.name} (${it.code})" == lbl }
                if (chosen != null) {
                  resetUserForm()
                  onFilterDepotChanged(chosen.id)
                }
              },
              modifier = Modifier.fillMaxWidth().testTag("depot_user_filter"),
            )
          } else {
            Text(
              "Managing users for: ${selectedDepot.name} Depot (${selectedDepot.code})",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = NavyPrimary,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              if (editingUserKey == null) "Add User to ${selectedDepot.name}" else "Edit User in ${selectedDepot.name}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = NavyPrimary,
            )
            if (editingUserKey != null) {
              OutlinedButton(onClick = ::resetUserForm) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel")
              }
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = uId,
              onValueChange = { uId = it },
              label = { Text("User ID *") },
              placeholder = { Text("DA-001") },
              singleLine = true,
              modifier = Modifier.weight(0.9f).testTag("depot_user_id_input"),
            )
            OutlinedTextField(
              value = uName,
              onValueChange = { uName = it },
              label = { Text("Full Name *") },
              singleLine = true,
              modifier = Modifier.weight(1.3f).testTag("depot_user_name_input"),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = uPhone,
              onValueChange = { uPhone = it },
              label = { Text("Phone") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = uUsername,
              onValueChange = { uUsername = it },
              label = { Text("Username *") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("depot_user_username_input"),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField(
              label = "Role",
              selected = uRole.label,
              options = selectableRoles.map { it.label },
              onSelected = { lbl -> uRole = selectableRoles.firstOrNull { it.label == lbl } ?: UserRole.USER },
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = uEmail,
              onValueChange = { uEmail = it },
              label = { Text("Email (optional)") },
              singleLine = true,
              modifier = Modifier.weight(1.2f),
            )
          }
          OutlinedTextField(
            value = uPassword,
            onValueChange = { uPassword = it },
            label = { Text(if (editingUserKey == null) "Password *" else "New Password (blank = keep)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("depot_user_password_input"),
          )
          OutlinedTextField(
            value = uPhotoUrl,
            onValueChange = { uPhotoUrl = it },
            label = { Text("Photo URL (https://...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (!userErr.isNullOrBlank()) {
            Text(userErr!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
          }
          Button(
            onClick = {
              if (uId.isBlank() || uName.isBlank() || uUsername.isBlank() || (editingUserKey == null && uPassword.isBlank())) {
                userErr = "Fill User ID, Name, Username, and Password"
                return@Button
              }
              userErr = null
              onSaveDepotUser(selectedDepot, editingUserKey, uId, uName, uPhone, uUsername, uEmail, uPassword, uRole, uPhotoUrl)
              resetUserForm()
            },
            enabled = !state.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("depot_user_save_btn"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (editingUserKey == null) "Create User in ${selectedDepot.name}" else "Update User")
          }
        }
      }
    }

    if (state.depotUsers.isEmpty()) {
      item {
        EmptyStateCard(
          title = "No Users in ${selectedDepot.name}",
          subtitle = "Add a user above to give them access to ${selectedDepot.name} Depot only.",
        )
      }
    } else {
      items(state.depotUsers, key = { "du_${selectedDepot.id}_${it.key}" }) { u ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (u.isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            UserAvatar(u.name, u.photoUrl, size = 42.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(u.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                "${u.userId} • ${u.depot.ifBlank { selectedDepot.name }} • ${u.phone.ifBlank { "No phone" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(4.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RolePill(u.role)
                StatusPill(
                  if (u.isActive) "Active" else "Disabled",
                  if (u.isActive) EmeraldSoft else CrimsonSoft,
                  if (u.isActive) EmeraldOk else CrimsonErr,
                )
              }
            }
            Row {
              IconButton(
                onClick = {
                  editingUserKey = u.key
                  uId = u.userId
                  uName = u.name
                  uPhone = u.phone
                  uUsername = u.username
                  uEmail = u.email
                  uPassword = ""
                  uRole = if (u.role == UserRole.SYSTEMADMIN) UserRole.ADMIN else u.role
                  uPhotoUrl = u.photoUrl
                  userErr = null
                },
              ) { Icon(Icons.Rounded.Edit, contentDescription = "Edit user", tint = AmberWarn) }
              IconButton(onClick = { onToggleUserActive(selectedDepot, u) }) {
                Icon(
                  if (u.isActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                  contentDescription = if (u.isActive) "Disable user" else "Enable user",
                  tint = if (u.isActive) AmberWarn else EmeraldOk,
                )
              }
              IconButton(onClick = { deleteUserTarget = u }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete user", tint = CrimsonErr)
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  deleteDepotTarget?.let { depot ->
    ConfirmDialog(
      title = "Delete Depot",
      message = "Remove \"${depot.name}\" (${depot.code}) from the depot registry? Its external Firebase database data will not be wiped, only unlinked.",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = {
        onDeleteDepot(depot)
        deleteDepotTarget = null
      },
      onDismiss = { deleteDepotTarget = null },
    )
  }

  if (showPasteDialog) {
    AlertDialog(
      onDismissRequest = { showPasteDialog = false },
      title = { Text("Paste Firebase Config", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Paste google-services.json or a Firebase config block (apiKey, authDomain, databaseURL, projectId, storageBucket, messagingSenderId, appId, measurementId).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = pasteText,
            onValueChange = { pasteText = it },
            label = { Text("JSON or JS Config") },
            minLines = 6,
            maxLines = 10,
            modifier = Modifier.fillMaxWidth().testTag("depot_paste_textarea"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            applyImportedConfig(pasteText)
            showPasteDialog = false
          },
          modifier = Modifier.testTag("depot_paste_apply_btn"),
        ) { Text("Apply") }
      },
      dismissButton = {
        TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") }
      },
    )
  }

  deleteUserTarget?.let { u ->
    ConfirmDialog(
      title = "Delete User",
      message = "Permanently delete ${u.name} (${u.userId}) from ${selectedDepot.name} Depot?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = {
        onDeleteUser(selectedDepot, u)
        deleteUserTarget = null
      },
      onDismiss = { deleteUserTarget = null },
    )
  }
}
