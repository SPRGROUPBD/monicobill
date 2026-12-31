package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSuite
import com.example.model.AppTab
import com.example.model.TransportBill
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.MonthFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CyanIou
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.util.ModuleMath
import com.example.viewmodel.AppUiState

private data class AccuModuleTile(
  val suite: AppSuite,
  val label: String,
  val sub: String,
  val icon: ImageVector,
  val bg: Color,
  val fg: Color,
)

@Composable
fun AccuDeskDashboardScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onSelectSuite: (AppSuite) -> Unit,
  onNavigateTab: (AppSuite, AppTab) -> Unit,
) {
  val ym = state.globalMonth
  val today = Formatters.todayIso()

  val bankTotal = remember(state.bankDeposits, ym) {
    state.bankDeposits.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.amount }
  }
  val delivExp = remember(state.bills, ym) {
    state.bills.filter { it.status != "draft" && Formatters.isDateInMonth(it.effectiveDate, ym) }.sumOf { it.totalAmount }
  }
  val officeExp = remember(state.lunchBills, state.cleaningBills, state.dinnerBills, state.hsabBills, ym) {
    state.lunchBills.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.amount } +
      state.cleaningBills.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.amount } +
      state.dinnerBills.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.total } +
      state.hsabBills.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.total }
  }
  val convExp = remember(state.convBills, ym) {
    state.convBills.filter { Formatters.isDateInMonth(it.billDate, ym) }.sumOf { it.total }
  }
  val depotExp = remember(state.depotBills, ym) {
    state.depotBills.filter { (ym.isBlank() || it.month == ym) && it.type != "Credit" }.sumOf { it.amount }
  }
  val transportExp = remember(state.transportBills, ym) {
    state.transportBills.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.total }
  }
  val honorariumExp = remember(state.honPayOrders, ym) {
    state.honPayOrders.filter { !it.isCancelled && (ym.isBlank() || it.month == ym) }.sumOf { it.amount }
  }
  val damageExp = remember(state.dmgHistory, ym) {
    state.dmgHistory.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { ch -> ch.entries.sumOf { it.qty * it.mrp } }
  }
  val totalExpense = delivExp + officeExp + convExp + depotExp + transportExp + honorariumExp + damageExp

  val attHolidayMap = remember(state.attHolidays) { state.attHolidays.associate { it.date to it.name } }
  val activeAttStaff = remember(state.attStaff) { state.attStaff.filter { it.active } }
  val todayDay = remember(today) { today.takeLast(2).toIntOrNull() ?: 1 }
  val presentToday = remember(activeAttStaff, today, todayDay, state.attConfig, attHolidayMap, state.attByDate) {
    activeAttStaff.count {
      val st = ModuleMath.resolveAttCell(it, today, todayDay, today, state.attConfig, attHolidayMap, state.attByDate).status
      st == "P" || st == "T"
    }
  }
  val pendingAtt = remember(state.attByDate) { state.attByDate.values.sumOf { m -> m.values.count { !it.approved } } }

  val pendingDeliv = remember(state.bills) { state.bills.count { it.status == "red" || it.status == "orange" } }
  val pendingDepot = remember(state.depotBills) { state.depotBills.count { !it.checked } }
  val pendingDcc = remember(state.dccForms) { state.dccForms.count { it.status.startsWith("Pending") } }
  val pendingTrans = remember(state.transportBills) { state.transportBills.count { it.status == "Pending" } }
  val pendingHon = remember(state.honPayOrders) { state.honPayOrders.count { !it.isCancelled && it.payOrderNo.isBlank() } }
  val totalPending = pendingDeliv + pendingDepot + pendingAtt + pendingDcc + pendingTrans + pendingHon

  val tiles = remember(
    presentToday, bankTotal, state.convBills.size, state.bills.size, state.dccForms.size,
    state.depotBills.size, state.honPayOrders.size, state.dmgHistory.size, officeExp,
    state.transportBills.size, state.depots.size,
  ) {
    listOf(
      AccuModuleTile(AppSuite.ATTENDANCE, "Attendance", "$presentToday Present", Icons.Rounded.EventAvailable, Color(0xFFDBEAFE), Color(0xFF1D4ED8)),
      AccuModuleTile(AppSuite.BANK, "Bank Deposit", "৳${Formatters.fmtWhole(bankTotal)}", Icons.Rounded.AccountBalance, EmeraldSoft, EmeraldOk),
      AccuModuleTile(AppSuite.CONVEYANCE, "Conveyance Bill", "${state.convBills.size} Bills", Icons.Rounded.DirectionsBus, Color(0xFFEDE9FE), Color(0xFF6D28D9)),
      AccuModuleTile(AppSuite.DELIVERY, "Delivery Bill", "${state.bills.size} Bills", Icons.Rounded.LocalShipping, Color(0xFFDCFCE7), Color(0xFF15803D)),
      AccuModuleTile(AppSuite.DCC, "DCC Application", "${state.dccForms.size} Forms", Icons.AutoMirrored.Rounded.Assignment, Color(0xFFFFEDD5), Color(0xFFC2410C)),
      AccuModuleTile(AppSuite.DEPOT, "Depot Bill", "${state.depotBills.size} Items", Icons.Rounded.Store, Color(0xFFCCFBF1), Color(0xFF0F766E)),
      AccuModuleTile(AppSuite.HONORARIUM, "Doctor Honorarium", "${state.honPayOrders.size} POs", Icons.Rounded.MedicalServices, Color(0xFFFCE7F3), Color(0xFFBE185D)),
      AccuModuleTile(AppSuite.DAMAGE, "Damage & Repacking", "${state.dmgHistory.size} Challans", Icons.Rounded.Inventory2, Color(0xFFF3E8FF), Color(0xFF7E22CE)),
      AccuModuleTile(AppSuite.OFFICE, "Lunch Bills", "৳${Formatters.fmtWhole(officeExp)}", Icons.Rounded.Restaurant, Color(0xFFECFCCB), Color(0xFF4D7C0F)),
      AccuModuleTile(AppSuite.TRANSPORT, "Transport Bill", "${state.transportBills.size} Bills", Icons.Rounded.DirectionsBus, Color(0xFFE0F2FE), Color(0xFF0369A1)),
      AccuModuleTile(AppSuite.SETTING, "Setting", "${state.depots.size} Depots", Icons.Rounded.Settings, Color(0xFFF1F5F9), Color(0xFF334155)),
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("accudesk_dashboard_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      MonthFilterBar(monthYm = state.globalMonth, onMonthChange = onMonthChange)
    }

    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = NavyDeep,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            "AccuDesk — ${state.activeDepot.name} Depot",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
          Text(
            "Smart Business. Simple Accounting. • 11 Live Modules",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.78f),
          )
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Bank Deposits",
          value = "৳${Formatters.fmtWhole(bankTotal)}",
          icon = Icons.Rounded.AccountBalance,
          accent = EmeraldOk,
          modifier = Modifier.weight(1f).clickable { onSelectSuite(AppSuite.BANK) },
        )
        KpiCard(
          label = "Total Expense",
          value = "৳${Formatters.fmtWhole(totalExpense)}",
          icon = Icons.Rounded.LocalShipping,
          accent = CrimsonErr,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard(
          label = "Present Today",
          value = "$presentToday / ${activeAttStaff.size}",
          icon = Icons.Rounded.People,
          accent = IndigoInfo,
          modifier = Modifier.weight(1f).clickable { onSelectSuite(AppSuite.ATTENDANCE) },
        )
        KpiCard(
          label = "Pending Approvals",
          value = "$totalPending",
          icon = Icons.Rounded.PendingActions,
          accent = AmberWarn,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      SectionHeader("All Operations (11 Modules)", Icons.Rounded.Store, NavyPrimary)
    }

    items(tiles.chunked(2)) { pair ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        pair.forEach { tile ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 96.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable { onSelectSuite(tile.suite) }
              .testTag("tile_${tile.suite.name.lowercase()}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
              horizontalAlignment = Alignment.Start,
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(11.dp))
                  .background(tile.bg),
                contentAlignment = Alignment.Center,
              ) {
                Icon(tile.icon, contentDescription = tile.label, tint = tile.fg, modifier = Modifier.size(22.dp))
              }
              Text(
                tile.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                tile.sub,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
          }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
      }
    }

    if (totalPending > 0) {
      item {
        SectionHeader("Pending Approvals ($totalPending)", Icons.Rounded.PendingActions, AmberWarn)
      }
      if (pendingDeliv > 0) {
        item {
          PendingQueueRow("Delivery Bills", "$pendingDeliv bill(s) awaiting approval") {
            onNavigateTab(AppSuite.DELIVERY, AppTab.DELIVERY_HISTORY)
          }
        }
      }
      if (pendingDepot > 0) {
        item {
          PendingQueueRow("Depot Bills", "$pendingDepot bill(s) unchecked") {
            onNavigateTab(AppSuite.DEPOT, AppTab.DEPOT_BILLS)
          }
        }
      }
      if (pendingAtt > 0) {
        item {
          PendingQueueRow("Attendance", "$pendingAtt record(s) awaiting approval") {
            onSelectSuite(AppSuite.ATTENDANCE)
          }
        }
      }
      if (pendingDcc > 0) {
        item {
          PendingQueueRow("DCC Applications", "$pendingDcc pending review") {
            onSelectSuite(AppSuite.DCC)
          }
        }
      }
      if (pendingTrans > 0) {
        item {
          PendingQueueRow("Transport Bills", "$pendingTrans pending") {
            onSelectSuite(AppSuite.TRANSPORT)
          }
        }
      }
      if (pendingHon > 0) {
        item {
          PendingQueueRow("Doctor Honorarium", "$pendingHon PO(s) missing number") {
            onSelectSuite(AppSuite.HONORARIUM)
          }
        }
      }
    }

    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
private fun PendingQueueRow(badge: String, message: String, onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = AmberSoft.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.35f)),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
        StatusPill(badge, AmberSoft, AmberWarn)
        Text(message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Text("Open", style = MaterialTheme.typography.labelLarge, color = TealAccent, fontWeight = FontWeight.Bold)
    }
  }
}

// ---- TRANSPORT BILL SCREEN ----

@Composable
fun TransportBillsScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onSave: (TransportBill) -> Unit,
  onDelete: (String) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var dateIso by remember { mutableStateOf(Formatters.todayIso()) }
  var billNo by remember { mutableStateOf("TR-001") }
  var vehicle by remember { mutableStateOf("") }
  var challanNo by remember { mutableStateOf("") }
  var from by remember { mutableStateOf(state.activeDepot.name) }
  var to by remember { mutableStateOf("") }
  var amountStr by remember { mutableStateOf("") }
  var labourStr by remember { mutableStateOf("") }
  var status by remember { mutableStateOf("Pending") }
  var remarks by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<TransportBill?>(null) }

  val filtered = remember(state.transportBills, state.globalMonth) {
    state.transportBills.filter { Formatters.isDateInMonth(it.date, state.globalMonth) }
  }
  val totalSum = remember(filtered) { filtered.sumOf { it.total } }

  if (pendingDelete != null) {
    ConfirmDialog(
      title = "Delete Transport Bill",
      message = "Delete bill ${pendingDelete?.billNo}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { pendingDelete?.let { onDelete(it.id) } },
      onDismiss = { pendingDelete = null },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("transport_bills_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item { MonthFilterBar(state.globalMonth, onMonthChange) }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard("Bills Count", "${filtered.size}", Icons.Rounded.DirectionsBus, CyanIou, Modifier.weight(1f))
        KpiCard("Total Freight", "৳${Formatters.fmtWhole(totalSum)}", Icons.Rounded.LocalShipping, TealAccent, Modifier.weight(1f))
      }
    }
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(if (editingId.isBlank()) "New Transport Bill" else "Edit Transport Bill", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          DatePickerField("Date", dateIso, onDateSelected = { dateIso = it }, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = billNo, onValueChange = { billNo = it }, label = { Text("Bill No") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = challanNo, onValueChange = { challanNo = it }, label = { Text("Challan") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(value = vehicle, onValueChange = { vehicle = it }, label = { Text("Carrier / Vehicle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = from, onValueChange = { from = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = to, onValueChange = { to = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Freight (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = labourStr, onValueChange = { labourStr = it }, label = { Text("Labour (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          }
          DropdownField("Status", status, listOf("Pending", "Approved", "Paid"), onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              val amt = amountStr.toDoubleOrNull() ?: 0.0
              val lab = labourStr.toDoubleOrNull() ?: 0.0
              if (billNo.isNotBlank() && vehicle.isNotBlank()) {
                onSave(TransportBill(id = editingId, date = dateIso, billNo = billNo, vehicle = vehicle, challanNo = challanNo, from = from, to = to, amount = amt, labour = lab, total = amt + lab, status = status, remarks = remarks))
                editingId = ""; vehicle = ""; challanNo = ""; to = ""; amountStr = ""; labourStr = ""; remarks = ""
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("transport_save_btn"),
          ) { Text(if (editingId.isBlank()) "Save Transport Bill" else "Update Transport Bill") }
        }
      }
    }
    item { SectionHeader("Transport Register (${filtered.size})", Icons.Rounded.History, NavyPrimary) }
    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Transport Bills", "Add transport bills using the form above.") }
    } else {
      items(filtered, key = { it.id }) { b ->
        val (bg, fg) = when (b.status) {
          "Paid" -> EmeraldSoft to EmeraldOk
          "Approved" -> IndigoSoft to IndigoInfo
          else -> AmberSoft to AmberWarn
        }
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${b.billNo} • ${b.vehicle}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusPill(b.status, bg, fg)
              }
              Text("${Formatters.fmtDateDisplay(b.date)} • ${b.from} → ${b.to}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("৳${Formatters.fmtMoney(b.total)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = NavyPrimary)
            }
            IconButton(onClick = {
              editingId = b.id; dateIso = b.date; billNo = b.billNo; vehicle = b.vehicle; challanNo = b.challanNo; from = b.from; to = b.to; amountStr = b.amount.toString(); labourStr = b.labour.toString(); status = b.status; remarks = b.remarks
            }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
            IconButton(onClick = { pendingDelete = b }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
          }
        }
      }
    }
  }
}

