// ---- AccuDesk Upgraded Module 2: Damage & Repacking ----
(function () {
  const DEFAULT_REASONS = [
    { name: 'Damaged Carton / Outer Box', type: 'repacking' },
    { name: 'Label Torn / Faded', type: 'repacking' },
    { name: 'Foil / Blister Press Damage', type: 'repacking' },
    { name: 'Transit Breakage', type: 'damage' },
    { name: 'Leakage / Spillage', type: 'damage' },
    { name: 'Date Expired', type: 'damage' },
    { name: 'Customer Market Return Damage', type: 'damage' },
    { name: 'Moisture / Rain Affected', type: 'damage' },
  ];

  function ensureDmgState() {
    if (!state.dmgMod) state.dmgMod = {};
    const m = state.dmgMod;
    if (!m.subTab) m.subTab = 'entry';
    if (!m.entryType) m.entryType = 'repacking';
    if (!Array.isArray(m.products)) m.products = [];
    if (!Array.isArray(m.reasons)) m.reasons = [];
    if (!Array.isArray(m.history)) m.history = [];
    if (!m.signatures) m.signatures = {};
    if (!Array.isArray(m.sessR)) m.sessR = [];
    if (!Array.isArray(m.sessD)) m.sessD = [];
    if (m.histFilter === undefined) m.histFilter = 'all';
    if (m.histSearch === undefined) m.histSearch = '';
    if (m.prodQuery === undefined) m.prodQuery = '';
    if (!m.draftProd) m.draftProd = '';
    if (!m.draftPack) m.draftPack = '';
    if (m.draftMrp === undefined) m.draftMrp = '';
    if (!m.draftBatch) m.draftBatch = '';
    if (!m.draftMfg) m.draftMfg = '';
    if (!m.draftExp) m.draftExp = '';
    if (!m.draftQty) m.draftQty = '1';
    if (!m.draftReason) m.draftReason = '';
    if (!m.draftReasonOther) m.draftReasonOther = '';
    if (!m.draftRemarks) m.draftRemarks = '';
    return m;
  }

  async function syncDamageModule() {
    const m = ensureDmgState();
    const [prods, reas, cnts, hist, sigs] = await Promise.all([
      modGet('damage', 'mp_products', 8000).catch(() => null),
      modGet('damage', 'mp_reasons', 8000).catch(() => null),
      modGet('damage', 'mp_counters', 8000).catch(() => null),
      modGet('damage', 'mp_history', 9000).catch(() => null),
      modGet('damage', 'mp_signatures', 8000).catch(() => null),
    ]);
    if (prods && typeof prods === 'object') {
      m.products = Object.entries(prods).map(([id, v]) => ({ id, ...v })).sort((a, b) => String(a.name || '').localeCompare(String(b.name || '')));
    }
    if (reas && typeof reas === 'object' && Object.keys(reas).length) {
      m.reasons = Object.entries(reas).map(([id, v]) => ({ id, ...v }));
    } else if (m.reasons.length === 0) {
      const seeded = [];
      for (const r of DEFAULT_REASONS) {
        try {
          const rid = await modPush('damage', 'mp_reasons', r);
          seeded.push({ id: rid, ...r });
        } catch {}
      }
      m.reasons = seeded.length ? seeded : DEFAULT_REASONS.map((r, i) => ({ id: 'def_' + i, ...r }));
    }
    if (cnts && typeof cnts === 'object') {
      m.refR = Number(cnts.mp_ref_r || 0);
      m.refD = Number(cnts.mp_ref_d || 0);
    }
    if (hist && typeof hist === 'object') {
      m.history = Object.entries(hist).map(([id, v]) => ({ id, ...v, entries: Array.isArray(v.entries) ? v.entries : [] })).sort((a, b) => String(b.id).localeCompare(String(a.id)));
    }
    if (sigs && typeof sigs === 'object') m.signatures = sigs;
    m.loaded = true;
    return m;
  }

  function dmgCalcBatchDates(batchStr) {
    const clean = String(batchStr || '').replace(/\D/g, '');
    if (clean.length !== 6) return { mfg: '', exp: '' };
    const dd = parseInt(clean.slice(0, 2), 10);
    const mm = parseInt(clean.slice(2, 4), 10);
    const yy = 2000 + parseInt(clean.slice(4, 6), 10);
    if (mm < 1 || mm > 12 || dd < 1 || dd > 31) return { mfg: '', exp: '' };
    const names = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'];
    const mfg = `${names[mm - 1]}-${String(yy).slice(-2)}`;
    const expDate = new Date(yy + 2, mm - 2, 1); // +2 years - 1 month
    const exp = `${names[expDate.getMonth()]}-${String(expDate.getFullYear()).slice(-2)}`;
    return { mfg, exp };
  }

  function dmgFmtTodayShort() {
    const d = new Date();
    const m = ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'][d.getMonth()];
    return `${String(d.getDate()).padStart(2, '0')}-${m}-${String(d.getFullYear()).slice(-2)}`;
  }

  function dmgNextRef(type) {
    const m = ensureDmgState();
    const depot = getActiveDepot();
    const code = (depot.code || 'KS').toUpperCase();
    const yr = new Date().getFullYear();
    const nextNum = (type === 'damage' ? (m.refD || 0) : (m.refR || 0)) + 1;
    return `MPL${code}/${type === 'damage' ? 'D' : 'R'}/${yr}/${String(nextNum).padStart(3, '0')}`;
  }

  function dmgSubTabBtn(key, label) {
    const active = ensureDmgState().subTab === key;
    return `<button class="btn ${active ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.dmgMod.subTab='${key}';render();">${esc(label)}</button>`;
  }

  function viewDamageRepacking() {
    const m = ensureDmgState();
    if (!m.loaded && !m._loading) {
      m._loading = true;
      syncDamageModule().finally(() => { m._loading = false; render(); });
    }
    const depot = getActiveDepot();
    const dbUrl = getModuleDbUrl('damage', depot);
    const repCnt = m.history.filter(h => h.type !== 'damage').length;
    const dmgCnt = m.history.filter(h => h.type === 'damage').length;

    const nav = `<div class="card" style="padding:12px 16px;margin-bottom:14px;">
      <div class="toolbar" style="margin-bottom:8px;">
        <div>
          <h3 style="margin:0;">Damage &amp; Repacking Challan — ${esc(depot.name)} Depot</h3>
          <div style="font-size:11.5px;color:#64748B;margin-top:2px;">Auto DB: <span class="mono">${esc(dbUrl)}</span></div>
        </div>
        <button class="btn btn-outline btn-sm" onclick="dmgRefreshNow()">↻ Sync Damage DB</button>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${dmgSubTabBtn('dashboard', 'Dashboard')}
        ${dmgSubTabBtn('entry', `Challan Entry (${m.sessR.length + m.sessD.length})`)}
        ${dmgSubTabBtn('history', `History (${m.history.length})`)}
        ${dmgSubTabBtn('products', `Products (${m.products.length})`)}
        ${dmgSubTabBtn('reasons', `Reasons (${m.reasons.length})`)}
        ${dmgSubTabBtn('signatures', 'Signatures')}
      </div>
    </div>`;

    let body = '';
    if (m.subTab === 'dashboard') {
      const totalVal = m.history.reduce((s, h) => s + (h.entries || []).reduce((x, e) => x + Number(e.qty || 0) * Number(e.mrp || 0), 0), 0);
      body = `
        <div class="kpi-grid">
          <div class="kpi" style="border-left-color:#7E22CE;"><div class="lbl">Repacking Challans</div><div class="val">${repCnt}</div></div>
          <div class="kpi" style="border-left-color:#DC2626;"><div class="lbl">Damage Challans</div><div class="val">${dmgCnt}</div></div>
          <div class="kpi" style="border-left-color:#0D9488;"><div class="lbl">Product Catalog</div><div class="val">${m.products.length}</div></div>
          <div class="kpi" style="border-left-color:#2563EB;"><div class="lbl">Total Recorded MRP Value</div><div class="val">৳${money(totalVal)}</div></div>
        </div>
        <div class="card">
          <div class="toolbar"><h3>Recent Challans</h3><button class="btn btn-teal btn-sm" onclick="state.dmgMod.subTab='entry';render();">+ New Challan</button></div>
          <div class="table-wrap"><table>
            <thead><tr><th>Ref No</th><th>Type</th><th>Date</th><th>Items</th><th class="r">Total Value</th><th>Actions</th></tr></thead>
            <tbody>
              ${m.history.slice(0, 10).map(h => {
                const v = (h.entries || []).reduce((s, e) => s + Number(e.qty || 0) * Number(e.mrp || 0), 0);
                return `<tr>
                  <td class="mono"><strong>${esc(h.ref)}</strong></td>
                  <td><span class="pill ${h.type === 'damage' ? 'pill-red' : 'pill-indigo'}">${esc(h.type === 'damage' ? 'Damage' : 'Repacking')}</span></td>
                  <td>${esc(h.date || '-')}</td>
                  <td>${(h.entries || []).length} items</td>
                  <td class="r mono">৳${money(v)}</td>
                  <td><button class="btn btn-primary btn-sm" onclick="dmgPrintChallan('${esc(h.id)}')">Print</button></td>
                </tr>`;
              }).join('') || '<tr><td colspan="6" class="c" style="color:#64748B;">No challans yet</td></tr>'}
            </tbody>
          </table></div>
        </div>`;
    } else if (m.subTab === 'entry') {
      const t = m.entryType || 'repacking';
      const sess = t === 'damage' ? m.sessD : m.sessR;
      const typeReasons = m.reasons.filter(r => r.type === t);
      const q = (m.prodQuery || '').toLowerCase().trim();
      const filteredProds = q ? m.products.filter(p => String(p.name || '').toLowerCase().includes(q)) : m.products.slice(0, 50);
      const totalSess = sess.reduce((s, e) => s + Number(e.qty || 0) * Number(e.mrp || 0), 0);
      body = `
        <div class="two-col">
          <div class="card">
            <div class="toolbar">
              <h3>Add Item to ${t === 'damage' ? 'Damage' : 'Repacking'} Challan</h3>
              <div class="row-actions">
                <button class="btn ${t === 'repacking' ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.dmgMod.entryType='repacking';render();">Repacking</button>
                <button class="btn ${t === 'damage' ? 'btn-danger' : 'btn-outline'} btn-sm" onclick="state.dmgMod.entryType='damage';render();">Damage</button>
              </div>
            </div>
            <div class="grid">
              <div style="grid-column:span 2;">
                <label>Search &amp; Pick Product (${m.products.length})</label>
                <input placeholder="Type product name..." value="${esc(m.prodQuery)}" oninput="state.dmgMod.prodQuery=this.value;render();" />
                <select id="dmgProdPick" onchange="dmgOnProductPick(this.value)" style="margin-top:6px;">
                  <option value="">-- Select from catalog or type manually below --</option>
                  ${filteredProds.map(p => `<option value="${esc(p.id)}">${esc(p.name)} (${esc(p.pack)}) — ৳${Number(p.mrp || 0).toFixed(2)}</option>`).join('')}
                </select>
              </div>
              <div><label>Product Name *</label><input id="dmgProdName" value="${esc(m.draftProd)}" oninput="state.dmgMod.draftProd=this.value;" placeholder="Product name" /></div>
              <div><label>Pack Size</label><input id="dmgPack" value="${esc(m.draftPack)}" oninput="state.dmgMod.draftPack=this.value;" placeholder="e.g. 10x10s" /></div>
              <div><label>Batch (6-digit DDMMYY) *</label><input id="dmgBatch" value="${esc(m.draftBatch)}" oninput="dmgOnBatchChange(this.value)" placeholder="e.g. 150326" /></div>
              <div><label>Mfg Date</label><input id="dmgMfg" value="${esc(m.draftMfg)}" oninput="state.dmgMod.draftMfg=this.value;" placeholder="Mar-26" /></div>
              <div><label>Exp Date (+2y -1m)</label><input id="dmgExp" value="${esc(m.draftExp)}" oninput="state.dmgMod.draftExp=this.value;" placeholder="Feb-28" /></div>
              <div><label>Qty *</label><input id="dmgQty" type="number" value="${esc(m.draftQty)}" oninput="state.dmgMod.draftQty=this.value;" /></div>
              <div><label>MRP (৳)</label><input id="dmgMrp" type="number" step="0.01" value="${esc(m.draftMrp)}" oninput="state.dmgMod.draftMrp=this.value;" /></div>
              <div><label>Remarks</label><input id="dmgRem" value="${esc(m.draftRemarks)}" oninput="state.dmgMod.draftRemarks=this.value;" /></div>
            </div>
            <div style="margin:10px 0;">
              <label>Reason *</label>
              <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:4px;">
                ${typeReasons.map(r => `<label style="display:inline-flex;align-items:center;gap:5px;padding:6px 10px;border:1px solid var(--border);border-radius:8px;cursor:pointer;margin:0;background:${m.draftReason === r.name ? '#CCFBF1' : '#fff'};">
                  <input type="radio" name="dmgReasonRad" value="${esc(r.name)}" style="width:auto;" ${m.draftReason === r.name ? 'checked' : ''} onchange="state.dmgMod.draftReason=this.value;render();" /> ${esc(r.name)}
                </label>`).join('')}
                <label style="display:inline-flex;align-items:center;gap:5px;padding:6px 10px;border:1px solid var(--border);border-radius:8px;cursor:pointer;margin:0;background:${m.draftReason === '__other__' ? '#CCFBF1' : '#fff'};">
                  <input type="radio" name="dmgReasonRad" value="__other__" style="width:auto;" ${m.draftReason === '__other__' ? 'checked' : ''} onchange="state.dmgMod.draftReason='__other__';render();" /> Other
                </label>
              </div>
              ${m.draftReason === '__other__' ? `<input style="margin-top:8px;" placeholder="Enter custom reason..." value="${esc(m.draftReasonOther)}" oninput="state.dmgMod.draftReasonOther=this.value;" />` : ''}
            </div>
            <button class="btn btn-teal" onclick="dmgAddToSession()">+ Add Item to Session List</button>
          </div>

          <div class="card">
            <div class="toolbar">
              <h3>Current Session List (${sess.length})</h3>
              <span class="mono" style="font-weight:700;color:#0F766E;">Next Ref: ${esc(dmgNextRef(t))}</span>
            </div>
            <div class="table-wrap"><table>
              <thead><tr><th>Product</th><th>Batch</th><th>Mfg / Exp</th><th class="r">Qty</th><th class="r">Value</th><th>Reason</th><th>Del</th></tr></thead>
              <tbody>
                ${sess.map((e, idx) => `<tr>
                  <td><strong>${esc(e.product)}</strong><div style="font-size:11px;color:#64748B;">${esc(e.packSize)}</div></td>
                  <td class="mono">${esc(e.batch)}</td>
                  <td style="font-size:11.5px;">${esc(e.mfgDate)} / ${esc(e.expDate)}</td>
                  <td class="r mono">${e.qty}</td>
                  <td class="r mono">৳${money(e.qty * e.mrp)}</td>
                  <td style="font-size:11.5px;">${esc(e.reason)}</td>
                  <td><button class="btn btn-danger btn-sm" onclick="dmgRemoveSession(${idx})">Del</button></td>
                </tr>`).join('') || '<tr><td colspan="7" class="c" style="color:#64748B;">Add items on the left to build your challan</td></tr>'}
              </tbody>
              <tfoot><tr><th colspan="4" class="r">Total Value</th><th class="r mono">৳${money(totalSess)}</th><th colspan="2"></th></tr></tfoot>
            </table></div>
            <div style="display:flex;gap:8px;margin-top:10px;">
              <button class="btn btn-primary" ${sess.length ? '' : 'disabled'} onclick="dmgSaveChallan(true)">Save &amp; Print Challan</button>
              <button class="btn btn-teal" ${sess.length ? '' : 'disabled'} onclick="dmgSaveChallan(false)">Save Only</button>
            </div>
          </div>
        </div>`;
    } else if (m.subTab === 'history') {
      const f = m.histFilter || 'all';
      const q = (m.histSearch || '').toLowerCase().trim();
      const shown = m.history.filter(h => (f === 'all' || h.type === f) && (!q || String(h.ref || '').toLowerCase().includes(q) || (h.entries || []).some(e => String(e.product || '').toLowerCase().includes(q))));
      body = `<div class="card">
        <div class="toolbar">
          <h3>Saved Challan History (${shown.length})</h3>
          <div style="display:flex;gap:6px;flex-wrap:wrap;">
            <select onchange="state.dmgMod.histFilter=this.value;render();" style="width:130px;">
              <option value="all" ${f === 'all' ? 'selected' : ''}>All Types</option>
              <option value="repacking" ${f === 'repacking' ? 'selected' : ''}>Repacking</option>
              <option value="damage" ${f === 'damage' ? 'selected' : ''}>Damage</option>
            </select>
            <input placeholder="Search Ref or Product..." value="${esc(m.histSearch)}" oninput="state.dmgMod.histSearch=this.value;render();" style="width:200px;" />
          </div>
        </div>
        ${shown.map(h => {
          const isExp = m.expandedKey === h.id;
          const val = (h.entries || []).reduce((s, e) => s + Number(e.qty || 0) * Number(e.mrp || 0), 0);
          return `<div style="border:1px solid var(--border);border-radius:10px;padding:12px;margin-bottom:10px;background:#fff;">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
              <div>
                <span class="pill ${h.type === 'damage' ? 'pill-red' : 'pill-indigo'}">${esc(h.type === 'damage' ? 'DAMAGE' : 'REPACKING')}</span>
                <strong class="mono" style="margin-left:8px;">${esc(h.ref)}</strong>
                <span style="font-size:12px;color:#64748B;margin-left:8px;">${esc(h.date)} • ${(h.entries || []).length} items • ৳${money(val)}</span>
              </div>
              <div class="row-actions">
                <button class="btn btn-outline btn-sm" onclick="state.dmgMod.expandedKey=state.dmgMod.expandedKey==='${esc(h.id)}'?null:'${esc(h.id)}';render();">${isExp ? 'Hide' : 'Details'}</button>
                <button class="btn btn-primary btn-sm" onclick="dmgPrintChallan('${esc(h.id)}')">Print</button>
                <button class="btn btn-outline btn-sm" onclick="dmgExportWord('${esc(h.id)}')">Word .doc</button>
                <button class="btn btn-danger btn-sm" onclick="dmgDeleteChallan('${esc(h.id)}')">Del</button>
              </div>
            </div>
            ${isExp ? `<div class="table-wrap" style="margin-top:10px;"><table>
              <thead><tr><th>SL</th><th>Product</th><th>Pack</th><th>Batch</th><th>Mfg / Exp</th><th class="r">Qty</th><th class="r">MRP</th><th>Reason</th></tr></thead>
              <tbody>${(h.entries || []).map((e, i) => `<tr>
                <td>${i + 1}</td><td>${esc(e.product)}</td><td>${esc(e.packSize)}</td><td class="mono">${esc(e.batch)}</td>
                <td>${esc(e.mfgDate)} / ${esc(e.expDate)}</td><td class="r mono">${e.qty}</td><td class="r mono">${money(e.mrp)}</td><td>${esc(e.reason)}</td>
              </tr>`).join('')}</tbody>
            </table></div>` : ''}
          </div>`;
        }).join('') || '<p style="color:#64748B;">No saved challans match filter.</p>'}
      </div>`;
    } else if (m.subTab === 'products') {
      const ep = m.editingProdId ? m.products.find(p => p.id === m.editingProdId) : null;
      body = `<div class="two-col">
        <div class="card">
          <h3>${ep ? 'Edit Product' : 'Add Product'} &amp; CSV Import</h3>
          <div class="grid">
            <div><label>Product Name *</label><input id="dpName" value="${esc(ep?.name || '')}" /></div>
            <div><label>Pack Size</label><input id="dpPack" value="${esc(ep?.pack || '')}" placeholder="10x10s" /></div>
            <div><label>MRP (৳)</label><input id="dpMrp" type="number" step="0.01" value="${esc(ep?.mrp ?? '')}" /></div>
          </div>
          <div style="display:flex;gap:8px;margin-bottom:12px;">
            <button class="btn btn-teal" onclick="dmgSaveProduct()">${ep ? 'Update Product' : 'Add Product'}</button>
            ${ep ? `<button class="btn btn-outline btn-sm" onclick="state.dmgMod.editingProdId=null;render();">Cancel</button>` : ''}
          </div>
          <hr style="border:none;border-top:1px solid var(--border);margin:10px 0;" />
          <label>Import Products CSV (columns: Name, Pack, MRP)</label>
          <input type="file" accept=".csv,text/csv" onchange="dmgImportProductsCsv(this)" />
        </div>
        <div class="card">
          <h3>Products (${m.products.length})</h3>
          <div class="table-wrap" style="max-height:420px;overflow:auto;"><table>
            <thead><tr><th>Name</th><th>Pack</th><th class="r">MRP</th><th>Actions</th></tr></thead>
            <tbody>
              ${m.products.map(p => `<tr>
                <td><strong>${esc(p.name)}</strong></td>
                <td>${esc(p.pack)}</td>
                <td class="r mono">৳${money(p.mrp || 0)}</td>
                <td><div class="row-actions">
                  <button class="btn btn-outline btn-sm" onclick="state.dmgMod.editingProdId='${esc(p.id)}';render();">Edit</button>
                  <button class="btn btn-danger btn-sm" onclick="dmgDeleteProduct('${esc(p.id)}')">Del</button>
                </div></td>
              </tr>`).join('') || '<tr><td colspan="4" class="c">No products</td></tr>'}
            </tbody>
          </table></div>
        </div>
      </div>`;
    } else if (m.subTab === 'reasons') {
      body = `<div class="two-col">
        <div class="card">
          <h3>Add Reason</h3>
          <div class="grid">
            <div><label>Type</label><select id="drType"><option value="repacking">Repacking</option><option value="damage">Damage</option></select></div>
            <div><label>Reason Text *</label><input id="drName" placeholder="e.g. Damaged Outer Box" /></div>
          </div>
          <button class="btn btn-teal" onclick="dmgAddReason()">Save Reason</button>
        </div>
        <div class="card">
          <h3>Reasons List (${m.reasons.length})</h3>
          <div class="table-wrap"><table>
            <thead><tr><th>Type</th><th>Reason</th><th>Del</th></tr></thead>
            <tbody>
              ${m.reasons.map(r => `<tr>
                <td><span class="pill ${r.type === 'damage' ? 'pill-red' : 'pill-indigo'}">${esc(r.type)}</span></td>
                <td>${esc(r.name)}</td>
                <td><button class="btn btn-danger btn-sm" onclick="dmgDeleteReason('${esc(r.id)}')">Del</button></td>
              </tr>`).join('')}
            </tbody>
          </table></div>
        </div>
      </div>`;
    } else if (m.subTab === 'signatures') {
      const dic = m.signatures?.dic || '';
      const sr = m.signatures?.srRsm || '';
      body = `<div class="card">
        <h3>Damage &amp; Repacking Challan Signatures</h3>
        <div class="grid">
          <div>
            <label>DIC Signature</label>
            <input type="file" accept="image/*" onchange="dmgUploadSig('dic', this)" />
            ${isSafeImageSrc(dic) ? `<div style="margin-top:8px;"><img src="${dic}" style="max-height:60px;border:1px solid var(--border);padding:4px;border-radius:6px;" /> <button class="btn btn-danger btn-sm" onclick="dmgClearSig('dic')">Remove</button></div>` : ''}
          </div>
          <div>
            <label>Sr. RSM / RSM Signature</label>
            <input type="file" accept="image/*" onchange="dmgUploadSig('srRsm', this)" />
            ${isSafeImageSrc(sr) ? `<div style="margin-top:8px;"><img src="${sr}" style="max-height:60px;border:1px solid var(--border);padding:4px;border-radius:6px;" /> <button class="btn btn-danger btn-sm" onclick="dmgClearSig('srRsm')">Remove</button></div>` : ''}
          </div>
        </div>
      </div>`;
    }

    return nav + body;
  }

  window.syncDamageModule = syncDamageModule;
  window.viewDamageRepacking = viewDamageRepacking;
  window.dmgRefreshNow = async () => { await syncDamageModule(); render(); toast('Damage & Repacking synced'); };
  window.dmgOnProductPick = (id) => {
    const m = ensureDmgState();
    const p = m.products.find(x => x.id === id);
    if (!p) return;
    m.draftProd = p.name || '';
    m.draftPack = p.pack || '';
    m.draftMrp = String(p.mrp ?? 0);
    render();
  };
  window.dmgOnBatchChange = (val) => {
    const m = ensureDmgState();
    m.draftBatch = val;
    const calc = dmgCalcBatchDates(val);
    if (calc.mfg) {
      m.draftMfg = calc.mfg;
      m.draftExp = calc.exp;
      const mEl = document.getElementById('dmgMfg'); if (mEl) mEl.value = calc.mfg;
      const eEl = document.getElementById('dmgExp'); if (eEl) eEl.value = calc.exp;
    }
  };
  window.dmgAddToSession = () => {
    const m = ensureDmgState();
    const product = document.getElementById('dmgProdName')?.value.trim() || m.draftProd.trim();
    const packSize = document.getElementById('dmgPack')?.value.trim() || '';
    const batch = document.getElementById('dmgBatch')?.value.trim() || '';
    const mfgDate = document.getElementById('dmgMfg')?.value.trim() || '';
    const expDate = document.getElementById('dmgExp')?.value.trim() || '';
    const qty = Number(document.getElementById('dmgQty')?.value || 0);
    const mrp = Number(document.getElementById('dmgMrp')?.value || 0);
    const remarks = document.getElementById('dmgRem')?.value.trim() || '';
    const reason = m.draftReason === '__other__' ? m.draftReasonOther.trim() : m.draftReason;
    if (!product || !batch || qty <= 0 || !reason) {
      toast('Enter Product, Batch, Qty > 0, and select Reason', true); return;
    }
    const item = { product, packSize, batch, mfgDate, expDate, qty, mrp, reason, remarks };
    if (m.entryType === 'damage') m.sessD.push(item); else m.sessR.push(item);
    m.draftProd = ''; m.draftPack = ''; m.draftMrp = ''; m.draftBatch = ''; m.draftMfg = ''; m.draftExp = ''; m.draftQty = '1'; m.draftRemarks = '';
    render();
    toast('Added to session');
  };
  window.dmgRemoveSession = (idx) => {
    const m = ensureDmgState();
    if (m.entryType === 'damage') m.sessD.splice(idx, 1); else m.sessR.splice(idx, 1);
    render();
  };
  window.dmgSaveChallan = async (andPrint) => {
    const m = ensureDmgState();
    const t = m.entryType || 'repacking';
    const entries = t === 'damage' ? [...m.sessD] : [...m.sessR];
    if (!entries.length) { toast('Session list is empty', true); return; }
    const nextCnt = (t === 'damage' ? (m.refD || 0) : (m.refR || 0)) + 1;
    const ref = dmgNextRef(t);
    const tsId = String(Date.now());
    const challan = { id: tsId, type: t, ref, date: dmgFmtTodayShort(), createdAt: new Date().toISOString(), entries };
    await modSet('damage', `mp_history/${tsId}`, challan);
    await modSet('damage', `mp_counters/${t === 'damage' ? 'mp_ref_d' : 'mp_ref_r'}`, nextCnt);
    if (t === 'damage') { m.refD = nextCnt; m.sessD = []; } else { m.refR = nextCnt; m.sessR = []; }
    m.history.unshift(challan);
    render();
    toast(`Challan ${ref} saved`);
    if (andPrint) window.dmgPrintChallan(tsId);
  };
  window.dmgDeleteChallan = async (id) => {
    if (!confirm('Delete saved challan?')) return;
    await modRemove('damage', `mp_history/${id}`);
    const m = ensureDmgState();
    m.history = m.history.filter(h => h.id !== id);
    render();
    toast('Challan deleted');
  };
  window.dmgSaveProduct = async () => {
    const m = ensureDmgState();
    const name = document.getElementById('dpName')?.value.trim();
    const pack = document.getElementById('dpPack')?.value.trim() || '';
    const mrp = Number(document.getElementById('dpMrp')?.value || 0);
    if (!name) { toast('Product name required', true); return; }
    if (m.editingProdId) {
      await modUpdate('damage', `mp_products/${m.editingProdId}`, { name, pack, mrp });
      const idx = m.products.findIndex(p => p.id === m.editingProdId);
      if (idx >= 0) m.products[idx] = { id: m.editingProdId, name, pack, mrp };
      m.editingProdId = null;
    } else {
      const id = await modPush('damage', 'mp_products', { name, pack, mrp });
      m.products.push({ id, name, pack, mrp });
    }
    render();
    toast('Product saved');
  };
  window.dmgDeleteProduct = async (id) => {
    await modRemove('damage', `mp_products/${id}`);
    const m = ensureDmgState();
    m.products = m.products.filter(p => p.id !== id);
    render();
  };
  window.dmgImportProductsCsv = (input) => {
    const f = input?.files?.[0]; if (!f) return;
    const reader = new FileReader();
    reader.onload = async (e) => {
      const lines = String(e.target.result || '').split(/\r?\n/).filter(Boolean);
      let added = 0;
      const m = ensureDmgState();
      for (const line of lines) {
        const parts = line.split(',').map(x => x.trim().replace(/^"|"$/g, ''));
        if (!parts[0] || parts[0].toLowerCase() === 'name' || parts[0].toLowerCase() === 'product') continue;
        const prod = { name: parts[0], pack: parts[1] || '', mrp: Number(parts[2] || 0) };
        const id = await modPush('damage', 'mp_products', prod);
        m.products.push({ id, ...prod });
        added++;
      }
      render();
      toast(`Imported ${added} products`);
    };
    reader.readAsText(f);
  };
  window.dmgAddReason = async () => {
    const type = document.getElementById('drType')?.value || 'repacking';
    const name = document.getElementById('drName')?.value.trim();
    if (!name) { toast('Enter reason text', true); return; }
    const id = await modPush('damage', 'mp_reasons', { name, type });
    ensureDmgState().reasons.push({ id, name, type });
    render();
    toast('Reason saved');
  };
  window.dmgDeleteReason = async (id) => {
    await modRemove('damage', `mp_reasons/${id}`);
    ensureDmgState().reasons = ensureDmgState().reasons.filter(r => r.id !== id);
    render();
  };
  window.dmgUploadSig = async (key, input) => {
    const f = input?.files?.[0]; if (!f) return;
    const img = await compressImageFile(f, 500, 0.8);
    await modSet('damage', `mp_signatures/${key}`, img);
    ensureDmgState().signatures[key] = img;
    render();
    toast('Signature saved');
  };
  window.dmgClearSig = async (key) => {
    await modRemove('damage', `mp_signatures/${key}`);
    delete ensureDmgState().signatures[key];
    render();
  };
  function buildDmgChallanHtml(h) {
    const m = ensureDmgState();
    const depot = getActiveDepot();
    const tot = (h.entries || []).reduce((s, e) => s + Number(e.qty || 0) * Number(e.mrp || 0), 0);
    const dic = isSafeImageSrc(m.signatures?.dic) ? `<img src="${m.signatures.dic}" style="max-height:42px;display:block;margin:0 auto 4px;" />` : '';
    const sr = isSafeImageSrc(m.signatures?.srRsm) ? `<img src="${m.signatures.srRsm}" style="max-height:42px;display:block;margin:0 auto 4px;" />` : '';
    return `<div class="depot-print-paper">
      ${typeof buildBillHeaderHtml === 'function' ? buildBillHeaderHtml(h.type === 'damage' ? 'PRODUCT DAMAGE DECLARATION FORM' : 'PRODUCT REPACKING REQUISITION') : `<div class="report-header"><h3>${esc(getActiveCompany().name)}</h3><p>${esc(depot.name)} Depot — ${h.type === 'damage' ? 'PRODUCT DAMAGE DECLARATION FORM' : 'PRODUCT REPACKING REQUISITION'}</p></div>`}
      <div class="report-meta"><span>Ref: <strong>${esc(h.ref)}</strong></span><span>Date: <strong>${esc(h.date)}</strong></span></div>
      <table class="report-table">
        <thead><tr><th>SL</th><th>Product Name</th><th>Pack</th><th>Batch</th><th>Mfg Date</th><th>Exp Date</th><th class="text-right">Qty</th><th class="text-right">MRP</th><th class="text-right">Value</th><th>Reason</th></tr></thead>
        <tbody>${(h.entries || []).map((e, i) => `<tr>
          <td>${i + 1}</td><td class="text-left">${esc(e.product)}</td><td>${esc(e.packSize)}</td><td>${esc(e.batch)}</td>
          <td>${esc(e.mfgDate)}</td><td>${esc(e.expDate)}</td><td class="text-right">${e.qty}</td>
          <td class="text-right">${money(e.mrp)}</td><td class="text-right">${money(e.qty * e.mrp)}</td><td class="text-left">${esc(e.reason)}</td>
        </tr>`).join('')}</tbody>
        <tfoot><tr><th colspan="8" class="text-right">Total Value</th><th class="text-right">৳${money(tot)}</th><th></th></tr></tfoot>
      </table>
      <div class="signatures">
        <div class="sign-box">${dic}<div class="sign-line"></div><div class="sign-label">Depot In-Charge (DIC)</div></div>
        <div class="sign-box">${sr}<div class="sign-line"></div><div class="sign-label">Sr. RSM / PMD</div></div>
        <div class="sign-box"><div class="sign-line"></div><div class="sign-label">HO Operation</div></div>
      </div>
    </div>`;
  }
  window.dmgPrintChallan = (id) => {
    const h = ensureDmgState().history.find(x => x.id === id);
    if (!h) return;
    openPrintDoc(h.ref || 'Challan', buildDmgChallanHtml(h), false);
  };
  window.dmgExportWord = (id) => {
    const h = ensureDmgState().history.find(x => x.id === id);
    if (!h) return;
    const html = `<html><head><meta charset="utf-8"><style>table{border-collapse:collapse;width:100%;}th,td{border:1px solid #000;padding:4px;font-size:11px;}</style></head><body>${buildDmgChallanHtml(h)}</body></html>`;
    const blob = new Blob(['\ufeff', html], { type: 'application/msword' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a'); a.href = url; a.download = (h.ref || 'challan').replace(/[\\/]/g, '_') + '.doc';
    document.body.appendChild(a); a.click(); a.remove(); URL.revokeObjectURL(url);
  };
})();
