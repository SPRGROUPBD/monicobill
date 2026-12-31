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
import androidx.compose.material.icons.rounded.Business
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
import com.example.model.CompanyConfig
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
  onSelectCompanyFilter: (String) -> Unit,
  onSaveCompany: (CompanyConfig, String, Boolean) -> Unit,
  onDeleteCompany: (CompanyConfig) -> Unit,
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
  // Strict role separation: DIC (ADMIN) is depot-scoped only and CANNOT manage companies or switch/edit depots.
  val isSystemAdmin = currentUser.role == UserRole.SYSTEMADMIN
  val isPowerAdmin = currentUser.role == UserRole.POWERADMIN
  val canManageDepots = isSystemAdmin || isPowerAdmin
  val selectableRoles = remember {
    UserRole.entries.filter { it != UserRole.SYSTEMADMIN && it != UserRole.POWERADMIN }
  }

  val context = LocalContext.current

  val activeCompanyFilterId = if (isPowerAdmin) {
    currentUser.companyId.ifBlank { state.activeCompany.id }
  } else {
    state.selectedCompanyFilterId.ifBlank { state.activeCompany.id }
  }
  val filteredCompany = remember(state.companies, activeCompanyFilterId) {
    state.companies.firstOrNull { it.id.equals(activeCompanyFilterId, ignoreCase = true) }
      ?: state.activeCompany
  }
  val visibleDepots = remember(state.depots, activeCompanyFilterId, isSystemAdmin, isPowerAdmin, state.activeDepot) {
    when {
      isSystemAdmin || isPowerAdmin -> state.depots.filter { it.companyId.equals(activeCompanyFilterId, ignoreCase = true) }
      else -> listOf(state.activeDepot)
    }
  }

  var editingCompany by remember { mutableStateOf<CompanyConfig?>(null) }

  // Depot CRUD form state (System Admin & Power Admin only)
  var editingDepotId by remember { mutableStateOf<String?>(null) }
  var editingIsDefault by remember { mutableStateOf(false) }
  var editingCreatedAt by remember { mutableStateOf(0L) }
  var dCode by remember { mutableStateOf("") }
  var dName by remember { mutableStateOf("") }
  var dAddress by remember { mutableStateOf("") }
  var dPhone by remember { mutableStateOf("") }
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
    dPhone = depot.phone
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
    FirebaseConfig.parseFirebaseConfigText(rawText).onSuccess { cfg ->
      when {
        importTarget.startsWith("Attendance") -> if (cfg.databaseUrl.isNotBlank()) dAttDbUrl = cfg.databaseUrl
        importTarget.startsWith("Damage") -> if (cfg.databaseUrl.isNotBlank()) dDmgDbUrl = cfg.databaseUrl
        importTarget.startsWith("DCC") -> if (cfg.databaseUrl.isNotBlank()) dDccDbUrl = cfg.databaseUrl
        importTarget.startsWith("Doctor Honorarium") -> if (cfg.databaseUrl.isNotBlank()) dHonDbUrl = cfg.databaseUrl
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
        "Imported from ${cfg.sourceType}. Leave DB URL blank to inherit company DB."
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
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          ?: throw IllegalStateException("Could not read selected file")
      }.onSuccess(::applyImportedConfig)
        .onFailure { err ->
          importStatus = null
          depotErr = "File read error: ${err.message}"
        }
    }
  }

  fun resetDepotForm() {
    editingDepotId = null
    editingIsDefault = false
    editingCreatedAt = 0L
    dCode = ""; dName = ""; dAddress = ""; dPhone = ""
    dApiKey = ""; dAuthDomain = ""; dUrl = ""; dProjectId = ""
    dStorageBucket = ""; dMessagingSenderId = ""; dAppId = ""; dMeasurementId = ""
    dAttDbUrl = ""; dDmgDbUrl = ""; dDccDbUrl = ""; dHonDbUrl = ""
    importTarget = "Main Depot DB (All Modules)"
    dActive = true
    depotErr = null
    importStatus = null
    onClearTestResult()
  }

  // Depot-wise user management state
  val selectedDepot = remember(visibleDepots, state.selectedDepotFilterId, state.activeDepot, canManageDepots) {
    if (canManageDepots) {
      visibleDepots.firstOrNull { it.id == state.selectedDepotFilterId }
        ?: visibleDepots.firstOrNull()
        ?: state.activeDepot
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
    uId = ""; uName = ""; uPhone = ""; uUsername = ""; uEmail = ""; uPassword = ""
    uRole = UserRole.USER; uPhotoUrl = ""; userErr = null
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // ---- SECTION 0: COMPANY & POWER ADMIN MANAGEMENT ----
    if (isSystemAdmin) {
      item {
        SectionHeader(
          title = "Companies & Power Admins (${state.companies.size})",
          icon = Icons.Rounded.Business,
          accent = NavyPrimary,
        )
      }
      item {
        CompanyFormCard(
          isBusy = state.isBusy,
          editingCompany = editingCompany,
          onCancelEdit = { editingCompany = null },
          onSaveCompany = { cfg, paPass, isEdit ->
            onSaveCompany(cfg, paPass, isEdit)
            editingCompany = null
          },
        )
      }
      items(state.companies, key = { "comp_${it.id}" }) { comp ->
        CompanyListCard(
          company = comp,
          isSelected = comp.id.equals(activeCompanyFilterId, ignoreCase = true),
          depotCount = state.depots.count { it.companyId.equals(comp.id, ignoreCase = true) },
          onSelect = {
            resetDepotForm()
            resetUserForm()
            onSelectCompanyFilter(comp.id)
          },
          onEdit = { editingCompany = comp },
          onDelete = { onDeleteCompany(comp) },
        )
      }
    } else if (isPowerAdmin) {
      item {
        SectionHeader(
          title = "My Company",
          icon = Icons.Rounded.Business,
          accent = NavyPrimary,
        )
      }
      item {
        ReadOnlyCompanyCard(
          company = filteredCompany,
          subtitle = "Power Admin • Manage depots strictly inside your company",
        )
      }
    }

    // ---- SECTION 1: DEPOT & DATABASE MANAGEMENT ----
    item {
      SectionHeader(
        title = if (canManageDepots) {
          "Depots for ${filteredCompany.name} (${visibleDepots.size})"
        } else {
          "Assigned Depot"
        },
        icon = Icons.Rounded.Storage,
        accent = NavyPrimary,
      )
    }

    if (canManageDepots) {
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
                  if (editingDepotId == null) "Add Depot (${filteredCompany.name})" else "Edit Depot (${filteredCompany.name})",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = NavyPrimary,
                )
              }
              if (editingDepotId != null) {
                OutlinedButton(onClick = ::resetDepotForm, modifier = Modifier.testTag("depot_cancel_edit_btn")) {
                  Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Cancel")
                }
              }
            }

            if (isSystemAdmin && state.companies.size > 1) {
              DropdownField(
                label = "Company Filter",
                selected = filteredCompany.name,
                options = state.companies.map { it.name },
                onSelected = { nm ->
                  state.companies.firstOrNull { it.name == nm }?.let { c ->
                    resetDepotForm()
                    resetUserForm()
                    onSelectCompanyFilter(c.id)
                  }
                },
                modifier = Modifier.fillMaxWidth().testTag("depot_company_filter_dropdown"),
              )
            }

            Text(
              "Each depot is strictly isolated. Leave Database URL blank to automatically inherit ${filteredCompany.name}'s database URL under an isolated path.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            DropdownField(
              label = "Upload For Depot",
              selected = editingDepotId?.let { id ->
                visibleDepots.firstOrNull { it.id == id }?.let { "${it.name} (${it.code})" }
              } ?: "+ New Depot",
              options = listOf("+ New Depot") + visibleDepots.map { "${it.name} (${it.code})" },
              onSelected = { lbl ->
                if (lbl == "+ New Depot") {
                  resetDepotForm()
                } else {
                  visibleDepots.firstOrNull { "${it.name} (${it.code})" == lbl }?.let(::populateDepotForm)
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
                onClick = { jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.weight(1.3f).height(48.dp).testTag("depot_import_json_btn"),
              ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = "Import google-services.json", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import JSON", maxLines = 1)
              }
              OutlinedButton(
                onClick = { pasteText = ""; showPasteDialog = true },
                modifier = Modifier.weight(1f).height(48.dp).testTag("depot_paste_config_btn"),
              ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste Firebase config", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Paste", maxLines = 1)
              }
            }
            if (!importStatus.isNullOrBlank()) {
              val warn = importStatus!!.contains("Leave DB URL")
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
              label = { Text("Depot Address") },
              placeholder = { Text("Depot street / area (shown on bill headers)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_address_input"),
            )
            OutlinedTextField(
              value = dPhone,
              onValueChange = { dPhone = it },
              label = { Text("Depot Phone No") },
              placeholder = { Text("Optional phone for bill headers") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_phone_input"),
            )
            OutlinedTextField(
              value = dApiKey,
              onValueChange = { dApiKey = it },
              label = { Text("apiKey") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_apikey_input"),
            )
            OutlinedTextField(
              value = dAuthDomain,
              onValueChange = { dAuthDomain = it },
              label = { Text("authDomain") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_authdomain_input"),
            )
            OutlinedTextField(
              value = dUrl,
              onValueChange = { dUrl = it },
              label = { Text("databaseURL (blank = inherit company DB)") },
              placeholder = { Text(filteredCompany.databaseUrl.ifBlank { "https://my-depot-rtdb.firebaseio.com" }) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("depot_url_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(dProjectId, { dProjectId = it }, label = { Text("projectId") }, singleLine = true, modifier = Modifier.weight(1f).testTag("depot_project_input"))
              OutlinedTextField(dMessagingSenderId, { dMessagingSenderId = it }, label = { Text("messagingSenderId") }, singleLine = true, modifier = Modifier.weight(1f).testTag("depot_sender_input"))
            }
            OutlinedTextField(dStorageBucket, { dStorageBucket = it }, label = { Text("storageBucket") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("depot_bucket_input"))
            OutlinedTextField(dAppId, { dAppId = it }, label = { Text("appId") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("depot_appid_input"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(dMeasurementId, { dMeasurementId = it }, label = { Text("measurementId") }, singleLine = true, modifier = Modifier.weight(1f).testTag("depot_measurement_input"))
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                  checked = if (editingIsDefault) true else dActive,
                  onCheckedChange = { if (!editingIsDefault) dActive = it },
                  enabled = !editingIsDefault,
                )
                Text("Active", style = MaterialTheme.typography.bodySmall)
              }
            }
            OutlinedTextField(dAttDbUrl, { dAttDbUrl = it }, label = { Text("Attendance DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("depot_att_url_input"))
            OutlinedTextField(dDmgDbUrl, { dDmgDbUrl = it }, label = { Text("Damage & Repacking DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("depot_dmg_url_input"))
            OutlinedTextField(dDccDbUrl, { dDccDbUrl = it }, label = { Text("DCC Application DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("depot_dcc_url_input"))
            OutlinedTextField(dHonDbUrl, { dHonDbUrl = it }, label = { Text("Doctor Honorarium DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("depot_hon_url_input"))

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
              val rawOrInherited = dUrl.ifBlank { filteredCompany.databaseUrl }
              val normalized = FirebaseConfig.normalizeDatabaseUrl(rawOrInherited)
              if (dCode.isBlank() || dName.isBlank()) {
                depotErr = "Enter Depot Code and Depot Name"
                return
              }
              if (normalized.isBlank() || !FirebaseConfig.isValidFirebaseRtdbUrl(normalized)) {
                depotErr = "Enter a valid Database URL or configure one on the company"
                return
              }
              val modUrls = listOf(dAttDbUrl, dDmgDbUrl, dDccDbUrl, dHonDbUrl).map { FirebaseConfig.normalizeDatabaseUrl(it) }
              if (modUrls.any { it.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(it) }) {
                depotErr = "Optional module DB URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"
                return
              }
              depotErr = null
              val cfg = DepotConfig(
                id = editingDepotId.orEmpty(),
                companyId = filteredCompany.id,
                code = dCode.trim().uppercase(),
                name = dName.trim(),
                address = dAddress.trim(),
                phone = dPhone.trim(),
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
                  val normalized = FirebaseConfig.normalizeDatabaseUrl(dUrl.ifBlank { filteredCompany.databaseUrl })
                  if (!FirebaseConfig.isValidFirebaseRtdbUrl(normalized)) {
                    depotErr = "Enter a valid Firebase RTDB URL"
                    return@OutlinedButton
                  }
                  depotErr = null
                  onTestConnection(normalized)
                },
                enabled = !state.isTestingDepot && (dUrl.isNotBlank() || filteredCompany.databaseUrl.isNotBlank()),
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

      if (visibleDepots.isEmpty()) {
        item {
          EmptyStateCard(
            title = "No Depots in ${filteredCompany.name}",
            subtitle = "Add the first depot above for this company.",
          )
        }
      } else {
        items(visibleDepots, key = { "depot_${it.id}" }) { depot ->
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
                  Text("${depot.name} (${depot.code})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
                  val meta = listOf(depot.address, depot.phone).filter { it.isNotBlank() }.joinToString(" • ")
                  if (meta.isNotBlank()) {
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(depot.databaseUrl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  if (isActiveDb) StatusPill("Active DB", EmeraldSoft, EmeraldOk)
                  else if (depot.isDefault) StatusPill("Default", MaterialTheme.colorScheme.primaryContainer, NavyPrimary)
                  if (!depot.isActive) StatusPill("Disabled", CrimsonSoft, CrimsonErr)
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
                IconButton(onClick = { onTestConnection(depot.databaseUrl) }, modifier = Modifier.testTag("depot_test_${depot.id}")) {
                  Icon(Icons.Rounded.NetworkCheck, contentDescription = "Test depot connection", tint = TealAccent)
                }
                IconButton(onClick = { populateDepotForm(depot) }, modifier = Modifier.testTag("depot_edit_${depot.id}")) {
                  Icon(Icons.Rounded.Edit, contentDescription = "Edit depot", tint = AmberWarn)
                }
                if (!depot.isDefault && depot.id != FirebaseConfig.DEFAULT_DEPOT_ID) {
                  IconButton(onClick = { deleteDepotTarget = depot }, modifier = Modifier.testTag("depot_delete_${depot.id}")) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete depot", tint = CrimsonErr)
                  }
                }
              }
            }
          }
        }
      }
    } else {
      // Read-only assigned depot card for DIC (ADMIN), RSM (SUPERADMIN), and DA (USER)
      item {
        val dep = state.activeDepot
        val comp = state.activeCompany
        ReadOnlyCompanyCard(
          company = comp,
          subtitle = "Isolated Depot Mode",
        )
        Spacer(Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(20.dp))
              Text("${dep.name} Depot (${dep.code})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            }
            if (dep.address.isNotBlank()) {
              Text(dep.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (dep.phone.isNotBlank()) {
              Text("Phone: ${dep.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
              "Connected strictly to your assigned depot database. Only System Admin or your company's Power Admin can manage or switch depots.",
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
          if (canManageDepots && visibleDepots.isNotEmpty()) {
            DropdownField(
              label = "Target Depot Database",
              selected = "${selectedDepot.name} (${selectedDepot.code})",
              options = visibleDepots.map { "${it.name} (${it.code})" },
              onSelected = { lbl ->
                visibleDepots.firstOrNull { "${it.name} (${it.code})" == lbl }?.let { chosen ->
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
            OutlinedTextField(uId, { uId = it }, label = { Text("User ID *") }, placeholder = { Text("DA-001") }, singleLine = true, modifier = Modifier.weight(0.9f).testTag("depot_user_id_input"))
            OutlinedTextField(uName, { uName = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.weight(1.3f).testTag("depot_user_name_input"))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(uPhone, { uPhone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(uUsername, { uUsername = it }, label = { Text("Username *") }, singleLine = true, modifier = Modifier.weight(1f).testTag("depot_user_username_input"))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField(
              label = "Role",
              selected = uRole.label,
              options = selectableRoles.map { it.label },
              onSelected = { lbl -> uRole = selectableRoles.firstOrNull { it.label == lbl } ?: UserRole.USER },
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(uEmail, { uEmail = it }, label = { Text("Email (optional)") }, singleLine = true, modifier = Modifier.weight(1.2f))
          }
          OutlinedTextField(
            value = uPassword,
            onValueChange = { uPassword = it },
            label = { Text(if (editingUserKey == null) "Password *" else "New Password (blank = keep)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("depot_user_password_input"),
          )
          OutlinedTextField(uPhotoUrl, { uPhotoUrl = it }, label = { Text("Photo URL (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                  editingUserKey = u.key; uId = u.userId; uName = u.name; uPhone = u.phone
                  uUsername = u.username; uEmail = u.email; uPassword = ""
                  uRole = if (u.role == UserRole.SYSTEMADMIN || u.role == UserRole.POWERADMIN) UserRole.ADMIN else u.role
                  uPhotoUrl = u.photoUrl; userErr = null
                },
              ) { Icon(Icons.Rounded.Edit, contentDescription = "Edit user", tint = AmberWarn) }
              IconButton(onClick = { onToggleUserActive(selectedDepot, u) }) {
                Icon(
                  if (u.isActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                  contentDescription = if (u.isActive) "Disable user" else "Enable user",
                  tint = if (u.isActive) AmberWarn else EmeraldOk,
                )
              }
              if (u.role != UserRole.SYSTEMADMIN && u.role != UserRole.POWERADMIN) {
                IconButton(onClick = { deleteUserTarget = u }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete user", tint = CrimsonErr)
                }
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
      message = "Remove \"${depot.name}\" (${depot.code}) from ${filteredCompany.name}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDeleteDepot(depot); deleteDepotTarget = null },
      onDismiss = { deleteDepotTarget = null },
    )
  }

  if (showPasteDialog) {
    AlertDialog(
      onDismissRequest = { showPasteDialog = false },
      title = { Text("Paste Firebase Config", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = pasteText,
          onValueChange = { pasteText = it },
          label = { Text("JSON or JS Config") },
          minLines = 6,
          maxLines = 10,
          modifier = Modifier.fillMaxWidth().testTag("depot_paste_textarea"),
        )
      },
      confirmButton = {
        Button(onClick = { applyImportedConfig(pasteText); showPasteDialog = false }, modifier = Modifier.testTag("depot_paste_apply_btn")) {
          Text("Apply")
        }
      },
      dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") } },
    )
  }

  deleteUserTarget?.let { u ->
    ConfirmDialog(
      title = "Delete User",
      message = "Permanently delete ${u.name} (${u.userId}) from ${selectedDepot.name} Depot?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDeleteUser(selectedDepot, u); deleteUserTarget = null },
      onDismiss = { deleteUserTarget = null },
    )
  }
}
