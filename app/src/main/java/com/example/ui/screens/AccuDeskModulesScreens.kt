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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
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
import com.example.model.AttendanceRecord
import com.example.model.DamageRepacking
import com.example.model.DccApplication
import com.example.model.DoctorHonorarium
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
import com.example.ui.theme.CrimsonSoft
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
  val honorariumExp = remember(state.doctorHonorariums, ym) {
    state.doctorHonorariums.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.amount }
  }
  val damageExp = remember(state.damageRepackings, ym) {
    state.damageRepackings.filter { Formatters.isDateInMonth(it.date, ym) }.sumOf { it.repackCost }
  }
  val totalExpense = delivExp + officeExp + convExp + depotExp + transportExp + honorariumExp + damageExp

  val todayAtt = remember(state.attendanceRecords, today) { state.attendanceRecords.filter { it.date == today } }
  val presentToday = remember(todayAtt) { todayAtt.count { it.status == "Present" || it.status == "Late" } }
  val activeStaffCount = remember(state.users) { state.users.count { it.isActive } }

  val pendingDeliv = remember(state.bills) { state.bills.count { it.status == "red" || it.status == "orange" } }
  val pendingDepot = remember(state.depotBills) { state.depotBills.count { !it.checked } }
  val pendingDcc = remember(state.dccApplications) { state.dccApplications.count { it.status == "Pending" } }
  val pendingTrans = remember(state.transportBills) { state.transportBills.count { it.status == "Pending" } }
  val pendingHon = remember(state.doctorHonorariums) { state.doctorHonorariums.count { it.status == "Pending" } }
  val totalPending = pendingDeliv + pendingDepot + pendingDcc + pendingTrans + pendingHon

  val tiles = remember(
    presentToday, bankTotal, state.convBills.size, state.bills.size, state.dccApplications.size,
    state.depotBills.size, state.doctorHonorariums.size, state.damageRepackings.size, officeExp,
    state.transportBills.size, state.depots.size,
  ) {
    listOf(
      AccuModuleTile(AppSuite.ATTENDANCE, "Attendance", "$presentToday Present", Icons.Rounded.EventAvailable, Color(0xFFDBEAFE), Color(0xFF1D4ED8)),
      AccuModuleTile(AppSuite.BANK, "Bank Deposit", "৳${Formatters.fmtWhole(bankTotal)}", Icons.Rounded.AccountBalance, EmeraldSoft, EmeraldOk),
      AccuModuleTile(AppSuite.CONVEYANCE, "Conveyance Bill", "${state.convBills.size} Bills", Icons.Rounded.DirectionsBus, Color(0xFFEDE9FE), Color(0xFF6D28D9)),
      AccuModuleTile(AppSuite.DELIVERY, "Delivery Bill", "${state.bills.size} Bills", Icons.Rounded.LocalShipping, Color(0xFFDCFCE7), Color(0xFF15803D)),
      AccuModuleTile(AppSuite.DCC, "DCC Application", "${state.dccApplications.size} Apps", Icons.AutoMirrored.Rounded.Assignment, Color(0xFFFFEDD5), Color(0xFFC2410C)),
      AccuModuleTile(AppSuite.DEPOT, "Depot Bill", "${state.depotBills.size} Items", Icons.Rounded.Store, Color(0xFFCCFBF1), Color(0xFF0F766E)),
      AccuModuleTile(AppSuite.HONORARIUM, "Doctor Honorarium", "${state.doctorHonorariums.size} Vouchers", Icons.Rounded.MedicalServices, Color(0xFFFCE7F3), Color(0xFFBE185D)),
      AccuModuleTile(AppSuite.DAMAGE, "Damage & Repacking", "${state.damageRepackings.size} Logs", Icons.Rounded.Inventory2, Color(0xFFF3E8FF), Color(0xFF7E22CE)),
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
          value = "$presentToday / ${if (todayAtt.isNotEmpty()) todayAtt.size else activeStaffCount}",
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
          PendingQueueRow("Doctor Honorarium", "$pendingHon pending payment") {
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

// ---- 1. ATTENDANCE SCREEN ----

@Composable
fun AttendanceScreen(
  state: AppUiState,
  onSave: (AttendanceRecord) -> Unit,
  onMarkAllPresent: (String) -> Unit,
  onDelete: (String) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var dateIso by remember { mutableStateOf(Formatters.todayIso()) }
  var filterAll by remember { mutableStateOf(false) }
  var staffName by remember { mutableStateOf("") }
  var status by remember { mutableStateOf("Present") }
  var checkIn by remember { mutableStateOf("09:00") }
  var checkOut by remember { mutableStateOf("17:30") }
  var remarks by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<AttendanceRecord?>(null) }

  val filtered = remember(state.attendanceRecords, dateIso, filterAll) {
    if (filterAll) state.attendanceRecords else state.attendanceRecords.filter { it.date == dateIso }
  }
  val presentCount = remember(filtered) { filtered.count { it.status == "Present" || it.status == "Late" } }
  val absentCount = remember(filtered) { filtered.count { it.status == "Absent" } }

  if (pendingDelete != null) {
    ConfirmDialog(
      title = "Delete Attendance",
      message = "Remove attendance record for ${pendingDelete?.staffName}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { pendingDelete?.let { onDelete(it.id) } },
      onDismiss = { pendingDelete = null },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("attendance_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard("Present / Late", "$presentCount", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
        KpiCard("Absent", "$absentCount", Icons.Rounded.People, CrimsonErr, Modifier.weight(1f))
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(if (editingId.isBlank()) "Mark Staff Attendance" else "Edit Attendance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          DatePickerField("Date", dateIso, onDateSelected = { dateIso = it }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Employee Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("att_name_input"))
          DropdownField("Status", status, listOf("Present", "Late", "Absent", "Leave"), onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = checkIn, onValueChange = { checkIn = it }, label = { Text("Check-In") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = checkOut, onValueChange = { checkOut = it }, label = { Text("Check-Out") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                if (staffName.isNotBlank()) {
                  onSave(AttendanceRecord(id = editingId, date = dateIso, staffName = staffName, status = status, checkIn = checkIn, checkOut = checkOut, remarks = remarks))
                  editingId = ""; staffName = ""; remarks = ""
                }
              },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_save_btn"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null)
              Spacer(Modifier.size(6.dp))
              Text(if (editingId.isBlank()) "Save Attendance" else "Update")
            }
            if (editingId.isNotBlank()) {
              OutlinedButton(
                onClick = { editingId = ""; staffName = ""; remarks = "" },
                modifier = Modifier.heightIn(min = 48.dp),
              ) { Text("Cancel") }
            }
          }
          OutlinedButton(
            onClick = { onMarkAllPresent(dateIso) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_mark_all_btn"),
          ) {
            Text("Mark All Active Depot Staff Present")
          }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        SectionHeader("Register (${filtered.size})", Icons.Rounded.History, NavyPrimary)
        OutlinedButton(
          onClick = { filterAll = !filterAll },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(if (filterAll) "Today Only" else "Show All")
        }
      }
    }

    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Attendance Records", "Mark staff attendance above.") }
    } else {
      items(filtered, key = { it.id }) { rec ->
        val (bg, fg) = when (rec.status) {
          "Present" -> EmeraldSoft to EmeraldOk
          "Late" -> AmberSoft to AmberWarn
          "Leave" -> IndigoSoft to IndigoInfo
          else -> CrimsonSoft to CrimsonErr
        }
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(rec.staffName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusPill(rec.status, bg, fg)
              }
              Text("${Formatters.fmtDateDisplay(rec.date)} • ${rec.checkIn} - ${rec.checkOut}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (rec.remarks.isNotBlank()) Text(rec.remarks, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = {
              editingId = rec.id; dateIso = rec.date; staffName = rec.staffName; status = rec.status; checkIn = rec.checkIn; checkOut = rec.checkOut; remarks = rec.remarks
            }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
            IconButton(onClick = { pendingDelete = rec }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr)
            }
          }
        }
      }
    }
  }
}

// ---- 2. TRANSPORT BILL SCREEN ----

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

// ---- 3. DAMAGE & REPACKING SCREEN ----

@Composable
fun DamageRepackingScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onSave: (DamageRepacking) -> Unit,
  onDelete: (String) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var dateIso by remember { mutableStateOf(Formatters.todayIso()) }
  var refNo by remember { mutableStateOf("DR-001") }
  var product by remember { mutableStateOf("") }
  var batch by remember { mutableStateOf("") }
  var qtyStr by remember { mutableStateOf("1") }
  var valStr by remember { mutableStateOf("") }
  var costStr by remember { mutableStateOf("") }
  var status by remember { mutableStateOf("Reported") }
  var reason by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<DamageRepacking?>(null) }

  val filtered = remember(state.damageRepackings, state.globalMonth) {
    state.damageRepackings.filter { Formatters.isDateInMonth(it.date, state.globalMonth) }
  }
  val totalLoss = remember(filtered) { filtered.sumOf { it.damageValue } }
  val totalRepack = remember(filtered) { filtered.sumOf { it.repackCost } }

  if (pendingDelete != null) {
    ConfirmDialog(
      title = "Delete Entry",
      message = "Delete ${pendingDelete?.productName}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { pendingDelete?.let { onDelete(it.id) } },
      onDismiss = { pendingDelete = null },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("damage_repacking_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item { MonthFilterBar(state.globalMonth, onMonthChange) }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard("Damage Value", "৳${Formatters.fmtWhole(totalLoss)}", Icons.Rounded.Inventory2, CrimsonErr, Modifier.weight(1f))
        KpiCard("Repack Cost", "৳${Formatters.fmtWhole(totalRepack)}", Icons.Rounded.Store, TealAccent, Modifier.weight(1f))
      }
    }
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(if (editingId.isBlank()) "New Damage & Repacking" else "Edit Damage Entry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          DatePickerField("Date", dateIso, onDateSelected = { dateIso = it }, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("Ref No") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch No") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(value = product, onValueChange = { product = it }, label = { Text("Product / Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
            OutlinedTextField(value = valStr, onValueChange = { valStr = it }, label = { Text("Damage ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Repack ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          }
          DropdownField("Status", status, listOf("Reported", "Repacked", "Settled"), onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason / Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              if (product.isNotBlank()) {
                onSave(DamageRepacking(id = editingId, date = dateIso, refNo = refNo, productName = product, batchNo = batch, qty = qtyStr.toIntOrNull() ?: 1, damageValue = valStr.toDoubleOrNull() ?: 0.0, repackCost = costStr.toDoubleOrNull() ?: 0.0, status = status, reason = reason))
                editingId = ""; product = ""; batch = ""; valStr = ""; costStr = ""; reason = ""
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("damage_save_btn"),
          ) { Text(if (editingId.isBlank()) "Save Entry" else "Update Entry") }
        }
      }
    }
    item { SectionHeader("Damage & Repacking Log (${filtered.size})", Icons.Rounded.History, NavyPrimary) }
    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Damage Logs", "Record damaged or repacked stock above.") }
    } else {
      items(filtered, key = { it.id }) { d ->
        val (bg, fg) = when (d.status) {
          "Settled" -> EmeraldSoft to EmeraldOk
          "Repacked" -> IndigoSoft to IndigoInfo
          else -> CrimsonSoft to CrimsonErr
        }
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(d.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusPill(d.status, bg, fg)
              }
              Text("${Formatters.fmtDateDisplay(d.date)} • ${d.refNo} • Qty: ${d.qty}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("Loss: ৳${Formatters.fmtMoney(d.damageValue)} • Repack: ৳${Formatters.fmtMoney(d.repackCost)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.SemiBold, color = NavyPrimary)
            }
            IconButton(onClick = {
              editingId = d.id; dateIso = d.date; refNo = d.refNo; product = d.productName; batch = d.batchNo; qtyStr = d.qty.toString(); valStr = d.damageValue.toString(); costStr = d.repackCost.toString(); status = d.status; reason = d.reason
            }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
            IconButton(onClick = { pendingDelete = d }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
          }
        }
      }
    }
  }
}

// ---- 4. DCC APPLICATION SCREEN ----

@Composable
fun DccApplicationsScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onApprove: (DccApplication) -> Unit,
  onSave: (DccApplication) -> Unit,
  onDelete: (String) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var dateIso by remember { mutableStateOf(Formatters.todayIso()) }
  var appNo by remember { mutableStateOf("DCC-001") }
  var applicant by remember { mutableStateOf("") }
  var partyName by remember { mutableStateOf("") }
  var reqStr by remember { mutableStateOf("") }
  var appStr by remember { mutableStateOf("") }
  var status by remember { mutableStateOf("Pending") }
  var subject by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<DccApplication?>(null) }

  val filtered = remember(state.dccApplications, state.globalMonth) {
    state.dccApplications.filter { Formatters.isDateInMonth(it.date, state.globalMonth) }
  }
  val reqSum = remember(filtered) { filtered.sumOf { it.requestedAmount } }
  val appSum = remember(filtered) { filtered.sumOf { it.approvedAmount } }

  if (pendingDelete != null) {
    ConfirmDialog(
      title = "Delete DCC Application",
      message = "Delete ${pendingDelete?.appNo}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { pendingDelete?.let { onDelete(it.id) } },
      onDismiss = { pendingDelete = null },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("dcc_applications_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item { MonthFilterBar(state.globalMonth, onMonthChange) }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard("Requested", "৳${Formatters.fmtWhole(reqSum)}", Icons.AutoMirrored.Rounded.Assignment, IndigoInfo, Modifier.weight(1f))
        KpiCard("Approved", "৳${Formatters.fmtWhole(appSum)}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
      }
    }
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(if (editingId.isBlank()) "New DCC Application" else "Edit DCC Application", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          DatePickerField("Date", dateIso, onDateSelected = { dateIso = it }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = appNo, onValueChange = { appNo = it }, label = { Text("Application No") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = applicant, onValueChange = { applicant = it }, label = { Text("Applicant / MPO") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = partyName, onValueChange = { partyName = it }, label = { Text("Doctor / Party Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = reqStr, onValueChange = { reqStr = it }, label = { Text("Requested ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = appStr, onValueChange = { appStr = it }, label = { Text("Approved ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          }
          DropdownField("Status", status, listOf("Pending", "Approved", "Rejected"), onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject / Purpose") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              if (applicant.isNotBlank()) {
                onSave(DccApplication(id = editingId, date = dateIso, appNo = appNo, applicant = applicant, partyName = partyName, requestedAmount = reqStr.toDoubleOrNull() ?: 0.0, approvedAmount = appStr.toDoubleOrNull() ?: 0.0, status = status, subject = subject))
                editingId = ""; applicant = ""; partyName = ""; reqStr = ""; appStr = ""; subject = ""
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dcc_save_btn"),
          ) { Text(if (editingId.isBlank()) "Submit DCC Application" else "Update Application") }
        }
      }
    }
    item { SectionHeader("DCC Applications (${filtered.size})", Icons.Rounded.History, NavyPrimary) }
    if (filtered.isEmpty()) {
      item { EmptyStateCard("No DCC Applications", "Submit an application above.") }
    } else {
      items(filtered, key = { it.id }) { a ->
        val (bg, fg) = when (a.status) {
          "Approved" -> EmeraldSoft to EmeraldOk
          "Rejected" -> CrimsonSoft to CrimsonErr
          else -> AmberSoft to AmberWarn
        }
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${a.appNo} • ${a.applicant}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusPill(a.status, bg, fg)
              }
              Text("${Formatters.fmtDateDisplay(a.date)} • ${a.partyName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("Req: ৳${Formatters.fmtMoney(a.requestedAmount)} • App: ৳${Formatters.fmtMoney(a.approvedAmount)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.SemiBold, color = NavyPrimary)
            }
            if (a.status == "Pending") {
              IconButton(onClick = { onApprove(a) }) { Icon(Icons.Rounded.CheckCircle, contentDescription = "Approve", tint = EmeraldOk) }
            }
            IconButton(onClick = {
              editingId = a.id; dateIso = a.date; appNo = a.appNo; applicant = a.applicant; partyName = a.partyName; reqStr = a.requestedAmount.toString(); appStr = a.approvedAmount.toString(); status = a.status; subject = a.subject
            }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
            IconButton(onClick = { pendingDelete = a }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
          }
        }
      }
    }
  }
}

// ---- 5. DOCTOR HONORARIUM SCREEN ----

@Composable
fun DoctorHonorariumScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onMarkPaid: (String) -> Unit,
  onSave: (DoctorHonorarium) -> Unit,
  onDelete: (String) -> Unit,
) {
  var editingId by remember { mutableStateOf("") }
  var dateIso by remember { mutableStateOf(Formatters.todayIso()) }
  var voucherNo by remember { mutableStateOf("DH-001") }
  var doctorName by remember { mutableStateOf("") }
  var specialty by remember { mutableStateOf("") }
  var territory by remember { mutableStateOf("") }
  var purpose by remember { mutableStateOf("") }
  var amtStr by remember { mutableStateOf("") }
  var paymentMode by remember { mutableStateOf("Cash") }
  var status by remember { mutableStateOf("Pending") }
  var remarks by remember { mutableStateOf("") }
  var pendingDelete by remember { mutableStateOf<DoctorHonorarium?>(null) }

  val filtered = remember(state.doctorHonorariums, state.globalMonth) {
    state.doctorHonorariums.filter { Formatters.isDateInMonth(it.date, state.globalMonth) }
  }
  val totalSum = remember(filtered) { filtered.sumOf { it.amount } }
  val paidSum = remember(filtered) { filtered.filter { it.status == "Paid" }.sumOf { it.amount } }

  if (pendingDelete != null) {
    ConfirmDialog(
      title = "Delete Honorarium",
      message = "Delete voucher for ${pendingDelete?.doctorName}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { pendingDelete?.let { onDelete(it.id) } },
      onDismiss = { pendingDelete = null },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("doctor_honorarium_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item { MonthFilterBar(state.globalMonth, onMonthChange) }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        KpiCard("Total Amount", "৳${Formatters.fmtWhole(totalSum)}", Icons.Rounded.MedicalServices, IndigoInfo, Modifier.weight(1f))
        KpiCard("Paid", "৳${Formatters.fmtWhole(paidSum)}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
      }
    }
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(if (editingId.isBlank()) "New Doctor Honorarium" else "Edit Honorarium", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          DatePickerField("Date", dateIso, onDateSelected = { dateIso = it }, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = voucherNo, onValueChange = { voucherNo = it }, label = { Text("Voucher No") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(value = doctorName, onValueChange = { doctorName = it }, label = { Text("Doctor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = specialty, onValueChange = { specialty = it }, label = { Text("Degree / Specialty") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = territory, onValueChange = { territory = it }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("Program / Purpose") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField("Mode", paymentMode, listOf("Cash", "Cheque", "Bank Transfer"), onSelected = { paymentMode = it }, modifier = Modifier.weight(1f))
            DropdownField("Status", status, listOf("Pending", "Paid"), onSelected = { status = it }, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              val amt = amtStr.toDoubleOrNull() ?: 0.0
              if (doctorName.isNotBlank() && amt > 0.0) {
                onSave(DoctorHonorarium(id = editingId, date = dateIso, voucherNo = voucherNo, doctorName = doctorName, specialty = specialty, territory = territory, purpose = purpose, amount = amt, paymentMode = paymentMode, status = status, remarks = remarks))
                editingId = ""; doctorName = ""; specialty = ""; territory = ""; purpose = ""; amtStr = ""; remarks = ""
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("honorarium_save_btn"),
          ) { Text(if (editingId.isBlank()) "Save Honorarium" else "Update Honorarium") }
        }
      }
    }
    item { SectionHeader("Honorarium Register (${filtered.size})", Icons.Rounded.History, NavyPrimary) }
    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Honorarium Records", "Record doctor honorarium vouchers above.") }
    } else {
      items(filtered, key = { it.id }) { h ->
        val (bg, fg) = if (h.status == "Paid") EmeraldSoft to EmeraldOk else AmberSoft to AmberWarn
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(h.doctorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusPill(h.status, bg, fg)
              }
              Text("${Formatters.fmtDateDisplay(h.date)} • ${h.voucherNo} • ${h.territory}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("৳${Formatters.fmtMoney(h.amount)} (${h.paymentMode})", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = NavyPrimary)
            }
            if (h.status != "Paid") {
              IconButton(onClick = { onMarkPaid(h.id) }) { Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark Paid", tint = EmeraldOk) }
            }
            IconButton(onClick = {
              editingId = h.id; dateIso = h.date; voucherNo = h.voucherNo; doctorName = h.doctorName; specialty = h.specialty; territory = h.territory; purpose = h.purpose; amtStr = h.amount.toString(); paymentMode = h.paymentMode; status = h.status; remarks = h.remarks
            }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
            IconButton(onClick = { pendingDelete = h }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
          }
        }
      }
    }
  }
}
