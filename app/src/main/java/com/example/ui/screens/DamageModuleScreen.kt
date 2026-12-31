package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DmgChallan
import com.example.model.DmgEntry
import com.example.model.DmgProduct
import com.example.print.PrintHelper
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DamageModuleScreen(
  state: AppUiState,
  onSaveChallan: (DmgChallan, Int) -> Unit,
  onDeleteChallan: (String) -> Unit,
  onSaveProduct: (DmgProduct) -> Unit,
  onImportCsv: (String) -> Unit,
  onDeleteProduct: (String) -> Unit,
  onSaveReason: (String, String) -> Unit,
  onDeleteReason: (String) -> Unit,
  onSaveSignature: (String, String) -> Unit,
) {
  val context = LocalContext.current
  val subTabs = remember { listOf("Entry", "History", "Products", "Reasons", "Signatures") }
  var activeSubTab by remember { mutableStateOf("Entry") }
  var entryType by remember { mutableStateOf("repacking") }

  val cartRepack = remember { mutableStateListOf<DmgEntry>() }
  val cartDamage = remember { mutableStateListOf<DmgEntry>() }
  val activeCart = if (entryType == "damage") cartDamage else cartRepack

  val nextRef = remember(state.activeDepot.code, entryType, state.dmgRefR, state.dmgRefD) {
    ModuleMath.nextDmgRef(state.activeDepot.code, entryType, state.dmgRefR, state.dmgRefD)
  }

  Column(modifier = Modifier.fillMaxSize().testTag("damage_module_screen")) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      subTabs.forEach { tab ->
        val label = if (tab == "History") "History (${state.dmgHistory.size})" else tab
        FilterChip(
          selected = activeSubTab == tab,
          onClick = { activeSubTab = tab },
          label = { Text(label) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("dmg_subtab_${tab.lowercase()}"),
        )
      }
    }

    when (activeSubTab) {
      "Entry" -> {
        var prodQuery by remember { mutableStateOf("") }
        var prodName by remember { mutableStateOf("") }
        var packSize by remember { mutableStateOf("") }
        var mrpStr by remember { mutableStateOf("") }
        var batch by remember { mutableStateOf("") }
        var mfgDate by remember { mutableStateOf("") }
        var expDate by remember { mutableStateOf("") }
        var qtyStr by remember { mutableStateOf("1") }
        var selectedReason by remember { mutableStateOf("") }
        var otherReason by remember { mutableStateOf("") }
        var remarks by remember { mutableStateOf("") }

        val typeReasons = remember(state.dmgReasons, entryType) {
          state.dmgReasons.filter { it.type == entryType }.map { it.name } + "Other"
        }
        val filteredProds = remember(state.dmgProducts, prodQuery) {
          if (prodQuery.isBlank()) state.dmgProducts.take(6)
          else state.dmgProducts.filter { it.name.contains(prodQuery, true) }.take(8)
        }
        val cartValue = activeCart.sumOf { it.qty * it.mrp }

        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text("${state.activeDepot.name} Depot — Damage & Repacking", fontWeight = FontWeight.Bold)
                Text("Auto DB: ${state.activeDepot.dbUrlFor("damage")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              KpiCard("Repacking Challans", "${state.dmgHistory.count { it.type != "damage" }}", Icons.Rounded.Store, TealAccent, Modifier.weight(1f))
              KpiCard("Damage Challans", "${state.dmgHistory.count { it.type == "damage" }}", Icons.Rounded.Inventory2, CrimsonErr, Modifier.weight(1f))
            }
          }
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(selected = entryType == "repacking", onClick = { entryType = "repacking"; selectedReason = "" }, label = { Text("Repacking (${cartRepack.size})") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
              FilterChip(selected = entryType == "damage", onClick = { entryType = "damage"; selectedReason = "" }, label = { Text("Damage (${cartDamage.size})") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
            }
          }
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Next Challan Ref: $nextRef", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = NavyPrimary, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                  value = prodQuery,
                  onValueChange = { prodQuery = it },
                  label = { Text("Search Product Catalog (${state.dmgProducts.size})") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                if (filteredProds.isNotEmpty() && prodQuery.isNotBlank()) {
                  filteredProds.forEach { p ->
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                        prodName = p.name; packSize = p.pack; mrpStr = p.mrp.toString(); prodQuery = ""
                      },
                    ) {
                      Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.name} (${p.pack})", fontWeight = FontWeight.SemiBold)
                        Text("৳${Formatters.fmtMoney(p.mrp)}", style = MaterialTheme.typography.bodySmall)
                      }
                    }
                  }
                }
                OutlinedTextField(value = prodName, onValueChange = { prodName = it }, label = { Text("Product Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("dmg_product_input"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = packSize, onValueChange = { packSize = it }, label = { Text("Pack Size") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = mrpStr, onValueChange = { mrpStr = it }, label = { Text("MRP (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                }
                OutlinedTextField(
                  value = batch,
                  onValueChange = { next ->
                    batch = next
                    val (mfg, exp) = ModuleMath.calcBatchMfgExp(next)
                    if (mfg.isNotBlank()) { mfgDate = mfg; expDate = exp }
                  },
                  label = { Text("6-Digit Batch (DDMMYY auto Mfg/Exp)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("dmg_batch_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = mfgDate, onValueChange = { mfgDate = it }, label = { Text("Mfg Date") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = expDate, onValueChange = { expDate = it }, label = { Text("Exp Date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                DropdownField(
                  label = "Reason",
                  selected = selectedReason.ifBlank { typeReasons.firstOrNull().orEmpty() },
                  options = typeReasons,
                  onSelected = { selectedReason = it },
                  modifier = Modifier.fillMaxWidth(),
                )
                if (selectedReason == "Other") {
                  OutlinedTextField(value = otherReason, onValueChange = { otherReason = it }, label = { Text("Specify Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                  onClick = {
                    val reasonVal = (if (selectedReason == "Other") otherReason else selectedReason.ifBlank { typeReasons.firstOrNull().orEmpty() }).trim()
                    if (prodName.isNotBlank()) {
                      activeCart.add(
                        DmgEntry(
                          product = prodName.trim(),
                          packSize = packSize.trim(),
                          batch = batch.trim(),
                          mfgDate = mfgDate.trim(),
                          expDate = expDate.trim(),
                          qty = (qtyStr.toIntOrNull() ?: 1).coerceAtLeast(1),
                          mrp = mrpStr.toDoubleOrNull() ?: 0.0,
                          reason = reasonVal,
                          remarks = remarks.trim(),
                        ),
                      )
                      prodName = ""; packSize = ""; mrpStr = ""; batch = ""; mfgDate = ""; expDate = ""; qtyStr = "1"; remarks = ""
                    }
                  },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dmg_add_cart_btn"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null)
                  Spacer(Modifier.size(6.dp))
                  Text("Add to ${if (entryType == "damage") "Damage" else "Repacking"} Cart")
                }
              }
            }
          }

          if (activeCart.isNotEmpty()) {
            item { SectionHeader("Session Cart (${activeCart.size} items • ৳${Formatters.fmtMoney(cartValue)})", Icons.Rounded.Inventory2, TealAccent) }
            items(activeCart.indices.toList()) { idx ->
              val e = activeCart[idx]
              Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${e.product} (${e.packSize})", fontWeight = FontWeight.Bold)
                    Text("Batch: ${e.batch} • Mfg: ${e.mfgDate} • Exp: ${e.expDate} • Qty ${e.qty} × ৳${Formatters.fmtMoney(e.mrp)}", style = MaterialTheme.typography.bodySmall)
                  }
                  IconButton(onClick = { activeCart.removeAt(idx) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = CrimsonErr) }
                }
              }
            }
            item {
              Button(
                onClick = {
                  val dateShort = SimpleDateFormat("dd-MMM-yy", Locale.US).format(Date())
                  val nextCnt = (if (entryType == "damage") state.dmgRefD else state.dmgRefR) + 1
                  val challan = DmgChallan(
                    id = System.currentTimeMillis().toString(),
                    type = entryType,
                    ref = nextRef,
                    date = dateShort,
                    createdAt = Formatters.todayIso(),
                    entries = activeCart.toList(),
                  )
                  onSaveChallan(challan, nextCnt)
                  activeCart.clear()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dmg_submit_challan_btn"),
              ) { Text("Generate & Save Challan ($nextRef)") }
            }
          }
        }
      }

      "History" -> {
        var filter by remember { mutableStateOf("all") }
        var search by remember { mutableStateOf("") }
        var pendingDelete by remember { mutableStateOf<DmgChallan?>(null) }
        val filtered = remember(state.dmgHistory, filter, search) {
          state.dmgHistory.filter { c ->
            (filter == "all" || c.type == filter) &&
              (search.isBlank() || c.ref.contains(search, true) || c.entries.any { it.product.contains(search, true) })
          }
        }
        if (pendingDelete != null) {
          ConfirmDialog("Delete Challan", "Delete challan ${pendingDelete?.ref}?", "Delete", true, { pendingDelete?.let { onDeleteChallan(it.id) } }, { pendingDelete = null })
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("all" to "All", "repacking" to "Repacking", "damage" to "Damage").forEach { (k, lbl) ->
                FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(lbl) }, modifier = Modifier.heightIn(min = 48.dp))
              }
            }
          }
          item { OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Search ref or product") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
          if (filtered.isEmpty()) {
            item { EmptyStateCard("No Challans Found", "Generate a Repacking or Damage challan in the Entry tab.") }
          } else {
            items(filtered, key = { it.id }) { c ->
              val totalVal = c.entries.sumOf { it.qty * it.mrp }
              Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.ref, fontWeight = FontWeight.Bold)
                        StatusPill(if (c.type == "damage") "Damage" else "Repacking", if (c.type == "damage") CrimsonSoft else EmeraldSoft, if (c.type == "damage") CrimsonErr else EmeraldOk)
                      }
                      Text("${c.date} • ${c.entries.size} item(s) • ৳${Formatters.fmtMoney(totalVal)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { PrintHelper.printDmgChallan(context, state.activeDepot.name, c) }) {
                      Icon(Icons.Rounded.Print, contentDescription = "Print Challan", tint = IndigoInfo)
                    }
                    IconButton(onClick = { pendingDelete = c }) {
                      Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr)
                    }
                  }
                  c.entries.take(3).forEach { e ->
                    Text("• ${e.product} (${e.batch}) — Qty ${e.qty} • ${e.reason}", style = MaterialTheme.typography.bodySmall)
                  }
                }
              }
            }
          }
        }
      }

      "Products" -> {
        var editingId by remember { mutableStateOf("") }
        var pName by remember { mutableStateOf("") }
        var pPack by remember { mutableStateOf("") }
        var pMrp by remember { mutableStateOf("") }
        val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
          if (uri != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }
              .getOrNull()?.let { onImportCsv(it) }
          }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            OutlinedButton(
              onClick = { csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) },
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Import Products CSV (Name, Pack, MRP)") }
          }
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (editingId.isBlank()) "Add Product" else "Edit Product", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = pName, onValueChange = { pName = it }, label = { Text("Product Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedTextField(value = pPack, onValueChange = { pPack = it }, label = { Text("Pack") }, singleLine = true, modifier = Modifier.weight(1f))
                  OutlinedTextField(value = pMrp, onValueChange = { pMrp = it }, label = { Text("MRP (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Button(
                  onClick = {
                    if (pName.isNotBlank()) {
                      onSaveProduct(DmgProduct(id = editingId, name = pName, pack = pPack, mrp = pMrp.toDoubleOrNull() ?: 0.0))
                      editingId = ""; pName = ""; pPack = ""; pMrp = ""
                    }
                  },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (editingId.isBlank()) "Save Product" else "Update Product") }
              }
            }
          }
          items(state.dmgProducts, key = { it.id }) { p ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(p.name, fontWeight = FontWeight.Bold)
                  Text("Pack: ${p.pack} • MRP: ৳${Formatters.fmtMoney(p.mrp)}", style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = { editingId = p.id; pName = p.name; pPack = p.pack; pMrp = p.mrp.toString() }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                IconButton(onClick = { onDeleteProduct(p.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
              }
            }
          }
        }
      }

      "Reasons" -> {
        var rName by remember { mutableStateOf("") }
        var rType by remember { mutableStateOf("repacking") }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Reason", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Reason Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DropdownField("Category", rType, listOf("repacking", "damage"), onSelected = { rType = it }, modifier = Modifier.fillMaxWidth())
                Button(
                  onClick = { if (rName.isNotBlank()) { onSaveReason(rName, rType); rName = "" } },
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Add Reason") }
              }
            }
          }
          items(state.dmgReasons, key = { it.id }) { r ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(r.name, fontWeight = FontWeight.SemiBold)
                  Text(r.type.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDeleteReason(r.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CrimsonErr) }
              }
            }
          }
        }
      }

      "Signatures" -> {
        var sigKey by remember { mutableStateOf("dic") }
        val sigPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) ImageCodec.uriToDataUrl(context, uri, 360, 85)?.let { onSaveSignature(sigKey, it) }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Challan Authorization Signatures", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { sigKey = "dic"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) { Text(if (state.dmgSignatures.dic.isBlank()) "Upload DIC Sign" else "DIC Sign ✓") }
                  OutlinedButton(
                    onClick = { sigKey = "srRsm"; sigPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) { Text(if (state.dmgSignatures.srRsm.isBlank()) "Upload Sr. RSM Sign" else "Sr. RSM ✓") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  if (state.dmgSignatures.dic.isNotBlank()) {
                    OutlinedButton(onClick = { onSaveSignature("dic", "") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Clear DIC") }
                  }
                  if (state.dmgSignatures.srRsm.isNotBlank()) {
                    OutlinedButton(onClick = { onSaveSignature("srRsm", "") }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Clear Sr. RSM") }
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
