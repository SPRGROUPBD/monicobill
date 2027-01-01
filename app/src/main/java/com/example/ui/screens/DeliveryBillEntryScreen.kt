package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DeliveryBill
import com.example.model.ExpenseItem
import com.example.model.UserRole
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

private val EXPENSE_MODES = listOf(
  "Rickshaw", "Auto", "Bus", "CNG", "Van", "Motorcycle",
  "Tempo", "Pickup", "Daily Allowance", "Labour Bill",
)

@Composable
fun DeliveryBillEntryScreen(
  state: AppUiState,
  onSubmit: (DeliveryBill, Boolean) -> Unit,
  onCancelEdit: () -> Unit,
) {
  val curUser = state.currentUser ?: return
  val editing = state.editingBill
  val prefillIou = state.prefillIou
  val isEditingApproved = editing?.status == "green" && curUser.role != UserRole.USER

  var daName by remember { mutableStateOf(curUser.name) }
  var depot by remember { mutableStateOf(curUser.depot) }
  var depDate by remember { mutableStateOf(Formatters.todayIso()) }
  var retDate by remember { mutableStateOf(Formatters.todayIso()) }
  var submitDate by remember { mutableStateOf(Formatters.todayIso()) }
  var route by remember { mutableStateOf("") }
  var mpo by remember { mutableStateOf("") }
  var summaryNo by remember { mutableStateOf("") }
  var tpSales by remember { mutableStateOf("") }
  var returnVal by remember { mutableStateOf("0") }
  var invoiceQty by remember { mutableStateOf("") }
  var bundleQty by remember { mutableStateOf("0") }
  var remarks by remember { mutableStateOf("") }
  var iouId by remember { mutableStateOf<String?>(null) }
  var iouAmount by remember { mutableStateOf(0.0) }
  val expenses = remember { mutableStateListOf<ExpenseItem>() }

  // Quick Entry row state
  var qFrom by remember { mutableStateOf("") }
  var qTo by remember { mutableStateOf("") }
  var qMode by remember { mutableStateOf("Rickshaw") }
  var qAmount by remember { mutableStateOf("") }
  var qDa by remember { mutableStateOf("") }
  var validationError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(editing, prefillIou) {
    when {
      editing != null -> {
        daName = editing.daName
        depot = editing.depot
        depDate = Formatters.toIsoDate(editing.depDate).ifBlank { Formatters.todayIso() }
        retDate = Formatters.toIsoDate(editing.retDate).ifBlank { Formatters.todayIso() }
        submitDate = Formatters.toIsoDate(editing.effectiveDate).ifBlank { Formatters.todayIso() }
        route = editing.route
        mpo = editing.mpo
        summaryNo = editing.summaryNo
        tpSales = editing.invoiceVal.toString()
        returnVal = editing.returnVal.toString()
        invoiceQty = editing.invoiceQty.toString()
        bundleQty = editing.bundleQty.toString()
        remarks = editing.remarks
        iouId = editing.iouId
        iouAmount = editing.iouAmount
        expenses.clear()
        expenses.addAll(
          editing.expenses.map { ex ->
            ex.copy(
              date = Formatters.toIsoDate(ex.date).ifBlank { Formatters.toIsoDate(editing.depDate).ifBlank { Formatters.todayIso() } },
              mode = ex.mode.ifBlank { "Rickshaw" },
            )
          }
        )
      }
      prefillIou != null -> {
        daName = curUser.name
        depot = curUser.depot
        depDate = prefillIou.date
        retDate = prefillIou.date
        submitDate = prefillIou.date
        route = prefillIou.territory
        mpo = prefillIou.mpo
        summaryNo = prefillIou.summary
        tpSales = (if (prefillIou.soldVal > 0) prefillIou.soldVal else prefillIou.sales).toString()
        returnVal = prefillIou.returnVal.toString()
        invoiceQty = prefillIou.qty.toString()
        bundleQty = prefillIou.bundleQty.toString()
        remarks = ""
        iouId = prefillIou.id
        iouAmount = prefillIou.taka
        expenses.clear()
      }
    }
  }

  val invD = tpSales.toDoubleOrNull() ?: 0.0
  val retD = returnVal.toDoubleOrNull() ?: 0.0
  val soldD = (invD - retD).coerceAtLeast(0.0)
  val grossTotal = expenses.sumOf { it.gross }
  val dedTotal = expenses.sumOf { it.deduction }
  val netTotal = expenses.sumOf { it.net }
  val costPct = if (invD > 0) (netTotal / invD) * 100.0 else 0.0

  val showDedCol = isEditingApproved || (editing != null && curUser.role != UserRole.USER)

  fun buildBill(status: String): DeliveryBill {
    val targetStatus = if (isEditingApproved) "green" else status
    return DeliveryBill(
      id = editing?.id.orEmpty(),
      year = editing?.year.orEmpty(),
      month = editing?.month.orEmpty(),
      daKey = editing?.daKey.orEmpty(),
      daName = daName,
      depot = depot,
      depDate = depDate,
      retDate = retDate,
      submitDate = submitDate,
      route = route.trim(),
      mpo = mpo.trim(),
      summaryNo = summaryNo.trim(),
      invoiceVal = invD,
      returnVal = retD,
      soldVal = soldD,
      invoiceQty = invoiceQty.toIntOrNull() ?: 0,
      bundleQty = bundleQty.toIntOrNull() ?: 0,
      totalAmount = if (showDedCol) netTotal else grossTotal,
      originalAmount = grossTotal,
      deduction = if (showDedCol) dedTotal else 0.0,
      status = targetStatus,
      iouId = iouId,
      iouAmount = iouAmount,
      remarks = remarks.trim(),
      expenses = expenses.toList(),
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
          when {
            isEditingApproved -> "Edit Approved Bill"
            editing != null -> "Edit Delivery Bill"
            prefillIou != null -> "Bill from IOU"
            else -> "Delivery Expense Bill"
          },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        if (editing != null) {
          OutlinedButton(onClick = onCancelEdit) {
            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Cancel")
          }
        }
      }
      if (isEditingApproved) {
        Spacer(Modifier.height(6.dp))
        StatusPill("IOU stays USED • Deduction editable", AmberSoft, AmberWarn)
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(daName, {}, readOnly = true, label = { Text("DA Name") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(depot, {}, readOnly = true, label = { Text("Depot") }, modifier = Modifier.weight(0.7f), singleLine = true)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("Departure", depDate, { depDate = it }, Modifier.weight(1f))
            DatePickerField("Return", retDate, { retDate = it }, Modifier.weight(1f))
          }
          DatePickerField("Bill Date", submitDate, { submitDate = it }, Modifier.fillMaxWidth())
          OutlinedTextField(route, { route = it }, label = { Text("Route / Territory *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(mpo, { mpo = it }, label = { Text("MPO") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(summaryNo, { summaryNo = it }, label = { Text("Summary No") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(tpSales, { tpSales = it }, label = { Text("TP Sales") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(returnVal, { returnVal = it }, label = { Text("Return") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(Formatters.fmtMoney(soldD), {}, readOnly = true, label = { Text("Sold") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(invoiceQty, { invoiceQty = it }, label = { Text("Invoice Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(bundleQty, { bundleQty = it }, label = { Text("Bundle Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          }
          OutlinedTextField(remarks, { remarks = it }, label = { Text("Remarks") }, modifier = Modifier.fillMaxWidth())
        }
      }
    }

    // Quick Entry Card
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        val isDaMode = qMode == "Daily Allowance"
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Quick Expense Entry", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
          DropdownField("Mode", qMode, EXPENSE_MODES, {
            qMode = it
            if (it == "Daily Allowance") { qFrom = ""; qTo = ""; qAmount = "" } else { qDa = "" }
          })
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(qFrom, { qFrom = it }, enabled = !isDaMode, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(qTo, { qTo = it }, enabled = !isDaMode, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(qAmount, { qAmount = it }, enabled = !isDaMode, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(qDa, { qDa = it }, enabled = isDaMode, label = { Text("DA Exp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            Button(
              onClick = {
                val noRoute = qMode == "Daily Allowance" || qMode == "Labour Bill"
                if (!noRoute && qFrom.isBlank() && qTo.isBlank()) {
                  validationError = "Enter From or To location"
                  return@Button
                }
                validationError = null
                expenses.add(
                  ExpenseItem(
                    date = depDate,
                    from = qFrom.trim(),
                    to = qTo.trim(),
                    mode = qMode,
                    amount = qAmount.toDoubleOrNull() ?: 0.0,
                    da = qDa.toDoubleOrNull() ?: 0.0,
                  )
                )
                qFrom = ""; qTo = ""; qAmount = ""; qDa = ""
              },
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
              modifier = Modifier.height(52.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "Add row")
              Text("Add")
            }
          }
        }
      }
    }

    if (!validationError.isNullOrBlank()) {
      item { Text(validationError!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall) }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.weight(1f)) {
          SectionHeader("Expense Rows (${expenses.size})", Icons.Rounded.Add, NavyPrimary)
        }
        OutlinedButton(
          onClick = {
            expenses.add(ExpenseItem(date = depDate, from = "", to = "", mode = "Rickshaw", amount = 0.0, da = 0.0, deduction = 0.0))
          },
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Add empty row", modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("+ Row")
        }
      }
    }

    if (expenses.isEmpty()) {
      item {
        Text(
          "No expense rows yet. Use Quick Expense Entry or tap + Row to add.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
      }
    }

    itemsIndexed(expenses) { idx, item ->
      val isRowDa = item.mode == "Daily Allowance"
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("#${idx + 1} • ${item.mode}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = { expenses.removeAt(idx) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Remove row", tint = CrimsonErr, modifier = Modifier.size(18.dp))
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("Date", item.date.ifBlank { depDate }, { expenses[idx] = item.copy(date = it) }, Modifier.weight(1f))
            DropdownField("Mode", item.mode, EXPENSE_MODES, { newMode ->
              expenses[idx] = if (newMode == "Daily Allowance") {
                item.copy(mode = newMode, from = "", to = "", amount = 0.0)
              } else {
                item.copy(mode = newMode, da = 0.0)
              }
            }, Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = item.from,
              onValueChange = { expenses[idx] = item.copy(from = it) },
              enabled = !isRowDa,
              label = { Text("From") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = item.to,
              onValueChange = { expenses[idx] = item.copy(to = it) },
              enabled = !isRowDa,
              label = { Text("To") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = if (item.amount == 0.0) "" else item.amount.toString(),
              onValueChange = { v -> expenses[idx] = item.copy(amount = v.toDoubleOrNull() ?: 0.0) },
              enabled = !isRowDa,
              label = { Text("Amount") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = if (item.da == 0.0) "" else item.da.toString(),
              onValueChange = { v -> expenses[idx] = item.copy(da = v.toDoubleOrNull() ?: 0.0) },
              enabled = isRowDa,
              label = { Text("DA Exp") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          if (showDedCol) {
            OutlinedTextField(
              value = if (item.deduction == 0.0) "" else item.deduction.toString(),
              onValueChange = { v ->
                expenses[idx] = item.copy(deduction = v.toDoubleOrNull() ?: 0.0)
              },
              label = { Text("Deduction (Tk)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Text("Line Net: ৳${Formatters.fmtMoney(item.net)}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = EmeraldOk, fontWeight = FontWeight.Bold)
        }
      }
    }

    // Totals summary bar
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (showDedCol) "Payable Total" else "Grand Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("৳${Formatters.fmtMoney(if (showDedCol) netTotal else grossTotal)}", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily), color = NavyPrimary, fontWeight = FontWeight.Bold)
          }
          if (showDedCol) {
            Text("Total Deduction: ৳${Formatters.fmtMoney(dedTotal)}", style = MaterialTheme.typography.bodySmall, color = CrimsonErr, fontWeight = FontWeight.SemiBold)
          }
          Text("Cost %: ${String.format("%.2f%%", costPct)}  •  IOU: ৳${Formatters.fmtMoney(iouAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
      }
    }

    // Action buttons
    item {
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        if (!isEditingApproved) {
          OutlinedButton(
            onClick = {
              if (route.isBlank()) { validationError = "Enter Route / Territory"; return@OutlinedButton }
              onSubmit(buildBill("draft"), editing != null)
            },
            enabled = !state.isBusy,
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Draft")
          }
        }
        Button(
          onClick = {
            if (route.isBlank()) { validationError = "Enter Route / Territory"; return@Button }
            onSubmit(buildBill("red"), editing != null)
          },
          enabled = !state.isBusy,
          colors = ButtonDefaults.buttonColors(containerColor = if (isEditingApproved) AmberWarn else EmeraldOk),
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(when {
            isEditingApproved -> "Update Approved"
            editing != null -> "Update Bill"
            else -> "Submit Bill"
          })
        }
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}
