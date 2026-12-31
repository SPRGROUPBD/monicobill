package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AppUser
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
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun UsersManagementScreen(
  state: AppUiState,
  onSaveUser: (String?, String, String, String, String, String, String, String, UserRole, String) -> Unit,
  onToggleActive: (AppUser) -> Unit,
  onDeleteUser: (AppUser) -> Unit,
) {
  var editingKey by remember { mutableStateOf<String?>(null) }
  var userId by remember { mutableStateOf("") }
  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var depot by remember(state.activeDepot.name) { mutableStateOf(state.activeDepot.name) }
  var username by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var role by remember { mutableStateOf(UserRole.USER) }
  var photoUrl by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<AppUser?>(null) }
  var err by remember { mutableStateOf<String?>(null) }

  fun resetForm() {
    editingKey = null; userId = ""; name = ""; phone = ""; depot = state.activeDepot.name
    username = ""; email = ""; password = ""; role = UserRole.USER; photoUrl = ""; err = null
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (editingKey == null) "New User Record" else "Edit User Record", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            if (editingKey != null) {
              OutlinedButton(onClick = ::resetForm) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel")
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(userId, { userId = it }, label = { Text("User ID *") }, placeholder = { Text("DA-001") }, singleLine = true, modifier = Modifier.weight(0.9f))
            OutlinedTextField(name, { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.weight(1.3f))
          }
          val depotNames = remember(state.activeDepot) {
            listOf(state.activeDepot.name)
          }
          val assignableRoles = remember { UserRole.entries.filter { it != UserRole.SYSTEMADMIN && it != UserRole.POWERADMIN } }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.weight(1f))
            DropdownField("Depot", depot, depotNames, { depot = it }, Modifier.weight(0.9f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(username, { username = it }, label = { Text("Username *") }, singleLine = true, modifier = Modifier.weight(1f))
            DropdownField("Role", role.label, assignableRoles.map { it.label }, { lbl -> role = assignableRoles.firstOrNull { it.label == lbl } ?: UserRole.USER }, Modifier.weight(1f))
          }
          OutlinedTextField(
            password,
            { password = it },
            label = { Text(if (editingKey == null) "Password *" else "New Password (leave blank to keep)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(photoUrl, { photoUrl = it }, label = { Text("Photo URL (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          if (!err.isNullOrBlank()) Text(err!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
          Button(
            onClick = {
              if (userId.isBlank() || name.isBlank() || username.isBlank() || (editingKey == null && password.isBlank())) {
                err = "Fill ID, Name, Username, and Password"
                return@Button
              }
              err = null
              onSaveUser(editingKey, userId, name, phone, depot, username, email, password, role, photoUrl)
              resetForm()
            },
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (editingKey == null) "Create User" else "Update User")
          }
        }
      }
    }

    item { SectionHeader("User Directory (${state.users.size})", Icons.Rounded.People, NavyPrimary) }
    if (state.users.isEmpty()) {
      item { EmptyStateCard("No Users Loaded", "Create your first user or check connection") }
    } else {
      items(state.users, key = { it.key }) { u ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (u.isActive) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            UserAvatar(u.name, u.photoUrl, size = 42.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(u.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("${u.userId} • ${u.depot} • ${u.phone.ifBlank { "No phone" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(Modifier.height(4.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RolePill(u.role)
                StatusPill(if (u.isActive) "Active" else "Deactivated", if (u.isActive) EmeraldSoft else CrimsonSoft, if (u.isActive) EmeraldOk else CrimsonErr)
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Row {
                IconButton(onClick = {
                  editingKey = u.key; userId = u.userId; name = u.name; phone = u.phone
                  depot = u.depot; username = u.username; email = u.email; password = ""
                  role = if (u.role == UserRole.SYSTEMADMIN || u.role == UserRole.POWERADMIN) UserRole.ADMIN else u.role; photoUrl = u.photoUrl
                }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit user", tint = AmberWarn) }
                IconButton(onClick = { onToggleActive(u) }) {
                  Icon(if (u.isActive) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Toggle active", tint = if (u.isActive) AmberWarn else EmeraldOk)
                }
                if (u.role != UserRole.SYSTEMADMIN && u.role != UserRole.POWERADMIN) {
                  IconButton(onClick = { deleteTarget = u }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete user", tint = CrimsonErr) }
                }
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  deleteTarget?.let { u ->
    ConfirmDialog(
      title = "Delete User",
      message = "Permanently delete ${u.name} (${u.userId})? This cannot be undone.",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDeleteUser(u) },
      onDismiss = { deleteTarget = null },
    )
  }
}

@Composable
fun SettingsBackupScreen(
  state: AppUiState,
  onExportBackup: (String, List<String>, (String, String) -> Unit) -> Unit,
  onRestoreBackup: (String, Boolean, Set<String>) -> Unit,
  onPreviewDelete: (String, List<String>) -> Unit,
  onDeleteMonth: (String, List<String>) -> Unit,
) {
  val context = LocalContext.current
  var bkMonth by remember { mutableStateOf(Formatters.currentMonthIso()) }
  var bkBills by remember { mutableStateOf(true) }
  var bkIou by remember { mutableStateOf(true) }
  var bkUsers by remember { mutableStateOf(true) }
  var bkTop by remember { mutableStateOf(true) }
  var pendingSaveJson by remember { mutableStateOf<String?>(null) }

  val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    val json = pendingSaveJson ?: return@rememberLauncherForActivityResult
    if (uri != null) {
      context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
    }
    pendingSaveJson = null
  }

  var rsReplace by remember { mutableStateOf(false) }
  var rsBills by remember { mutableStateOf(true) }
  var rsIou by remember { mutableStateOf(true) }
  var rsUsers by remember { mutableStateOf(false) }
  var rsTop by remember { mutableStateOf(true) }

  val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
      val nodes = buildSet {
        if (rsBills) add("Bills")
        if (rsIou) add("IOU_List")
        if (rsUsers) add("Users")
        if (rsTop) add("TopSheets")
      }
      if (text.isNotBlank() && nodes.isNotEmpty()) onRestoreBackup(text, rsReplace, nodes)
    }
  }

  var delMonth by remember { mutableStateOf(Formatters.currentMonthIso()) }
  var delBills by remember { mutableStateOf(true) }
  var delIou by remember { mutableStateOf(true) }
  var delTop by remember { mutableStateOf(false) }
  var delConfirm by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // BACKUP
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldOk.copy(alpha = 0.4f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Backup, contentDescription = null, tint = EmeraldOk)
            Text("Month-Wise Backup (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldOk)
          }
          OutlinedTextField(bkMonth, { bkMonth = it }, label = { Text("Month (YYYY-MM, blank = All)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckRow("Bills", bkBills) { bkBills = it }
            CheckRow("IOU", bkIou) { bkIou = it }
            CheckRow("Users", bkUsers) { bkUsers = it }
            CheckRow("TopSheet", bkTop) { bkTop = it }
          }
          Button(
            onClick = {
              val nodes = buildList {
                if (bkBills) add("Bills")
                if (bkIou) add("IOU_List")
                if (bkUsers) add("Users")
                if (bkTop) add("TopSheets")
              }
              if (nodes.isNotEmpty()) {
                onExportBackup(bkMonth.trim(), nodes) { fname, json ->
                  pendingSaveJson = json
                  saveLauncher.launch(fname)
                }
              }
            },
            enabled = !state.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) { Text("Export Backup JSON") }
        }
      }
    }

    // RESTORE
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, AmberWarn.copy(alpha = 0.5f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Restore, contentDescription = null, tint = AmberWarn)
            Text("Restore Backup (JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AmberWarn)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckRow("Bills", rsBills) { rsBills = it }
            CheckRow("IOU", rsIou) { rsIou = it }
            CheckRow("Users", rsUsers) { rsUsers = it }
            CheckRow("TopSheet", rsTop) { rsTop = it }
          }
          CheckRow("Replace existing (overwrite instead of merge)", rsReplace) { rsReplace = it }
          OutlinedButton(
            onClick = { openLauncher.launch(arrayOf("application/json", "*/*")) },
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) { Text("Choose JSON File & Restore") }
        }
      }
    }

    // DELETE MONTH
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = CrimsonSoft.copy(alpha = 0.25f),
        border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonErr.copy(alpha = 0.4f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = CrimsonErr)
            Text("Delete Month-Wise Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = CrimsonErr)
          }
          Text("Always export a backup before deleting. This permanently removes selected Firebase nodes.", style = MaterialTheme.typography.bodySmall)
          OutlinedTextField(delMonth, { delMonth = it }, label = { Text("Month (YYYY-MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CheckRow("Bills", delBills) { delBills = it }
            CheckRow("IOU", delIou) { delIou = it }
            CheckRow("TopSheets", delTop) { delTop = it }
          }
          OutlinedButton(
            onClick = {
              val nodes = buildList { if (delBills) add("Bills"); if (delIou) add("IOU_List"); if (delTop) add("TopSheets") }
              onPreviewDelete(delMonth.trim(), nodes)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Preview Records to Delete")
          }
          if (state.deletePreview.isNotEmpty()) {
            state.deletePreview.forEach { row ->
              Text(
                if (row.error != null) "${row.path}: Error ${row.error}"
                else "${row.path}: ${row.recordCount} records (${row.samples.joinToString()})",
                style = MaterialTheme.typography.bodySmall,
                color = if (row.recordCount > 0) CrimsonErr else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          OutlinedTextField(delConfirm, { delConfirm = it }, label = { Text("Type DELETE to confirm") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              val nodes = buildList { if (delBills) add("Bills"); if (delIou) add("IOU_List"); if (delTop) add("TopSheets") }
              if (nodes.isNotEmpty()) {
                onDeleteMonth(delMonth.trim(), nodes)
                delConfirm = ""
              }
            },
            enabled = delConfirm.trim() == "DELETE" && !state.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonErr),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) { Text("Delete Selected Month Data") }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Checkbox(checked = checked, onCheckedChange = onChange)
    Text(label, style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
fun EditProfileDialog(
  user: AppUser,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String) -> Unit,
) {
  var name by remember { mutableStateOf(user.name) }
  var phone by remember { mutableStateOf(user.phone) }
  var depot by remember { mutableStateOf(user.depot) }
  var username by remember { mutableStateOf(user.username) }
  var photoUrl by remember { mutableStateOf(user.photoUrl) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        DropdownField("Depot", depot, listOf("Kushtia", "Other"), { depot = it })
        OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(photoUrl, { photoUrl = it }, label = { Text("Photo URL (https://...)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
    },
    confirmButton = {
      Button(onClick = { onSave(name, phone, depot, username, photoUrl); onDismiss() }, enabled = name.isNotBlank() && username.isNotBlank()) {
        Text("Save")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun ChangePasswordDialog(
  onDismiss: () -> Unit,
  onChange: (String, String) -> Unit,
) {
  var cur by remember { mutableStateOf("") }
  var newP by remember { mutableStateOf("") }
  var confirm by remember { mutableStateOf("") }
  val mismatch = confirm.isNotEmpty() && newP != confirm

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Change Password", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(cur, { cur = it }, label = { Text("Current Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(newP, { newP = it }, label = { Text("New Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, isError = mismatch, modifier = Modifier.fillMaxWidth())
        if (mismatch) Text("Passwords do not match", color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
      }
    },
    confirmButton = {
      Button(onClick = { onChange(cur, newP); onDismiss() }, enabled = cur.isNotEmpty() && newP.isNotEmpty() && newP == confirm) {
        Text("Update")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
