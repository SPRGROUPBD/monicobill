package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AttConfig
import com.example.model.AttStaffUser
import com.example.print.PrintHelper
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.MonthFilterBar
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
import com.example.util.Formatters
import com.example.util.ImageCodec
import com.example.util.ModuleMath
import com.example.viewmodel.AppUiState

private val TableBorderColor = Color(0xFFCBD5E1)
private val TableHeaderBg = Color(0xFFF1F5F9)
private val FriBgTint = Color(0x14D97706)
private val HolBgTint = Color(0x149333EA)
private val LetBgTint = Color(0x12D97706)
private val PurpleHol = Color(0xFF9333EA)
private val PurpleSoft = Color(0xFFF3E8FF)
private val BlueTour = Color(0xFF2563EB)
private val BlueSoft = Color(0xFFDBEAFE)

@Composable
private fun TableCell(
  width: Dp,
  height: Dp,
  bg: Color = Color.Transparent,
  align: Alignment = Alignment.Center,
  content: @Composable () -> Unit,
) {
  Box(
    modifier = Modifier
      .width(width)
      .height(height)
      .background(bg)
      .border(0.5.dp, TableBorderColor)
      .padding(horizontal = 3.dp, vertical = 2.dp),
    contentAlignment = align,
  ) {
    content()
  }
}

@Composable
fun AttendanceReportTabContent(
  state: AppUiState,
  ym: String,
  today: String,
  deptFilterOptions: List<String>,
  onMonthChange: (String) -> Unit,
  onJumpEdit1to31: (String) -> Unit,
  reportStaffFor: (String, String) -> List<AttStaffUser>,
  deptOf: (AttStaffUser) -> String,
) {
  val context = LocalContext.current
  var repDeptFilter by remember { mutableStateOf("All") }
  val repStaff = remember(state.attStaff, state.attByDate, ym, repDeptFilter) {
    reportStaffFor(ym, repDeptFilter)
  }
  val days = remember(ym) { ModuleMath.daysInMonth(ym) }
  val holidayMap = remember(state.attHolidays) { state.attHolidays.associate { it.date to it.name } }
  val holidayChips = remember(ym, days, holidayMap) {
    (1..days).mapNotNull { d ->
      val ds = "$ym-${d.toString().padStart(2, '0')}"
      val fri = ModuleMath.isFriday(ds)
      val name = holidayMap[ds].orEmpty().ifBlank { if (fri) "Friday" else "" }
      if (name.isBlank()) null else Triple(d, name, fri)
    }
  }

  val wSl = 34.dp
  val wImg = 48.dp
  val wName = 128.dp
  val wDesig = 102.dp
  val wJoin = 80.dp
  val wStatus = 62.dp
  val wAttLbl = 50.dp
  val wDay = 54.dp
  val wStat = 36.dp
  val wLet = 40.dp
  val subRowH = 28.dp
  val spanRowH = subRowH * 3
  val headerH = 34.dp

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item { MonthFilterBar(ym, onMonthChange) }
    item {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Attendance Report — $ym", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                "${state.activeDepot.name} Depot • Showing ${repStaff.size} staff • Filter: $repDeptFilter",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            DropdownField(
              label = "Department",
              selected = repDeptFilter,
              options = deptFilterOptions,
              onSelected = { repDeptFilter = it },
              modifier = Modifier.weight(1f).testTag("att_report_dept_filter"),
            )
            Button(
              onClick = {
                PrintHelper.printAtt3RowReport(
                  context = context,
                  depotName = state.activeDepot.name,
                  ym = ym,
                  staff = state.attStaff,
                  config = state.attConfig,
                  holidays = state.attHolidays,
                  attByDate = state.attByDate,
                  deptFilter = repDeptFilter,
                  signatures = state.attSignatures,
                  userImages = state.attUserImages,
                )
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("att_print_3row_btn"),
            ) {
              Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(6.dp))
              Text("Print A4")
            }
          }
          if (holidayChips.isNotEmpty()) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              holidayChips.forEach { (day, name, isFri) ->
                StatusPill(
                  text = "$day: $name",
                  bg = if (isFri) AmberSoft else PurpleSoft,
                  fg = if (isFri) AmberWarn else PurpleHol,
                )
              }
            }
          }
        }
      }
    }

    if (repStaff.isEmpty()) {
      item { EmptyStateCard("No Staff", "No attendance data found for $repDeptFilter in $ym.") }
    } else {
      item {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, TableBorderColor),
        ) {
          Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            // Table Header matching Desktop exactly
            Row(modifier = Modifier.background(TableHeaderBg)) {
              TableCell(wSl, headerH) { Text("Sl", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
              TableCell(wImg, headerH) { Text("Image", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
              TableCell(wName, headerH, align = Alignment.CenterStart) { Text("Name", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
              TableCell(wDesig, headerH, align = Alignment.CenterStart) { Text("Designation", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
              TableCell(wJoin, headerH) { Text("Join Date", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
              TableCell(wStatus, headerH) { Text("Status", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
              TableCell(wAttLbl, headerH) { Text("Attend.", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              for (d in 1..days) {
                val ds = "$ym-${d.toString().padStart(2, '0')}"
                val fri = ModuleMath.isFriday(ds)
                val hol = !fri && holidayMap.containsKey(ds)
                val bg = when {
                  fri -> FriBgTint
                  hol -> HolBgTint
                  else -> Color.Transparent
                }
                val fg = when {
                  fri -> AmberWarn
                  hol -> PurpleHol
                  else -> MaterialTheme.colorScheme.onSurface
                }
                TableCell(wDay, headerH, bg = bg) {
                  Text("$d", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
                }
              }
              TableCell(wStat, headerH) { Text("P", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = EmeraldOk) }
              TableCell(wStat, headerH) { Text("A", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CrimsonErr) }
              TableCell(wStat, headerH) { Text("T", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = BlueTour) }
              TableCell(wStat, headerH) { Text("L", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AmberWarn) }
              TableCell(wLet, headerH, bg = LetBgTint) { Text("LET", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = AmberWarn) }
              TableCell(wStat, headerH) { Text("H", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PurpleHol) }
            }

            // Staff 3-row groups (IN / OUT / ATT)
            repStaff.forEachIndexed { idx, u ->
              val st = remember(u, ym, state.attByDate, state.attHolidays, state.attConfig) {
                ModuleMath.computeStaffMonthStats(u, ym, today, state.attConfig, state.attHolidays, state.attByDate)
              }
              val photoBmp = remember(state.attUserImages[u.uid]) {
                ImageCodec.decodeDataUrl(state.attUserImages[u.uid].orEmpty())
              }
              Row {
                // Spanning identity columns
                TableCell(wSl, spanRowH) { Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                TableCell(wImg, spanRowH) {
                  if (photoBmp != null) {
                    Image(
                      bitmap = photoBmp,
                      contentDescription = u.name,
                      modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).border(0.5.dp, TableBorderColor, RoundedCornerShape(6.dp)),
                      contentScale = ContentScale.Crop,
                    )
                  } else {
                    Box(
                      modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFFF1F5F9)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(Icons.Rounded.Person, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(20.dp))
                    }
                  }
                }
                TableCell(wName, spanRowH, align = Alignment.CenterStart) {
                  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(u.name, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    OutlinedButton(
                      onClick = { onJumpEdit1to31(u.uid) },
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                      modifier = Modifier.heightIn(min = 48.dp).testTag("att_edit_1_31_${u.id}"),
                    ) {
                      Text("Edit 1-31", fontSize = 10.sp)
                    }
                  }
                }
                TableCell(wDesig, spanRowH, align = Alignment.CenterStart) {
                  Column {
                    Text(u.designation, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color(0xFF334155))
                    Text(deptOf(u), fontSize = 9.sp, color = Color(0xFF64748B))
                  }
                }
                TableCell(wJoin, spanRowH) {
                  Text(
                    ModuleMath.formatPrintDate(u.joinDate).ifBlank { "-" },
                    fontSize = 9.5.sp,
                    fontFamily = JetBrainsMonoFamily,
                    color = Color(0xFF475569),
                  )
                }
                TableCell(wStatus, spanRowH) {
                  StatusPill(
                    text = if (u.active) "Active" else "Inactive",
                    bg = if (u.active) EmeraldSoft else CrimsonSoft,
                    fg = if (u.active) EmeraldOk else CrimsonErr,
                  )
                }

                // 3 stacked rows: IN / OUT / ATT
                Column {
                  // IN row
                  Row {
                    TableCell(wAttLbl, subRowH) { Text("IN", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = EmeraldOk) }
                    st.cells.forEach { c ->
                      val bg = when {
                        c.isFri -> FriBgTint.copy(alpha = 0.05f)
                        c.isHol -> HolBgTint.copy(alpha = 0.05f)
                        else -> Color.Transparent
                      }
                      TableCell(wDay, subRowH, bg = bg) {
                        Text(
                          text = ModuleMath.formatTime12(c.inTime),
                          fontSize = 8.2.sp,
                          maxLines = 1,
                          fontWeight = if (c.isLate) FontWeight.Bold else FontWeight.Normal,
                          color = if (c.isLate) AmberWarn else Color(0xFF334155),
                        )
                      }
                    }
                    repeat(4) { TableCell(wStat, subRowH) {} }
                    TableCell(wLet, subRowH, bg = LetBgTint) {}
                    TableCell(wStat, subRowH) {}
                  }
                  // OUT row
                  Row {
                    TableCell(wAttLbl, subRowH) { Text("OUT", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = BlueTour) }
                    st.cells.forEach { c ->
                      val bg = when {
                        c.isFri -> FriBgTint.copy(alpha = 0.05f)
                        c.isHol -> HolBgTint.copy(alpha = 0.05f)
                        else -> Color.Transparent
                      }
                      val outTxt = if (c.outTime.isNotBlank()) ModuleMath.formatTime12(c.outTime) else if (c.status == "L") "-" else ""
                      TableCell(wDay, subRowH, bg = bg) {
                        Text(outTxt, fontSize = 8.2.sp, maxLines = 1, color = Color(0xFF334155))
                      }
                    }
                    repeat(4) { TableCell(wStat, subRowH) {} }
                    TableCell(wLet, subRowH, bg = LetBgTint) {}
                    TableCell(wStat, subRowH) {}
                  }
                  // ATT row + monthly summary counts
                  Row {
                    TableCell(wAttLbl, subRowH) { Text("ATT", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF475569)) }
                    st.cells.forEach { c ->
                      val bg = when {
                        c.isFri -> FriBgTint.copy(alpha = 0.05f)
                        c.isHol -> HolBgTint.copy(alpha = 0.05f)
                        else -> Color.Transparent
                      }
                      val (pillBg, pillFg) = when (c.status) {
                        "P" -> EmeraldSoft to EmeraldOk
                        "A" -> CrimsonSoft to CrimsonErr
                        "T" -> BlueSoft to BlueTour
                        "L" -> AmberSoft to AmberWarn
                        "H" -> PurpleSoft to PurpleHol
                        else -> Color.Transparent to Color.Transparent
                      }
                      TableCell(wDay, subRowH, bg = bg) {
                        if (c.status.isNotBlank()) {
                          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                            Box(
                              modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(pillBg)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            ) {
                              Text(c.status, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = pillFg)
                            }
                            if (c.status == "T" && c.image.isNotBlank()) {
                              Icon(Icons.Rounded.PhotoCamera, contentDescription = "Tour Photo", tint = BlueTour, modifier = Modifier.size(9.dp))
                            }
                            if (c.isLate) Text("•", fontSize = 10.sp, fontWeight = FontWeight.Black, color = AmberWarn)
                            if (c.noOutPending) Text("!", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = AmberWarn)
                          }
                        }
                      }
                    }
                    TableCell(wStat, subRowH) { Text("${st.present}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = EmeraldOk) }
                    TableCell(wStat, subRowH) { Text("${st.absent}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = CrimsonErr) }
                    TableCell(wStat, subRowH) { Text("${st.tour}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = BlueTour) }
                    TableCell(wStat, subRowH) { Text("${st.leave}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = AmberWarn) }
                    TableCell(wLet, subRowH, bg = LetBgTint) { Text("${st.lateCount}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = AmberWarn) }
                    TableCell(wStat, subRowH) { Text("${st.holiday}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = PurpleHol) }
                  }
                }
              }
              HorizontalDivider(thickness = 1.5.dp, color = TableBorderColor)
            }
          }
        }
      }
      item {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        ) {
          Text(
            "P=Present (IN+OUT Approved)  •  A=Absent  •  T=Tour  •  L=Leave  •  LET=Late Entry (>${ModuleMath.formatTime12(state.attConfig.lateTime)})  •  H=Holiday  •  ! = OUT Pending  •  Inactive = Previous attendance retained",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }
}

@Composable
fun AttendanceSalaryTabContent(
  state: AppUiState,
  ym: String,
  today: String,
  deptFilterOptions: List<String>,
  onMonthChange: (String) -> Unit,
  reportStaffFor: (String, String) -> List<AttStaffUser>,
  deptOf: (AttStaffUser) -> String,
) {
  val context = LocalContext.current
  var salDeptFilter by remember { mutableStateOf("All") }
  val salStaff = remember(state.attStaff, state.attByDate, ym, salDeptFilter) {
    reportStaffFor(ym, salDeptFilter)
  }
  val days = remember(ym) { ModuleMath.daysInMonth(ym) }
  val statsList = remember(salStaff, ym, state.attByDate, state.attHolidays, state.attConfig) {
    salStaff.map { it to ModuleMath.computeStaffMonthStats(it, ym, today, state.attConfig, state.attHolidays, state.attByDate) }
  }
  val totBasic = statsList.sumOf { it.second.basicSalary }
  val totAbs = statsList.sumOf { it.second.absentDeduction }
  val totLet = statsList.sumOf { it.second.letDeductAmount }
  val totNet = statsList.sumOf { it.second.netSalary }

  val rowH = 38.dp
  val headerH = 36.dp

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item { MonthFilterBar(ym, onMonthChange) }
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DropdownField(
          label = "Department",
          selected = salDeptFilter,
          options = deptFilterOptions,
          onSelected = { salDeptFilter = it },
          modifier = Modifier.weight(1f).testTag("att_salary_dept_filter"),
        )
        Button(
          onClick = {
            PrintHelper.printAttSalarySheet(
              context = context,
              depotName = state.activeDepot.name,
              ym = ym,
              staff = state.attStaff,
              config = state.attConfig,
              holidays = state.attHolidays,
              attByDate = state.attByDate,
              deptFilter = salDeptFilter,
              signatures = state.attSignatures,
            )
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("att_print_salary_btn"),
        ) {
          Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(6.dp))
          Text("Print Sheet")
        }
      }
    }
    item {
      KpiCard("Net Salary Payable ($ym • $salDeptFilter)", "৳${Formatters.fmtWhole(totNet)}", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.fillMaxWidth())
    }
    if (statsList.isEmpty()) {
      item { EmptyStateCard("No Staff", "No staff match $salDeptFilter for $ym.") }
    } else {
      item {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, TableBorderColor),
        ) {
          Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            // 19-Column Header matching Desktop 1:1
            Row(modifier = Modifier.background(TableHeaderBg)) {
              TableCell(32.dp, headerH) { Text("Sl", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(126.dp, headerH, align = Alignment.CenterStart) { Text("Name", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(108.dp, headerH, align = Alignment.CenterStart) { Text("Designation", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(74.dp, headerH, align = Alignment.CenterStart) { Text("Depot", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(76.dp, headerH) { Text("Join Date", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(72.dp, headerH, align = Alignment.CenterEnd) { Text("Basic (৳)", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(66.dp, headerH, align = Alignment.CenterEnd) { Text("Daily Rate", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(44.dp, headerH) { Text("Present", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(42.dp, headerH) { Text("Absent", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(38.dp, headerH) { Text("Tour", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(40.dp, headerH) { Text("Leave", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(40.dp, headerH, bg = LetBgTint) { Text("LET", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AmberWarn) }
              TableCell(44.dp, headerH) { Text("Holiday", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(38.dp, headerH) { Text("Days", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(74.dp, headerH, align = Alignment.CenterEnd) { Text("Abs Ded (৳)", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(84.dp, headerH, bg = LetBgTint, align = Alignment.CenterEnd) { Text("LET Ded (৳)", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = AmberWarn) }
              TableCell(82.dp, headerH, align = Alignment.CenterEnd) { Text("Net Salary", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
              TableCell(58.dp, headerH) { Text("Received", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
              TableCell(72.dp, headerH) { Text("Signature", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
            }

            statsList.forEachIndexed { idx, (u, s) ->
              Row {
                TableCell(32.dp, rowH) { Text("${idx + 1}", fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                TableCell(126.dp, rowH, align = Alignment.CenterStart) {
                  Text(u.name, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TableCell(108.dp, rowH, align = Alignment.CenterStart) {
                  Column {
                    Text(u.designation, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFF475569))
                    Text(deptOf(u), fontSize = 8.5.sp, color = Color(0xFF64748B))
                  }
                }
                TableCell(74.dp, rowH, align = Alignment.CenterStart) {
                  Text(u.depot.ifBlank { state.activeDepot.name }, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TableCell(76.dp, rowH) { Text(ModuleMath.formatPrintDate(u.joinDate).ifBlank { "-" }, fontSize = 9.sp, fontFamily = JetBrainsMonoFamily) }
                TableCell(72.dp, rowH, align = Alignment.CenterEnd) { Text("৳${Formatters.fmtWhole(s.basicSalary)}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily) }
                TableCell(66.dp, rowH, align = Alignment.CenterEnd) { Text("৳${Formatters.fmtWhole(s.dailyRate)}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily) }
                TableCell(44.dp, rowH) { Text("${s.present}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = EmeraldOk) }
                TableCell(42.dp, rowH) { Text("${s.absent}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = CrimsonErr) }
                TableCell(38.dp, rowH) { Text("${s.tour}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = BlueTour) }
                TableCell(40.dp, rowH) { Text("${s.leave}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = AmberWarn) }
                TableCell(40.dp, rowH, bg = LetBgTint) { Text("${s.lateCount}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = AmberWarn) }
                TableCell(44.dp, rowH) { Text("${s.holiday}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = PurpleHol) }
                TableCell(38.dp, rowH) { Text("$days", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily) }
                TableCell(74.dp, rowH, align = Alignment.CenterEnd) { Text("৳${Formatters.fmtWhole(s.absentDeduction)}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, color = CrimsonErr) }
                TableCell(84.dp, rowH, bg = LetBgTint, align = Alignment.CenterEnd) {
                  Column(horizontalAlignment = Alignment.End) {
                    Text("৳${Formatters.fmtWhole(s.letDeductAmount)}", fontSize = 9.5.sp, fontFamily = JetBrainsMonoFamily, color = AmberWarn)
                    Text("${s.letDeductDays} day(s)", fontSize = 8.sp, color = Color(0xFF64748B))
                  }
                }
                TableCell(82.dp, rowH, align = Alignment.CenterEnd) {
                  Text("৳${Formatters.fmtWhole(s.netSalary)}", fontSize = 10.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, color = EmeraldOk)
                }
                TableCell(58.dp, rowH) {}
                TableCell(72.dp, rowH) {}
              }
            }

            // TOTAL Footer Row matching Desktop 1:1
            Row(modifier = Modifier.background(TableHeaderBg)) {
              TableCell(416.dp, 34.dp, align = Alignment.CenterEnd) {
                Text("TOTAL", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
              }
              TableCell(72.dp, 34.dp, align = Alignment.CenterEnd) {
                Text("৳${Formatters.fmtWhole(totBasic)}", fontSize = 9.8.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, color = EmeraldOk)
              }
              TableCell(352.dp, 34.dp) {}
              TableCell(74.dp, 34.dp, align = Alignment.CenterEnd) {
                Text("৳${Formatters.fmtWhole(totAbs)}", fontSize = 9.8.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, color = CrimsonErr)
              }
              TableCell(84.dp, 34.dp, bg = LetBgTint, align = Alignment.CenterEnd) {
                Text("৳${Formatters.fmtWhole(totLet)}", fontSize = 9.8.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, color = AmberWarn)
              }
              TableCell(82.dp, 34.dp, align = Alignment.CenterEnd) {
                Text("৳${Formatters.fmtWhole(totNet)}", fontSize = 10.5.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.ExtraBold, color = EmeraldOk)
              }
              TableCell(130.dp, 34.dp) {}
            }
          }
        }
      }
      item {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = AmberSoft.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.25f)),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              "LET Rule: Every 3 LET = 1 Day Salary Deduction  |  Daily Rate = Basic / $days  |  Net = Basic - Absent Deduct - LET Deduct",
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = NavyPrimary,
            )
            Text(
              "Present = IN + OUT Both Approved  |  Leave = No OUT Required  |  Office End: ${ModuleMath.formatTime12(state.attConfig.endTime)}  |  After ${ModuleMath.formatTime12(state.attConfig.lateTime)} = LET  |  Checkout unlocks at ${ModuleMath.formatTime12(state.attConfig.checkoutUnlockTime)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
fun AttendanceHolidaysTabContent(
  state: AppUiState,
  today: String,
  onSaveHoliday: (String, String) -> Unit,
  onDeleteHoliday: (String) -> Unit,
) {
  var holDate by remember { mutableStateOf(today) }
  var holName by remember { mutableStateOf("") }
  val sortedHolidays = remember(state.attHolidays) { state.attHolidays.sortedBy { it.date } }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Add / Update Holiday", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          DatePickerField("Holiday Date *", holDate, onDateSelected = { holDate = it }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = holName, onValueChange = { holName = it }, label = { Text("Holiday Name *") }, placeholder = { Text("Eid / Victory Day...") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              if (holName.isNotBlank()) {
                onSaveHoliday(holDate, holName.trim())
                holName = ""
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("att_save_holiday_btn"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.size(6.dp))
            Text("Save Holiday")
          }
        }
      }
    }
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Configured Holidays (${sortedHolidays.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("Fridays are marked as weekly holidays automatically.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (sortedHolidays.isEmpty()) {
            EmptyStateCard("No Custom Holidays", "Add Eid or Govt holidays above.")
          } else {
            sortedHolidays.forEach { h ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(h.name, fontWeight = FontWeight.SemiBold)
                  Text(ModuleMath.formatPrintDate(h.date), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDeleteHoliday(h.date) }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete Holiday", tint = CrimsonErr)
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
          }
        }
      }
    }
  }
}

@Composable
fun AttendanceSettingsTabContent(
  state: AppUiState,
  onSaveConfig: (AttConfig) -> Unit,
  onSaveSignature: (String, String) -> Unit,
) {
  val context = LocalContext.current
  var startTime by remember(state.attConfig) { mutableStateOf(state.attConfig.startTime) }
  var lateTime by remember(state.attConfig) { mutableStateOf(state.attConfig.lateTime) }
  var endTime by remember(state.attConfig) { mutableStateOf(state.attConfig.endTime) }
  var unlockTime by remember(state.attConfig) { mutableStateOf(state.attConfig.checkoutUnlockTime) }
  var sigTarget by remember { mutableStateOf("dic") }
  val sigPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) ImageCodec.uriToDataUrl(context, uri, 360, 85)?.let { onSaveSignature(sigTarget, it) }
  }
  val dicBmp = remember(state.attSignatures["dic"]) { ImageCodec.decodeDataUrl(state.attSignatures["dic"].orEmpty()) }
  val rsmBmp = remember(state.attSignatures["rsm"]) { ImageCodec.decodeDataUrl(state.attSignatures["rsm"].orEmpty()) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Office Time Configuration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Office Start") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = lateTime, onValueChange = { lateTime = it }, label = { Text("Late Cutoff") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("Office End") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = unlockTime, onValueChange = { unlockTime = it }, label = { Text("Check-Out Unlock") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { onSaveConfig(AttConfig(startTime, lateTime, endTime, unlockTime)) },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Save Time Config") }
            OutlinedButton(
              onClick = {
                startTime = "08:30"; lateTime = "09:10"; endTime = "19:00"; unlockTime = "19:00"
                onSaveConfig(AttConfig("08:30", "09:10", "19:00", "19:00"))
              },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("att_settings_reset_btn"),
            ) { Text("Reset Defaults") }
          }
        }
      }
    }

    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Report & Salary Signatures", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // DIC Signature Card
            Column(
              modifier = Modifier
                .weight(1f)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .padding(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("DIC Signature", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
              Box(
                modifier = Modifier.fillMaxWidth().height(54.dp).background(Color(0xFFF8FAFC), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
              ) {
                if (dicBmp != null) {
                  Image(bitmap = dicBmp, contentDescription = "DIC Signature", modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                } else {
                  Text("Not Uploaded", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                  onClick = { sigTarget = "dic"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  contentPadding = PaddingValues(horizontal = 6.dp),
                ) { Text("Upload", fontSize = 11.sp) }
                if (dicBmp != null) {
                  OutlinedButton(
                    onClick = { onSaveSignature("dic", "") },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonErr),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("att_remove_dic_sig"),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                  ) { Text("Del", fontSize = 11.sp) }
                }
              }
            }
            // RSM Signature Card
            Column(
              modifier = Modifier
                .weight(1f)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .padding(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("RSM Signature", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
              Box(
                modifier = Modifier.fillMaxWidth().height(54.dp).background(Color(0xFFF8FAFC), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
              ) {
                if (rsmBmp != null) {
                  Image(bitmap = rsmBmp, contentDescription = "RSM Signature", modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                } else {
                  Text("Not Uploaded", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                  onClick = { sigTarget = "rsm"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  contentPadding = PaddingValues(horizontal = 6.dp),
                ) { Text("Upload", fontSize = 11.sp) }
                if (rsmBmp != null) {
                  OutlinedButton(
                    onClick = { onSaveSignature("rsm", "") },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonErr),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("att_remove_rsm_sig"),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                  ) { Text("Del", fontSize = 11.sp) }
                }
              }
            }
          }

          // Live 4-Column Print Footer Preview matching Desktop 1:1
          Text("Live Print Footer Preview", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
              .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(
              Triple("Prepared by\nDepot In-Charge", dicBmp, true),
              Triple("Rechecked by\nRSM/Sr.RSM", rsmBmp, true),
              Triple("Recommended by", null, false),
              Triple("Approved by", null, false),
            ).forEach { (label, bmp, _) ->
              Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.height(30.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                  if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = label, modifier = Modifier.height(26.dp), contentScale = ContentScale.Fit)
                  }
                }
                HorizontalDivider(color = Color(0xFF334155), thickness = 1.dp)
                Text(label, fontSize = 8.sp, textAlign = TextAlign.Center, lineHeight = 10.sp, modifier = Modifier.padding(top = 2.dp))
              }
            }
          }
        }
      }
    }
  }
}
