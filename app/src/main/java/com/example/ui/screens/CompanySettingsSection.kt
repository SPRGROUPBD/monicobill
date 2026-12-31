package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FirebaseConfig
import com.example.model.CompanyConfig
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.ImageCodec

@Composable
fun CompanyFormCard(
  isBusy: Boolean,
  editingCompany: CompanyConfig?,
  onCancelEdit: () -> Unit,
  onSaveCompany: (CompanyConfig, String, Boolean) -> Unit,
) {
  val context = LocalContext.current
  val isEditing = editingCompany != null

  var cName by remember(editingCompany?.id) { mutableStateOf(editingCompany?.name.orEmpty()) }
  var cAddress by remember(editingCompany?.id) { mutableStateOf(editingCompany?.address.orEmpty()) }
  var cPhone by remember(editingCompany?.id) { mutableStateOf(editingCompany?.phone.orEmpty()) }
  var cLogo by remember(editingCompany?.id) { mutableStateOf(editingCompany?.logo.orEmpty()) }
  var paId by remember(editingCompany?.id) { mutableStateOf(editingCompany?.powerAdminId.orEmpty()) }
  var paName by remember(editingCompany?.id) { mutableStateOf(editingCompany?.powerAdminName.orEmpty()) }
  var paPass by remember(editingCompany?.id) { mutableStateOf("") }

  var apiKey by remember(editingCompany?.id) { mutableStateOf(editingCompany?.apiKey.orEmpty()) }
  var authDomain by remember(editingCompany?.id) { mutableStateOf(editingCompany?.authDomain.orEmpty()) }
  var dbUrl by remember(editingCompany?.id) { mutableStateOf(editingCompany?.databaseUrl.orEmpty()) }
  var projectId by remember(editingCompany?.id) { mutableStateOf(editingCompany?.projectId.orEmpty()) }
  var storageBucket by remember(editingCompany?.id) { mutableStateOf(editingCompany?.storageBucket.orEmpty()) }
  var senderId by remember(editingCompany?.id) { mutableStateOf(editingCompany?.messagingSenderId.orEmpty()) }
  var appId by remember(editingCompany?.id) { mutableStateOf(editingCompany?.appId.orEmpty()) }
  var measurementId by remember(editingCompany?.id) { mutableStateOf(editingCompany?.measurementId.orEmpty()) }
  var attDbUrl by remember(editingCompany?.id) { mutableStateOf(editingCompany?.attendanceDbUrl.orEmpty()) }
  var dmgDbUrl by remember(editingCompany?.id) { mutableStateOf(editingCompany?.damageDbUrl.orEmpty()) }
  var dccDbUrl by remember(editingCompany?.id) { mutableStateOf(editingCompany?.dccDbUrl.orEmpty()) }
  var honDbUrl by remember(editingCompany?.id) { mutableStateOf(editingCompany?.honorariumDbUrl.orEmpty()) }

  var importTarget by remember { mutableStateOf("Main Company DB (All Modules)") }
  var importStatus by remember { mutableStateOf<String?>(null) }
  var errMsg by remember { mutableStateOf<String?>(null) }
  var showPaste by remember { mutableStateOf(false) }
  var pasteText by remember { mutableStateOf("") }

  val logoBitmap = remember(cLogo) { ImageCodec.decodeDataUrl(cLogo) }

  val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
    if (uri != null) {
      val encoded = ImageCodec.uriToDataUrl(context, uri, maxDim = 320, quality = 80)
      if (encoded != null) {
        cLogo = encoded
        errMsg = null
      } else {
        errMsg = "Could not load selected logo image"
      }
    }
  }

  fun applyConfig(raw: String) {
    FirebaseConfig.parseFirebaseConfigText(raw).onSuccess { cfg ->
      when {
        importTarget.startsWith("Attendance") -> if (cfg.databaseUrl.isNotBlank()) attDbUrl = cfg.databaseUrl
        importTarget.startsWith("Damage") -> if (cfg.databaseUrl.isNotBlank()) dmgDbUrl = cfg.databaseUrl
        importTarget.startsWith("DCC") -> if (cfg.databaseUrl.isNotBlank()) dccDbUrl = cfg.databaseUrl
        importTarget.startsWith("Doctor") -> if (cfg.databaseUrl.isNotBlank()) honDbUrl = cfg.databaseUrl
        else -> {
          if (cfg.apiKey.isNotBlank()) apiKey = cfg.apiKey
          if (cfg.authDomain.isNotBlank()) authDomain = cfg.authDomain
          if (cfg.databaseUrl.isNotBlank()) dbUrl = cfg.databaseUrl
          if (cfg.projectId.isNotBlank()) projectId = cfg.projectId
          if (cfg.storageBucket.isNotBlank()) storageBucket = cfg.storageBucket
          if (cfg.messagingSenderId.isNotBlank()) senderId = cfg.messagingSenderId
          if (cfg.appId.isNotBlank()) appId = cfg.appId
          if (cfg.measurementId.isNotBlank()) measurementId = cfg.measurementId
        }
      }
      errMsg = null
      importStatus = if (cfg.databaseUrl.isBlank()) {
        "Imported from ${cfg.sourceType}. Please enter Database URL."
      } else {
        "Imported into $importTarget from ${cfg.sourceType}"
      }
    }.onFailure { e ->
      importStatus = null
      errMsg = e.message ?: "Failed to parse Firebase config"
    }
  }

  val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
      }.onSuccess(::applyConfig)
        .onFailure { errMsg = "File read error: ${it.message}" }
    }
  }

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
          Icon(Icons.Rounded.Business, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
          Text(
            if (isEditing) "Edit Company & Power Admin" else "Create Company & Power Admin",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
          )
        }
        if (isEditing) {
          OutlinedButton(onClick = onCancelEdit, modifier = Modifier.testTag("company_cancel_edit_btn")) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Cancel")
          }
        }
      }

      Text(
        "Create a company with its own Firebase database and Power Admin. Power Admin can only create and manage depots inside their own company.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Logo upload & preview
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(56.dp),
        ) {
          if (logoBitmap != null) {
            Image(
              bitmap = logoBitmap,
              contentDescription = "Company logo preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
        OutlinedButton(
          onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          modifier = Modifier.height(48.dp).testTag("company_logo_upload_btn"),
        ) {
          Text(if (cLogo.isBlank()) "Upload Logo" else "Change Logo")
        }
        if (cLogo.isNotBlank()) {
          IconButton(onClick = { cLogo = "" }, modifier = Modifier.testTag("company_logo_clear_btn")) {
            Icon(Icons.Rounded.Close, contentDescription = "Clear logo", tint = CrimsonErr)
          }
        }
      }

      OutlinedTextField(
        value = cName,
        onValueChange = { cName = it },
        label = { Text("Company Name *") },
        placeholder = { Text("Acme Pharma Ltd") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("company_name_input"),
      )
      OutlinedTextField(
        value = cAddress,
        onValueChange = { cAddress = it },
        label = { Text("Company Address") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("company_address_input"),
      )
      OutlinedTextField(
        value = cPhone,
        onValueChange = { cPhone = it },
        label = { Text("Company Phone No") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("company_phone_input"),
      )

      Text("Power Admin Account", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = TealAccent)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = paId,
          onValueChange = { paId = it },
          label = { Text("Power Admin ID *") },
          placeholder = { Text("PA-001") },
          singleLine = true,
          modifier = Modifier.weight(0.9f).testTag("company_pa_id_input"),
        )
        OutlinedTextField(
          value = paName,
          onValueChange = { paName = it },
          label = { Text("Power Admin Name *") },
          singleLine = true,
          modifier = Modifier.weight(1.3f).testTag("company_pa_name_input"),
        )
      }
      OutlinedTextField(
        value = paPass,
        onValueChange = { paPass = it },
        label = { Text(if (isEditing) "Power Admin Password (blank = keep)" else "Power Admin Password *") },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("company_pa_password_input"),
      )

      Text("Company Database (Firebase RTDB)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NavyPrimary)
      DropdownField(
        label = "Database Target",
        selected = importTarget,
        options = listOf(
          "Main Company DB (All Modules)",
          "Attendance Module DB",
          "Damage & Repacking DB",
          "DCC Application DB",
          "Doctor Honorarium DB",
        ),
        onSelected = { importTarget = it },
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { jsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
          modifier = Modifier.weight(1.3f).height(48.dp).testTag("company_import_json_btn"),
        ) {
          Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Import JSON", maxLines = 1)
        }
        OutlinedButton(
          onClick = { pasteText = ""; showPaste = true },
          modifier = Modifier.weight(1f).height(48.dp).testTag("company_paste_btn"),
        ) {
          Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Paste", maxLines = 1)
        }
      }
      if (!importStatus.isNullOrBlank()) {
        val warn = importStatus!!.contains("Please enter")
        StatusPill(
          text = importStatus!!,
          bg = if (warn) MaterialTheme.colorScheme.tertiaryContainer else EmeraldSoft,
          fg = if (warn) AmberWarn else EmeraldOk,
        )
      }
      OutlinedTextField(
        value = dbUrl,
        onValueChange = { dbUrl = it },
        label = { Text("databaseURL *") },
        placeholder = { Text("https://company-rtdb.firebaseio.com") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("company_db_url_input"),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(apiKey, { apiKey = it }, label = { Text("apiKey") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(projectId, { projectId = it }, label = { Text("projectId") }, singleLine = true, modifier = Modifier.weight(1f))
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(authDomain, { authDomain = it }, label = { Text("authDomain") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(storageBucket, { storageBucket = it }, label = { Text("storageBucket") }, singleLine = true, modifier = Modifier.weight(1f))
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(senderId, { senderId = it }, label = { Text("messagingSenderId") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(measurementId, { measurementId = it }, label = { Text("measurementId") }, singleLine = true, modifier = Modifier.weight(1f))
      }
      OutlinedTextField(appId, { appId = it }, label = { Text("appId") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(attDbUrl, { attDbUrl = it }, label = { Text("Attendance DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(dmgDbUrl, { dmgDbUrl = it }, label = { Text("Damage & Repacking DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(dccDbUrl, { dccDbUrl = it }, label = { Text("DCC Application DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      OutlinedTextField(honDbUrl, { honDbUrl = it }, label = { Text("Doctor Honorarium DB URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

      if (!errMsg.isNullOrBlank()) {
        Text(errMsg!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
      }

      Button(
        onClick = {
          val normDb = FirebaseConfig.normalizeDatabaseUrl(dbUrl)
          if (cName.isBlank()) {
            errMsg = "Company Name is required"
            return@Button
          }
          if (!isEditing && (paId.isBlank() || paName.isBlank() || paPass.isBlank())) {
            errMsg = "Power Admin ID, Name, and Password are required"
            return@Button
          }
          if (normDb.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(normDb)) {
            errMsg = "Database URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"
            return@Button
          }
          val modUrls = listOf(attDbUrl, dmgDbUrl, dccDbUrl, honDbUrl).map { FirebaseConfig.normalizeDatabaseUrl(it) }
          if (modUrls.any { it.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(it) }) {
            errMsg = "Optional module DB URL must be a valid Firebase RTDB URL"
            return@Button
          }
          errMsg = null
          val cfg = CompanyConfig(
            id = editingCompany?.id.orEmpty(),
            name = cName.trim(),
            address = cAddress.trim(),
            phone = cPhone.trim(),
            logo = cLogo,
            powerAdminKey = editingCompany?.powerAdminKey.orEmpty(),
            powerAdminId = paId.trim(),
            powerAdminName = paName.trim(),
            apiKey = apiKey.trim(),
            authDomain = authDomain.trim(),
            databaseUrl = normDb,
            projectId = projectId.trim(),
            storageBucket = storageBucket.trim(),
            messagingSenderId = senderId.trim(),
            appId = appId.trim(),
            measurementId = measurementId.trim(),
            attendanceDbUrl = modUrls[0],
            damageDbUrl = modUrls[1],
            dccDbUrl = modUrls[2],
            honorariumDbUrl = modUrls[3],
            isDefault = editingCompany?.isDefault ?: false,
            isActive = editingCompany?.isActive ?: true,
            createdAt = editingCompany?.createdAt ?: 0L,
          )
          onSaveCompany(cfg, paPass, isEditing)
          paPass = ""
          if (!isEditing) {
            cName = ""; cAddress = ""; cPhone = ""; cLogo = ""
            paId = ""; paName = ""
            apiKey = ""; authDomain = ""; dbUrl = ""; projectId = ""
            storageBucket = ""; senderId = ""; appId = ""; measurementId = ""
            attDbUrl = ""; dmgDbUrl = ""; dccDbUrl = ""; honDbUrl = ""
            importStatus = null
          }
        },
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("company_save_btn"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (isEditing) "Update Company" else "Create Company & Power Admin")
      }
    }
  }

  if (showPaste) {
    AlertDialog(
      onDismissRequest = { showPaste = false },
      title = { Text("Paste Company Firebase Config", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = pasteText,
          onValueChange = { pasteText = it },
          label = { Text("google-services.json or JS Config") },
          minLines = 6,
          maxLines = 10,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = { applyConfig(pasteText); showPaste = false }) { Text("Apply") }
      },
      dismissButton = {
        TextButton(onClick = { showPaste = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
fun CompanyListCard(
  company: CompanyConfig,
  isSelected: Boolean,
  depotCount: Int,
  onSelect: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val logoBmp = remember(company.logo) { ImageCodec.decodeDataUrl(company.logo) }
  var confirmDelete by remember { mutableStateOf(false) }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (isSelected) EmeraldSoft.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) EmeraldOk else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
      ) {
        if (logoBmp != null) {
          Image(bitmap = logoBmp, contentDescription = company.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().background(NavyPrimary.copy(alpha = 0.1f))) {
            Icon(Icons.Rounded.Business, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(22.dp))
          }
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(company.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
        if (company.address.isNotBlank() || company.phone.isNotBlank()) {
          Text(
            listOf(company.address, company.phone).filter { it.isNotBlank() }.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          StatusPill("$depotCount Depots", MaterialTheme.colorScheme.primaryContainer, NavyPrimary)
          if (company.powerAdminId.isNotBlank()) {
            StatusPill("PA: ${company.powerAdminId}", EmeraldSoft, EmeraldOk)
          }
          if (company.isDefault) {
            StatusPill("Default", MaterialTheme.colorScheme.secondaryContainer, NavyPrimary)
          }
        }
      }
      Column(horizontalAlignment = Alignment.End) {
        OutlinedButton(
          onClick = onSelect,
          modifier = Modifier.height(48.dp).testTag("company_select_${company.id}"),
        ) {
          Text(if (isSelected) "Selected" else "Depots")
        }
        Row {
          IconButton(onClick = onEdit, modifier = Modifier.testTag("company_edit_${company.id}")) {
            Icon(Icons.Rounded.Edit, contentDescription = "Edit company", tint = AmberWarn)
          }
          if (!company.isDefault && company.id != FirebaseConfig.DEFAULT_COMPANY_ID) {
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("company_delete_${company.id}")) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete company", tint = CrimsonErr)
            }
          }
        }
      }
    }
  }

  if (confirmDelete) {
    ConfirmDialog(
      title = "Delete Company",
      message = "Delete \"${company.name}\" and disable its Power Admin account?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDelete(); confirmDelete = false },
      onDismiss = { confirmDelete = false },
    )
  }
}

@Composable
fun ReadOnlyCompanyCard(company: CompanyConfig, subtitle: String) {
  val logoBmp = remember(company.logo) { ImageCodec.decodeDataUrl(company.logo) }
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, NavyPrimary.copy(alpha = 0.25f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(52.dp)) {
        if (logoBmp != null) {
          Image(bitmap = logoBmp, contentDescription = company.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(Icons.Rounded.Business, contentDescription = null, tint = NavyPrimary)
          }
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(company.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
        if (company.address.isNotBlank()) {
          Text(company.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (company.phone.isNotBlank()) {
          Text("Phone: ${company.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TealAccent)
      }
    }
  }
}
