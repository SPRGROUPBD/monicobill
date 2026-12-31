package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.model.DccApplicant
import com.example.model.DccForm
import com.example.model.DccMgmtPerson
import com.example.model.DccSignatures
import com.example.model.DccUserAccount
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.util.ImageCodec
import com.example.viewmodel.AppUiState

@Composable
fun DccModuleScreen(
  state: AppUiState,
  onSaveForm: (DccForm) -> Unit,
  onTransitionForm: (String, String, String) -> Unit,
  onDeleteForm: (String) -> Unit,
  onSaveApplicant: (DccApplicant) -> Unit,
  onSaveMgmt: (String, DccMgmtPerson) -> Unit,
  onSaveDccUser: (DccUserAccount) -> Unit,
  onDeleteMaster: (String) -> Unit,
) {
  val context = LocalContext.current
  val subTabs = remember { listOf("Dashboard", "Form", "History", "Master") }
  var activeSubTab by remember { mutableStateOf("History") }
  var editingForm by remember { mutableStateOf<DccForm?>(null) }

  val amPending = remember(state.dccForms) { state.dccForms.count { it.status == "Pending at AM" } }
  val rsmPending = remember(state.dccForms) { state.dccForms.count { it.status == "Pending at RSM" } }
  val dicPending = remember(state.dccForms) { state.dccForms.count { it.status == "Pending at DIC" } }
  val approvedCount = remember(state.dccForms) { state.dccForms.count { it.status == "Approved" } }

  Column(modifier = Modifier.fillMaxSize().testTag("dcc_module_screen")) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      subTabs.forEach { tab ->
        val label = when (tab) {
          "History" -> "Applications (${state.dccForms.size})"
          "Form" -> if (editingForm != null) "Edit Form" else "+ New Form"
          else -> tab
        }
        FilterChip(
          selected = activeSubTab == tab,
          onClick = { activeSubTab = tab },
          label = { Text(label) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("dcc_subtab_${tab.lowercase()}"),
        )
      }
    }

    when (activeSubTab) {
      "Dashboard" -> {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text("${state.activeDepot.name} Depot — DCC Application System", fontWeight = FontWeight.Bold)
                Text("Auto DB: ${state.activeDepot.dbUrlFor("dcc")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Total Forms", "${state.dccForms.size}", Icons.AutoMirrored.Rounded.Assignment, IndigoInfo, Modifier.weight(1f))
              KpiCard("Approved", "$approvedCount", Icons.Rounded.CheckCircle, EmeraldOk, Modifier.weight(1f))
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("At AM / RSM", "$amPending / $rsmPending", Icons.Rounded.PendingActions, AmberWarn, Modifier.weight(1f))
              KpiCard("At DIC", "$dicPending", Icons.Rounded.PendingActions, CrimsonErr, Modifier.weight(1f))
            }
          }
          item {
            Button(
              onClick = { editingForm = null; activeSubTab = "Form" },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("+ Create New DCC Application") }
          }
        }
      }

      "Form" -> {
        val code = state.activeDepot.code.ifBlank { "KS" }.uppercase()
        val ymCompact = Formatters.currentMonthIso().replace("-", "")
        val defaultNo = remember(state.dccForms.size, code) {
          val prefix = "$code-DCC$ymCompact"
          val n = state.dccForms.count { it.formNumber.startsWith(prefix) } + 1
          "$prefix${n.toString().padStart(2, '0')}"
        }
        val base = editingForm
        var formNumber by remember(base) { mutableStateOf(base?.formNumber?.ifBlank { defaultNo } ?: defaultNo) }
        var formId by remember(base) { mutableStateOf(base?.formId ?: "") }
        var dateBangla by remember(base) { mutableStateOf(base?.dateBangla?.ifBlank { Formatters.todayIso() } ?: Formatters.todayIso()) }
        var chemistCode by remember(base) { mutableStateOf(base?.chemistCode ?: "") }
        var pharmacyName by remember(base) { mutableStateOf(base?.pharmacyName ?: "") }
        var pharmacyAddress by remember(base) { mutableStateOf(base?.pharmacyAddress ?: "") }
        var dccName by remember(base) { mutableStateOf(base?.dccName ?: "") }
        var dccMobile by remember(base) { mutableStateOf(base?.dccMobile ?: "") }
        var startDate by remember(base) { mutableStateOf(base?.startDate?.ifBlank { Formatters.todayIso() } ?: Formatters.todayIso()) }
        var endDate by remember(base) { mutableStateOf(base?.endDate?.ifBlank { Formatters.todayIso() } ?: Formatters.todayIso()) }
        var salesStr by remember(base) { mutableStateOf(if ((base?.salesAmount ?: 0.0) > 0) base!!.salesAmount.toString() else "") }
        var discStr by remember(base) { mutableStateOf(if ((base?.discountPercent ?: 0.0) > 0) base!!.discountPercent.toString() else "") }
        var applicantId by remember(base) { mutableStateOf(base?.applicantId ?: "") }
        var depotName by remember(base) { mutableStateOf(base?.depotName?.ifBlank { state.activeDepot.name.uppercase() } ?: state.activeDepot.name.uppercase()) }
        var region by remember(base) { mutableStateOf(base?.region ?: "") }
        var territory by remember(base) { mutableStateOf(base?.territory ?: "") }
        var mpoName by remember(base) { mutableStateOf(base?.mpoName ?: "") }
        var amName by remember(base) { mutableStateOf(base?.amName ?: state.dccAmList.firstOrNull()?.name.orEmpty()) }
        var rsmName by remember(base) { mutableStateOf(base?.rsmName ?: state.dccRsmList.firstOrNull()?.name.orEmpty()) }
        var dicName by remember(base) { mutableStateOf(base?.dicName?.ifBlank { state.currentUser?.name.orEmpty() } ?: state.currentUser?.name.orEmpty()) }
        var dicDate by remember(base) { mutableStateOf(base?.dicDate?.ifBlank { Formatters.todayIso() } ?: Formatters.todayIso()) }
        var chemistSignText by remember(base) { mutableStateOf(base?.chemistSignText ?: "") }
        var sigs by remember(base) { mutableStateOf(base?.signatures ?: DccSignatures()) }
        var activeSigSlot by remember { mutableStateOf<String?>(null) }

        val sigPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          val slot = activeSigSlot ?: return@rememberLauncherForActivityResult
          if (uri != null) {
            ImageCodec.uriToDataUrl(context, uri, 360, 85)?.let { data ->
              sigs = updateDccSig(sigs, slot, data)
            }
          }
          activeSigSlot = null
        }

        if (activeSigSlot != null) {
          val slot = activeSigSlot!!
          SignatureDrawDialog(
            slotTitle = "Draw Signature (${slot.uppercase()})",
            onDismiss = { activeSigSlot = null },
            onSave = { dataUrl ->
              sigs = updateDccSig(sigs, slot, dataUrl)
              activeSigSlot = null
            },
          )
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Official DCC Application Form", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = formNumber, onValueChange = { formNumber = it.uppercase() }, label = { Text("Form Number") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = formId, onValueChange = { formId = it.uppercase() }, label = { Text("Form ID") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                DatePickerField("Application Date", dateBangla, onDateSelected = { dateBangla = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = chemistCode, onValueChange = { chemistCode = it.uppercase() }, label = { Text("Chemist Code") }, singleLine = true, modifier = Modifier.weight(0.9f))
                  OutlinedTextField(value = pharmacyName, onValueChange = { pharmacyName = it.uppercase() }, label = { Text("Pharmacy Name") }, singleLine = true, modifier = Modifier.weight(1.3f).testTag("dcc_pharmacy_input"))
                }
                OutlinedTextField(value = pharmacyAddress, onValueChange = { pharmacyAddress = it.uppercase() }, label = { Text("Pharmacy Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = dccName, onValueChange = { dccName = it.uppercase() }, label = { Text("DCC / Owner Name") }, singleLine = true, modifier = Modifier.weight(1.2f))
                  OutlinedTextField(value = dccMobile, onValueChange = { dccMobile = it }, label = { Text("Mobile") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  DatePickerField("Start Date", startDate, onDateSelected = { startDate = it }, modifier = Modifier.weight(1f))
                  DatePickerField("End Date", endDate, onDateSelected = { endDate = it }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = salesStr, onValueChange = { salesStr = it }, label = { Text("Sales Target (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = discStr, onValueChange = { discStr = it }, label = { Text("Discount %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.9f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  OutlinedTextField(
                    value = applicantId,
                    onValueChange = { next ->
                      applicantId = next.uppercase()
                      val found = state.dccApplicants.firstOrNull { it.id.equals(next.trim(), true) }
                      if (found != null) {
                        mpoName = found.name
                        depotName = found.depotName.ifBlank { depotName }
                        region = found.region
                        territory = found.territory
                      }
                    },
                    label = { Text("Applicant ID (Auto Lookup)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(value = mpoName, onValueChange = { mpoName = it.uppercase() }, label = { Text("MPO Name") }, singleLine = true, modifier = Modifier.weight(1.2f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = depotName, onValueChange = { depotName = it.uppercase() }, label = { Text("Depot") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = region, onValueChange = { region = it.uppercase() }, label = { Text("Region") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = territory, onValueChange = { territory = it.uppercase() }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (state.dccAmList.isNotEmpty()) {
                  DropdownField("AM Name", amName, state.dccAmList.map { it.name }, onSelected = { amName = it }, modifier = Modifier.fillMaxWidth())
                } else {
                  OutlinedTextField(value = amName, onValueChange = { amName = it.uppercase() }, label = { Text("AM Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (state.dccRsmList.isNotEmpty()) {
                  DropdownField("RSM Name", rsmName, state.dccRsmList.map { it.name }, onSelected = { rsmName = it }, modifier = Modifier.fillMaxWidth())
                } else {
                  OutlinedTextField(value = rsmName, onValueChange = { rsmName = it.uppercase() }, label = { Text("RSM Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = dicName, onValueChange = { dicName = it.uppercase() }, label = { Text("DIC Name") }, singleLine = true, modifier = Modifier.weight(1.2f))
                  DatePickerField("DIC Date", dicDate, onDateSelected = { dicDate = it }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = chemistSignText, onValueChange = { chemistSignText = it.uppercase() }, label = { Text("Chemist Sign / Stamp Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("7 Official Signatures (Tap to Draw)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  listOf("mpo", "am", "rsm", "pmd", "hop", "it", "dic").forEach { slot ->
                    val hasSig = getDccSig(sigs, slot).isNotBlank()
                    OutlinedButton(
                      onClick = { activeSigSlot = slot },
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("${slot.uppercase()} ${if (hasSig) "✓" else "+"}") }
                  }
                }
                OutlinedButton(
                  onClick = { activeSigSlot = "dic"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Upload DIC Signature Image") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = {
                      if (pharmacyName.isNotBlank()) {
                        onSaveForm(
                          DccForm(
                            key = base?.key ?: "",
                            formNumber = formNumber,
                            formId = formId,
                            dateBangla = dateBangla,
                            chemistCode = chemistCode,
                            pharmacyName = pharmacyName,
                            pharmacyAddress = pharmacyAddress,
                            dccName = dccName,
                            dccMobile = dccMobile,
                            startDate = startDate,
                            endDate = endDate,
                            salesAmount = salesStr.toDoubleOrNull() ?: 0.0,
                            discountPercent = discStr.toDoubleOrNull() ?: 0.0,
                            applicantId = applicantId,
                            depotName = depotName,
                            region = region,
                            territory = territory,
                            mpoName = mpoName,
                            amName = amName,
                            rsmName = rsmName,
                            dicName = dicName,
                            dicDate = dicDate,
                            chemistSignText = chemistSignText,
                            signatures = sigs,
                            status = base?.status ?: "Pending at AM",
                            remarks = base?.remarks ?: "",
                            createdBy = base?.createdBy ?: "",
                            createdAt = base?.createdAt ?: "",
                          ),
                        )
                        editingForm = null
                        activeSubTab = "History"
                      }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dcc_submit_btn"),
                  ) { Text(if (base == null) "Submit DCC Form" else "Update Form") }
                  if (base != null) {
                    OutlinedButton(onClick = { editingForm = null; activeSubTab = "History" }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                  }
                }
              }
            }
          }
        }
      }

      "History" -> {
        var statusFilter by remember { mutableStateOf("ALL") }
        var search by remember { mutableStateOf("") }
        var pendingDelete by remember { mutableStateOf<DccForm?>(null) }
        var rejectTarget by remember { mutableStateOf<Pair<DccForm, String>?>(null) }
        var rejectReason by remember { mutableStateOf("") }

        val statuses = remember { listOf("ALL", "Pending at AM", "Pending at RSM", "Pending at DIC", "Approved", "Rejected") }
        val filtered = remember(state.dccForms, statusFilter, search) {
          state.dccForms.filter { f ->
            (statusFilter == "ALL" || f.status == statusFilter) &&
              (search.isBlank() || f.formNumber.contains(search, true) || f.pharmacyName.contains(search, true) || f.mpoName.contains(search, true))
          }
        }

        if (pendingDelete != null) {
          ConfirmDialog("Delete DCC Form", "Delete ${pendingDelete?.formNumber}?", "Delete", true, { pendingDelete?.let { onDeleteForm(it.key) } }, { pendingDelete = null })
        }
        if (rejectTarget != null) {
          val (target, nextSt) = rejectTarget!!
          AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("$nextSt — ${target.formNumber}", fontWeight = FontWeight.Bold) },
            text = { OutlinedTextField(value = rejectReason, onValueChange = { rejectReason = it }, label = { Text("Remarks / Reason") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
              TextButton(onClick = {
                onTransitionForm(target.key, nextSt, rejectReason)
                rejectTarget = null; rejectReason = ""
              }) { Text("Confirm", color = CrimsonErr, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } },
          )
        }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              statuses.forEach { st ->
                FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st) }, modifier = Modifier.heightIn(min = 48.dp))
              }
            }
          }
          item { OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search form / pharmacy / MPO") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
          if (filtered.isEmpty()) {
            item { EmptyStateCard("No DCC Applications", "Submit a new DCC application in + New Form.") }
          } else {
            items(filtered, key = { it.key }) { f ->
              val (bg, fg) = when {
                f.status == "Approved" -> EmeraldSoft to EmeraldOk
                f.status == "Rejected" || f.status.startsWith("Returned") -> CrimsonSoft to CrimsonErr
                else -> AmberSoft to AmberWarn
              }
              val nextStep = when (f.status) {
                "Pending at AM" -> "Pending at RSM"
                "Pending at RSM" -> "Pending at DIC"
                "Pending at DIC" -> "Approved"
                else -> null
              }
              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(f.formNumber, fontWeight = FontWeight.Bold)
                        StatusPill(f.status, bg, fg)
                      }
                      Text("${f.pharmacyName} (${f.chemistCode})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                      Text("MPO: ${f.mpoName} • Sales ৳${Formatters.fmtMoney(f.salesAmount)} • Disc ${f.discountPercent}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { PrintHelper.printDccForm(context, f) }) { Icon(Icons.Rounded.Print, contentDescription = "Print", tint = IndigoInfo) }
                    IconButton(onClick = { editingForm = f; activeSubTab = "Form" }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { pendingDelete = f }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
                  }
                  if (nextStep != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      Button(
                        onClick = { onTransitionForm(f.key, nextStep, f.remarks) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                      ) { Text(if (nextStep == "Approved") "Approve" else "Forward → ${nextStep.removePrefix("Pending at ")}") }
                      OutlinedButton(
                        onClick = { rejectTarget = f to "Returned" },
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) { Text("Return", color = AmberWarn) }
                      OutlinedButton(
                        onClick = { rejectTarget = f to "Rejected" },
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) { Text("Reject", color = CrimsonErr) }
                    }
                  }
                }
              }
            }
          }
        }
      }

      "Master" -> {
        var mgmtTab by remember { mutableStateOf("Applicants") }
        var mId by remember { mutableStateOf("") }
        var mName by remember { mutableStateOf("") }
        var mRegion by remember { mutableStateOf("") }
        var mPhone by remember { mutableStateOf("") }
        var mExtra by remember { mutableStateOf("") }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("Applicants", "AM", "RSM", "DCC Users").forEach { t ->
                FilterChip(selected = mgmtTab == t, onClick = { mgmtTab = t }, label = { Text(t) }, modifier = Modifier.heightIn(min = 48.dp))
              }
            }
          }
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add $mgmtTab Entry", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = mId, onValueChange = { mId = it }, label = { Text(if (mgmtTab == "DCC Users") "Username" else "ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mRegion, onValueChange = { mRegion = it }, label = { Text(if (mgmtTab == "DCC Users") "Role (MPO/AM/RSM/DIC)" else "Region") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mPhone, onValueChange = { mPhone = it }, label = { Text(if (mgmtTab == "DCC Users") "Password" else "Mobile / Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (mgmtTab == "Applicants") {
                  OutlinedTextField(value = mExtra, onValueChange = { mExtra = it }, label = { Text("Territory") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Button(
                  onClick = {
                    if (mName.isNotBlank()) {
                      when (mgmtTab) {
                        "Applicants" -> onSaveApplicant(DccApplicant(id = mId, name = mName, depotName = state.activeDepot.name, region = mRegion, territory = mExtra, mobile = mPhone))
                        "AM" -> onSaveMgmt("am", DccMgmtPerson(id = mId, name = mName, region = mRegion, phone = mPhone))
                        "RSM" -> onSaveMgmt("rsm", DccMgmtPerson(id = mId, name = mName, region = mRegion, phone = mPhone))
                        else -> onSaveDccUser(DccUserAccount(id = mId, username = mId, role = mRegion.ifBlank { "MPO" }, name = mName, password = mPhone))
                      }
                      mId = ""; mName = ""; mRegion = ""; mPhone = ""; mExtra = ""
                    }
                  },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Save $mgmtTab") }
              }
            }
          }
          when (mgmtTab) {
            "Applicants" -> items(state.dccApplicants, key = { it.id }) { a ->
              MasterRowCard("${a.id} — ${a.name}", "${a.depotName} • ${a.territory} • ${a.mobile}") { onDeleteMaster("applicants/${a.id}") }
            }
            "AM" -> items(state.dccAmList, key = { it.id }) { p ->
              MasterRowCard(p.name, "${p.region} • ${p.phone}") { onDeleteMaster("management/am/${p.id}") }
            }
            "RSM" -> items(state.dccRsmList, key = { it.id }) { p ->
              MasterRowCard(p.name, "${p.region} • ${p.phone}") { onDeleteMaster("management/rsm/${p.id}") }
            }
            else -> items(state.dccUsers, key = { it.id }) { u ->
              MasterRowCard("${u.name} (${u.username})", "Role: ${u.role}") { onDeleteMaster("users/${u.id}") }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MasterRowCard(title: String, subtitle: String, onDelete: () -> Unit) {
  Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
    }
  }
}

@Composable
private fun SignatureDrawDialog(
  slotTitle: String,
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  val strokes = remember { mutableStateListOf<List<Offset>>() }
  var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var canvasSize by remember { mutableStateOf(IntSize(360, 140)) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(slotTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
              detectDragGestures(
                onDragStart = { start -> currentStroke = listOf(start) },
                onDrag = { change, _ ->
                  change.consume()
                  currentStroke = currentStroke + change.position
                },
                onDragEnd = {
                  if (currentStroke.isNotEmpty()) strokes.add(currentStroke)
                  currentStroke = emptyList()
                },
              )
            },
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val all = strokes + listOfNotNull(currentStroke.takeIf { it.isNotEmpty() })
            all.forEach { pts ->
              if (pts.isNotEmpty()) {
                val p = Path().apply {
                  moveTo(pts.first().x, pts.first().y)
                  for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                drawPath(p, color = Color(0xFF0F172A), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
              }
            }
          }
        }
        OutlinedButton(onClick = { strokes.clear(); currentStroke = emptyList() }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Clear Pad") }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val dataUrl = ImageCodec.strokesToPngDataUrl(strokes.toList(), canvasSize.width.toFloat(), canvasSize.height.toFloat())
        onSave(dataUrl)
      }) { Text("Save Sign", fontWeight = FontWeight.Bold) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

private fun getDccSig(s: DccSignatures, slot: String): String = when (slot) {
  "mpo" -> s.mpo; "am" -> s.am; "rsm" -> s.rsm; "pmd" -> s.pmd; "hop" -> s.hop; "it" -> s.it; else -> s.dic
}

private fun updateDccSig(s: DccSignatures, slot: String, value: String): DccSignatures = when (slot) {
  "mpo" -> s.copy(mpo = value)
  "am" -> s.copy(am = value)
  "rsm" -> s.copy(rsm = value)
  "pmd" -> s.copy(pmd = value)
  "hop" -> s.copy(hop = value)
  "it" -> s.copy(it = value)
  else -> s.copy(dic = value)
}
