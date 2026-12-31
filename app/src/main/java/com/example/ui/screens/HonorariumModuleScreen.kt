package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HonDoctor
import com.example.model.HonMpo
import com.example.model.HonPayOrder
import com.example.model.HonSalesAlloc
import com.example.model.HonSalesEntry
import com.example.model.HonSettings
import com.example.model.HonSlab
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealAccent
import com.example.util.Formatters
import com.example.util.ImageCodec
import com.example.util.ModuleMath
import com.example.viewmodel.AppUiState

@Composable
fun HonorariumModuleScreen(
  state: AppUiState,
  onMonthChange: (String) -> Unit,
  onSavePayOrder: (HonPayOrder) -> Unit,
  onQuickSavePoNo: (String, String) -> Unit,
  onToggleCancelPo: (String, Boolean) -> Unit,
  onDeletePayOrder: (String) -> Unit,
  onSaveMpoSale: (String, HonSalesEntry) -> Unit,
  onSaveSalesAlloc: (String, String, String, HonSalesAlloc) -> Unit,
  onAutoDistribute: (String) -> Unit,
  onToggleHold: (String, String, Boolean) -> Unit,
  onSaveDoctor: (HonDoctor, String) -> Unit,
  onDeleteDoctor: (String) -> Unit,
  onSaveMpo: (HonMpo) -> Unit,
  onDeleteMpo: (String) -> Unit,
  onSaveSettings: (HonSettings) -> Unit,
  onSaveSignature: (String, String) -> Unit,
  onSaveAreas: (List<String>) -> Unit,
) {
  val context = LocalContext.current
  val ym = state.globalMonth.ifBlank { Formatters.currentMonthIso() }
  val subTabs = remember { listOf("PO Entry", "MPO Sales", "Reports", "Doctors", "MPOs", "Settings") }
  var activeSubTab by remember { mutableStateOf("PO Entry") }

  val docById = remember(state.honDoctors) { state.honDoctors.associateBy { it.id } }
  val mpoById = remember(state.honMpos) { state.honMpos.associateBy { it.id } }
  val salesMap = remember(state.honMpoSalesByMonth, ym) { state.honMpoSalesByMonth[ym].orEmpty() }
  val prevSalesMap = remember(state.honMpoSalesByMonth, ym) { state.honMpoSalesByMonth[ModuleMath.prevMonthIso(ym)].orEmpty() }
  val allocByMpo = remember(state.honSalesWiseByMonth, ym) { state.honSalesWiseByMonth[ym].orEmpty() }
  val holdups = remember(state.honHoldupsByMonth, ym) { state.honHoldupsByMonth[ym].orEmpty() }
  val monthPos = remember(state.honPayOrders, ym) { state.honPayOrders.filter { it.month == ym || ym.isBlank() } }

  Column(modifier = Modifier.fillMaxSize().testTag("honorarium_module_screen")) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      subTabs.forEach { tab ->
        val label = when (tab) {
          "PO Entry" -> "PO Entry (${monthPos.size})"
          "Doctors" -> "Doctors (${state.honDoctors.size})"
          "MPOs" -> "MPOs (${state.honMpos.size})"
          else -> tab
        }
        FilterChip(
          selected = activeSubTab == tab,
          onClick = { activeSubTab = tab },
          label = { Text(label) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("hon_subtab_${tab.lowercase().replace(" ", "_")}"),
        )
      }
    }

    when (activeSubTab) {
      "PO Entry" -> {
        var editingPoId by remember { mutableStateOf("") }
        val activeDocs = remember(state.honDoctors) { state.honDoctors.filter { it.active } }
        val docLabels = remember(activeDocs) { activeDocs.map { "${it.name} (${it.doctorId})" } }
        var selectedDocIdx by remember(activeDocs) { mutableStateOf(0) }
        var poNo by remember { mutableStateOf("") }
        var poDate by remember { mutableStateOf(Formatters.todayIso()) }
        var amtStr by remember { mutableStateOf("") }
        var poType by remember(state.honSettings) { mutableStateOf(state.honSettings.defaultType) }
        var remarks by remember { mutableStateOf("") }
        var poImage by remember { mutableStateOf("") }
        var pendingDelete by remember { mutableStateOf<HonPayOrder?>(null) }

        val poImgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) poImage = ImageCodec.uriToDataUrl(context, uri, 800, 75).orEmpty()
        }

        val amountNum = amtStr.toDoubleOrNull() ?: 0.0
        val (comm, vat) = remember(amountNum, state.honSettings.commissionSlabs) {
          ModuleMath.calcCommissionAndVat(amountNum, state.honSettings.commissionSlabs)
        }
        val activeSum = remember(monthPos) { monthPos.filter { !it.isCancelled }.sumOf { it.amount } }
        val totalCommVat = remember(monthPos) { monthPos.filter { !it.isCancelled }.sumOf { it.commission + it.vat } }

        if (pendingDelete != null) {
          ConfirmDialog("Delete Pay Order", "Delete PO ${pendingDelete?.payOrderNo}?", "Delete", true, { pendingDelete?.let { onDeletePayOrder(it.id) } }, { pendingDelete = null })
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item { MonthFilterBar(ym, onMonthChange) }
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text("${state.activeDepot.name} Depot — Doctor Honorarium & Pay Order", fontWeight = FontWeight.Bold)
                Text("Auto DB: ${state.activeDepot.dbUrlFor("honorarium")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Active PO Value", "৳${Formatters.fmtWhole(activeSum)}", Icons.Rounded.AccountBalance, EmeraldOk, Modifier.weight(1f))
              KpiCard("Comm + 15% VAT", "৳${Formatters.fmtMoney(totalCommVat)}", Icons.Rounded.MedicalServices, IndigoInfo, Modifier.weight(1f))
            }
          }
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (editingPoId.isBlank()) "Create Pay Order" else "Edit Pay Order", fontWeight = FontWeight.Bold)
                DropdownField(
                  label = "Doctor",
                  selected = docLabels.getOrElse(selectedDocIdx) { "Select Doctor" },
                  options = docLabels.ifEmpty { listOf("No Doctors") },
                  onSelected = { chosen ->
                    val idx = docLabels.indexOf(chosen)
                    if (idx >= 0) {
                      selectedDocIdx = idx
                      val d = activeDocs[idx]
                      val mId = ModuleMath.doctorMpoForMonth(d, ym)
                      val alloc = allocByMpo[mId]?.get(d.id)?.amount
                      amtStr = (alloc ?: d.amount).let { if (it > 0) it.toString() else "" }
                    }
                  },
                  modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = poNo, onValueChange = { poNo = it }, label = { Text("Pay Order No") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Amount (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Auto Slab Commission: ৳${Formatters.fmtMoney(comm)} • VAT (15%): ৳${Formatters.fmtMoney(vat)}", style = MaterialTheme.typography.bodySmall, color = TealAccent, fontWeight = FontWeight.SemiBold)
                DatePickerField("PO Date", poDate, onDateSelected = { poDate = it }, modifier = Modifier.fillMaxWidth())
                DropdownField("PO Favor Type", poType, listOf("In Favor of Doctor", "In Favor of Chemist", "Bearer / Cash"), onSelected = { poType = it }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { poImgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) { Text(if (poImage.isBlank()) "Attach PO Image" else "PO Image ✓") }
                  Button(
                    onClick = {
                      val d = activeDocs.getOrNull(selectedDocIdx) ?: return@Button
                      val mId = ModuleMath.doctorMpoForMonth(d, ym)
                      val s = salesMap[mId]
                      onSavePayOrder(
                        HonPayOrder(
                          id = editingPoId,
                          doctorId = d.id,
                          mpoId = mId,
                          amount = amountNum,
                          month = ym,
                          payOrderNo = poNo,
                          poDate = poDate,
                          poType = poType,
                          commission = comm,
                          vat = vat,
                          tp1 = s?.tp1 ?: 0.0,
                          tp2 = s?.tp2 ?: 0.0,
                          remarks = remarks,
                          poImage = poImage,
                        ),
                      )
                      editingPoId = ""; poNo = ""; amtStr = ""; remarks = ""; poImage = ""
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hon_save_po_btn"),
                  ) { Text(if (editingPoId.isBlank()) "Save PO" else "Update PO") }
                }
              }
            }
          }

          if (monthPos.isEmpty()) {
            item { EmptyStateCard("No Pay Orders ($ym)", "Select a Doctor above to issue a Pay Order.") }
          } else {
            items(monthPos, key = { it.id }) { po ->
              val d = docById[po.doctorId]
              val m = mpoById[po.mpoId]
              var inlineNo by remember(po.id, po.payOrderNo) { mutableStateOf(po.payOrderNo) }
              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(d?.name ?: po.doctorId, fontWeight = FontWeight.Bold)
                        StatusPill(if (po.isCancelled) "Cancelled" else "Active", if (po.isCancelled) CrimsonSoft else EmeraldSoft, if (po.isCancelled) CrimsonErr else EmeraldOk)
                      }
                      Text("MPO: ${m?.name ?: "-"} • ${po.poDate} • Comm ৳${Formatters.fmtMoney(po.commission)} + VAT ৳${Formatters.fmtMoney(po.vat)}", style = MaterialTheme.typography.bodySmall)
                      Text("৳${Formatters.fmtMoney(po.amount)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily), color = NavyPrimary, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { onToggleCancelPo(po.id, !po.isCancelled) }) {
                      Icon(if (po.isCancelled) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, contentDescription = "Toggle Cancel", tint = AmberWarn)
                    }
                    IconButton(onClick = {
                      editingPoId = po.id; poNo = po.payOrderNo; poDate = po.poDate; amtStr = po.amount.toString(); poType = po.poType; remarks = po.remarks; poImage = po.poImage
                      val di = activeDocs.indexOfFirst { it.id == po.doctorId }
                      if (di >= 0) selectedDocIdx = di
                    }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { pendingDelete = po }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = inlineNo, onValueChange = { inlineNo = it }, label = { Text("Quick PO No") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { onQuickSavePoNo(po.id, inlineNo) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save No") }
                  }
                }
              }
            }
          }
        }
      }

      "MPO Sales" -> {
        val activeMpos = remember(state.honMpos) { state.honMpos.filter { it.active } }
        val qualifiedLimit = state.honSettings.qualifiedCurrentMonth
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item { MonthFilterBar(ym, onMonthChange) }
          item {
            Button(
              onClick = { onAutoDistribute(ym) },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hon_autodist_btn"),
            ) { Text("Auto-Distribute Earned Honorarium ($ym)") }
          }
          if (activeMpos.isEmpty()) {
            item { EmptyStateCard("No Active MPOs", "Add MPOs in the MPOs tab first.") }
          } else {
            items(activeMpos, key = { it.id }) { mpo ->
              val cur = salesMap[mpo.id]
              val prevTp2 = prevSalesMap[mpo.id]?.tp2 ?: 0.0
              var tp1Str by remember(ym, mpo.id, cur) { mutableStateOf((cur?.tp1 ?: prevTp2).let { if (it > 0) it.toString() else "" }) }
              var tp2Str by remember(ym, mpo.id, cur) { mutableStateOf((cur?.tp2 ?: 0.0).let { if (it > 0) it.toString() else "" }) }
              var commitStr by remember(ym, mpo.id, cur) { mutableStateOf((cur?.commit ?: 0.0).let { if (it > 0) it.toString() else "" }) }
              val tp2Val = tp2Str.toDoubleOrNull() ?: 0.0
              val earned = ModuleMath.calcEarnedHonorarium(tp2Val, qualifiedLimit)
              val qualified = tp2Val >= qualifiedLimit

              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${mpo.name} (${mpo.territory})", fontWeight = FontWeight.Bold)
                      Text("Earned Pool: ৳${Formatters.fmtWhole(earned)}", style = MaterialTheme.typography.bodySmall, color = TealAccent, fontWeight = FontWeight.SemiBold)
                    }
                    StatusPill(if (qualified) "Qualified" else "Below Limit", if (qualified) EmeraldSoft else AmberSoft, if (qualified) EmeraldOk else AmberWarn)
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = tp1Str, onValueChange = { tp1Str = it }, label = { Text("TP1") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = tp2Str, onValueChange = { tp2Str = it }, label = { Text("TP2") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = commitStr, onValueChange = { commitStr = it }, label = { Text("Commit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                  }
                  OutlinedButton(
                    onClick = { onSaveMpoSale(ym, HonSalesEntry(mpoId = mpo.id, month = ym, tp1 = tp1Str.toDoubleOrNull() ?: 0.0, tp2 = tp2Val, commit = commitStr.toDoubleOrNull() ?: 0.0)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                  ) { Text("Save ${mpo.name} Sales") }
                }
              }
            }
          }
        }
      }

      "Reports" -> {
        var repSub by remember { mutableStateOf("Sheet") }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item { MonthFilterBar(ym, onMonthChange) }
          item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("Sheet", "PO Report", "Labels", "Gallery").forEach { r ->
                FilterChip(selected = repSub == r, onClick = { repSub = r }, label = { Text(r) }, modifier = Modifier.heightIn(min = 48.dp))
              }
            }
          }
          when (repSub) {
            "Sheet" -> {
              item {
                Button(
                  onClick = { PrintHelper.printHonSheet(context, state.activeDepot.name, ym, state.honDoctors, state.honMpos, salesMap, allocByMpo, holdups) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hon_print_sheet_btn"),
                ) {
                  Icon(Icons.Rounded.Print, contentDescription = null)
                  Spacer(Modifier.size(8.dp))
                  Text("Print Honorarium Sheet (12/Page A4)")
                }
              }
              items(state.honDoctors.filter { it.active }, key = { it.id }) { doc ->
                val mId = ModuleMath.doctorMpoForMonth(doc, ym)
                val mName = mpoById[mId]?.name ?: "-"
                val isHold = holdups.contains(doc.id)
                val curAlloc = allocByMpo[mId]?.get(doc.id)?.amount ?: doc.amount
                var amtEdit by remember(ym, doc.id, curAlloc) { mutableStateOf(curAlloc.toString()) }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text("${doc.doctorId} — ${doc.name}", fontWeight = FontWeight.Bold)
                        Text("MPO: $mName • ${doc.bankName} (${doc.acNo})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      }
                      OutlinedButton(
                        onClick = { onToggleHold(ym, doc.id, !isHold) },
                        colors = if (isHold) ButtonDefaults.outlinedButtonColors(contentColor = CrimsonErr) else ButtonDefaults.outlinedButtonColors(),
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) {
                        Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(if (isHold) "HOLD" else "Active")
                      }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                      OutlinedTextField(value = amtEdit, onValueChange = { amtEdit = it }, label = { Text("Payable (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                      OutlinedButton(
                        onClick = {
                          val v = amtEdit.toDoubleOrNull() ?: 0.0
                          onSaveSalesAlloc(ym, mId, doc.id, HonSalesAlloc(amount = v, defaultAmount = doc.amount, manuallyEdited = true))
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) { Text("Save") }
                    }
                  }
                }
              }
            }

            "PO Report" -> {
              item {
                Button(
                  onClick = { PrintHelper.printHonPoReport(context, state.activeDepot.name, ym, monthPos, state.honDoctors, state.honMpos) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hon_print_poreport_btn"),
                ) {
                  Icon(Icons.Rounded.Print, contentDescription = null)
                  Spacer(Modifier.size(8.dp))
                  Text("Print Pay Order Report (8/Page A4)")
                }
              }
              items(monthPos, key = { it.id }) { po ->
                val d = docById[po.doctorId]
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                  Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${po.payOrderNo.ifBlank { "-" }} • ${d?.name ?: po.doctorId}", fontWeight = FontWeight.Bold)
                      Text("${po.poDate} • Comm ৳${Formatters.fmtMoney(po.commission)} • VAT ৳${Formatters.fmtMoney(po.vat)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("৳${Formatters.fmtMoney(po.amount + po.commission + po.vat)}", fontWeight = FontWeight.Bold, color = NavyPrimary)
                  }
                }
              }
            }

            "Labels" -> {
              item {
                Button(
                  onClick = { PrintHelper.printHonLabels(context, state.activeDepot.name, ym, state.honDoctors, state.honMpos, holdups) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hon_print_labels_btn"),
                ) {
                  Icon(Icons.Rounded.Print, contentDescription = null)
                  Spacer(Modifier.size(8.dp))
                  Text("Print 10-Up Envelope Address Labels (A4)")
                }
              }
              items(state.honDoctors.filter { it.active && !holdups.contains(it.id) }, key = { it.id }) { d ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                  Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${d.doctorId} — ${d.name}", fontWeight = FontWeight.Bold)
                    Text("${d.degree} (${d.specialty}) • ${d.chamber}", style = MaterialTheme.typography.bodySmall)
                    Text("Mobile: ${d.mobile} • Territory: ${d.territory}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
              }
            }

            else -> {
              val withImages = monthPos.filter { it.poImage.isNotBlank() }
              if (withImages.isEmpty()) {
                item { EmptyStateCard("No PO Images", "Attach Pay Order photos in the PO Entry tab.") }
              } else {
                items(withImages, key = { it.id }) { po ->
                  Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                      Text("${po.payOrderNo.ifBlank { po.poDate }} — ${docById[po.doctorId]?.name ?: po.doctorId}", fontWeight = FontWeight.Bold)
                      ImageCodec.decodeDataUrl(po.poImage)?.let { bmp ->
                        Image(bitmap = bmp, contentDescription = "Pay Order Scan", modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      "Doctors" -> {
        var editingDoc by remember { mutableStateOf<HonDoctor?>(null) }
        val nextCode = remember(state.activeDepot.code, state.honDoctors.size) {
          val c = state.activeDepot.code.ifBlank { "KS" }.uppercase()
          "${c}DOC${(state.honDoctors.size + 1).toString().padStart(2, '0')}"
        }
        var docCode by remember(editingDoc) { mutableStateOf(editingDoc?.doctorId ?: nextCode) }
        var docName by remember(editingDoc) { mutableStateOf(editingDoc?.name ?: "") }
        var degree by remember(editingDoc) { mutableStateOf(editingDoc?.degree ?: "") }
        var specialty by remember(editingDoc) { mutableStateOf(editingDoc?.specialty ?: "") }
        var chamber by remember(editingDoc) { mutableStateOf(editingDoc?.chamber ?: "") }
        var mobile by remember(editingDoc) { mutableStateOf(editingDoc?.mobile ?: "") }
        var territory by remember(editingDoc) { mutableStateOf(editingDoc?.territory ?: "") }
        var baseAmt by remember(editingDoc) { mutableStateOf(if ((editingDoc?.amount ?: 0.0) > 0) editingDoc!!.amount.toString() else "") }
        var bankName by remember(editingDoc) { mutableStateOf(editingDoc?.bankName ?: "") }
        var acNo by remember(editingDoc) { mutableStateOf(editingDoc?.acNo ?: "") }
        var branchName by remember(editingDoc) { mutableStateOf(editingDoc?.branchName ?: "") }
        val mpoLabels = remember(state.honMpos) { state.honMpos.map { "${it.name} (${it.territory})" } }
        var selectedMpoIdx by remember(editingDoc, state.honMpos) {
          mutableStateOf(state.honMpos.indexOfFirst { it.id == editingDoc?.assignedMpoId }.coerceAtLeast(0))
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (editingDoc == null) "Register Doctor" else "Edit Doctor", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = docCode, onValueChange = { docCode = it.uppercase() }, label = { Text("Doc ID") }, singleLine = true, modifier = Modifier.weight(0.8f))
                  OutlinedTextField(value = docName, onValueChange = { docName = it }, label = { Text("Doctor Name") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = degree, onValueChange = { degree = it }, label = { Text("Degree") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = specialty, onValueChange = { specialty = it }, label = { Text("Specialty") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = chamber, onValueChange = { chamber = it }, label = { Text("Chamber / Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = territory, onValueChange = { territory = it }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = baseAmt, onValueChange = { baseAmt = it }, label = { Text("Default ৳") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.9f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = acNo, onValueChange = { acNo = it }, label = { Text("A/C No") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = branchName, onValueChange = { branchName = it }, label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (mpoLabels.isNotEmpty()) {
                  DropdownField(
                    label = "Assigned MPO",
                    selected = mpoLabels.getOrElse(selectedMpoIdx) { "Select MPO" },
                    options = mpoLabels,
                    onSelected = { chosen -> val idx = mpoLabels.indexOf(chosen); if (idx >= 0) selectedMpoIdx = idx },
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
                Button(
                  onClick = {
                    if (docName.isNotBlank()) {
                      val mpoId = state.honMpos.getOrNull(selectedMpoIdx)?.id.orEmpty()
                      onSaveDoctor(
                        HonDoctor(
                          id = editingDoc?.id.orEmpty(),
                          doctorId = docCode,
                          name = docName,
                          degree = degree,
                          specialty = specialty,
                          chamber = chamber,
                          mobile = mobile,
                          territory = territory,
                          amount = baseAmt.toDoubleOrNull() ?: 0.0,
                          bankName = bankName,
                          acNo = acNo,
                          branchName = branchName,
                          assignedMpoId = mpoId,
                          mpoHistory = editingDoc?.mpoHistory.orEmpty(),
                          active = true,
                        ),
                        editingDoc?.assignedMpoId.orEmpty(),
                      )
                      editingDoc = null
                    }
                  },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (editingDoc == null) "Save Doctor" else "Update Doctor") }
              }
            }
          }
          items(state.honDoctors, key = { it.id }) { d ->
            val mName = mpoById[d.assignedMpoId]?.name ?: "-"
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${d.doctorId} — ${d.name}", fontWeight = FontWeight.Bold)
                  Text("MPO: $mName • ৳${Formatters.fmtWhole(d.amount)} • ${d.bankName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { editingDoc = d }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = { onDeleteDoctor(d.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
              }
            }
          }
        }
      }

      "MPOs" -> {
        var editingMpo by remember { mutableStateOf<HonMpo?>(null) }
        var mName by remember(editingMpo) { mutableStateOf(editingMpo?.name ?: "") }
        var empId by remember(editingMpo) { mutableStateOf(editingMpo?.employeeId ?: "") }
        var area by remember(editingMpo) { mutableStateOf(editingMpo?.area ?: state.honAreas.firstOrNull().orEmpty()) }
        var territory by remember(editingMpo) { mutableStateOf(editingMpo?.territory ?: "") }
        var mobile by remember(editingMpo) { mutableStateOf(editingMpo?.mobile ?: "") }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (editingMpo == null) "Register MPO" else "Edit MPO", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = empId, onValueChange = { empId = it }, label = { Text("Employee ID") }, singleLine = true, modifier = Modifier.weight(0.9f))
                  OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("MPO Name") }, singleLine = true, modifier = Modifier.weight(1.3f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Area") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = territory, onValueChange = { territory = it }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                  onClick = {
                    if (mName.isNotBlank()) {
                      onSaveMpo(HonMpo(id = editingMpo?.id.orEmpty(), name = mName, employeeId = empId, area = area, territory = territory, mobile = mobile, joiningDate = Formatters.todayIso(), active = true))
                      editingMpo = null
                    }
                  },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (editingMpo == null) "Save MPO" else "Update MPO") }
              }
            }
          }
          items(state.honMpos, key = { it.id }) { m ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${m.name} (${m.employeeId})", fontWeight = FontWeight.Bold)
                  Text("Area: ${m.area} • Territory: ${m.territory} • ${m.mobile}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { editingMpo = m }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = { onDeleteMpo(m.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
              }
            }
          }
        }
      }

      "Settings" -> {
        var defaultType by remember(state.honSettings) { mutableStateOf(state.honSettings.defaultType) }
        var qualCur by remember(state.honSettings) { mutableStateOf(state.honSettings.qualifiedCurrentMonth.toString()) }
        var qualNext by remember(state.honSettings) { mutableStateOf(state.honSettings.qualifiedNextMonth.toString()) }
        var newArea by remember { mutableStateOf("") }
        var sigSlot by remember { mutableStateOf("dic") }
        val sigPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) ImageCodec.uriToDataUrl(context, uri, 360, 85)?.let { onSaveSignature(sigSlot, it) }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pay Order & Qualification Settings", fontWeight = FontWeight.Bold)
                DropdownField("Default PO Type", defaultType, listOf("In Favor of Doctor", "In Favor of Chemist", "Bearer / Cash"), onSelected = { defaultType = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = qualCur, onValueChange = { qualCur = it }, label = { Text("Qualified Sales (Current)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = qualNext, onValueChange = { qualNext = it }, label = { Text("Qualified Sales (Next)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(
                  onClick = {
                    onSaveSettings(state.honSettings.copy(defaultType = defaultType, qualifiedCurrentMonth = qualCur.toDoubleOrNull() ?: 80000.0, qualifiedNextMonth = qualNext.toDoubleOrNull() ?: 80000.0))
                  },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Save Honorarium Settings") }
              }
            }
          }
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Areas & Approval Signatures", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = newArea, onValueChange = { newArea = it }, label = { Text("New Area Name") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedButton(
                    onClick = { if (newArea.isNotBlank()) { onSaveAreas(state.honAreas + newArea.trim()); newArea = "" } },
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) { Text("Add Area") }
                }
                state.honAreas.forEach { areaItem ->
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(areaItem)
                    IconButton(onClick = { onSaveAreas(state.honAreas.filterNot { it == areaItem }) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = CrimsonErr) }
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(onClick = { sigSlot = "dic"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (state.honSettings.dicSign.isBlank()) "Upload DIC Sign" else "DIC Sign ✓")
                  }
                  OutlinedButton(onClick = { sigSlot = "rsm"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(if (state.honSettings.rsmSign.isBlank()) "Upload RSM Sign" else "RSM Sign ✓")
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
