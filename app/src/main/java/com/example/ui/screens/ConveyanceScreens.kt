package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ConvBill
import com.example.model.ConvIou
import com.example.model.ConvLocation
import com.example.model.ConvRow
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun ConvEntryScreen(
  state: AppUiState,
  onSaveBill: (ConvBill, String?) -> Unit,
  onDeleteBill: (ConvBill) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var editingBillNo by remember { mutableStateOf("") }
  var prevIouId by remember { mutableStateOf<String?>(null) }
  var selectedIouId by remember { mutableStateOf<String?>(null) }
  var billDate by remember { mutableStateOf(Formatters.todayIso()) }
  var name by remember { mutableStateOf(state.currentUser?.name.orEmpty()) }
  var depot by remember { mutableStateOf(state.activeDepot.name) }
  var dept by remember { mutableStateOf("Distribution") }
  var purpose by remember { mutableStateOf("") }
  val rows = remember { mutableStateListOf(ConvRow()) }
  var err by remember { mutableStateOf<String?>(null) }
  var deleteTarget by remember { mutableStateOf<ConvBill?>(null) }

  val pendingIous = remember(state.convIous, prevIouId) {
    state.convIous.filter { it.status == "Pending" || it.id == prevIouId }
  }
  val total = rows.sumOf { it.amount }

  fun resetForm() {
    editingId = ""; editingBillNo = ""; prevIouId = null; selectedIouId = null
    billDate = Formatters.todayIso(); name = state.currentUser?.name.orEmpty()
    depot = state.activeDepot.name; dept = "Distribution"; purpose = ""
    rows.clear(); rows.add(ConvRow()); err = null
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (editingId.isBlank()) "New Conveyance Bill" else "Edit $editingBillNo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            if (editingId.isNotBlank()) {
              OutlinedButton(onClick = ::resetForm) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp)); Text("Cancel")
              }
            }
          }
          if (pendingIous.isNotEmpty()) {
            val labels = listOf("No IOU") + pendingIous.map { "${it.iouNo} — ${it.name} (${Formatters.fmtMoney(it.amount)})" }
            val currentLbl = pendingIous.firstOrNull { it.id == selectedIouId }
              ?.let { "${it.iouNo} — ${it.name} (${Formatters.fmtMoney(it.amount)})" } ?: "No IOU"
            DropdownField("Link Pending IOU", currentLbl, labels, { lbl ->
              val hit = pendingIous.firstOrNull { "${it.iouNo} — ${it.name} (${Formatters.fmtMoney(it.amount)})" == lbl }
              selectedIouId = hit?.id
              if (hit != null) {
                name = hit.name; depot = hit.depot; dept = hit.dept; purpose = hit.purpose
              }
            })
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("Bill Date", billDate, { billDate = it }, Modifier.weight(1f))
            OutlinedTextField(depot, { depot = it }, label = { Text("Depot *") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.weight(1.2f))
            OutlinedTextField(dept, { dept = it }, label = { Text("Dept") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(purpose, { purpose = it }, label = { Text("Purpose") }, singleLine = true, modifier = Modifier.fillMaxWidth())

          Text("Travel Rows", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = TealAccent)
          rows.forEachIndexed { idx, r ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(r.from, { rows[idx] = r.copy(from = it) }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(r.to, { rows[idx] = r.copy(to = it) }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(
                if (r.amount == 0.0) "" else r.amount.toString(),
                { rows[idx] = r.copy(amount = it.toDoubleOrNull() ?: 0.0) },
                label = { Text("Tk") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(0.75f),
              )
              if (rows.size > 1) {
                IconButton(onClick = { rows.removeAt(idx) }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Remove row", tint = CrimsonErr)
                }
              }
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { rows.add(ConvRow()) }) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp)); Text("Add Row")
            }
            Text("Total: ${Formatters.fmtMoney(total)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
          }
          if (!err.isNullOrBlank()) Text(err!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
          Button(
            onClick = {
              val validRows = rows.filter { it.from.isNotBlank() || it.to.isNotBlank() || it.amount > 0 }
              if (name.isBlank() || depot.isBlank() || validRows.isEmpty()) {
                err = "Fill Name, Depot, and at least one travel row"
                return@Button
              }
              val iou = pendingIous.firstOrNull { it.id == selectedIouId }
              onSaveBill(
                ConvBill(
                  id = editingId, billNo = editingBillNo, billDate = billDate,
                  name = name, depot = depot, dept = dept, purpose = purpose,
                  rows = validRows, total = validRows.sumOf { it.amount },
                  iouId = selectedIouId, cnNumber = iou?.cnNumber.orEmpty(),
                  convType = iou?.convType.orEmpty(), ref = iou?.ref.orEmpty(),
                ),
                prevIouId,
              )
              resetForm()
            },
            enabled = !state.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (editingId.isBlank()) "Save Conveyance Bill" else "Update Conveyance Bill")
          }
        }
      }
    }

    item { SectionHeader("Recent Conveyance Bills (${state.convBills.size})", Icons.Rounded.DirectionsBus, NavyPrimary) }
    if (state.convBills.isEmpty()) {
      item { EmptyStateCard("No Conveyance Bills", "Add your first conveyance bill above.") }
    } else {
      items(state.convBills, key = { it.id }) { b ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${b.billNo} • ${b.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("${Formatters.fmtDateDisplay(b.billDate)} • ${b.depot} • ${b.rows.size} row(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (b.purpose.isNotBlank()) Text(b.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(Formatters.fmtMoney(b.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldOk)
              Row {
                IconButton(onClick = {
                  editingId = b.id; editingBillNo = b.billNo; prevIouId = b.iouId; selectedIouId = b.iouId
                  billDate = b.billDate; name = b.name; depot = b.depot; dept = b.dept; purpose = b.purpose
                  rows.clear(); rows.addAll(b.rows.ifEmpty { listOf(ConvRow()) })
                }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit bill", tint = AmberWarn) }
                IconButton(onClick = { deleteTarget = b }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete bill", tint = CrimsonErr) }
              }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  deleteTarget?.let { b ->
    ConfirmDialog(
      title = "Delete Conveyance Bill",
      message = "Delete ${b.billNo} (${Formatters.fmtMoney(b.total)})?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDeleteBill(b); deleteTarget = null },
      onDismiss = { deleteTarget = null },
    )
  }
}

@Composable
fun ConvSummaryScreen(state: AppUiState) {
  val totalBills = state.convBills.sumOf { it.total }
  val pendingIous = state.convIous.filter { it.status == "Pending" }
  val totalPendingIou = pendingIous.sumOf { it.amount }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Total Bills",
          value = Formatters.fmtMoney(totalBills),
          icon = Icons.Rounded.DirectionsBus,
          accent = TealAccent,
          subtitle = "${state.convBills.size} bills",
          modifier = Modifier.weight(1f),
        )
        KpiCard(
          label = "Pending IOU",
          value = Formatters.fmtMoney(totalPendingIou),
          icon = Icons.Rounded.AccountBalanceWallet,
          accent = AmberWarn,
          subtitle = "${pendingIous.size} pending",
          modifier = Modifier.weight(1f),
        )
      }
    }
    item { SectionHeader("All Conveyance Bills", Icons.Rounded.ReceiptLong, NavyPrimary) }
    if (state.convBills.isEmpty()) {
      item { EmptyStateCard("No Summary Data", "Saved conveyance bills will appear here.") }
    } else {
      items(state.convBills, key = { "cs_${it.id}" }) { b ->
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${b.billNo} — ${b.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("${Formatters.fmtDateDisplay(b.billDate)} • ${b.purpose.ifBlank { b.dept }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(Formatters.fmtMoney(b.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = IndigoInfo)
          }
        }
      }
    }
  }
}

@Composable
fun ConvIouScreen(
  state: AppUiState,
  onSaveIou: (ConvIou) -> Unit,
  onDeleteIou: (String) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var editingNo by remember { mutableStateOf("") }
  var iouDate by remember { mutableStateOf(Formatters.todayIso()) }
  var name by remember { mutableStateOf("") }
  var depot by remember { mutableStateOf(state.activeDepot.name) }
  var purpose by remember { mutableStateOf("") }
  var amount by remember { mutableStateOf("") }
  var iouType by remember { mutableStateOf("Bill Entry") }
  var err by remember { mutableStateOf<String?>(null) }

  fun resetForm() {
    editingId = ""; editingNo = ""; iouDate = Formatters.todayIso(); name = ""
    depot = state.activeDepot.name; purpose = ""; amount = ""; iouType = "Bill Entry"; err = null
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(if (editingId.isBlank()) "New Conveyance IOU" else "Edit $editingNo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("IOU Date", iouDate, { iouDate = it }, Modifier.weight(1f))
            DropdownField("Type", iouType, listOf("Bill Entry", "Bill Payment No Bill"), { iouType = it }, Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.weight(1.2f))
            OutlinedTextField(amount, { amount = it }, label = { Text("Amount *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(0.9f))
          }
          OutlinedTextField(purpose, { purpose = it }, label = { Text("Purpose") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          if (!err.isNullOrBlank()) Text(err!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)
          Button(
            onClick = {
              val amt = amount.toDoubleOrNull() ?: 0.0
              if (name.isBlank() || amt <= 0.0) { err = "Enter Name and Amount > 0"; return@Button }
              onSaveIou(ConvIou(id = editingId, iouNo = editingNo, iouDate = iouDate, name = name, depot = depot, purpose = purpose, amount = amt, iouType = iouType))
              resetForm()
            },
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) { Text(if (editingId.isBlank()) "Save IOU" else "Update IOU") }
        }
      }
    }
    item { SectionHeader("Conveyance IOU List (${state.convIous.size})", Icons.Rounded.AccountBalanceWallet, TealAccent) }
    items(state.convIous, key = { it.id }) { i ->
      Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${i.iouNo} — ${i.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("${Formatters.fmtDateDisplay(i.iouDate)} • ${Formatters.fmtMoney(i.amount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            StatusPill(i.status, if (i.status == "Pending") AmberSoft else EmeraldSoft, if (i.status == "Pending") AmberWarn else EmeraldOk)
          }
          IconButton(onClick = { onDeleteIou(i.id) }) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete IOU", tint = CrimsonErr)
          }
        }
      }
    }
  }
}

@Composable
fun ConvLocationsScreen(
  state: AppUiState,
  onSaveLocation: (String) -> Unit,
  onDeleteLocation: (String) -> Unit,
) {
  var newLoc by remember { mutableStateOf("") }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(newLoc, { newLoc = it }, label = { Text("Add Location") }, singleLine = true, modifier = Modifier.weight(1f))
          Button(
            onClick = { if (newLoc.isNotBlank()) { onSaveLocation(newLoc); newLoc = "" } },
            modifier = Modifier.height(48.dp),
          ) { Text("Add") }
        }
      }
    }
    item { SectionHeader("Saved Locations (${state.convLocations.size})", Icons.Rounded.LocationOn, NavyPrimary) }
    items(state.convLocations, key = { it.id }) { loc: ConvLocation ->
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(loc.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
          IconButton(onClick = { onDeleteLocation(loc.id) }) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete location", tint = CrimsonErr)
          }
        }
      }
    }
  }
}
