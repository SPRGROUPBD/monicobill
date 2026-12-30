package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.TopSheetReport
import com.example.model.UserRole
import com.example.print.PrintHelper
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun BillSummaryScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
) {
  val context = LocalContext.current
  val daNames = state.users.filter { it.role == UserRole.USER }.map { it.name }.sorted()
  var selectedDa by remember { mutableStateOf(daNames.firstOrNull().orEmpty()) }

  val approvedForDa = state.bills.filter { b ->
    b.status == "green" &&
      b.daName == selectedDa &&
      Formatters.isDateInMonth(b.effectiveDate, state.globalMonth)
  }.sortedBy { it.effectiveDate }

  val tSales = approvedForDa.sumOf { if (it.soldVal > 0) it.soldVal else it.invoiceVal - it.returnVal }
  val tDa = approvedForDa.sumOf { b -> b.expenses.sumOf { it.da } }
  val tNet = approvedForDa.sumOf { it.totalAmount }
  val tTaka = tNet - tDa
  val pct = if (tSales > 0) (tNet / tSales) * 100.0 else 0.0

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item { MonthFilterBar(state.globalMonth, onMonthChange) }
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DropdownField("Select DA", selectedDa.ifBlank { "Select DA" }, daNames.ifEmpty { listOf("No DAs") }, { selectedDa = it }, Modifier.weight(1f))
        Button(
          onClick = { PrintHelper.printBillSummary(context, selectedDa, Formatters.fmtMonthLabel(state.globalMonth), approvedForDa) },
          enabled = approvedForDa.isNotEmpty(),
          modifier = Modifier.height(52.dp),
        ) {
          Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Print")
        }
      }
    }
    item {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Summary Grand Total (${approvedForDa.size} bills)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text("Net Payable: ৳${Formatters.fmtMoney(tNet)}  •  Cost: ${String.format("%.2f%%", pct)}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold, color = NavyPrimary)
          Text("TP Sales: ৳${Formatters.fmtMoney(tSales)}  |  Taka: ৳${Formatters.fmtMoney(tTaka)}  |  DA: ৳${Formatters.fmtMoney(tDa)}", style = MaterialTheme.typography.bodySmall)
        }
      }
    }
    if (approvedForDa.isEmpty()) {
      item { EmptyStateCard("No Approved Bills", "Select a DA with approved bills for ${Formatters.fmtMonthLabel(state.globalMonth)}") }
    } else {
      items(approvedForDa, key = { it.id }) { b ->
        val netSales = if (b.soldVal > 0) b.soldVal else b.invoiceVal - b.returnVal
        val sumDa = b.expenses.sumOf { it.da }
        val taka = b.totalAmount - sumDa
        val cPct = if (netSales > 0) (b.totalAmount / netSales) * 100.0 else 0.0
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(b.route.ifBlank { "N/A" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("${Formatters.fmtDateDisplay(b.effectiveDate)} • TP ৳${Formatters.fmtMoney(netSales)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text("Taka: ৳${Formatters.fmtMoney(taka)} | DA: ৳${Formatters.fmtMoney(sumDa)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("৳${Formatters.fmtMoney(b.totalAmount)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = EmeraldOk, fontWeight = FontWeight.Bold)
              Text(String.format("%.2f%%", cPct), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }
}

@Composable
fun TopSheetScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onGenerateReport: (String, Double) -> Unit,
) {
  val context = LocalContext.current
  var salesInput by remember { mutableStateOf("") }
  var viewingReport by remember { mutableStateOf<TopSheetReport?>(null) }

  val month = state.globalMonth.ifBlank { Formatters.currentMonthIso() }
  val agg = sortedMapOf<String, Double>()
  state.bills
    .filter { it.status == "green" && Formatters.isDateInMonth(it.effectiveDate, month) }
    .forEach { b -> agg[b.daName] = (agg[b.daName] ?: 0.0) + b.totalAmount }
  val grandTotal = agg.values.sum()
  val salesD = salesInput.toDoubleOrNull() ?: 0.0
  val costPct = if (salesD > 0) (grandTotal / salesD) * 100.0 else 0.0

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item { MonthFilterBar(state.globalMonth, onMonthChange) }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Live Top Sheet Preview (${Formatters.fmtMonthLabel(month)})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = salesInput,
              onValueChange = { salesInput = it },
              label = { Text("Total TP Sales (Tk)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            Surface(shape = RoundedCornerShape(10.dp), color = IndigoSoft) {
              Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Cost %", style = MaterialTheme.typography.labelMedium, color = IndigoInfo)
                Text(String.format("%.2f%%", costPct), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = IndigoInfo, fontWeight = FontWeight.Bold)
              }
            }
          }
          if (agg.isEmpty()) {
            Text("No approved bills for ${Formatters.fmtMonthLabel(month)}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            agg.forEach { (da, amt) ->
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(da, style = MaterialTheme.typography.bodyMedium)
                Text("৳${Formatters.fmtMoney(amt)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.SemiBold)
              }
            }
            HorizontalDivider()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("GRAND TOTAL", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("৳${Formatters.fmtMoney(grandTotal)}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), color = EmeraldOk, fontWeight = FontWeight.Bold)
            }
          }
          Button(
            onClick = { onGenerateReport(month, salesD) },
            enabled = agg.isNotEmpty() && !state.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Generate & Save Report")
          }
        }
      }
    }

    item { SectionHeader("Generated Reports (${state.topSheets.size})", Icons.Rounded.Assessment, NavyPrimary) }
    if (state.topSheets.isEmpty()) {
      item { EmptyStateCard("No Reports Yet", "Generate your first monthly Top Sheet above") }
    } else {
      items(state.topSheets, key = { it.reportId }) { r ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
              StatusPill(r.reportId, IndigoSoft, IndigoInfo)
              Spacer(Modifier.height(4.dp))
              Text(r.monthLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text("৳${Formatters.fmtMoney(r.grandTotal)} • Cost ${String.format("%.2f%%", r.costPercent)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily), color = EmeraldOk, fontWeight = FontWeight.SemiBold)
            }
            Row {
              IconButton(onClick = { viewingReport = r }) { Icon(Icons.Rounded.Visibility, contentDescription = "View report", tint = NavyPrimary) }
              IconButton(onClick = { PrintHelper.printTopSheet(context, r) }) { Icon(Icons.Rounded.Print, contentDescription = "Print report", tint = IndigoInfo) }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  viewingReport?.let { r ->
    AlertDialog(
      onDismissRequest = { viewingReport = null },
      title = { Text("${r.reportId} • ${r.monthLabel}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          r.details.entries.sortedBy { it.key }.forEach { (da, amt) ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(da, style = MaterialTheme.typography.bodyMedium)
              Text("৳${Formatters.fmtMoney(amt)}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Bold)
            }
          }
          HorizontalDivider()
          Text("Total: ৳${Formatters.fmtMoney(r.grandTotal)}", fontWeight = FontWeight.Bold, color = EmeraldOk)
          Text("TP Sales: ৳${Formatters.fmtMoney(r.sales)} • Cost: ${String.format("%.2f%%", r.costPercent)}", style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = {
        OutlinedButton(onClick = { PrintHelper.printTopSheet(context, r) }) { Text("Print PDF") }
      },
      dismissButton = { TextButton(onClick = { viewingReport = null }) { Text("Close") } },
    )
  }
}
