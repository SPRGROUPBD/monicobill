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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DinnerBill
import com.example.model.HsabBill
import com.example.model.HsabRow
import com.example.print.PrintHelper
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CyanIou
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

private val dinnerStaffDefaults = listOf("Md Sajjad Ahmed", "Md Shihab Hasan")

@Composable
fun OfficeDinnerScreen(
  state: AppUiState,
  onSave: (DinnerBill) -> Unit,
  onStartEdit: (DinnerBill) -> Unit,
  onCancelEdit: () -> Unit,
  onDelete: (String) -> Unit,
) {
  val context = LocalContext.current
  val staffOptions = remember(state.users) {
    (dinnerStaffDefaults + state.users.filter { it.isActive }.map { it.name.trim() }.filter { it.isNotEmpty() }).distinct()
  }

  val editing = state.editingDinner
  var name by remember(editing) { mutableStateOf(editing?.name ?: staffOptions.first()) }
  var date by remember(editing) { mutableStateOf(editing?.date ?: Formatters.todayIso()) }
  var location by remember(editing) { mutableStateOf(editing?.location ?: "Kushtia") }
  var purpose by remember(editing) { mutableStateOf(editing?.purpose ?: "") }
  var personsText by remember(editing) { mutableStateOf(editing?.persons?.let { Formatters.fmtWhole(it) } ?: "1") }
  var costText by remember(editing) { mutableStateOf(editing?.cost?.toString() ?: "0") }
  var remarks by remember(editing) { mutableStateOf(editing?.remarks ?: "") }
  var search by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<DinnerBill?>(null) }

  val persons = personsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
  val cost = costText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
  val total = persons * cost

  val filtered = remember(state.dinnerBills, search) {
    val q = search.trim().lowercase()
    state.dinnerBills.filter {
      q.isEmpty() || it.name.lowercase().contains(q) || it.location.lowercase().contains(q) || it.purpose.lowercase().contains(q)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("office_dinner_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (editing != null) AmberWarn else MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.DinnerDining, contentDescription = null, tint = AmberWarn)
              Text(
                if (editing == null) "New Dinner Bill" else "Edit Dinner Bill",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary,
              )
            }
            if (editing != null) {
              OutlinedButton(onClick = onCancelEdit) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel")
              }
            }
          }

          DropdownField("Employee Name", name, staffOptions, { name = it }, Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("Bill Date", date, { date = it }, Modifier.weight(1f))
            OutlinedTextField(location, { location = it }, label = { Text("Location / Venue") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(purpose, { purpose = it }, label = { Text("Purpose") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = personsText,
              onValueChange = { personsText = it },
              label = { Text("No of Persons") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = costText,
              onValueChange = { costText = it },
              label = { Text("Cost / Person (Tk)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
          }

          Surface(shape = RoundedCornerShape(12.dp), color = AmberSoft, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Grand Total", style = MaterialTheme.typography.labelMedium, color = AmberWarn)
                Text(Formatters.takaInWords(total), style = MaterialTheme.typography.bodySmall, color = AmberWarn.copy(alpha = 0.85f))
              }
              Text("৳${Formatters.fmtMoney(total)}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = AmberWarn)
            }
          }

          OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

          Button(
            onClick = {
              onSave(
                DinnerBill(
                  id = editing?.id.orEmpty(),
                  name = name,
                  date = date,
                  location = location.trim(),
                  purpose = purpose.trim(),
                  persons = persons,
                  cost = cost,
                  total = total,
                  remarks = remarks.trim(),
                  timestamp = editing?.timestamp ?: 0L,
                ),
              )
              if (editing == null) {
                purpose = ""; personsText = "1"; costText = "0"; remarks = ""
              }
            },
            enabled = !state.isBusy && persons > 0 && cost > 0,
            colors = ButtonDefaults.buttonColors(containerColor = AmberWarn),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_dinner_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (editing == null) "Save Dinner Bill" else "Update Dinner Bill")
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        label = { Text("Search Dinner Bills") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    item { SectionHeader("Saved Dinner Bills (${filtered.size})", Icons.Rounded.DinnerDining, NavyPrimary) }

    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Dinner Bills Found", "Save your first dinner voucher above.") }
    } else {
      items(filtered, key = { it.id }) { b ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(b.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("${Formatters.fmtDateDisplay(b.date)} • ${b.location.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("${Formatters.fmtWhole(b.persons)} persons × ৳${Formatters.fmtMoney(b.cost)}${if (b.purpose.isNotBlank()) " • ${b.purpose}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("৳${Formatters.fmtMoney(b.total)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = AmberWarn)
              Row {
                IconButton(onClick = { onStartEdit(b) }) {
                  Icon(Icons.Rounded.Edit, contentDescription = "Edit dinner bill", tint = AmberWarn)
                }
                IconButton(onClick = { PrintHelper.printDinnerBill(context, b) }) {
                  Icon(Icons.Rounded.Print, contentDescription = "Print dinner bill", tint = NavyPrimary)
                }
                IconButton(onClick = { deleteTarget = b }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete dinner bill", tint = CrimsonErr)
                }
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
      title = "Delete Dinner Bill",
      message = "Delete dinner bill for ${b.name} (${Formatters.fmtDateDisplay(b.date)})?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDelete(b.id) },
      onDismiss = { deleteTarget = null },
    )
  }
}

@Composable
fun OfficeHsabScreen(
  state: AppUiState,
  onLoadHolidays: (Int) -> Unit,
  onSave: (HsabBill) -> Unit,
  onStartEdit: (HsabBill) -> Unit,
  onCancelEdit: () -> Unit,
  onDelete: (String) -> Unit,
) {
  val context = LocalContext.current
  val staffOptions = remember(state.users) {
    (dinnerStaffDefaults + state.users.filter { it.isActive }.map { it.name.trim() }.filter { it.isNotEmpty() }).distinct()
  }
  val designations = listOf("DIC", "ADIC", "Other")
  fun defaultRate(desig: String): Double = when (desig) {
    "DIC" -> 350.0
    "ADIC" -> 250.0
    else -> 0.0
  }

  val editing = state.editingHsab
  var name by remember(editing) { mutableStateOf(editing?.name ?: staffOptions.first()) }
  var designation by remember(editing) { mutableStateOf(editing?.designation ?: "DIC") }
  var department by remember(editing) { mutableStateOf(editing?.department ?: "Distribution") }
  var billDate by remember(editing) { mutableStateOf(editing?.date ?: Formatters.todayIso()) }
  val rows = remember(editing) {
    mutableStateListOf<HsabRow>().apply {
      if (editing != null && editing.rows.isNotEmpty()) {
        addAll(editing.rows)
      } else {
        add(HsabRow(date = Formatters.todayIso(), holidayName = "", history = "", rate = 350.0, days = 1.0))
      }
    }
  }
  var search by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<HsabBill?>(null) }

  val yearInt = billDate.substringBefore("-").toIntOrNull() ?: 2026
  LaunchedEffect(yearInt) { onLoadHolidays(yearInt) }

  val billNo = editing?.billNo?.takeIf { it.isNotBlank() } ?: remember(billDate, state.hsabBills) {
    Formatters.generateHsabBillNo(billDate, state.hsabBills)
  }
  val (yr, mo) = Formatters.extractYearMonth(billDate)
  val monthLabel = Formatters.fmtMonthFromYm("$yr-$mo")
  val grandTotal = rows.sumOf { it.total }

  fun resolveHolidayName(dateIso: String): String {
    val y = dateIso.substringBefore("-").toIntOrNull() ?: yearInt
    onLoadHolidays(y)
    if (Formatters.isFriday(dateIso)) return "Weekly Holiday (Friday)"
    val hit = state.holidaysByYear[y].orEmpty().firstOrNull { it.date == dateIso }
    return hit?.name ?: "Other Holiday"
  }

  val filtered = remember(state.hsabBills, search) {
    val q = search.trim().lowercase()
    state.hsabBills.filter {
      q.isEmpty() || it.name.lowercase().contains(q) || it.billNo.lowercase().contains(q) || it.month.lowercase().contains(q)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("office_hsab_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (editing != null) AmberWarn else MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = CyanIou)
              Text(
                if (editing == null) "Holiday Duty (HSAB)" else "Edit HSAB Bill",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary,
              )
            }
            StatusPill(billNo, CyanIou.copy(alpha = 0.14f), CyanIou)
          }

          if (editing != null) {
            OutlinedButton(onClick = onCancelEdit, modifier = Modifier.fillMaxWidth()) {
              Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Cancel Edit")
            }
          }

          DropdownField("Employee Name", name, staffOptions, { name = it }, Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField(
              label = "Designation",
              selected = designation,
              options = designations,
              onSelected = { newDesig ->
                designation = newDesig
                val r = defaultRate(newDesig)
                if (r > 0) {
                  for (i in rows.indices) rows[i] = rows[i].copy(rate = r)
                }
              },
              modifier = Modifier.weight(0.9f),
            )
            OutlinedTextField(department, { department = it }, label = { Text("Department") }, singleLine = true, modifier = Modifier.weight(1.1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("Bill Date", billDate, { billDate = it }, Modifier.weight(1f))
            OutlinedTextField(monthLabel, {}, readOnly = true, label = { Text("Bill Month") }, singleLine = true, modifier = Modifier.weight(1f))
          }

          SectionHeader("Holiday Duty Rows (${rows.size})", Icons.Rounded.EventAvailable, CyanIou)

          rows.forEachIndexed { idx, row ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("Row #${idx + 1} — ৳${Formatters.fmtMoney(row.total)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NavyPrimary)
                  if (rows.size > 1) {
                    IconButton(onClick = { rows.removeAt(idx) }) {
                      Icon(Icons.Rounded.Delete, contentDescription = "Remove row", tint = CrimsonErr)
                    }
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DatePickerField(
                    label = "Holiday Date",
                    valueIso = row.date,
                    onDateSelected = { d ->
                      rows[idx] = row.copy(date = d, holidayName = resolveHolidayName(d))
                    },
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = row.holidayName,
                    onValueChange = { rows[idx] = row.copy(holidayName = it) },
                    label = { Text("Holiday Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f),
                  )
                }
                OutlinedTextField(
                  value = row.history,
                  onValueChange = { rows[idx] = row.copy(history = it) },
                  label = { Text("Working History") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(
                    value = if (row.rate == 0.0) "" else row.rate.toString(),
                    onValueChange = { rows[idx] = row.copy(rate = it.toDoubleOrNull() ?: 0.0) },
                    label = { Text("Daily Allow. (Tk)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = row.days.toString(),
                    onValueChange = { rows[idx] = row.copy(days = it.toDoubleOrNull() ?: 0.0) },
                    label = { Text("Day(s)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.8f),
                  )
                }
              }
            }
          }

          OutlinedButton(
            onClick = {
              rows.add(
                HsabRow(
                  date = billDate,
                  holidayName = resolveHolidayName(billDate),
                  history = "",
                  rate = defaultRate(designation).let { if (it > 0) it else 250.0 },
                  days = 1.0,
                ),
              )
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Holiday Duty Row")
          }

          Surface(shape = RoundedCornerShape(12.dp), color = CyanIou.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Grand Total", style = MaterialTheme.typography.labelMedium, color = CyanIou)
                Text(Formatters.takaInWords(grandTotal), style = MaterialTheme.typography.bodySmall, color = CyanIou)
              }
              Text("৳${Formatters.fmtMoney(grandTotal)}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = CyanIou)
            }
          }

          Button(
            onClick = {
              onSave(
                HsabBill(
                  id = editing?.id.orEmpty(),
                  billNo = billNo,
                  name = name,
                  designation = designation,
                  department = department.trim().ifBlank { "Distribution" },
                  month = monthLabel,
                  date = billDate,
                  rows = rows.toList(),
                  total = grandTotal,
                  timestamp = editing?.timestamp ?: 0L,
                ),
              )
              if (editing == null) {
                rows.clear()
                rows.add(HsabRow(date = Formatters.todayIso(), holidayName = "", history = "", rate = defaultRate(designation).let { if (it > 0) it else 350.0 }, days = 1.0))
              }
            },
            enabled = !state.isBusy && grandTotal > 0.0,
            colors = ButtonDefaults.buttonColors(containerColor = CyanIou),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_hsab_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (editing == null) "Save HSAB Bill ($billNo)" else "Update HSAB Bill")
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        label = { Text("Search HSAB by Name, Bill No, or Month") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    item { SectionHeader("Saved HSAB Bills (${filtered.size})", Icons.Rounded.EventAvailable, NavyPrimary) }

    if (filtered.isEmpty()) {
      item { EmptyStateCard("No HSAB Bills Found", "Save your first holiday duty allowance bill above.") }
    } else {
      items(filtered, key = { it.id }) { b ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(b.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusPill(b.billNo, CyanIou.copy(alpha = 0.14f), CyanIou)
              }
              Text("${b.designation} • ${b.month} • ${b.rows.size} row(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("৳${Formatters.fmtMoney(b.total)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = CyanIou)
              Row {
                IconButton(onClick = { onStartEdit(b) }) {
                  Icon(Icons.Rounded.Edit, contentDescription = "Edit HSAB bill", tint = AmberWarn)
                }
                IconButton(onClick = { PrintHelper.printHsabBill(context, b) }) {
                  Icon(Icons.Rounded.Print, contentDescription = "Print HSAB bill", tint = NavyPrimary)
                }
                IconButton(onClick = { deleteTarget = b }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete HSAB bill", tint = CrimsonErr)
                }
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
      title = "Delete HSAB Bill",
      message = "Delete holiday duty bill ${b.billNo} for ${b.name}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDelete(b.id) },
      onDismiss = { deleteTarget = null },
    )
  }
}
