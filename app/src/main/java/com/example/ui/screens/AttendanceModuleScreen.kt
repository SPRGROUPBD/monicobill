package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Schedule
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
import com.example.model.AttConfig
import com.example.model.AttDayRecord
import com.example.model.AttStaffUser
import com.example.print.PrintHelper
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
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.JetBrainsMonoFamily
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
    listOf("Overview", "Entry", "Approvals", "Records", "Report", "Salary", "Staff", "Settings")
  }
  var activeSubTab by remember { mutableStateOf("Overview") }

  val activeStaff = remember(state.attStaff) { state.attStaff.filter { it.active } }
  val holidayMap = remember(state.attHolidays) { state.attHolidays.associate { it.date to it.name } }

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
        val label = if (tab == "Approvals" && pendingApprovals.isNotEmpty()) "Approvals (${pendingApprovals.size})" else tab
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
          verticalArrangement = Arrangement.spacedBy(12.dp),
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Active Staff", "${activeStaff.size}", Icons.Rounded.People, IndigoInfo, Modifier.weight(1f))
              KpiCard("Present Today", "${todayCounts[0]}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Tour / Leave", "${todayCounts[1]}T / ${todayCounts[2]}L", Icons.Rounded.EventAvailable, AmberWarn, Modifier.weight(1f))
              KpiCard("Pending Appr.", "${pendingApprovals.size}", Icons.Rounded.Schedule, CrimsonErr, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { activeSubTab = "Entry" },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
              ) { Text("Mark Attendance") }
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
              ) { Text("Self Check-IN") }
            }
          }
          item { SectionHeader("Today's Status ($today)", Icons.Rounded.History, NavyPrimary) }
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
                    Text("${u.designation} • IN: ${c.inTime.ifBlank { "-" }}  OUT: ${c.outTime.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  StatusPill(c.status.ifBlank { "-" }, bg, fg)
                }
              }
            }
          }
        }
      }

      "Entry" -> {
        var entryDate by remember { mutableStateOf(today) }
        val staffLabels = remember(activeStaff) { activeStaff.map { "${it.name} (${it.id})" } }
        var selectedIdx by remember(activeStaff) { mutableStateOf(0) }
        var status by remember { mutableStateOf("P") }
        var inTime by remember { mutableStateOf(state.attConfig.startTime) }
        var outTime by remember { mutableStateOf(state.attConfig.endTime) }
        var locNote by remember { mutableStateOf("") }
        var tourPhoto by remember { mutableStateOf("") }
        var bulkMode by remember { mutableStateOf(false) }
        val bulkStatuses = remember(entryDate, activeStaff) {
          mutableStateMapOf<String, String>().apply {
            activeStaff.forEach { put(it.uid, state.attByDate[entryDate]?.get(it.uid)?.status ?: "P") }
          }
        }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) tourPhoto = ImageCodec.uriToDataUrl(context, uri).orEmpty()
        }

        // Monthly 1-31 grid editor for selected staff
        var showMonthlyModal by remember { mutableStateOf(false) }
        val monthGrid = remember(ym, selectedIdx, state.attByDate, showMonthlyModal) {
          mutableStateMapOf<String, String>().apply {
            val staff = activeStaff.getOrNull(selectedIdx)
            if (staff != null) {
              val days = ModuleMath.daysInMonth(ym)
              for (d in 1..days) {
                val ds = "$ym-${d.toString().padStart(2, '0')}"
                put(ds, ModuleMath.resolveAttCell(staff, ds, d, today, state.attConfig, holidayMap, state.attByDate).status.ifBlank { "P" })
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
                  DropdownField("Status", status, listOf("P", "A", "T", "L", "H"), onSelected = { status = it }, modifier = Modifier.fillMaxWidth())
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = inTime, onValueChange = { inTime = it }, label = { Text("IN (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = outTime, onValueChange = { outTime = it }, label = { Text("OUT (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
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
                  Button(
                    onClick = {
                      val staff = activeStaff.getOrNull(selectedIdx) ?: return@Button
                      onSaveDayRecord(
                        AttDayRecord(
                          date = entryDate,
                          uid = staff.uid,
                          status = status,
                          approved = true,
                          inTime = if (status in listOf("A", "L", "H")) "" else inTime,
                          outTime = if (status in listOf("A", "L", "H")) "" else outTime,
                          inLocation = locNote,
                          image = tourPhoto,
                        ),
                      )
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_save_single_btn"),
                  ) { Text("Save Attendance") }
                  OutlinedButton(
                    onClick = { showMonthlyModal = !showMonthlyModal },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                  ) { Text(if (showMonthlyModal) "Hide Monthly 1–31 Grid" else "Open Monthly 1–31 Matrix ($ym)") }
                }
              }
            }
            if (showMonthlyModal && activeStaff.isNotEmpty()) {
              val chosen = activeStaff.getOrNull(selectedIdx)!!
              item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.5f))) {
                  Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Monthly 1–31 Editor: ${chosen.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      listOf("P", "T", "L", "H").forEach { code ->
                        OutlinedButton(
                          onClick = { monthGrid.keys.forEach { ds -> if (!ModuleMath.isFriday(ds) && !holidayMap.containsKey(ds)) monthGrid[ds] = code } },
                          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("All $code") }
                      }
                    }
                    monthGrid.keys.sorted().chunked(4).forEach { rowDays ->
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        rowDays.forEach { ds ->
                          val curCode = monthGrid[ds] ?: "P"
                          Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                              .weight(1f)
                              .heightIn(min = 48.dp)
                              .clickable {
                                val next = when (curCode) {
                                  "P" -> "T"; "T" -> "L"; "L" -> "A"; "A" -> "H"; else -> "P"
                                }
                                monthGrid[ds] = next
                              },
                          ) {
                            Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                              Text(ds.takeLast(2), style = MaterialTheme.typography.labelSmall)
                              Text(curCode, fontWeight = FontWeight.Bold, color = NavyPrimary)
                            }
                          }
                        }
                        repeat(4 - rowDays.size) { Spacer(Modifier.weight(1f)) }
                      }
                    }
                    Button(
                      onClick = {
                        val batch = monthGrid.entries.map { (ds, stCode) ->
                          AttDayRecord(
                            date = ds,
                            uid = chosen.uid,
                            status = stCode,
                            approved = true,
                            inTime = if (stCode in listOf("P", "T")) state.attConfig.startTime else "",
                            outTime = if (stCode in listOf("P", "T")) state.attConfig.endTime else "",
                          )
                        }
                        onSaveMonthlyGrid(batch)
                        showMonthlyModal = false
                      },
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Save Monthly Grid") }
                  }
                }
              }
            }
          } else {
            items(activeStaff, key = { it.uid }) { u ->
              val st = bulkStatuses[u.uid] ?: "P"
              Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(u.name, fontWeight = FontWeight.Bold)
                    Text(u.id, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("P", "T", "L", "A").forEach { code ->
                      FilterChip(
                        selected = st == code,
                        onClick = { bulkStatuses[u.uid] = code },
                        label = { Text(code) },
                        modifier = Modifier.heightIn(min = 48.dp),
                      )
                    }
                  }
                }
              }
            }
            item {
              Button(
                onClick = {
                  val list = activeStaff.map { u ->
                    val code = bulkStatuses[u.uid] ?: "P"
                    AttDayRecord(
                      date = entryDate,
                      uid = u.uid,
                      status = code,
                      approved = true,
                      inTime = if (code in listOf("P", "T")) state.attConfig.startTime else "",
                      outTime = if (code in listOf("P", "T")) state.attConfig.endTime else "",
                    )
                  }
                  onSaveBulkDay(entryDate, list)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_save_bulk_btn"),
              ) { Text("Save All (${activeStaff.size}) for $entryDate") }
            }
          }
        }
      }

      "Approvals" -> {
        val staffById = remember(state.attStaff) { state.attStaff.associateBy { it.uid } }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item { SectionHeader("Pending Self Check-In / Tour Approvals (${pendingApprovals.size})", Icons.Rounded.Schedule, AmberWarn) }
          if (pendingApprovals.isEmpty()) {
            item { EmptyStateCard("All Caught Up", "No pending attendance requests awaiting approval.") }
          } else {
            items(pendingApprovals, key = { "${it.date}_${it.uid}" }) { rec ->
              val name = staffById[rec.uid]?.name ?: rec.uid
              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("$name • ${rec.date}", fontWeight = FontWeight.Bold)
                    StatusPill(rec.status, AmberSoft, AmberWarn)
                  }
                  Text("IN: ${rec.inTime} (${rec.inLocation.ifBlank { "-" }})", style = MaterialTheme.typography.bodySmall)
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
        val allRows = remember(state.attByDate, search, staffById) {
          state.attByDate.entries.flatMap { (d, map) ->
            map.values.map { it.copy(date = d) }
          }.filter {
            val sName = staffById[it.uid]?.name ?: it.uid
            search.isBlank() || sName.contains(search, true) || it.date.contains(search, true) || it.status.equals(search, true)
          }.sortedByDescending { it.date }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item { OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search staff / date / status") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
          if (allRows.isEmpty()) {
            item { EmptyStateCard("No Records", "Mark attendance to see logs here.") }
          } else {
            items(allRows, key = { "${it.date}_${it.uid}" }) { rec ->
              val name = staffById[rec.uid]?.name ?: rec.uid
              Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("$name (${rec.date})", fontWeight = FontWeight.Bold)
                    Text("Status: ${rec.status} • IN ${rec.inTime.ifBlank { "-" }} • OUT ${rec.outTime.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

      "Report" -> {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item { MonthFilterBar(ym, onMonthChange) }
          item {
            Button(
              onClick = { PrintHelper.printAtt3RowReport(context, state.activeDepot.name, ym, state.attStaff, state.attConfig, state.attHolidays, state.attByDate) },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_print_3row_btn"),
            ) {
              Icon(Icons.Rounded.Print, contentDescription = null)
              Spacer(Modifier.size(8.dp))
              Text("Print Monthly 3-Row Report (IN/OUT/ATT)")
            }
          }
          items(activeStaff, key = { it.uid }) { u ->
            val st = remember(u, ym, state.attByDate, state.attHolidays, state.attConfig) {
              ModuleMath.computeStaffMonthStats(u, ym, today, state.attConfig, state.attHolidays, state.attByDate)
            }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${u.name} (${u.id})", fontWeight = FontWeight.Bold)
                Text("P: ${st.present} • T: ${st.tour} • L: ${st.leave} • H: ${st.holiday} • A: ${st.absent} • LET: ${st.lateCount}", style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  st.cells.forEach { c ->
                    Box(
                      modifier = Modifier
                        .size(width = 36.dp, height = 44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (c.isLate) AmberSoft else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${c.day}", style = MaterialTheme.typography.labelSmall)
                        Text(c.status.ifBlank { "-" }, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      "Salary" -> {
        val totalNet = remember(activeStaff, ym, state.attByDate, state.attHolidays, state.attConfig) {
          activeStaff.sumOf { ModuleMath.computeStaffMonthStats(it, ym, today, state.attConfig, state.attHolidays, state.attByDate).netSalary }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item { MonthFilterBar(ym, onMonthChange) }
          item { KpiCard("Net Salary Payable ($ym)", "৳${Formatters.fmtWhole(totalNet)}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.fillMaxWidth()) }
          item {
            Button(
              onClick = { PrintHelper.printAttSalarySheet(context, state.activeDepot.name, ym, state.attStaff, state.attConfig, state.attHolidays, state.attByDate) },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_print_salary_btn"),
            ) {
              Icon(Icons.Rounded.Print, contentDescription = null)
              Spacer(Modifier.size(8.dp))
              Text("Print Monthly Salary Sheet (A4 Landscape)")
            }
          }
          items(activeStaff, key = { it.uid }) { u ->
            val st = remember(u, ym, state.attByDate, state.attHolidays, state.attConfig) {
              ModuleMath.computeStaffMonthStats(u, ym, today, state.attConfig, state.attHolidays, state.attByDate)
            }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${u.name} (${u.id})", fontWeight = FontWeight.Bold)
                  Text("৳${Formatters.fmtWhole(st.netSalary)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = EmeraldOk, fontWeight = FontWeight.Bold)
                }
                Text("Basic: ৳${Formatters.fmtWhole(st.basicSalary)} • Abs Ded: ৳${Formatters.fmtWhole(st.absentDeduction)} (${st.absent}d) • Late Ded: ৳${Formatters.fmtWhole(st.letDeductAmount)} (${st.lateCount}/3=${st.letDeductDays}d)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }

      "Staff" -> {
        var editingUid by remember { mutableStateOf("") }
        var staffId by remember { mutableStateOf("") }
        var staffName by remember { mutableStateOf("") }
        var desig by remember { mutableStateOf("Delivery Assistant") }
        var joinDate by remember { mutableStateOf(today) }
        var salaryStr by remember { mutableStateOf("") }
        var mobile by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("DA") }
        var staffPhoto by remember { mutableStateOf<String?>(null) }
        var pendingDelete by remember { mutableStateOf<AttStaffUser?>(null) }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) staffPhoto = ImageCodec.uriToDataUrl(context, uri)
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
                Text(if (editingUid.isBlank()) "Add Staff Profile" else "Edit Staff Profile", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = staffId, onValueChange = { staffId = it }, label = { Text("Staff ID") }, singleLine = true, modifier = Modifier.weight(0.9f))
                  OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.weight(1.3f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = salaryStr, onValueChange = { salaryStr = it }, label = { Text("Basic Salary ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true, modifier = Modifier.weight(1f))
                  DropdownField("Role", role, listOf("DA", "ADIC", "DIC"), onSelected = { role = it }, modifier = Modifier.weight(0.9f))
                }
                DatePickerField("Join Date", joinDate, onDateSelected = { joinDate = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (staffPhoto != null) "Photo Ready ✓" else "Upload Photo")
                  }
                  Button(
                    onClick = {
                      if (staffName.isNotBlank()) {
                        onSaveStaff(
                          AttStaffUser(uid = editingUid, id = staffId, name = staffName, designation = desig, depot = state.activeDepot.name, joinDate = joinDate, salary = salaryStr.toDoubleOrNull() ?: 0.0, mobile = mobile, role = role, active = true),
                          staffPhoto,
                        )
                        editingUid = ""; staffId = ""; staffName = ""; salaryStr = ""; mobile = ""; staffPhoto = null
                      }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_save_staff_btn"),
                  ) { Text(if (editingUid.isBlank()) "Save Staff" else "Update") }
                }
              }
            }
          }
          items(state.attStaff, key = { it.uid }) { u ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${u.name} (${u.id})", fontWeight = FontWeight.Bold)
                    StatusPill(if (u.active) u.role else "Inactive", if (u.active) EmeraldSoft else CrimsonSoft, if (u.active) EmeraldOk else CrimsonErr)
                  }
                  Text("${u.designation} • ৳${Formatters.fmtWhole(u.salary)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onToggleStaffActive(u) }) {
                  Icon(if (u.active) Icons.Rounded.Close else Icons.Rounded.CheckCircle, contentDescription = "Toggle Active")
                }
                IconButton(onClick = {
                  editingUid = u.uid; staffId = u.id; staffName = u.name; desig = u.designation; joinDate = u.joinDate.ifBlank { today }; salaryStr = u.salary.toString(); mobile = u.mobile; role = u.role
                }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = { pendingDelete = u }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
              }
            }
          }
        }
      }

      "Settings" -> {
        var startTime by remember(state.attConfig) { mutableStateOf(state.attConfig.startTime) }
        var lateTime by remember(state.attConfig) { mutableStateOf(state.attConfig.lateTime) }
        var endTime by remember(state.attConfig) { mutableStateOf(state.attConfig.endTime) }
        var unlockTime by remember(state.attConfig) { mutableStateOf(state.attConfig.checkoutUnlockTime) }
        var holDate by remember { mutableStateOf(today) }
        var holName by remember { mutableStateOf("") }
        var sigTarget by remember { mutableStateOf("dic") }
        val sigPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) ImageCodec.uriToDataUrl(context, uri, 360, 85)?.let { onSaveSignature(sigTarget, it) }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Office Timing Thresholds", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Start Time") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = lateTime, onValueChange = { lateTime = it }, label = { Text("Late Cutoff") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("End Time") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = unlockTime, onValueChange = { unlockTime = it }, label = { Text("Checkout Unlock") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(
                  onClick = { onSaveConfig(AttConfig(startTime, lateTime, endTime, unlockTime)) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Save Time Config") }
              }
            }
          }
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Govt Holidays", fontWeight = FontWeight.Bold)
                DatePickerField("Holiday Date", holDate, onDateSelected = { holDate = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = holName, onValueChange = { holName = it }, label = { Text("Holiday Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                  onClick = { if (holName.isNotBlank()) { onSaveHoliday(holDate, holName); holName = "" } },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null)
                  Spacer(Modifier.size(6.dp))
                  Text("Add Holiday")
                }
                state.attHolidays.forEach { h ->
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${h.date} — ${h.name}", style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { onDeleteHoliday(h.date) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
                  }
                }
              }
            }
          }
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Report Signatures (DIC & RSM)", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { sigTarget = "dic"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) { Text(if (state.attSignatures["dic"].isNullOrBlank()) "Upload DIC Sign" else "DIC Sign ✓") }
                  OutlinedButton(
                    onClick = { sigTarget = "rsm"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) { Text(if (state.attSignatures["rsm"].isNullOrBlank()) "Upload RSM Sign" else "RSM Sign ✓") }
                }
              }
            }
          }
        }
      }
    }
  }
}
