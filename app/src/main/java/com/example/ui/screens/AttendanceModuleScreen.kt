package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AttConfig
import com.example.model.AttDayRecord
import com.example.model.AttStaffUser
import com.example.print.PrintHelper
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
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.util.ImageCodec
import com.example.util.ModuleMath
import com.example.viewmodel.AppUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AttendanceModuleScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onSaveDayRecord: (AttDayRecord) -> Unit,
  onSaveBulkDay: (String, List<AttDayRecord>) -> Unit,
  onSaveMonthlyGrid: (List<AttDayRecord>) -> Unit,
  onApproveRecord: (String, String, Boolean) -> Unit,
  onDeleteRecord: (String, String) -> Unit,
  onSaveStaff: (AttStaffUser, String?) -> Unit,
  onToggleStaffActive: (AttStaffUser) -> Unit,
  onDeleteStaff: (String) -> Unit,
  onImportDepotStaff: () -> Unit,
  onSaveHoliday: (String, String) -> Unit,
  onDeleteHoliday: (String) -> Unit,
  onSaveConfig: (AttConfig) -> Unit,
  onSaveSignature: (String, String) -> Unit,
) {
  val context = LocalContext.current
  val ym = state.globalMonth.ifBlank { Formatters.currentMonthIso() }
  val today = Formatters.todayIso()
  val subTabs = remember {
    listOf("Overview", "Entry", "Approvals", "Records", "Report", "Salary", "Staff", "Holidays", "Settings")
  }
  var activeSubTab by remember { mutableStateOf("Overview") }
  var jumpMonthlyUid by remember { mutableStateOf<String?>(null) }

  val desigOptions = remember { listOf("Depot In-Charge", "Asst. Depot In-Charge", "Delivery Assistant") }
  val deptOptions = remember { listOf("Distribution", "Sales") }
  val deptFilterOptions = remember { listOf("All", "Distribution", "Sales") }
  val activeStaff = remember(state.attStaff) { state.attStaff.filter { it.active } }
  val holidayMap = remember(state.attHolidays) { state.attHolidays.associate { it.date to it.name } }

  fun roleForDesig(d: String): String = when (d) {
    "Depot In-Charge" -> "DIC"
    "Asst. Depot In-Charge" -> "ADIC"
    else -> "DA"
  }

  fun deptOf(u: AttStaffUser): String = if (u.department.equals("Sales", true)) "Sales" else "Distribution"

  fun reportStaffFor(targetYm: String, deptFilter: String): List<AttStaffUser> {
    return state.attStaff.filter { u ->
      val matchDept = deptFilter == "All" || deptOf(u) == deptFilter
      val hasData = state.attByDate.entries.any { (ds, map) -> ds.startsWith(targetYm) && map[u.uid]?.status?.isNotBlank() == true }
      matchDept && (u.active || hasData)
    }
  }

  val todayCounts = remember(activeStaff, state.attByDate, state.attHolidays, state.attConfig, today) {
    var p = 0; var t = 0; var l = 0; var a = 0; var late = 0
    activeStaff.forEach { u ->
      val day = today.takeLast(2).toIntOrNull() ?: 1
      val cell = ModuleMath.resolveAttCell(u, today, day, today, state.attConfig, holidayMap, state.attByDate)
      when (cell.status) {
        "P" -> { p++; if (cell.isLate) late++ }
        "T" -> { t++; if (cell.isLate) late++ }
        "L" -> l++
        "A" -> a++
      }
    }
    listOf(p, t, l, a, late)
  }

  val pendingApprovals = remember(state.attByDate) {
    state.attByDate.entries.flatMap { (d, perUser) ->
      perUser.values.filter { !it.approved }.map { it.copy(date = d) }
    }.sortedByDescending { it.date }
  }

  Column(modifier = Modifier.fillMaxSize().testTag("attendance_module_screen")) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      subTabs.forEach { tab ->
        val label = when (tab) {
          "Approvals" -> if (pendingApprovals.isNotEmpty()) "Approvals (${pendingApprovals.size})" else "Approvals"
          "Staff" -> "Staff (${state.attStaff.size})"
          "Report" -> "3-Row Report"
          "Salary" -> "Salary Sheet"
          "Settings" -> "Time & Signs"
          else -> tab
        }
        FilterChip(
          selected = activeSubTab == tab,
          onClick = { activeSubTab = tab },
          label = { Text(label, maxLines = 1) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("att_subtab_${tab.lowercase()}"),
        )
      }
    }

    when (activeSubTab) {
      "Overview" -> {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${state.activeDepot.name} Depot — Attendance & Payroll", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Auto DB: ${state.activeDepot.dbUrlFor("attendance")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              KpiCard("Active Staff", "${activeStaff.size}", Icons.Rounded.People, IndigoInfo, Modifier.weight(1f))
              KpiCard("Present Today", "${todayCounts[0]}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              KpiCard("On Tour (T)", "${todayCounts[1]}", Icons.Rounded.EventAvailable, Color(0xFF0891B2), Modifier.weight(1f))
              KpiCard("On Leave (L)", "${todayCounts[2]}", Icons.Rounded.Schedule, IndigoInfo, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              KpiCard("Absent (A)", "${todayCounts[3]}", Icons.Rounded.Close, CrimsonErr, Modifier.weight(1f))
              KpiCard("Late (>${ModuleMath.formatTime12(state.attConfig.lateTime)})", "${todayCounts[4]}", Icons.Rounded.Schedule, AmberWarn, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Button(
                onClick = { activeSubTab = "Entry" },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) { Text("Go to Entry", maxLines = 1) }
              OutlinedButton(
                onClick = {
                  val now = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                  val me = activeStaff.firstOrNull {
                    it.id.equals(state.currentUser?.userId, true) || it.name.equals(state.currentUser?.name, true)
                  } ?: activeStaff.firstOrNull()
                  if (me != null) {
                    onSaveDayRecord(AttDayRecord(date = today, uid = me.uid, status = "P", approved = true, inTime = now, inLocation = "Mobile Check-IN"))
                  }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_self_checkin"),
              ) { Text("Self IN", maxLines = 1) }
              OutlinedButton(
                onClick = {
                  PrintHelper.printAtt3RowReport(
                    context = context,
                    depotName = state.activeDepot.name,
                    ym = ym,
                    staff = state.attStaff,
                    config = state.attConfig,
                    holidays = state.attHolidays,
                    attByDate = state.attByDate,
                    deptFilter = "All",
                    signatures = state.attSignatures,
                    userImages = state.attUserImages,
                  )
                },
                modifier = Modifier.heightIn(min = 48.dp),
              ) { Icon(Icons.Rounded.Print, contentDescription = "Print 3-Row") }
            }
          }
          item { SectionHeader("Today's Live Attendance (${ModuleMath.formatPrintDate(today)})", Icons.Rounded.History, NavyPrimary) }
          if (activeStaff.isEmpty()) {
            item { EmptyStateCard("No Staff Loaded", "Add staff or import from Depot Users in the Staff tab.") }
          } else {
            items(activeStaff, key = { it.uid }) { u ->
              val d = today.takeLast(2).toIntOrNull() ?: 1
              val c = ModuleMath.resolveAttCell(u, today, d, today, state.attConfig, holidayMap, state.attByDate)
              val (bg, fg) = when (c.status) {
                "P" -> EmeraldSoft to EmeraldOk
                "T", "L" -> IndigoSoft to IndigoInfo
                "H" -> AmberSoft to AmberWarn
                else -> CrimsonSoft to CrimsonErr
              }
              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${u.name} (${u.id})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                      "${u.designation} • ${deptOf(u)} • IN: ${ModuleMath.formatTime12(c.inTime).ifBlank { "-" }}  OUT: ${ModuleMath.formatTime12(c.outTime).ifBlank { "-" }}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (c.inLocation.isNotBlank() || c.holidayName.isNotBlank()) {
                      Text(
                        c.inLocation.ifBlank { c.holidayName },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                  StatusPill(c.status.ifBlank { "-" } + if (c.isLate) " (LET)" else "", bg, fg)
                }
              }
            }
          }
        }
      }

      "Entry" -> {
        var entryDate by remember { mutableStateOf(today) }
        val staffLabels = remember(activeStaff) { activeStaff.map { "${it.name} (${it.id})" } }
        var selectedIdx by remember(activeStaff, jumpMonthlyUid) {
          val found = if (jumpMonthlyUid != null) activeStaff.indexOfFirst { it.uid == jumpMonthlyUid } else -1
          mutableStateOf(if (found >= 0) found else 0)
        }
        var status by remember { mutableStateOf("P") }
        var inTime by remember { mutableStateOf(state.attConfig.startTime) }
        var outTime by remember { mutableStateOf(state.attConfig.endTime) }
        var locNote by remember { mutableStateOf("") }
        var tourPhoto by remember { mutableStateOf("") }
        var bulkMode by remember { mutableStateOf(false) }
        var showMonthlyModal by remember(jumpMonthlyUid) { mutableStateOf(jumpMonthlyUid != null) }
        var bulkApplyStatus by remember { mutableStateOf("P") }
        var bulkApplyIn by remember { mutableStateOf(state.attConfig.startTime) }
        var bulkApplyOut by remember { mutableStateOf(state.attConfig.endTime) }

        val bulkStatuses = remember(entryDate, activeStaff) {
          mutableStateMapOf<String, String>().apply {
            activeStaff.forEach { put(it.uid, state.attByDate[entryDate]?.get(it.uid)?.status ?: "P") }
          }
        }
        val bulkInTimes = remember(entryDate, activeStaff) {
          mutableStateMapOf<String, String>().apply {
            activeStaff.forEach {
              put(it.uid, state.attByDate[entryDate]?.get(it.uid)?.inTime?.ifBlank { state.attConfig.startTime } ?: state.attConfig.startTime)
            }
          }
        }
        val bulkOutTimes = remember(entryDate, activeStaff) {
          mutableStateMapOf<String, String>().apply {
            activeStaff.forEach {
              put(it.uid, state.attByDate[entryDate]?.get(it.uid)?.outTime?.ifBlank { state.attConfig.endTime } ?: state.attConfig.endTime)
            }
          }
        }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) tourPhoto = ImageCodec.uriToDataUrl(context, uri).orEmpty()
        }

        val timeDisabled = status in listOf("A", "L", "H")
        val modalTargetStaff = activeStaff.getOrNull(selectedIdx)
        val monthGrid = remember(ym, modalTargetStaff?.uid, state.attByDate, showMonthlyModal) {
          mutableStateMapOf<String, String>().apply {
            if (modalTargetStaff != null) {
              val days = ModuleMath.daysInMonth(ym)
              for (d in 1..days) {
                val ds = "$ym-${d.toString().padStart(2, '0')}"
                val c = ModuleMath.resolveAttCell(modalTargetStaff, ds, d, today, state.attConfig, holidayMap, state.attByDate)
                put(ds, c.status.ifBlank { if (modalTargetStaff.joinDate.isNotBlank() && ds < modalTargetStaff.joinDate) "" else "P" })
              }
            }
          }
        }

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(selected = !bulkMode, onClick = { bulkMode = false }, label = { Text("Single Entry") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
              FilterChip(selected = bulkMode, onClick = { bulkMode = true }, label = { Text("Bulk Day Entry") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
            }
          }
          item {
            DatePickerField("Attendance Date", entryDate, onDateSelected = { entryDate = it }, modifier = Modifier.fillMaxWidth())
          }
          if (!bulkMode) {
            item {
              Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  DropdownField(
                    label = "Staff Member",
                    selected = staffLabels.getOrElse(selectedIdx) { "Select Staff" },
                    options = staffLabels.ifEmpty { listOf("No Active Staff") },
                    onSelected = { chosen ->
                      val idx = staffLabels.indexOf(chosen)
                      if (idx >= 0) selectedIdx = idx
                    },
                    modifier = Modifier.fillMaxWidth(),
                  )
                  DropdownField("Status", status, listOf("P", "T", "L", "A", "H"), onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                      value = if (timeDisabled) "" else inTime,
                      onValueChange = { inTime = it },
                      enabled = !timeDisabled,
                      label = { Text("IN (HH:mm)") },
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                      value = if (timeDisabled) "" else outTime,
                      onValueChange = { outTime = it },
                      enabled = !timeDisabled,
                      label = { Text("OUT (HH:mm)") },
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                    )
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                      onClick = { status = "P"; inTime = "09:00"; outTime = "18:00" },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_preset_9_6"),
                      contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("09:00 / 18:00", fontSize = 11.sp, maxLines = 1) }
                    OutlinedButton(
                      onClick = {
                        val staff = activeStaff.getOrNull(selectedIdx) ?: return@OutlinedButton
                        val now = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                        inTime = now; status = "P"
                        onSaveDayRecord(AttDayRecord(date = entryDate, uid = staff.uid, status = "P", approved = true, inTime = now, outTime = "", inLocation = locNote.ifBlank { "Self Check-IN" }, image = tourPhoto))
                      },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_self_in_now"),
                      contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("Check-IN Now", fontSize = 11.sp, maxLines = 1) }
                    OutlinedButton(
                      onClick = {
                        val staff = activeStaff.getOrNull(selectedIdx) ?: return@OutlinedButton
                        val now = SimpleDateFormat("HH:mm", Locale.US).format(Date())
                        val existing = state.attByDate[entryDate]?.get(staff.uid)
                        outTime = now
                        onSaveDayRecord(
                          (existing ?: AttDayRecord(date = entryDate, uid = staff.uid, status = "P", approved = true, inTime = inTime))
                            .copy(date = entryDate, outTime = now, outLocation = locNote.ifBlank { "Self Check-OUT" }),
                        )
                      },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_self_out_now"),
                      contentPadding = PaddingValues(horizontal = 6.dp),
                    ) { Text("Check-OUT Now", fontSize = 11.sp, maxLines = 1) }
                  }
                  OutlinedTextField(value = locNote, onValueChange = { locNote = it }, label = { Text("Location / Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                      onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text(if (tourPhoto.isBlank()) "Attach Photo (Tour/Check)" else "Photo Attached ✓") }
                    if (tourPhoto.isNotBlank()) {
                      OutlinedButton(onClick = { tourPhoto = "" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Clear") }
                    }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = {
                        val staff = activeStaff.getOrNull(selectedIdx) ?: return@Button
                        onSaveDayRecord(
                          AttDayRecord(
                            date = entryDate,
                            uid = staff.uid,
                            status = status,
                            approved = true,
                            inTime = if (timeDisabled) "" else inTime,
                            outTime = if (timeDisabled) "" else outTime,
                            inLocation = locNote,
                            image = tourPhoto,
                          ),
                        )
                      },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_save_single_btn"),
                    ) { Text("Save Approved", maxLines = 1) }
                    OutlinedButton(
                      onClick = {
                        val staff = activeStaff.getOrNull(selectedIdx) ?: return@OutlinedButton
                        onSaveDayRecord(
                          AttDayRecord(
                            date = entryDate,
                            uid = staff.uid,
                            status = status,
                            approved = false,
                            inTime = if (timeDisabled) "" else inTime,
                            outTime = if (timeDisabled) "" else outTime,
                            inLocation = locNote,
                            image = tourPhoto,
                            submittedBy = state.currentUser?.name.orEmpty(),
                          ),
                        )
                      },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_submit_approval_btn"),
                    ) { Text("For Approval", maxLines = 1) }
                  }
                  OutlinedButton(
                    onClick = {
                      showMonthlyModal = !showMonthlyModal
                      if (!showMonthlyModal) jumpMonthlyUid = null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                  ) { Text(if (showMonthlyModal) "Hide Monthly 1–31 Grid" else "Open Monthly 1–31 Matrix ($ym)") }
                }
              }
            }
          } else {
            item {
              val bCounts = remember(bulkStatuses.toMap(), activeStaff) {
                var p = 0; var a = 0; var t = 0; var l = 0; var h = 0
                activeStaff.forEach { u ->
                  when (bulkStatuses[u.uid] ?: "P") {
                    "P" -> p++; "A" -> a++; "T" -> t++; "L" -> l++; "H" -> h++
                  }
                }
                listOf(p, a, t, l, h)
              }
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  StatusPill("P: ${bCounts[0]}", EmeraldSoft, EmeraldOk)
                  StatusPill("A: ${bCounts[1]}", CrimsonSoft, CrimsonErr)
                  StatusPill("T: ${bCounts[2]}", IndigoSoft, IndigoInfo)
                  StatusPill("L: ${bCounts[3]}", AmberSoft, AmberWarn)
                  StatusPill("H: ${bCounts[4]}", Color(0xFFF3E8FF), Color(0xFF9333EA))
                }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      DropdownField("All Status", bulkApplyStatus, listOf("P", "T", "L", "H", "A"), onSelected = { bulkApplyStatus = it }, modifier = Modifier.weight(1f))
                      OutlinedTextField(value = bulkApplyIn, onValueChange = { bulkApplyIn = it }, label = { Text("All IN") }, singleLine = true, modifier = Modifier.weight(0.9f))
                      OutlinedTextField(value = bulkApplyOut, onValueChange = { bulkApplyOut = it }, label = { Text("All OUT") }, singleLine = true, modifier = Modifier.weight(0.9f))
                    }
                    OutlinedButton(
                      onClick = {
                        activeStaff.forEach { u ->
                          bulkStatuses[u.uid] = bulkApplyStatus
                          val dis = bulkApplyStatus in listOf("A", "L", "H")
                          bulkInTimes[u.uid] = if (dis) "" else bulkApplyIn
                          bulkOutTimes[u.uid] = if (dis) "" else bulkApplyOut
                        }
                      },
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_bulk_apply_all"),
                    ) { Text("Apply to All Rows") }
                  }
                }
              }
            }
            items(activeStaff, key = { it.uid }) { u ->
              val st = bulkStatuses[u.uid] ?: "P"
              val rowDis = st in listOf("A", "L", "H")
              Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(u.name, fontWeight = FontWeight.Bold)
                      Text("${u.id} • ${deptOf(u)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(
                      onClick = {
                        val idx = activeStaff.indexOfFirst { it.uid == u.uid }
                        if (idx >= 0) selectedIdx = idx
                        bulkMode = false
                        showMonthlyModal = true
                      },
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("1-31") }
                  }
                  Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("P", "T", "L", "A", "H").forEach { code ->
                      FilterChip(
                        selected = st == code,
                        onClick = {
                          bulkStatuses[u.uid] = code
                          if (code in listOf("A", "L", "H")) {
                            bulkInTimes[u.uid] = ""; bulkOutTimes[u.uid] = ""
                          } else {
                            if (bulkInTimes[u.uid].isNullOrBlank()) bulkInTimes[u.uid] = bulkApplyIn
                            if (bulkOutTimes[u.uid].isNullOrBlank()) bulkOutTimes[u.uid] = bulkApplyOut
                          }
                        },
                        label = { Text(code) },
                        modifier = Modifier.heightIn(min = 48.dp),
                      )
                    }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                      value = if (rowDis) "" else (bulkInTimes[u.uid] ?: ""),
                      onValueChange = { bulkInTimes[u.uid] = it },
                      enabled = !rowDis,
                      label = { Text("IN") },
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                      value = if (rowDis) "" else (bulkOutTimes[u.uid] ?: ""),
                      onValueChange = { bulkOutTimes[u.uid] = it },
                      enabled = !rowDis,
                      label = { Text("OUT") },
                      singleLine = true,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
            item {
              Button(
                onClick = {
                  val list = activeStaff.map { u ->
                    val code = bulkStatuses[u.uid] ?: "P"
                    val dis = code in listOf("A", "L", "H")
                    AttDayRecord(
                      date = entryDate,
                      uid = u.uid,
                      status = code,
                      approved = true,
                      inTime = if (dis) "" else (bulkInTimes[u.uid]?.ifBlank { state.attConfig.startTime } ?: state.attConfig.startTime),
                      outTime = if (dis) "" else (bulkOutTimes[u.uid]?.ifBlank { state.attConfig.endTime } ?: state.attConfig.endTime),
                    )
                  }
                  onSaveBulkDay(entryDate, list)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_save_bulk_btn"),
              ) { Text("Save All (${activeStaff.size}) for $entryDate") }
            }
          }

          if (showMonthlyModal && modalTargetStaff != null) {
            item {
              Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.6f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Monthly 1–31: ${modalTargetStaff.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showMonthlyModal = false; jumpMonthlyUid = null }) { Text("Close") }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("P", "T", "L", "H").forEach { code ->
                      OutlinedButton(
                        onClick = {
                          monthGrid.keys.forEach { ds ->
                            val preJoin = modalTargetStaff.joinDate.isNotBlank() && ds < modalTargetStaff.joinDate
                            if (!preJoin && !ModuleMath.isFriday(ds) && !holidayMap.containsKey(ds)) {
                              monthGrid[ds] = code
                            }
                          }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                      ) { Text("All $code", fontSize = 11.sp) }
                    }
                  }
                  monthGrid.keys.sorted().chunked(4).forEach { rowDays ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                      rowDays.forEach { ds ->
                        val preJoin = modalTargetStaff.joinDate.isNotBlank() && ds < modalTargetStaff.joinDate
                        val fri = ModuleMath.isFriday(ds)
                        val hol = holidayMap.containsKey(ds)
                        val curCode = monthGrid[ds] ?: ""
                        val bg = when {
                          preJoin -> Color(0xFFE2E8F0)
                          fri -> AmberSoft.copy(alpha = 0.65f)
                          hol -> Color(0xFFF3E8FF)
                          else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                        Surface(
                          shape = RoundedCornerShape(8.dp),
                          color = bg,
                          modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .let { mod ->
                              if (preJoin) mod else mod.clickable {
                                val next = when (curCode) {
                                  "P" -> "T"; "T" -> "L"; "L" -> "A"; "A" -> "H"; else -> "P"
                                }
                                monthGrid[ds] = next
                              }
                            },
                        ) {
                          Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(ds.takeLast(2), style = MaterialTheme.typography.labelSmall)
                            Text(
                              if (preJoin) "Pre" else curCode.ifBlank { "-" },
                              fontWeight = FontWeight.Bold,
                              fontSize = 11.sp,
                              color = if (preJoin) Color(0xFF64748B) else NavyPrimary,
                            )
                          }
                        }
                      }
                      repeat(4 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                    }
                  }
                  Button(
                    onClick = {
                      val batch = monthGrid.entries
                        .filter { (ds, stCode) ->
                          val preJoin = modalTargetStaff.joinDate.isNotBlank() && ds < modalTargetStaff.joinDate
                          !preJoin && stCode.isNotBlank()
                        }
                        .map { (ds, stCode) ->
                          AttDayRecord(
                            date = ds,
                            uid = modalTargetStaff.uid,
                            status = stCode,
                            approved = true,
                            inTime = if (stCode in listOf("P", "T")) state.attConfig.startTime else "",
                            outTime = if (stCode in listOf("P", "T")) state.attConfig.endTime else "",
                          )
                        }
                      onSaveMonthlyGrid(batch)
                      showMonthlyModal = false
                      jumpMonthlyUid = null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                  ) { Text("Save Monthly Grid") }
                }
              }
            }
          }
        }
      }

      "Approvals" -> {
        val staffById = remember(state.attStaff) { state.attStaff.associateBy { it.uid } }
        var apprFrom by remember { mutableStateOf("") }
        var apprTo by remember { mutableStateOf("") }
        var apprDeptFilter by remember { mutableStateOf("All") }
        var apprStaffFilter by remember { mutableStateOf("All Staff") }
        val staffFilterOpts = remember(state.attStaff) { listOf("All Staff") + state.attStaff.map { "${it.name} (${it.id})" } }
        val filteredPending = remember(pendingApprovals, apprFrom, apprTo, apprDeptFilter, apprStaffFilter, staffById) {
          pendingApprovals.filter { rec ->
            val u = staffById[rec.uid]
            val matchDate = (apprFrom.isBlank() || rec.date >= apprFrom) && (apprTo.isBlank() || rec.date <= apprTo)
            val matchDept = apprDeptFilter == "All" || (u != null && deptOf(u) == apprDeptFilter)
            val matchStaff = apprStaffFilter == "All Staff" || (u != null && "${u.name} (${u.id})" == apprStaffFilter)
            matchDate && matchDept && matchStaff
          }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item { SectionHeader("Pending Approvals (${filteredPending.size})", Icons.Rounded.Schedule, AmberWarn) }
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DatePickerField("From Date", apprFrom, onDateSelected = { apprFrom = it }, modifier = Modifier.weight(1f))
                  DatePickerField("To Date", apprTo, onDateSelected = { apprTo = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DropdownField("Department", apprDeptFilter, deptFilterOptions, onSelected = { apprDeptFilter = it }, modifier = Modifier.weight(1f))
                  DropdownField("Staff", apprStaffFilter, staffFilterOpts, onSelected = { apprStaffFilter = it }, modifier = Modifier.weight(1.2f))
                }
                if (filteredPending.isNotEmpty()) {
                  Button(
                    onClick = { filteredPending.forEach { onApproveRecord(it.date, it.uid, true) } },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_approve_all_btn"),
                  ) { Text("✓ Approve All (${filteredPending.size})") }
                }
              }
            }
          }
          if (filteredPending.isEmpty()) {
            item { EmptyStateCard("All Caught Up", "No pending attendance requests awaiting approval.") }
          } else {
            items(filteredPending, key = { "${it.date}_${it.uid}" }) { rec ->
              val name = staffById[rec.uid]?.name ?: rec.uid
              val dept = staffById[rec.uid]?.let { deptOf(it) } ?: "Distribution"
              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("$name ($dept) • ${ModuleMath.formatPrintDate(rec.date)}", fontWeight = FontWeight.Bold)
                    StatusPill(rec.status, AmberSoft, AmberWarn)
                  }
                  Text("IN: ${ModuleMath.formatTime12(rec.inTime).ifBlank { "-" }}  /  OUT: ${ModuleMath.formatTime12(rec.outTime).ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                  Text("Location: ${rec.inLocation.ifBlank { "-" }} ${if (rec.submittedBy.isNotBlank()) "(${rec.submittedBy})" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  ImageCodec.decodeDataUrl(rec.image)?.let { bmp ->
                    Image(bitmap = bmp, contentDescription = "Attachment", modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = { onApproveRecord(rec.date, rec.uid, true) },
                      colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Approve") }
                    OutlinedButton(
                      onClick = { onApproveRecord(rec.date, rec.uid, false) },
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Reject", color = CrimsonErr) }
                  }
                }
              }
            }
          }
        }
      }

      "Records" -> {
        val staffById = remember(state.attStaff) { state.attStaff.associateBy { it.uid } }
        var search by remember { mutableStateOf("") }
        var recFrom by remember { mutableStateOf("") }
        var recTo by remember { mutableStateOf("") }
        var recDeptFilter by remember { mutableStateOf("All") }
        var recStaffFilter by remember { mutableStateOf("All Staff") }
        var recStatusFilter by remember { mutableStateOf("All") }
        var editingRec by remember { mutableStateOf<AttDayRecord?>(null) }
        val staffFilterOpts = remember(state.attStaff) { listOf("All Staff") + state.attStaff.map { "${it.name} (${it.id})" } }

        val allRows = remember(state.attByDate, search, recFrom, recTo, recDeptFilter, recStaffFilter, recStatusFilter, staffById) {
          state.attByDate.entries.flatMap { (d, map) ->
            map.values.map { it.copy(date = d) }
          }.filter { rec ->
            val u = staffById[rec.uid]
            val sName = u?.name ?: rec.uid
            val matchDate = (recFrom.isBlank() || rec.date >= recFrom) && (recTo.isBlank() || rec.date <= recTo)
            val matchDept = recDeptFilter == "All" || (u != null && deptOf(u) == recDeptFilter)
            val matchStaff = recStaffFilter == "All Staff" || (u != null && "${u.name} (${u.id})" == recStaffFilter)
            val matchStatus = recStatusFilter == "All" || rec.status == recStatusFilter
            val matchSearch = search.isBlank() || sName.contains(search, true) || rec.date.contains(search, true) || rec.status.equals(search, true)
            matchDate && matchDept && matchStaff && matchStatus && matchSearch
          }.sortedByDescending { it.date }
        }
        editingRec?.let { rec ->
          var eStatus by remember(rec) { mutableStateOf(rec.status) }
          var eIn by remember(rec) { mutableStateOf(rec.inTime) }
          var eOut by remember(rec) { mutableStateOf(rec.outTime) }
          val timeDisabled = eStatus in listOf("A", "L", "H")
          AlertDialog(
            onDismissRequest = { editingRec = null },
            title = { Text("Edit Record (${ModuleMath.formatPrintDate(rec.date)})") },
            text = {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownField("Status", eStatus, listOf("P", "T", "L", "A", "H"), onSelected = { eStatus = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = if (timeDisabled) "" else eIn, onValueChange = { eIn = it }, enabled = !timeDisabled, label = { Text("IN Time (HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = if (timeDisabled) "" else eOut, onValueChange = { eOut = it }, enabled = !timeDisabled, label = { Text("OUT Time (HH:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("IN Loc (locked): ${rec.inLocation.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("OUT Loc (locked): ${rec.outLocation.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            },
            confirmButton = {
              TextButton(onClick = {
                onSaveDayRecord(rec.copy(status = eStatus, inTime = if (timeDisabled) "" else eIn, outTime = if (timeDisabled) "" else eOut))
                editingRec = null
              }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingRec = null }) { Text("Cancel") } },
          )
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search staff / date / status") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DatePickerField("From", recFrom, onDateSelected = { recFrom = it }, modifier = Modifier.weight(1f))
                  DatePickerField("To", recTo, onDateSelected = { recTo = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  DropdownField("Dept", recDeptFilter, deptFilterOptions, onSelected = { recDeptFilter = it }, modifier = Modifier.weight(1f))
                  DropdownField("Status", recStatusFilter, listOf("All", "P", "T", "L", "A", "H"), onSelected = { recStatusFilter = it }, modifier = Modifier.weight(0.8f))
                }
                DropdownField("Staff", recStaffFilter, staffFilterOpts, onSelected = { recStaffFilter = it }, modifier = Modifier.fillMaxWidth())
              }
            }
          }
          if (allRows.isEmpty()) {
            item { EmptyStateCard("No Records", "No saved records match the selected filters.") }
          } else {
            items(allRows, key = { "${it.date}_${it.uid}" }) { rec ->
              val u = staffById[rec.uid]
              val name = u?.name ?: rec.uid
              val dept = u?.let { deptOf(it) } ?: "Distribution"
              Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("$name ($dept) • ${ModuleMath.formatPrintDate(rec.date)}", fontWeight = FontWeight.Bold)
                    Text("Status: ${rec.status} • IN ${ModuleMath.formatTime12(rec.inTime).ifBlank { "-" }} • OUT ${ModuleMath.formatTime12(rec.outTime).ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (rec.inLocation.isNotBlank() || rec.outLocation.isNotBlank()) {
                      Text("${rec.inLocation}${if (rec.outLocation.isNotBlank()) " / ${rec.outLocation}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                  }
                  IconButton(onClick = { editingRec = rec }) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit record")
                  }
                  IconButton(onClick = { onDeleteRecord(rec.date, rec.uid) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete record", tint = CrimsonErr)
                  }
                }
              }
            }
          }
        }
      }

      "Report" -> AttendanceReportTabContent(
        state = state,
        ym = ym,
        today = today,
        deptFilterOptions = deptFilterOptions,
        onMonthChange = onMonthChange,
        onJumpEdit1to31 = { uid ->
          jumpMonthlyUid = uid
          activeSubTab = "Entry"
        },
        reportStaffFor = ::reportStaffFor,
        deptOf = ::deptOf,
      )

      "Salary" -> AttendanceSalaryTabContent(
        state = state,
        ym = ym,
        today = today,
        deptFilterOptions = deptFilterOptions,
        onMonthChange = onMonthChange,
        reportStaffFor = ::reportStaffFor,
        deptOf = ::deptOf,
      )

      "Staff" -> {
        var editingUid by remember { mutableStateOf("") }
        var staffId by remember { mutableStateOf("") }
        var staffName by remember { mutableStateOf("") }
        var desig by remember { mutableStateOf("Delivery Assistant") }
        var department by remember { mutableStateOf("Distribution") }
        var depotName by remember { mutableStateOf(state.activeDepot.name) }
        var joinDate by remember { mutableStateOf(today) }
        var salaryStr by remember { mutableStateOf("") }
        var mobile by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("DA") }
        var activeFlag by remember { mutableStateOf("Active") }
        var staffPhoto by remember { mutableStateOf<String?>(null) }
        var pendingDelete by remember { mutableStateOf<AttStaffUser?>(null) }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) staffPhoto = ImageCodec.uriToDataUrl(context, uri)
        }
        fun clearForm() {
          editingUid = ""; staffId = ""; staffName = ""; desig = "Delivery Assistant"
          department = "Distribution"; depotName = state.activeDepot.name; joinDate = today
          salaryStr = ""; mobile = ""; role = "DA"; activeFlag = "Active"; staffPhoto = null
        }
        if (pendingDelete != null) {
          ConfirmDialog("Delete Staff", "Remove ${pendingDelete?.name}?", "Delete", true, { pendingDelete?.let { onDeleteStaff(it.uid) } }, { pendingDelete = null })
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            OutlinedButton(
              onClick = onImportDepotStaff,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_import_staff_btn"),
            ) { Text("Import Active Staff From Depot Users") }
          }
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text(if (editingUid.isBlank()) "Add Attendance Staff" else "Edit Attendance Staff", fontWeight = FontWeight.Bold)
                  if (editingUid.isNotBlank()) {
                    TextButton(onClick = ::clearForm) { Text("Cancel") }
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = staffId, onValueChange = { staffId = it }, label = { Text("Employee ID *") }, singleLine = true, modifier = Modifier.weight(0.9f))
                  OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.weight(1.3f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DropdownField(
                    label = "Designation",
                    selected = desig,
                    options = desigOptions,
                    onSelected = {
                      desig = it
                      role = roleForDesig(it)
                    },
                    modifier = Modifier.weight(1.2f).testTag("att_staff_desig_dropdown"),
                  )
                  DropdownField(
                    label = "Department *",
                    selected = department,
                    options = deptOptions,
                    onSelected = { department = it },
                    modifier = Modifier.weight(1f).testTag("att_staff_dept_dropdown"),
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = depotName, onValueChange = { depotName = it }, label = { Text("Depot") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = salaryStr, onValueChange = { salaryStr = it }, label = { Text("Basic Salary ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DropdownField("Role (Auto)", role, listOf("DA", "ADIC", "DIC"), onSelected = { role = it }, modifier = Modifier.weight(1f))
                  DropdownField("Status", activeFlag, listOf("Active", "Inactive"), onSelected = { activeFlag = it }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DatePickerField("Join Date", joinDate, onDateSelected = { joinDate = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (staffPhoto != null) "Photo Ready ✓" else "Upload Photo")
                  }
                  Button(
                    onClick = {
                      if (staffName.isNotBlank()) {
                        onSaveStaff(
                          AttStaffUser(
                            uid = editingUid,
                            id = staffId,
                            name = staffName,
                            designation = desig,
                            department = department,
                            depot = depotName.ifBlank { state.activeDepot.name },
                            joinDate = joinDate,
                            salary = salaryStr.toDoubleOrNull() ?: 0.0,
                            mobile = mobile,
                            role = role,
                            active = activeFlag == "Active",
                          ),
                          staffPhoto,
                        )
                        clearForm()
                      }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_save_staff_btn"),
                  ) { Text(if (editingUid.isBlank()) "Save Staff" else "Update Staff") }
                }
              }
            }
          }
          items(state.attStaff, key = { it.uid }) { u ->
            val d = deptOf(u)
            val thumbBmp = remember(state.attUserImages[u.uid]) {
              ImageCodec.decodeDataUrl(state.attUserImages[u.uid].orEmpty())
            }
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (thumbBmp != null) {
                  Image(
                    bitmap = thumbBmp,
                    contentDescription = u.name,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).border(0.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                  )
                } else {
                  Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFF94A3B8))
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${u.name} (${u.id})", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    StatusPill(if (u.active) u.role else "Inactive", if (u.active) EmeraldSoft else CrimsonSoft, if (u.active) EmeraldOk else CrimsonErr)
                  }
                  Text("${u.designation} • $d • ৳${Formatters.fmtWhole(u.salary)} • Join: ${ModuleMath.formatPrintDate(u.joinDate).ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onToggleStaffActive(u) }) {
                  Icon(if (u.active) Icons.Rounded.Close else Icons.Rounded.CheckCircle, contentDescription = "Toggle Active")
                }
                IconButton(onClick = {
                  editingUid = u.uid
                  staffId = u.id
                  staffName = u.name
                  desig = if (u.designation in desigOptions) u.designation else "Delivery Assistant"
                  department = deptOf(u)
                  depotName = u.depot.ifBlank { state.activeDepot.name }
                  joinDate = u.joinDate.ifBlank { today }
                  salaryStr = u.salary.toString()
                  mobile = u.mobile
                  role = u.role.ifBlank { roleForDesig(desig) }
                  activeFlag = if (u.active) "Active" else "Inactive"
                }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = { pendingDelete = u }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
              }
            }
          }
        }
      }

      "Holidays" -> AttendanceHolidaysTabContent(
        state = state,
        today = today,
        onSaveHoliday = onSaveHoliday,
        onDeleteHoliday = onDeleteHoliday,
      )

      "Settings" -> AttendanceSettingsTabContent(
        state = state,
        onSaveConfig = onSaveConfig,
        onSaveSignature = onSaveSignature,
      )
    }
  }
}
