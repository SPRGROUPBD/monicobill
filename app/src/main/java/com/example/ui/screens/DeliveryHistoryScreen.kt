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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.model.DeliveryBill
import com.example.model.ExpenseItem
import com.example.model.UserRole
import com.example.print.PrintHelper
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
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
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

@Composable
fun DeliveryHistoryScreen(
  state: AppUiState,
  approvedMode: Boolean,
  onMonthChange: (String) -> Unit,
  onEditBill: (DeliveryBill) -> Unit,
  onDeleteBill: (DeliveryBill) -> Unit,
  onSaveDeduction: (DeliveryBill, List<ExpenseItem>, String) -> Unit,
  onApproveBill: (DeliveryBill) -> Unit,
) {
  val context = LocalContext.current
  val user = state.currentUser ?: return
  var selectedDa by remember { mutableStateOf("All DAs") }
  var checkingBill by remember { mutableStateOf<DeliveryBill?>(null) }
  var deletingBill by remember { mutableStateOf<DeliveryBill?>(null) }
  var batchIdx by remember { mutableIntStateOf(0) }

  val daOptions = listOf("All DAs") + state.users.filter { it.role == UserRole.USER }.map { it.name }.sorted()

  val filteredBills = state.bills.filter { b ->
    if (!Formatters.isDateInMonth(b.effectiveDate, state.globalMonth)) return@filter false
    if (approvedMode) {
      b.status == "green" && (selectedDa == "All DAs" || b.daName == selectedDa)
    } else {
      when (user.role) {
        UserRole.USER -> b.daName == user.name && (b.status == "red" || b.status == "orange")
        UserRole.ADMIN -> b.status == "red" && (selectedDa == "All DAs" || b.daName == selectedDa)
        UserRole.SUPERADMIN -> b.status == "orange" && (selectedDa == "All DAs" || b.daName == selectedDa)
        UserRole.POWERADMIN, UserRole.SYSTEMADMIN -> (b.status == "red" || b.status == "orange") && (selectedDa == "All DAs" || b.daName == selectedDa)
      }
    }
  }

  val totalPayable = filteredBills.sumOf { if (user.role == UserRole.USER) it.grossBill else it.totalAmount }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      MonthFilterBar(monthYm = state.globalMonth, onMonthChange = { onMonthChange(it); batchIdx = 0 })
    }

    if (user.role != UserRole.USER) {
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          DropdownField("Filter DA", selectedDa, daOptions, { selectedDa = it; batchIdx = 0 }, Modifier.weight(1f))
          if (approvedMode && filteredBills.isNotEmpty()) {
            Button(
              onClick = {
                val start = batchIdx.coerceAtMost(filteredBills.lastIndex)
                val end = (start + 10).coerceAtMost(filteredBills.size)
                PrintHelper.printDeliveryBatch(context, filteredBills.subList(start, end))
                batchIdx = if (end >= filteredBills.size) 0 else end
              },
              modifier = Modifier.height(52.dp),
            ) {
              Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Batch 10")
            }
          }
        }
      }
    }

    item {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text(
            "${if (approvedMode) "Approved Bills" else "Bill Queue"}: ${filteredBills.size}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            "Total: ৳${Formatters.fmtMoney(totalPayable)}",
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    if (filteredBills.isEmpty()) {
      item {
        EmptyStateCard(
          if (approvedMode) "No Approved Bills" else "No Bills Found",
          "No matching bills for ${Formatters.fmtMonthLabel(state.globalMonth)}",
        )
      }
    } else {
      items(filteredBills, key = { "${it.year}_${it.month}_${it.id}" }) { b ->
        DeliveryBillCard(
          bill = b,
          role = user.role,
          approvedMode = approvedMode,
          onPrint = { PrintHelper.printDeliveryBill(context, b) },
          onEdit = { onEditBill(b) },
          onCheck = { checkingBill = b },
          onApprove = { onApproveBill(b) },
          onDelete = { deletingBill = b },
        )
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  checkingBill?.let { bill ->
    DeductionModal(
      bill = bill,
      isSuperAdmin = user.role == UserRole.SUPERADMIN || ((user.role == UserRole.POWERADMIN || user.role == UserRole.SYSTEMADMIN) && bill.status == "orange"),
      onDismiss = { checkingBill = null },
      onSave = { exps, rem ->
        onSaveDeduction(bill, exps, rem)
        checkingBill = null
      },
    )
  }

  deletingBill?.let { bill ->
    val msg = if (approvedMode && !bill.iouId.isNullOrBlank()) {
      "Delete this APPROVED bill for ${bill.daName}? The linked IOU will become ACTIVE again."
    } else {
      "Delete bill for ${bill.daName} (${Formatters.fmtDateDisplay(bill.effectiveDate)})?"
    }
    ConfirmDialog(
      title = "Delete Bill",
      message = msg,
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDeleteBill(bill) },
      onDismiss = { deletingBill = null },
    )
  }
}

@Composable
private fun DeliveryBillCard(
  bill: DeliveryBill,
  role: UserRole,
  approvedMode: Boolean,
  onPrint: () -> Unit,
  onEdit: () -> Unit,
  onCheck: () -> Unit,
  onApprove: () -> Unit,
  onDelete: () -> Unit,
) {
  val (stText, stBg, stFg) = when (bill.status) {
    "orange" -> Triple("Checked", IndigoSoft, IndigoInfo)
    "green" -> Triple("Approved", EmeraldSoft, EmeraldOk)
    else -> Triple("Pending", AmberSoft, AmberWarn)
  }
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Text(bill.daName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text("${Formatters.fmtDateDisplay(bill.effectiveDate)} • ${bill.route.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StatusPill(stText, stBg, stFg)
      }
      Spacer(Modifier.height(8.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column {
          Text("User Bill", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            "৳${Formatters.fmtMoney(bill.grossBill)} (${String.format("%.1f%%", bill.userCostPct)})",
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = JetBrainsMonoFamily,
              textDecoration = if (bill.deduction > 0 && role != UserRole.USER) TextDecoration.LineThrough else TextDecoration.None,
            ),
            color = if (bill.deduction > 0 && role != UserRole.USER) CrimsonErr else MaterialTheme.colorScheme.onSurface,
          )
        }
        if (role != UserRole.USER) {
          Column(horizontalAlignment = Alignment.End) {
            Text("Payable", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              "৳${Formatters.fmtMoney(bill.totalAmount)} (${String.format("%.1f%%", bill.payableCostPct)})",
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
              color = EmeraldOk,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
      if (role != UserRole.USER) {
        Text(
          "TP Sales: ৳${Formatters.fmtMoney(bill.invoiceVal)}  •  IOU: ৳${Formatters.fmtMoney(bill.iouAmount)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrint) {
          Icon(Icons.Rounded.Print, contentDescription = "Print bill", tint = IndigoInfo)
        }
        if (role == UserRole.USER && bill.status == "red") {
          IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit bill", tint = AmberWarn) }
          IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete bill", tint = CrimsonErr) }
        }
        if (role != UserRole.USER) {
          val isDic = role == UserRole.ADMIN
          val isElevatedAdmin = role == UserRole.POWERADMIN || role == UserRole.SYSTEMADMIN
          val canApprove = role == UserRole.SUPERADMIN || isElevatedAdmin
          val isRecheck = role == UserRole.SUPERADMIN || (isElevatedAdmin && bill.status == "orange")
          val canEditOrDelete = if (approvedMode) {
            isDic || isElevatedAdmin || role == UserRole.SUPERADMIN
          } else {
            (isDic && bill.status == "red") || isElevatedAdmin
          }
          if (canEditOrDelete) {
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit bill", tint = AmberWarn) }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete bill", tint = CrimsonErr) }
          }
          Spacer(Modifier.weight(1f))
          if (!approvedMode && ((isDic && bill.status == "red") || (role == UserRole.SUPERADMIN && bill.status == "orange") || isElevatedAdmin)) {
            OutlinedButton(onClick = onCheck) {
              Icon(Icons.Rounded.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(if (isRecheck) "Recheck" else "Check")
            }
          }
          if (!approvedMode && canApprove && bill.status == "orange") {
            Button(
              onClick = onApprove,
              colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
            ) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Approve")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeductionModal(
  bill: DeliveryBill,
  isSuperAdmin: Boolean,
  onDismiss: () -> Unit,
  onSave: (List<ExpenseItem>, String) -> Unit,
) {
  val editable = remember(bill.id) { mutableStateListOf(*bill.expenses.toTypedArray()) }
  var remarks by remember(bill.id) { mutableStateOf(bill.remarks) }
  val netTotal = editable.sumOf { it.net }
  val dedTotal = editable.sumOf { it.deduction }
  val pct = if (bill.invoiceVal > 0) (netTotal / bill.invoiceVal) * 100.0 else 0.0

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (isSuperAdmin) "Recheck & Deduction" else "Check & Deduction", fontWeight = FontWeight.Bold)
    },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${bill.daName} • ${bill.route}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        editable.forEachIndexed { idx, ex ->
          Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("${ex.mode}: ${if (ex.mode == "Daily Allowance") "DA ৳${Formatters.fmtMoney(ex.da)}" else "${ex.from}→${ex.to} ৳${Formatters.fmtMoney(ex.amount)}"}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
              OutlinedTextField(
                value = if (ex.deduction == 0.0) "" else ex.deduction.toString(),
                onValueChange = { v -> editable[idx] = ex.copy(deduction = v.toDoubleOrNull() ?: 0.0) },
                label = { Text("Deduction (Gross ৳${Formatters.fmtMoney(ex.gross)})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Text("Net: ৳${Formatters.fmtMoney(ex.net)}", style = MaterialTheme.typography.labelMedium, color = EmeraldOk, fontWeight = FontWeight.Bold)
            }
          }
        }
        Surface(color = CrimsonSoft.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text("Deduction: ৳${Formatters.fmtMoney(dedTotal)}", color = CrimsonErr, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
            Text("Final Payable: ৳${Formatters.fmtMoney(netTotal)} (${String.format("%.2f%%", pct)})", color = EmeraldOk, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          }
        }
        OutlinedTextField(remarks, { remarks = it }, label = { Text("Checking Remarks") }, modifier = Modifier.fillMaxWidth())
      }
    },
    confirmButton = {
      Button(onClick = { onSave(editable.toList(), remarks.trim()) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk)) {
        Text("Save Checked")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}
