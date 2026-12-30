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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.runtime.LaunchedEffect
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
import com.example.model.DeliveryBill
import com.example.model.IouItem
import com.example.model.UserRole
import com.example.print.PrintHelper
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthFilterBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CrimsonErr
import com.example.ui.theme.CyanIou
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.IndigoInfo
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.viewmodel.AppUiState

private val IOU_TYPES = listOf("Delivery", "Collection", "Return", "General", "Bill Payment")
private const val BILL_PAYMENT_CUTOFF = "2026-11-01"

@Composable
fun IouManagementScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onSaveIou: (IouItem, Boolean) -> Unit,
  onSettleBillPayment: (IouItem, Double, String) -> Unit,
  onEditIou: (IouItem) -> Unit,
  onCancelEdit: () -> Unit,
  onDeleteIou: (IouItem) -> Unit,
) {
  val context = LocalContext.current
  val editing = state.editingIou
  val activeDas = state.users.filter { it.role == UserRole.USER && (it.isActive || it.key == editing?.daId) }
  val allDaNames = listOf("All DAs") + state.users.filter { it.role == UserRole.USER }.map { it.name }.sorted()

  var date by remember { mutableStateOf(Formatters.todayIso()) }
  var selectedDaName by remember { mutableStateOf(activeDas.firstOrNull()?.name.orEmpty()) }
  var territory by remember { mutableStateOf("") }
  var mpo by remember { mutableStateOf("") }
  var summary by remember { mutableStateOf("") }
  var sales by remember { mutableStateOf("") }
  var returnVal by remember { mutableStateOf("0") }
  var qty by remember { mutableStateOf("") }
  var bundleQty by remember { mutableStateOf("") }
  var suggestPct by remember { mutableStateOf("2.5") }
  var taka by remember { mutableStateOf("") }
  var iouType by remember { mutableStateOf("Delivery") }
  var remarks by remember { mutableStateOf("") }
  var filterDa by remember { mutableStateOf("All DAs") }
  var deleteTarget by remember { mutableStateOf<IouItem?>(null) }

  // Bill Payment settlement state
  var selectedBillKey by remember { mutableStateOf("") }
  var extraPayable by remember { mutableStateOf("0") }
  var formErr by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(activeDas.size) {
    if (selectedDaName.isBlank() && activeDas.isNotEmpty()) {
      selectedDaName = activeDas.first().name
    }
  }

  LaunchedEffect(editing?.id) {
    if (editing != null) {
      date = editing.date.ifBlank { Formatters.todayIso() }
      selectedDaName = editing.daName
      territory = editing.territory
      mpo = editing.mpo
      summary = editing.summary
      sales = editing.sales.toString()
      returnVal = editing.returnVal.toString()
      qty = editing.qty.toString()
      bundleQty = editing.bundleQty.toString()
      suggestPct = editing.suggestPercent.toString()
      taka = editing.taka.toString()
      iouType = editing.type
      remarks = editing.remarks
      extraPayable = editing.extraPayable?.toString() ?: "0"
    }
  }

  val salesD = sales.toDoubleOrNull() ?: 0.0
  val retD = returnVal.toDoubleOrNull() ?: 0.0
  val soldD = (salesD - retD).coerceAtLeast(0.0)
  val takaD = taka.toDoubleOrNull() ?: 0.0
  val pctStr = if (soldD > 0) String.format("%.2f", (takaD / soldD) * 100.0) else "0"

  // Settled bill IDs to exclude from Bill Payment dropdown
  val settledBillIds = remember(state.allIous) {
    state.allIous.mapNotNull { it.linkedBillKey?.substringBefore("|") }.toSet()
  }
  val eligibleBills: List<DeliveryBill> = remember(state.bills, selectedDaName, settledBillIds) {
    state.bills.filter { b ->
      b.status == "green" &&
        b.daName == selectedDaName &&
        !b.iouId.isNullOrBlank() &&
        b.effectiveDate >= BILL_PAYMENT_CUTOFF &&
        !settledBillIds.contains(b.id) &&
        (b.totalAmount - b.iouAmount) != 0.0
    }
  }
  val chosenBill = eligibleBills.firstOrNull { "${it.id}|${it.year}|${it.month}|${it.daName}|${it.iouId}" == selectedBillKey }
  val linkedPrevIou = chosenBill?.iouId?.let { id -> state.allIous.firstOrNull { it.id == id } }

  val filteredIous = state.ious.filter { i ->
    Formatters.isDateInMonth(i.date, state.globalMonth) &&
      (filterDa == "All DAs" || i.daName == filterDa)
  }

  fun clearForm() {
    territory = ""; mpo = ""; summary = ""; sales = ""; returnVal = "0"
    qty = ""; bundleQty = ""; taka = ""; remarks = ""; suggestPct = "2.5"
    iouType = "Delivery"; selectedBillKey = ""; extraPayable = "0"; formErr = null
    onCancelEdit()
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      MonthFilterBar(monthYm = state.globalMonth, onMonthChange = onMonthChange)
    }

    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (editing != null) "Edit IOU Entry" else "New IOU Entry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            if (editing != null) {
              OutlinedButton(onClick = ::clearForm) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel")
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePickerField("Date", date, { date = it }, Modifier.weight(1f))
            DropdownField(
              "DA Name",
              selectedDaName.ifBlank { "Select DA" },
              activeDas.map { it.name }.ifEmpty { listOf("No active DAs") },
              { selectedDaName = it; selectedBillKey = "" },
              Modifier.weight(1f),
            )
          }
          DropdownField("IOU Type", iouType, IOU_TYPES, { iouType = it })

          if (iouType == "Bill Payment") {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = CyanSoft.copy(alpha = 0.45f),
              border = androidx.compose.foundation.BorderStroke(1.dp, CyanIou.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Settle Approved Bill onto Previous IOU (Nov-2026+)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = CyanIou)
                if (eligibleBills.isEmpty()) {
                  Text("No unsettled approved bills (Nov-2026+) found for $selectedDaName.", style = MaterialTheme.typography.bodySmall)
                } else {
                  val options = eligibleBills.map { b ->
                    val diff = b.totalAmount - b.iouAmount
                    val key = "${b.id}|${b.year}|${b.month}|${b.daName}|${b.iouId}"
                    key to "${Formatters.fmtDateShort(b.effectiveDate)} | ${b.route} | Appr: ${Formatters.fmtMoney(b.totalAmount)} | Extra: ${String.format("%+.2f", diff)}"
                  }
                  DropdownField(
                    "Approved Bill",
                    options.firstOrNull { it.first == selectedBillKey }?.second ?: "Select Bill",
                    options.map { it.second },
                    { label ->
                      val match = options.firstOrNull { it.second == label }?.first.orEmpty()
                      selectedBillKey = match
                      chosenBill?.let { b ->
                        taka = b.iouAmount.toString()
                        extraPayable = String.format("%.2f", b.totalAmount - b.iouAmount)
                      } ?: run {
                        eligibleBills.firstOrNull { "${it.id}|${it.year}|${it.month}|${it.daName}|${it.iouId}" == match }?.let { b ->
                          taka = b.iouAmount.toString()
                          extraPayable = String.format("%.2f", b.totalAmount - b.iouAmount)
                        }
                      }
                    },
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(taka, {}, readOnly = true, label = { Text("Prev IOU") }, modifier = Modifier.weight(1f), singleLine = true)
                  OutlinedTextField(extraPayable, { extraPayable = it }, label = { Text("Extra (+/-)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                  val sumTotal = (taka.toDoubleOrNull() ?: 0.0) + (extraPayable.toDoubleOrNull() ?: 0.0)
                  OutlinedTextField(Formatters.fmtMoney(sumTotal), {}, readOnly = true, label = { Text("Total") }, modifier = Modifier.weight(1f), singleLine = true)
                }
              }
            }
          } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(territory, { territory = it }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(mpo, { mpo = it }, label = { Text("MPO") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(summary, { summary = it }, label = { Text("Summary") }, singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(
                sales,
                {
                  sales = it
                  val s = it.toDoubleOrNull() ?: 0.0
                  val sg = suggestPct.toDoubleOrNull() ?: 2.5
                  if (s > 0 && sg > 0) taka = String.format("%.2f", (s * sg) / 100.0)
                },
                label = { Text("TP Sales") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(returnVal, { returnVal = it }, label = { Text("Return") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(qty, { qty = it }, label = { Text("Inv. Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(bundleQty, { bundleQty = it }, label = { Text("Bundle") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                suggestPct,
                {
                  suggestPct = it
                  val s = sales.toDoubleOrNull() ?: 0.0
                  val sg = it.toDoubleOrNull() ?: 0.0
                  if (s > 0 && sg > 0) taka = String.format("%.2f", (s * sg) / 100.0)
                },
                label = { Text("Suggest %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(0.8f),
              )
              OutlinedTextField(taka, { taka = it }, label = { Text("Taka *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField("$pctStr%", {}, readOnly = true, label = { Text("Cost %") }, singleLine = true, modifier = Modifier.weight(0.8f))
            }
            OutlinedTextField(remarks, { remarks = it }, label = { Text("Admin Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }

          if (!formErr.isNullOrBlank()) Text(formErr!!, color = CrimsonErr, style = MaterialTheme.typography.bodySmall)

          Button(
            onClick = {
              if (iouType == "Bill Payment") {
                val targetIou = linkedPrevIou ?: run {
                  formErr = "Select a valid approved bill with a linked previous IOU"
                  return@Button
                }
                val exVal = extraPayable.toDoubleOrNull() ?: 0.0
                onSettleBillPayment(targetIou, exVal, selectedBillKey)
                clearForm()
                return@Button
              }
              if (selectedDaName.isBlank()) { formErr = "Select a DA"; return@Button }
              val daUser = state.users.firstOrNull { it.name == selectedDaName }
              formErr = null
              onSaveIou(
                IouItem(
                  id = editing?.id.orEmpty(),
                  year = editing?.year.orEmpty(),
                  month = editing?.month.orEmpty(),
                  daKey = editing?.daKey.orEmpty(),
                  date = date,
                  daId = daUser?.key ?: editing?.daId.orEmpty(),
                  daName = selectedDaName,
                  territory = territory.trim(),
                  mpo = mpo.trim(),
                  summary = summary.trim(),
                  sales = salesD,
                  returnVal = retD,
                  soldVal = soldD,
                  qty = qty.toIntOrNull() ?: 0,
                  bundleQty = bundleQty.toIntOrNull() ?: 0,
                  taka = takaD,
                  percent = pctStr,
                  status = editing?.status ?: "active",
                  type = iouType,
                  remarks = remarks.trim(),
                  suggestPercent = suggestPct.toDoubleOrNull() ?: 2.5,
                ),
                editing != null,
              )
              clearForm()
            },
            enabled = !state.isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(when {
              iouType == "Bill Payment" -> "Apply Extra Payable to Prev IOU"
              editing != null -> "Update IOU"
              else -> "Save IOU Entry"
            })
          }
        }
      }
    }

    // Filter + Print Register
    item {
      SectionHeader("IOU Register (${filteredIous.size})", Icons.Rounded.Payments, NavyPrimary)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DropdownField("Filter DA", filterDa, allDaNames, { filterDa = it }, Modifier.weight(1f))
        OutlinedButton(
          onClick = { PrintHelper.printIouRegister(context, Formatters.fmtMonthLabel(state.globalMonth), filterDa, filteredIous) },
          enabled = filteredIous.isNotEmpty(),
          modifier = Modifier.height(52.dp),
        ) {
          Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Print")
        }
      }
    }

    if (filteredIous.isEmpty()) {
      item { EmptyStateCard("No IOUs Found", "No IOUs recorded for ${Formatters.fmtMonthLabel(state.globalMonth)}") }
    } else {
      items(filteredIous, key = { "${it.year}_${it.month}_${it.id}" }) { iou ->
        val used = iou.status == "used" || iou.isNoBill
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${iou.daName} • ${iou.territory.ifBlank { "N/A" }}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${Formatters.fmtDateDisplay(iou.date)} • ${iou.type}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              StatusPill(if (used) "Used" else "Active", if (used) EmeraldSoft else AmberSoft, if (used) EmeraldOk else AmberWarn)
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("TP: ৳${Formatters.fmtMoney(iou.sales)} • ${iou.percent}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                "৳${Formatters.fmtMoney(iou.taka)}" + (iou.extraPayable?.let { " (Ex: ${String.format("%+.0f", it)})" }.orEmpty()),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = IndigoInfo,
                fontWeight = FontWeight.Bold,
              )
            }
            if (iou.remarks.isNotBlank()) {
              Text("Remarks: ${iou.remarks}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
              IconButton(onClick = { onEditIou(iou) }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit IOU", tint = AmberWarn) }
              IconButton(onClick = { deleteTarget = iou }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete IOU", tint = CrimsonErr) }
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(16.dp)) }
  }

  deleteTarget?.let { target ->
    ConfirmDialog(
      title = "Delete IOU",
      message = "Delete IOU for ${target.daName} (৳${Formatters.fmtMoney(target.taka)})?",
      confirmLabel = "Delete",
      isDanger = true,
      onConfirm = { onDeleteIou(target) },
      onDismiss = { deleteTarget = null },
    )
  }
}
