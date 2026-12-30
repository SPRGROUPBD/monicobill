package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.model.CleaningBill
import com.example.model.LunchBill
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
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.viewmodel.AppUiState
import java.util.Calendar

private val defaultOfficeStaff = listOf("Md Sajjad Ahmed", "Md Shihab Hasan")

@Composable
private fun rememberStaffOptions(state: AppUiState): List<String> = remember(state.users) {
  (defaultOfficeStaff + state.users.filter { it.isActive }.map { it.name.trim() }.filter { it.isNotEmpty() }).distinct()
}

private fun shiftYm(ym: String, delta: Int): String {
  val p = ym.split("-")
  val y = p.getOrNull(0)?.toIntOrNull() ?: 2026
  val m = (p.getOrNull(1)?.toIntOrNull() ?: 1) - 1
  val cal = Calendar.getInstance()
  cal.set(y, m, 1)
  cal.add(Calendar.MONTH, delta)
  return "${cal.get(Calendar.YEAR)}-${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}"
}

@Composable
fun OfficeLunchScreen(
  state: AppUiState,
  onLoadHolidays: (Int) -> Unit,
  onSave: (LunchBill) -> Unit,
  onDelete: (String) -> Unit,
) {
  val context = LocalContext.current
  val staffOptions = rememberStaffOptions(state)
  var name by remember { mutableStateOf(staffOptions.first()) }
  var billMonthYm by remember { mutableStateOf(Formatters.currentMonthIso()) }
  var billDate by remember { mutableStateOf(Formatters.todayIso()) }
  var othersText by remember { mutableStateOf("0") }
  var leaveText by remember { mutableStateOf("0") }
  var rateText by remember { mutableStateOf("60") }
  var remarks by remember { mutableStateOf("") }
  var search by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<LunchBill?>(null) }

  val yearInt = billMonthYm.substringBefore("-").toIntOrNull() ?: 2026
  LaunchedEffect(yearInt) { onLoadHolidays(yearInt) }

  val monthHolidays = remember(state.holidaysByYear, billMonthYm) {
    state.holidaysByYear[yearInt].orEmpty().filter { it.date.startsWith("$billMonthYm-") }
  }
  val nonFridayHolidays = remember(monthHolidays) {
    monthHolidays.filter { !Formatters.isFriday(it.date) }
  }
  val (totalDays, fridays) = remember(billMonthYm) { Formatters.daysAndFridaysInMonth(billMonthYm) }
  val govtCount = nonFridayHolidays.size
  val others = othersText.toIntOrNull()?.coerceAtLeast(0) ?: 0
  val leave = leaveText.toIntOrNull()?.coerceAtLeast(0) ?: 0
  val rate = rateText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
  val workingDays = (totalDays - fridays - govtCount - others - leave).coerceAtLeast(0)
  val totalAmount = workingDays * rate
  val monthLabel = Formatters.fmtMonthFromYm(billMonthYm)

  val filtered = remember(state.lunchBills, search) {
    val q = search.trim().lowercase()
    state.lunchBills.filter {
      q.isEmpty() || it.name.lowercase().contains(q) || it.month.lowercase().contains(q) || it.remarks.lowercase().contains(q)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("office_lunch_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = TealAccent)
            Text("New Lunch Bill", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
          }

          DropdownField("Employee Name", name, staffOptions, { name = it }, Modifier.fillMaxWidth())

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              modifier = Modifier.weight(1.1f),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
              ) {
                IconButton(onClick = { billMonthYm = shiftYm(billMonthYm, -1) }) {
                  Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text("Bill Month", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(monthLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { billMonthYm = shiftYm(billMonthYm, 1) }) {
                  Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                }
              }
            }
            DatePickerField("Bill Date", billDate, { billDate = it }, Modifier.weight(1f))
          }

          if (monthHolidays.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                "BD Govt Holidays in $monthLabel ($govtCount non-Friday)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                monthHolidays.forEach { h ->
                  val isFri = Formatters.isFriday(h.date)
                  StatusPill(
                    text = "${h.date.takeLast(2)}: ${h.name}${if (isFri) " (Fri)" else ""}",
                    bg = if (isFri) AmberSoft else IndigoSoft,
                    fg = if (isFri) AmberWarn else IndigoInfo,
                  )
                }
              }
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat("Total Days", totalDays.toString(), Modifier.weight(1f))
            MiniStat("Fridays", fridays.toString(), Modifier.weight(1f))
            MiniStat("Govt Hol.", govtCount.toString(), Modifier.weight(1f))
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = othersText,
              onValueChange = { othersText = it.filter(Char::isDigit) },
              label = { Text("Others") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = leaveText,
              onValueChange = { leaveText = it.filter(Char::isDigit) },
              label = { Text("Leave") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = rateText,
              onValueChange = { rateText = it },
              label = { Text("Rate (Tk)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
          }

          Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldSoft,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Working Days: $workingDays", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldOk)
                Text(Formatters.takaInWords(totalAmount), style = MaterialTheme.typography.bodySmall, color = EmeraldOk.copy(alpha = 0.85f))
              }
              Text(
                "৳${Formatters.fmtMoney(totalAmount)}",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                fontWeight = FontWeight.Bold,
                color = EmeraldOk,
              )
            }
          }

          OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            label = { Text("Remarks (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          Button(
            onClick = {
              onSave(
                LunchBill(
                  id = "",
                  name = name,
                  month = monthLabel,
                  date = billDate,
                  totalDays = totalDays,
                  friday = fridays,
                  govtHoliday = govtCount,
                  othersHoliday = others,
                  leave = leave,
                  working = workingDays,
                  rate = rate,
                  amount = totalAmount,
                  remarks = remarks.trim(),
                ),
              )
              othersText = "0"; leaveText = "0"; remarks = ""
            },
            enabled = !state.isBusy && workingDays >= 0 && name.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = TealAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_lunch_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Lunch Bill")
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        label = { Text("Search Lunch Bills") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    item { SectionHeader("Saved Lunch Bills (${filtered.size})", Icons.Rounded.CalendarMonth, NavyPrimary) }

    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Lunch Bills Found", "Save your first lunch bill above.") }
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
              Text("${b.month} • ${Formatters.fmtDateDisplay(b.date)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                "Days ${b.totalDays} | Fri ${b.friday} | Govt ${b.govtHoliday} | Work ${b.working} × ৳${Formatters.fmtWhole(b.rate)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (b.remarks.isNotBlank()) Text("Note: ${b.remarks}", style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("৳${Formatters.fmtMoney(b.amount)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = TealAccent)
              Row {
                IconButton(onClick = { PrintHelper.printLunchBill(context, b) }) {
                  Icon(Icons.Rounded.Print, contentDescription = "Print lunch bill", tint = NavyPrimary)
                }
                IconButton(onClick = { deleteTarget = b }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete lunch bill", tint = CrimsonErr)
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
      title = "Delete Lunch Bill",
      message = "Delete lunch bill for ${b.name} (${b.month})?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDelete(b.id) },
      onDismiss = { deleteTarget = null },
    )
  }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
fun OfficeCleaningScreen(
  state: AppUiState,
  onSave: (CleaningBill) -> Unit,
  onDelete: (String) -> Unit,
) {
  val context = LocalContext.current
  val staffOptions = rememberStaffOptions(state)
  val designations = listOf("Depot In-charge", "SR", "DSR")

  var name by remember { mutableStateOf(staffOptions.first()) }
  var designation by remember { mutableStateOf(designations.first()) }
  var billDate by remember { mutableStateOf(Formatters.todayIso()) }
  var amountText by remember { mutableStateOf("1000") }
  var remarks by remember { mutableStateOf("") }
  var search by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<CleaningBill?>(null) }

  val autoBillNo = remember(billDate, state.cleaningBills) {
    Formatters.generateCleaningBillNo(billDate, state.cleaningBills)
  }
  val (yr, mo) = Formatters.extractYearMonth(billDate)
  val monthLabel = Formatters.fmtMonthFromYm("$yr-$mo")
  val amount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

  val filtered = remember(state.cleaningBills, search) {
    val q = search.trim().lowercase()
    state.cleaningBills.filter {
      q.isEmpty() || it.name.lowercase().contains(q) || it.billNo.lowercase().contains(q) || it.month.lowercase().contains(q)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("office_cleaning_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = IndigoInfo)
              Text("Office Cleaning Bill", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            }
            StatusPill(autoBillNo, IndigoSoft, IndigoInfo)
          }

          DropdownField("Employee Name", name, staffOptions, { name = it }, Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField("Designation", designation, designations, { designation = it }, Modifier.weight(1f))
            DatePickerField("Bill Date", billDate, { billDate = it }, Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = monthLabel,
              onValueChange = {},
              readOnly = true,
              label = { Text("Bill Month") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = amountText,
              onValueChange = { amountText = it },
              label = { Text("Amount (Tk)") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.weight(1f),
            )
          }

          Surface(shape = RoundedCornerShape(10.dp), color = IndigoSoft, modifier = Modifier.fillMaxWidth()) {
            Text(
              "In Words: ${Formatters.takaInWords(amount)}",
              style = MaterialTheme.typography.bodySmall,
              color = IndigoInfo,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(10.dp),
            )
          }

          OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            label = { Text("Remarks (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          Button(
            onClick = {
              onSave(
                CleaningBill(
                  id = "",
                  billNo = autoBillNo,
                  name = name,
                  designation = designation,
                  month = monthLabel,
                  date = billDate,
                  amount = amount,
                  remarks = remarks.trim(),
                ),
              )
              remarks = ""
            },
            enabled = !state.isBusy && amount > 0.0,
            colors = ButtonDefaults.buttonColors(containerColor = IndigoInfo),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_cleaning_button"),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Cleaning Bill ($autoBillNo)")
          }
        }
      }
    }

    item {
      OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        label = { Text("Search by Name, Bill No, or Month") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    item { SectionHeader("Saved Cleaning Bills (${filtered.size})", Icons.Rounded.CleaningServices, NavyPrimary) }

    if (filtered.isEmpty()) {
      item { EmptyStateCard("No Cleaning Bills Found", "Create your first office cleaning voucher above.") }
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
                StatusPill(b.billNo, IndigoSoft, IndigoInfo)
              }
              Text("${b.designation} • ${b.month} • ${Formatters.fmtDateDisplay(b.date)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              if (b.remarks.isNotBlank()) Text("Note: ${b.remarks}", style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("৳${Formatters.fmtMoney(b.amount)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = IndigoInfo)
              Row {
                IconButton(onClick = { PrintHelper.printCleaningBill(context, b) }) {
                  Icon(Icons.Rounded.Print, contentDescription = "Print cleaning bill", tint = NavyPrimary)
                }
                IconButton(onClick = { deleteTarget = b }) {
                  Icon(Icons.Rounded.Delete, contentDescription = "Delete cleaning bill", tint = CrimsonErr)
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
      title = "Delete Cleaning Bill",
      message = "Delete cleaning bill ${b.billNo} for ${b.name}?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDelete(b.id) },
      onDismiss = { deleteTarget = null },
    )
  }
}
