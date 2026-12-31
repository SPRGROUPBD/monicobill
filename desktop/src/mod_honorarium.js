// ---- AccuDesk Upgraded Module 4: Doctor Honorarium & Pay Order ----
(function () {
  function defaultHonSettings() {
    return {
      defaultType: 'In Favor of Doctor',
      commissionSlabs: [
        { min: 1, max: 10000, commission: 30 },
        { min: 10001, max: 25000, commission: 40 },
        { min: 25001, max: 100000, commission: 60 },
        { min: 100001, max: 500000, commission: 120 },
      ],
      qualifiedSales: { currentMonth: 80000, nextMonth: 80000 },
      signatures: { dic: '', rsm: '' },
    };
  }

  function ensureHonState() {
    if (!state.honMod) state.honMod = {};
    const m = state.honMod;
    if (!m.subTab) m.subTab = 'po_entry';
    if (!m.reportSub) m.reportSub = 'print_sheet';
    if (!m.doctors) m.doctors = {};
    if (!m.mpos) m.mpos = {};
    if (!m.honorarium) m.honorarium = {};
    if (!m.mpoSales) m.mpoSales = {};
    if (!m.salesWise) m.salesWise = {};
    if (!m.holdups) m.holdups = {};
    if (!Array.isArray(m.areas)) m.areas = [];
    if (!m.settings) m.settings = defaultHonSettings();
    if (!m.month) m.month = state.globalMonth || todayIso().slice(0, 7);
    if (m.docQuery === undefined) m.docQuery = '';
    if (m.poQuery === undefined) m.poQuery = '';
    if (m.pendingPoImg === undefined) m.pendingPoImg = '';
    return m;
  }

  async function syncHonorariumModule() {
    const m = ensureHonState();
    const [docs, mpos, hon, sales, sw, holds, areas, sets] = await Promise.all([
      modGet('honorarium', 'doctors', 9000).catch(() => null),
      modGet('honorarium', 'mpos', 8000).catch(() => null),
      modGet('honorarium', 'honorarium', 9000).catch(() => null),
      modGet('honorarium', 'mpoSales', 8000).catch(() => null),
      modGet('honorarium', 'salesWiseHonorarium', 8000).catch(() => null),
      modGet('honorarium', 'holdups', 8000).catch(() => null),
      modGet('honorarium', 'areas', 8000).catch(() => null),
      modGet('honorarium', 'settings', 8000).catch(() => null),
    ]);
    if (docs && typeof docs === 'object') m.doctors = docs;
    if (mpos && typeof mpos === 'object') m.mpos = mpos;
    if (hon && typeof hon === 'object') m.honorarium = hon;
    if (sales && typeof sales === 'object') m.mpoSales = sales;
    if (sw && typeof sw === 'object') m.salesWise = sw;
    if (holds && typeof holds === 'object') m.holdups = holds;
    if (areas) m.areas = Array.isArray(areas) ? areas : Object.values(areas);
    if (sets && typeof sets === 'object') m.settings = { ...defaultHonSettings(), ...sets };
    m.loaded = true;
    return m;
  }

  function honPrevMonth(ym) {
    const [y, mo] = String(ym || todayIso().slice(0, 7)).split('-').map(Number);
    if (!y || !mo) return ym;
    const d = new Date(y, mo - 2, 1);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
  }

  function honGetMpoForMonth(doc, ym) {
    const hist = Array.isArray(doc?.mpoHistory) ? doc.mpoHistory : [];
    if (!hist.length) return doc?.assignedMpoId || '';
    const [y, mo] = String(ym || todayIso().slice(0, 7)).split('-').map(Number);
    const endIso = `${y}-${String(mo).padStart(2, '0')}-${String(new Date(y, mo, 0).getDate()).padStart(2, '0')}`;
    let mpoId = doc.assignedMpoId || '';
    const sorted = [...hist].sort((a, b) => String(a.date || '').localeCompare(String(b.date || '')));
    for (const h of sorted) {
      if (String(h.date || '') <= endIso) mpoId = h.newMpoId || mpoId;
    }
    return mpoId;
  }

  function honCalcCommissionVat(amount, slabs) {
    const amt = Number(amount || 0);
    if (amt <= 0) return { commission: 0, vat: 0 };
    const list = Array.isArray(slabs) && slabs.length ? slabs : defaultHonSettings().commissionSlabs;
    let comm = 0;
    const match = list.find(s => amt >= Number(s.min || 0) && amt <= Number(s.max || 99999999));
    if (match) comm = Number(match.commission || 0);
    else if (list.length) comm = Number(list[list.length - 1].commission || 0);
    const vat = Math.round(comm * 0.15 * 100) / 100;
    return { commission: comm, vat };
  }

  function honCalcSalesWise(sales, qualifiedLimit = 80000) {
    const s = Number(sales || 0);
    if (s < Number(qualifiedLimit || 80000)) return 0;
    return 2000 + Math.floor(Math.max(0, s - 80000) / 10000) * 1000;
  }

  function honNextDocCode() {
    const m = ensureHonState();
    const code = (getActiveDepot().code || 'KS').toUpperCase();
    const prefix = `${code}DOC`;
    const n = Object.values(m.doctors || {}).length + 1;
    return `${prefix}${String(n).padStart(2, '0')}`;
  }

  function honSubTabBtn(key, label) {
    const active = ensureHonState().subTab === key;
    return `<button class="btn ${active ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.honMod.subTab='${key}';render();">${esc(label)}</button>`;
  }

  function viewDoctorHonorarium() {
    const m = ensureHonState();
    if (!m.loaded && !m._loading) {
      m._loading = true;
      syncHonorariumModule().finally(() => { m._loading = false; render(); });
    }
    const depot = getActiveDepot();
    const dbUrl = getModuleDbUrl('honorarium', depot);
    const ym = m.month || todayIso().slice(0, 7);
    const docList = Object.entries(m.doctors || {}).map(([id, v]) => ({ id, ...v })).sort((a, b) => String(a.doctorId || a.name).localeCompare(String(b.doctorId || b.name)));
    const mpoList = Object.entries(m.mpos || {}).map(([id, v]) => ({ id, ...v })).sort((a, b) => String(a.name || '').localeCompare(String(b.name || '')));
    const poList = Object.entries(m.honorarium || {}).map(([id, v]) => ({ id, ...v })).sort((a, b) => String(b.poDate || '').localeCompare(String(a.poDate || '')));
    const monthPos = poList.filter(p => !p.month || p.month === ym);
    const activeMonthPos = monthPos.filter(p => !p.isCancelled);

    const nav = `<div class="card" style="padding:12px 16px;margin-bottom:14px;">
      <div class="toolbar" style="margin-bottom:8px;">
        <div>
          <h3 style="margin:0;">Doctor Honorarium &amp; Pay Order — ${esc(depot.name)} Depot</h3>
          <div style="font-size:11.5px;color:#64748B;margin-top:2px;">Auto DB: <span class="mono">${esc(dbUrl)}</span></div>
        </div>
        <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
          <input type="month" value="${esc(ym)}" onchange="state.honMod.month=this.value;render();" style="width:155px;" />
          <button class="btn btn-outline btn-sm" onclick="honRefreshNow()">↻ Sync Honorarium DB</button>
        </div>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${honSubTabBtn('dashboard', 'Dashboard')}
        ${honSubTabBtn('po_entry', `Pay Order (${monthPos.length})`)}
        ${honSubTabBtn('reports', 'Reports & Print Sheet')}
        ${honSubTabBtn('sales', 'MPO Sales')}
        ${honSubTabBtn('doctors', `Doctors (${docList.length})`)}
        ${honSubTabBtn('mpos', `MPOs (${mpoList.length})`)}
        ${honSubTabBtn('settings', 'Slabs & Settings')}
      </div>
    </div>`;

    let body = '';
    if (m.subTab === 'dashboard') {
      const totAmt = activeMonthPos.reduce((s, p) => s + Number(p.amount || 0), 0);
      const totComm = activeMonthPos.reduce((s, p) => s + Number(p.commission || 0), 0);
      const totVat = activeMonthPos.reduce((s, p) => s + Number(p.vat || 0), 0);
      const pendingPo = activeMonthPos.filter(p => !p.payOrderNo).length;
      body = `
        <div class="kpi-grid">
          <div class="kpi" style="border-left-color:#BE185D;"><div class="lbl">Active Doctors</div><div class="val">${docList.filter(d => d.active !== false).length}</div></div>
          <div class="kpi" style="border-left-color:#2563EB;"><div class="lbl">Active MPOs</div><div class="val">${mpoList.filter(x => x.active !== false).length}</div></div>
          <div class="kpi" style="border-left-color:#059669;"><div class="lbl">Monthly Honorarium (${esc(monthLabel(ym))})</div><div class="val">৳${money(totAmt)}</div></div>
          <div class="kpi" style="border-left-color:#7C3AED;"><div class="lbl">Comm + VAT (15%)</div><div class="val">৳${money(totComm + totVat)}</div></div>
          <div class="kpi" style="border-left-color:#F59E0B;"><div class="lbl">Pending PO Numbers</div><div class="val">${pendingPo}</div></div>
        </div>
        <div class="card">
          <div class="toolbar"><h3>Recent Pay Orders (${esc(monthLabel(ym))})</h3><button class="btn btn-teal btn-sm" onclick="state.honMod.subTab='po_entry';render();">+ New Pay Order</button></div>
          <div class="table-wrap"><table>
            <thead><tr><th>PO No / Date</th><th>Doctor</th><th>MPO</th><th class="r">Amount</th><th class="r">Comm+VAT</th><th>Status</th></tr></thead>
            <tbody>
              ${monthPos.slice(0, 12).map(p => {
                const doc = m.doctors[p.doctorId] || {};
                const mpo = m.mpos[p.mpoId] || {};
                return `<tr>
                  <td class="mono"><strong>${esc(p.payOrderNo || 'PENDING')}</strong><div style="font-size:11px;color:#64748B;">${esc(p.poDate || '')}</div></td>
                  <td><strong>${esc(doc.name || p.doctorId)}</strong></td>
                  <td>${esc(mpo.name || p.mpoId)}</td>
                  <td class="r mono">৳${money(p.amount || 0)}</td>
                  <td class="r mono">৳${money(Number(p.commission || 0) + Number(p.vat || 0))}</td>
                  <td><span class="pill ${p.isCancelled ? 'pill-red' : p.payOrderNo ? 'pill-green' : 'pill-orange'}">${p.isCancelled ? 'Cancelled' : p.payOrderNo ? 'Issued' : 'Pending PO'}</span></td>
                </tr>`;
              }).join('') || '<tr><td colspan="6" class="c" style="color:#64748B;">No pay orders for this month</td></tr>'}
            </tbody>
          </table></div>
        </div>`;
    } else if (m.subTab === 'po_entry') {
      const ed = m.editingPoId ? m.honorarium[m.editingPoId] : null;
      const calcPreview = honCalcCommissionVat(ed ? ed.amount : 0, m.settings?.commissionSlabs);
      const q = (m.poQuery || '').toLowerCase().trim();
      const shown = monthPos.filter(p => {
        if (!q) return true;
        const d = m.doctors[p.doctorId] || {};
        const mp = m.mpos[p.mpoId] || {};
        return `${p.payOrderNo || ''} ${d.name || ''} ${d.doctorId || ''} ${mp.name || ''}`.toLowerCase().includes(q);
      });
      body = `
        <div class="two-col">
          <div class="card">
            <div class="toolbar"><h3>${ed ? 'Edit Pay Order' : 'New Pay Order Entry'}</h3>${ed ? `<button class="btn btn-outline btn-sm" onclick="state.honMod.editingPoId=null;state.honMod.pendingPoImg='';render();">Cancel</button>` : ''}</div>
            <div class="grid">
              <div><label>Month</label><input id="hpMonth" type="month" value="${esc(ed?.month || ym)}" /></div>
              <div><label>Doctor *</label><select id="hpDoc" onchange="honOnPoDocPick(this.value)">
                <option value="">-- Select Doctor --</option>
                ${docList.filter(d => d.active !== false).map(d => `<option value="${esc(d.id)}" ${ed?.doctorId === d.id ? 'selected' : ''}>${esc(d.doctorId || '')} — ${esc(d.name)}</option>`).join('')}
              </select></div>
              <div><label>MPO *</label><select id="hpMpo">
                <option value="">-- Select MPO --</option>
                ${mpoList.map(x => `<option value="${esc(x.id)}" ${ed?.mpoId === x.id ? 'selected' : ''}>${esc(x.name)} (${esc(x.territory || '')})</option>`).join('')}
              </select></div>
              <div><label>Amount (৳) *</label><input id="hpAmt" type="number" value="${esc(ed?.amount ?? '')}" oninput="honLiveCommPreview()" /></div>
              <div><label>PO Type</label><select id="hpType">${['In Favor of Doctor','In Favor of MPO','Bearer Cheque','Cash'].map(t => `<option ${(ed?.poType || m.settings?.defaultType) === t ? 'selected' : ''}>${t}</option>`).join('')}</select></div>
              <div><label>Pay Order No</label><input id="hpNo" value="${esc(ed?.payOrderNo || '')}" placeholder="PO No (optional if pending)" /></div>
              <div><label>PO Date</label><input id="hpDate" type="date" value="${esc(ed?.poDate || todayIso())}" /></div>
              <div><label>Comm / VAT (15%)</label><input id="hpCommDisp" readonly value="Comm: ৳${calcPreview.commission} | VAT: ৳${calcPreview.vat}" /></div>
              <div style="grid-column:span 2;"><label>Remarks</label><input id="hpRem" value="${esc(ed?.remarks || '')}" /></div>
              <div style="grid-column:span 2;"><label>Pay Order Image (with Cropper)</label><input type="file" accept="image/*" onchange="honOnPoImageSelected(this)" />
                ${isSafeImageSrc(m.pendingPoImg || ed?.poImage) ? `<div style="margin-top:6px;"><img src="${m.pendingPoImg || ed.poImage}" style="max-height:70px;border-radius:6px;border:1px solid var(--border);" /></div>` : ''}
              </div>
            </div>
            <button class="btn btn-teal" onclick="honSavePayOrder()">${ed ? 'Update Pay Order' : 'Save Pay Order'}</button>
          </div>

          <div class="card">
            <div class="toolbar">
              <h3>Pay Orders (${shown.length})</h3>
              <input placeholder="Search Doctor, MPO, PO No..." value="${esc(m.poQuery)}" oninput="state.honMod.poQuery=this.value;render();" style="width:210px;" />
            </div>
            <div class="table-wrap"><table>
              <thead><tr><th>Doctor / MPO</th><th class="r">Amount</th><th>PO No &amp; Save</th><th>Actions</th></tr></thead>
              <tbody>
                ${shown.map(p => {
                  const doc = m.doctors[p.doctorId] || {};
                  const mp = m.mpos[p.mpoId] || {};
                  return `<tr style="${p.isCancelled ? 'opacity:.55;background:#FEF2F2;' : ''}">
                    <td><strong>${esc(doc.name || p.doctorId)}</strong><div style="font-size:11px;color:#64748B;">${esc(mp.name || '')} • ${esc(p.poDate || '')}</div></td>
                    <td class="r mono"><strong>৳${money(p.amount || 0)}</strong><div style="font-size:10.5px;color:#64748B;">C:${p.commission || 0} V:${p.vat || 0}</div></td>
                    <td><div style="display:flex;gap:4px;">
                      <input id="inlinePo_${esc(p.id)}" value="${esc(p.payOrderNo || '')}" placeholder="PO No" style="width:95px;" />
                      <button class="btn btn-teal btn-sm" onclick="honQuickSavePoNo('${esc(p.id)}')">Save</button>
                    </div></td>
                    <td><div class="row-actions">
                      ${isSafeImageSrc(p.poImage) ? `<button class="btn btn-outline btn-sm" onclick="openImageLightbox(['${esc(p.poImage)}'],0)">Img</button>` : ''}
                      <button class="btn btn-outline btn-sm" onclick="state.honMod.editingPoId='${esc(p.id)}';state.honMod.pendingPoImg='';render();">Edit</button>
                      <button class="btn btn-warn btn-sm" onclick="honToggleCancelPo('${esc(p.id)}')">${p.isCancelled ? 'Restore' : 'Cancel'}</button>
                      <button class="btn btn-danger btn-sm" onclick="honDeletePo('${esc(p.id)}')">Del</button>
                    </div></td>
                  </tr>`;
                }).join('') || '<tr><td colspan="4" class="c" style="color:#64748B;">No pay orders in month</td></tr>'}
              </tbody>
            </table></div>
          </div>
        </div>
        <div id="honCropModal" style="display:none;position:fixed;inset:0;background:rgba(15,23,42,.65);z-index:220;align-items:center;justify-content:center;">
          <div class="card" style="width:520px;max-width:95vw;">
            <div class="toolbar"><h3>Crop Pay Order Image</h3><button class="btn btn-outline btn-sm" onclick="honCloseCrop()">Close</button></div>
            <div style="font-size:12px;color:#64748B;margin-bottom:6px;">Drag on image to select crop rectangle, or click Use Full Image.</div>
            <canvas id="honCropCanvas" width="460" height="280" style="width:100%;max-height:280px;border:1px solid #94A3B8;cursor:crosshair;background:#F8FAFC;"></canvas>
            <div style="display:flex;gap:8px;margin-top:8px;">
              <button class="btn btn-teal btn-sm" onclick="honApplyCrop()">Crop &amp; Use</button>
              <button class="btn btn-outline btn-sm" onclick="honCloseCrop()">Use Full Image</button>
            </div>
          </div>
        </div>`;
    } else if (m.subTab === 'sales') {
      const monthSales = m.mpoSales?.[ym] || {};
      const prevYm = honPrevMonth(ym);
      const prevSales = m.mpoSales?.[prevYm] || {};
      const qualLimit = Number(m.settings?.qualifiedSales?.currentMonth || 80000);
      body = `<div class="card">
        <div class="toolbar">
          <div>
            <h3>MPO Sales &amp; Honorarium Calculation — ${esc(monthLabel(ym))}</h3>
            <div style="font-size:12px;color:#64748B;">TP1 auto-carries prior month (${esc(prevYm)}) TP2 • Qualification Threshold: ৳${money(qualLimit)}</div>
          </div>
          <button class="btn btn-teal btn-sm" onclick="honAutoDistributeAll()">Auto-Distribute Earned Honorarium</button>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>MPO</th><th>Territory</th><th>TP1 (Prev TP2)</th><th>TP2 (Current)</th><th>Commit</th><th>Earned Hon</th><th>Save</th></tr></thead>
          <tbody>
            ${mpoList.filter(x => x.active !== false).map(mp => {
              const cur = monthSales[mp.id] || {};
              const tp1 = cur.tp1 !== undefined ? Number(cur.tp1) : Number(prevSales[mp.id]?.tp2 || 0);
              const tp2 = Number(cur.tp2 || 0);
              const commit = Number(cur.commit || 0);
              const earned = honCalcSalesWise(tp2, qualLimit);
              return `<tr data-sales-mpo="${esc(mp.id)}">
                <td><strong>${esc(mp.name)}</strong><div class="mono" style="font-size:11px;color:#64748B;">${esc(mp.employeeId || '')}</div></td>
                <td>${esc(mp.territory || mp.area || '')}</td>
                <td><input class="hs-tp1" type="number" value="${tp1}" style="width:105px;" /></td>
                <td><input class="hs-tp2" type="number" value="${tp2}" style="width:105px;" /></td>
                <td><input class="hs-com" type="number" value="${commit}" style="width:105px;" /></td>
                <td class="mono"><strong style="color:${earned > 0 ? '#047857' : '#DC2626'};">৳${money(earned)}</strong></td>
                <td><button class="btn btn-teal btn-sm" onclick="honSaveMpoSale('${esc(mp.id)}',this)">Save</button></td>
              </tr>`;
            }).join('') || '<tr><td colspan="7" class="c">No active MPOs</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
    } else if (m.subTab === 'reports') {
      const rSub = m.reportSub || 'print_sheet';
      const swMonth = m.salesWise?.[ym] || {};
      const holdMonth = m.holdups?.[ym] || {};
      const mSales = m.mpoSales?.[ym] || {};
      const sheetRows = docList.filter(d => d.active !== false).map(d => {
        const mpoId = honGetMpoForMonth(d, ym);
        const mp = m.mpos[mpoId] || {};
        const alloc = swMonth?.[mpoId]?.[d.id];
        const amt = alloc ? Number(alloc.amount || 0) : Number(d.amount || 0);
        const isHold = Boolean(holdMonth[d.id]);
        const s = mSales[mpoId] || {};
        return { doc: d, mpoId, mp, amt, isHold, tp1: Number(s.tp1 || 0), tp2: Number(s.tp2 || 0), remarks: alloc?.remarks || '' };
      });
      body = `<div class="card">
        <div class="toolbar">
          <h3>Reports &amp; Printing (${esc(monthLabel(ym))})</h3>
          <div class="row-actions">
            ${[['print_sheet','Print Sheet'],['po_report','Pay Order Report'],['labels','10-Up Labels'],['images','Image Gallery']].map(([k, l]) => `<button class="btn ${rSub === k ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.honMod.reportSub='${k}';render();">${l}</button>`).join('')}
          </div>
        </div>
        ${rSub === 'print_sheet' ? `
          <div style="display:flex;gap:8px;margin-bottom:10px;flex-wrap:wrap;">
            <button class="btn btn-primary btn-sm" onclick="honPrintSheet12()">🖨 Print Sheet (12/Page A4 Landscape)</button>
          </div>
          <div class="table-wrap"><table>
            <thead><tr><th>Doc ID</th><th>Doctor</th><th>MPO</th><th class="r">TP1 / TP2</th><th>Honorarium (Live Save)</th><th>Remarks</th><th>Hold Up</th></tr></thead>
            <tbody>
              ${sheetRows.map(r => `<tr style="${r.isHold ? 'background:#FEF2F2;' : ''}">
                <td class="mono">${esc(r.doc.doctorId)}</td>
                <td><strong>${esc(r.doc.name)}</strong><div style="font-size:11px;color:#64748B;">${esc(r.doc.territory || '')}</div></td>
                <td>${esc(r.mp.name || '-')}</td>
                <td class="r mono" style="font-size:11px;">${money(r.tp1)} / ${money(r.tp2)}</td>
                <td><input type="number" value="${r.amt}" style="width:100px;" onchange="honUpdateSheetAlloc('${esc(r.mpoId)}','${esc(r.doc.id)}',this.value,null)" /></td>
                <td><input value="${esc(r.remarks)}" placeholder="Note" style="width:120px;" onchange="honUpdateSheetAlloc('${esc(r.mpoId)}','${esc(r.doc.id)}',null,this.value)" /></td>
                <td><button class="btn ${r.isHold ? 'btn-danger' : 'btn-outline'} btn-sm" onclick="honToggleHold('${esc(r.doc.id)}')">${r.isHold ? 'Held' : 'Active'}</button></td>
              </tr>`).join('')}
            </tbody>
          </table></div>` : ''}
        ${rSub === 'po_report' ? `
          <div style="display:flex;gap:8px;margin-bottom:10px;flex-wrap:wrap;">
            <button class="btn btn-primary btn-sm" onclick="honPrintPoReport()">🖨 Print PO Report (8/Page A4)</button>
            <button class="btn btn-outline btn-sm" onclick="honExportPoExcel()">Export Excel (.xls)</button>
          </div>
          <div class="table-wrap"><table>
            <thead><tr><th>SL</th><th>PO No</th><th>Date</th><th>Doctor</th><th>MPO</th><th class="r">Amount</th><th class="r">Comm</th><th class="r">VAT (15%)</th><th class="r">Total</th></tr></thead>
            <tbody>
              ${activeMonthPos.map((p, i) => `<tr>
                <td>${i + 1}</td><td class="mono">${esc(p.payOrderNo || '-')}</td><td>${esc(p.poDate || '')}</td>
                <td>${esc(m.doctors[p.doctorId]?.name || '')}</td><td>${esc(m.mpos[p.mpoId]?.name || '')}</td>
                <td class="r mono">${money(p.amount)}</td><td class="r mono">${money(p.commission)}</td><td class="r mono">${money(p.vat)}</td>
                <td class="r mono"><strong>${money(Number(p.amount || 0) + Number(p.commission || 0) + Number(p.vat || 0))}</strong></td>
              </tr>`).join('')}
            </tbody>
          </table></div>` : ''}
        ${rSub === 'labels' ? `
          <button class="btn btn-primary btn-sm" onclick="honPrintLabels10Up()">🖨 Print 10-Up Address Labels (A4)</button>
          <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:10px;margin-top:10px;">
            ${docList.filter(d => d.active !== false).slice(0, 12).map(d => `<div style="border:1px dashed #64748B;border-radius:8px;padding:10px;">
              <strong>${esc(d.name)}</strong> (${esc(d.degree || '')})<br/><span style="font-size:12px;">${esc(d.chamber || d.territory || '')}</span><br/><span class="mono" style="font-size:11.5px;">Mob: ${esc(d.mobile || '-')}</span>
            </div>`).join('')}
          </div>` : ''}
        ${rSub === 'images' ? `
          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:10px;">
            ${activeMonthPos.filter(p => isSafeImageSrc(p.poImage)).map(p => `<div style="border:1px solid var(--border);border-radius:8px;padding:8px;">
              <img src="${p.poImage}" style="width:100%;height:130px;object-fit:cover;border-radius:6px;cursor:pointer;" onclick="openImageLightbox(['${esc(p.poImage)}'],0)" />
              <div style="font-size:12px;margin-top:6px;"><strong>${esc(m.doctors[p.doctorId]?.name || '')}</strong><div class="mono">${esc(p.payOrderNo || '')} • ৳${money(p.amount)}</div></div>
            </div>`).join('') || '<p style="color:#64748B;">No PO images uploaded for this month.</p>'}
          </div>` : ''}
      </div>`;
    } else if (m.subTab === 'doctors') {
      const ed = m.editingDocId ? m.doctors[m.editingDocId] : null;
      const q = (m.docQuery || '').toLowerCase().trim();
      const shownDocs = docList.filter(d => !q || `${d.doctorId} ${d.name} ${d.territory}`.toLowerCase().includes(q));
      body = `<div class="two-col">
        <div class="card">
          <div class="toolbar"><h3>${ed ? 'Edit Doctor' : 'Add Doctor'}</h3>${ed ? `<button class="btn btn-outline btn-sm" onclick="state.honMod.editingDocId=null;render();">Cancel</button>` : ''}</div>
          <div class="grid">
            <div><label>Doctor ID</label><input id="hdCode" value="${esc(ed?.doctorId || honNextDocCode())}" /></div>
            <div><label>Doctor Name *</label><input id="hdName" value="${esc(ed?.name || '')}" /></div>
            <div><label>Degree</label><input id="hdDeg" value="${esc(ed?.degree || '')}" /></div>
            <div><label>Specialty</label><input id="hdSpec" value="${esc(ed?.specialty || '')}" /></div>
            <div><label>Territory</label><input id="hdTer" value="${esc(ed?.territory || '')}" /></div>
            <div><label>Mobile</label><input id="hdMob" value="${esc(ed?.mobile || '')}" /></div>
            <div style="grid-column:span 2;"><label>Chamber</label><input id="hdChamb" value="${esc(ed?.chamber || '')}" /></div>
            <div><label>Default Amount (৳)</label><input id="hdAmt" type="number" value="${esc(ed?.amount || 0)}" /></div>
            <div><label>Assigned MPO</label><select id="hdMpo"><option value="">-- Unassigned --</option>${mpoList.map(x => `<option value="${esc(x.id)}" ${ed?.assignedMpoId === x.id ? 'selected' : ''}>${esc(x.name)}</option>`).join('')}</select></div>
            <div><label>Bank Name</label><input id="hdBank" value="${esc(ed?.bankName || '')}" /></div>
            <div><label>A/C No</label><input id="hdAc" value="${esc(ed?.acNo || '')}" /></div>
            <div><label>Branch</label><input id="hdBranch" value="${esc(ed?.branchName || '')}" /></div>
            <div><label>Status</label><select id="hdAct"><option value="true" ${ed?.active !== false ? 'selected' : ''}>Active</option><option value="false" ${ed?.active === false ? 'selected' : ''}>Inactive</option></select></div>
          </div>
          <button class="btn btn-teal" onclick="honSaveDoctor()">${ed ? 'Update Doctor' : 'Save Doctor'}</button>
        </div>
        <div class="card">
          <div class="toolbar"><h3>Doctors (${shownDocs.length})</h3><input placeholder="Search..." value="${esc(m.docQuery)}" oninput="state.honMod.docQuery=this.value;render();" style="width:180px;" /></div>
          <div class="table-wrap" style="max-height:460px;overflow:auto;"><table>
            <thead><tr><th>ID / Name</th><th>MPO</th><th class="r">Default ৳</th><th>Actions</th></tr></thead>
            <tbody>
              ${shownDocs.map(d => `<tr>
                <td><strong class="mono">${esc(d.doctorId)}</strong> ${esc(d.name)}<div style="font-size:11px;color:#64748B;">${esc(d.degree || '')} • ${esc(d.territory || '')}</div></td>
                <td>${esc(m.mpos[d.assignedMpoId]?.name || '-')}</td>
                <td class="r mono">৳${money(d.amount || 0)}</td>
                <td><div class="row-actions">
                  <button class="btn btn-outline btn-sm" onclick="state.honMod.editingDocId='${esc(d.id)}';render();">Edit</button>
                  <button class="btn btn-danger btn-sm" onclick="honDeleteDoctor('${esc(d.id)}')">Del</button>
                </div></td>
              </tr>`).join('')}
            </tbody>
          </table></div>
        </div>
      </div>`;
    } else if (m.subTab === 'mpos') {
      const em = m.editingMpoId ? m.mpos[m.editingMpoId] : null;
      body = `<div class="two-col">
        <div class="card">
          <div class="toolbar"><h3>${em ? 'Edit MPO' : 'Add MPO'}</h3>${em ? `<button class="btn btn-outline btn-sm" onclick="state.honMod.editingMpoId=null;render();">Cancel</button>` : ''}</div>
          <div class="grid">
            <div><label>Employee ID</label><input id="hmId" value="${esc(em?.employeeId || '')}" /></div>
            <div><label>MPO Name *</label><input id="hmName" value="${esc(em?.name || '')}" /></div>
            <div><label>Area</label><input id="hmArea" value="${esc(em?.area || '')}" /></div>
            <div><label>Territory</label><input id="hmTer" value="${esc(em?.territory || '')}" /></div>
            <div><label>Mobile</label><input id="hmMob" value="${esc(em?.mobile || '')}" /></div>
            <div><label>Joining Date</label><input id="hmJoin" type="date" value="${esc(em?.joiningDate || todayIso())}" /></div>
          </div>
          <button class="btn btn-teal" onclick="honSaveMpo()">${em ? 'Update MPO' : 'Save MPO'}</button>
        </div>
        <div class="card">
          <h3>MPO Directory (${mpoList.length})</h3>
          <div class="table-wrap"><table>
            <thead><tr><th>ID / Name</th><th>Area / Territory</th><th>Mobile</th><th>Actions</th></tr></thead>
            <tbody>
              ${mpoList.map(x => `<tr>
                <td><strong class="mono">${esc(x.employeeId || '')}</strong> ${esc(x.name)}</td>
                <td>${esc(x.area || '')} / ${esc(x.territory || '')}</td>
                <td class="mono">${esc(x.mobile || '-')}</td>
                <td><div class="row-actions">
                  <button class="btn btn-outline btn-sm" onclick="state.honMod.editingMpoId='${esc(x.id)}';render();">Edit</button>
                  <button class="btn btn-danger btn-sm" onclick="honDeleteMpo('${esc(x.id)}')">Del</button>
                </div></td>
              </tr>`).join('')}
            </tbody>
          </table></div>
        </div>
      </div>`;
    } else if (m.subTab === 'settings') {
      const s = m.settings || defaultHonSettings();
      body = `<div class="two-col">
        <div class="card">
          <h3>Honorarium Rules &amp; Commission Slabs</h3>
          <div class="grid">
            <div><label>Default PO Type</label><select id="hsDefType">${['In Favor of Doctor','In Favor of MPO','Bearer Cheque','Cash'].map(t => `<option ${s.defaultType === t ? 'selected' : ''}>${t}</option>`).join('')}</select></div>
            <div><label>Qualified Sales Limit (৳)</label><input id="hsQual" type="number" value="${Number(s.qualifiedSales?.currentMonth || 80000)}" /></div>
          </div>
          <h4 style="margin:10px 0 6px;">Commission Slabs (VAT = 15%)</h4>
          ${(s.commissionSlabs || []).map((sl, i) => `<div style="display:flex;gap:6px;margin-bottom:6px;align-items:center;" data-slab="${i}">
            <input class="sl-min" type="number" value="${sl.min || 0}" placeholder="Min" style="width:100px;" />
            <input class="sl-max" type="number" value="${sl.max || 0}" placeholder="Max" style="width:105px;" />
            <input class="sl-com" type="number" value="${sl.commission || 0}" placeholder="Comm ৳" style="width:95px;" />
            <span class="mono" style="font-size:11.5px;color:#64748B;">VAT: ৳${(Number(sl.commission || 0) * 0.15).toFixed(2)}</span>
          </div>`).join('')}
          <button class="btn btn-teal" onclick="honSaveSettings()">Save Settings</button>
        </div>
        <div class="card">
          <h3>Report Signatures &amp; Areas</h3>
          <div class="grid">
            <div><label>DIC Signature</label><input type="file" accept="image/*" onchange="honUploadSig('dic',this)" />${isSafeImageSrc(s.signatures?.dic) ? `<img src="${s.signatures.dic}" style="max-height:52px;margin-top:6px;" />` : ''}</div>
            <div><label>RSM Signature</label><input type="file" accept="image/*" onchange="honUploadSig('rsm',this)" />${isSafeImageSrc(s.signatures?.rsm) ? `<img src="${s.signatures.rsm}" style="max-height:52px;margin-top:6px;" />` : ''}</div>
          </div>
          <div style="margin-top:12px;"><label>Areas (${m.areas.length})</label>
            <div style="display:flex;gap:6px;"><input id="hsNewArea" placeholder="Area name" /><button class="btn btn-outline btn-sm" onclick="honAddArea()">Add</button></div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;">${m.areas.map((a, idx) => `<span class="pill pill-indigo">${esc(a)} <a href="#" onclick="honRemoveArea(${idx});return false;">×</a></span>`).join('')}</div>
          </div>
        </div>
      </div>`;
    }

    return nav + body;
  }

  let cropImgObj = null, cropDrag = null;

  window.syncHonorariumModule = syncHonorariumModule;
  window.viewDoctorHonorarium = viewDoctorHonorarium;
  window.honRefreshNow = async () => { await syncHonorariumModule(); render(); toast('Honorarium DB synced'); };
  window.honOnPoDocPick = (docId) => {
    const m = ensureHonState();
    const d = m.doctors[docId]; if (!d) return;
    const amtEl = document.getElementById('hpAmt');
    const mpoEl = document.getElementById('hpMpo');
    if (amtEl && !amtEl.value) amtEl.value = d.amount || '';
    if (mpoEl && d.assignedMpoId) mpoEl.value = honGetMpoForMonth(d, document.getElementById('hpMonth')?.value || m.month);
    window.honLiveCommPreview();
  };
  window.honLiveCommPreview = () => {
    const m = ensureHonState();
    const amt = Number(document.getElementById('hpAmt')?.value || 0);
    const cv = honCalcCommissionVat(amt, m.settings?.commissionSlabs);
    const el = document.getElementById('hpCommDisp');
    if (el) el.value = `Comm: ৳${cv.commission} | VAT: ৳${cv.vat}`;
  };
  window.honSavePayOrder = async () => {
    const m = ensureHonState();
    const month = document.getElementById('hpMonth')?.value || m.month;
    const doctorId = document.getElementById('hpDoc')?.value;
    const mpoId = document.getElementById('hpMpo')?.value;
    const amount = Number(document.getElementById('hpAmt')?.value || 0);
    if (!doctorId || amount <= 0) { toast('Select Doctor and Amount > 0', true); return; }
    const cv = honCalcCommissionVat(amount, m.settings?.commissionSlabs);
    const prev = m.editingPoId ? m.honorarium[m.editingPoId] : null;
    const s = m.mpoSales?.[month]?.[mpoId] || {};
    const payload = {
      doctorId, mpoId, amount, month,
      payOrderNo: document.getElementById('hpNo')?.value.trim() || '',
      poDate: document.getElementById('hpDate')?.value || todayIso(),
      poType: document.getElementById('hpType')?.value || m.settings?.defaultType || 'In Favor of Doctor',
      commission: cv.commission, vat: cv.vat,
      tp1: Number(s.tp1 || 0), tp2: Number(s.tp2 || 0),
      remarks: document.getElementById('hpRem')?.value.trim() || '',
      poImage: m.pendingPoImg || prev?.poImage || '',
      isCancelled: prev?.isCancelled || false,
    };
    if (m.editingPoId) {
      await modSet('honorarium', `honorarium/${m.editingPoId}`, payload);
      m.honorarium[m.editingPoId] = payload;
      m.editingPoId = null;
    } else {
      const id = await modPush('honorarium', 'honorarium', payload);
      m.honorarium[id] = payload;
    }
    m.pendingPoImg = '';
    render();
    toast('Pay Order saved');
  };
  window.honQuickSavePoNo = async (id) => {
    const no = document.getElementById('inlinePo_' + id)?.value.trim() || '';
    await modUpdate('honorarium', `honorarium/${id}`, { payOrderNo: no });
    ensureHonState().honorarium[id].payOrderNo = no;
    render();
    toast('PO No saved');
  };
  window.honToggleCancelPo = async (id) => {
    const p = ensureHonState().honorarium[id]; if (!p) return;
    const next = !p.isCancelled;
    await modUpdate('honorarium', `honorarium/${id}`, { isCancelled: next });
    p.isCancelled = next;
    render();
  };
  window.honDeletePo = async (id) => {
    if (!confirm('Delete Pay Order?')) return;
    await modRemove('honorarium', `honorarium/${id}`);
    delete ensureHonState().honorarium[id];
    render();
  };
  window.honOnPoImageSelected = async (input) => {
    const f = input?.files?.[0]; if (!f) return;
    const dataUrl = await compressImageFile(f, 1100, 0.8);
    ensureHonState().pendingPoImg = dataUrl;
    const modal = document.getElementById('honCropModal');
    const c = document.getElementById('honCropCanvas');
    if (!modal || !c) { render(); return; }
    cropImgObj = new Image();
    cropImgObj.onload = () => {
      modal.style.display = 'flex';
      const ctx = c.getContext('2d');
      ctx.clearRect(0, 0, c.width, c.height);
      ctx.drawImage(cropImgObj, 0, 0, c.width, c.height);
      let sx = 0, sy = 0, ex = 0, ey = 0, down = false;
      c.onpointerdown = (e) => { const r = c.getBoundingClientRect(); down = true; sx = (e.clientX - r.left) * (c.width / r.width); sy = (e.clientY - r.top) * (c.height / r.height); };
      c.onpointermove = (e) => { if (!down) return; const r = c.getBoundingClientRect(); ex = (e.clientX - r.left) * (c.width / r.width); ey = (e.clientY - r.top) * (c.height / r.height); ctx.clearRect(0, 0, c.width, c.height); ctx.drawImage(cropImgObj, 0, 0, c.width, c.height); ctx.strokeStyle = '#0D9488'; ctx.lineWidth = 2; ctx.strokeRect(Math.min(sx, ex), Math.min(sy, ey), Math.abs(ex - sx), Math.abs(ey - sy)); cropDrag = { sx: Math.min(sx, ex), sy: Math.min(sy, ey), w: Math.abs(ex - sx), h: Math.abs(ey - sy) }; };
      c.onpointerup = () => { down = false; };
    };
    cropImgObj.src = dataUrl;
  };
  window.honApplyCrop = () => {
    const c = document.getElementById('honCropCanvas');
    if (cropImgObj && cropDrag && cropDrag.w > 20 && cropDrag.h > 20) {
      const rx = cropImgObj.width / c.width, ry = cropImgObj.height / c.height;
      const out = document.createElement('canvas');
      out.width = Math.round(cropDrag.w * rx); out.height = Math.round(cropDrag.h * ry);
      out.getContext('2d').drawImage(cropImgObj, Math.round(cropDrag.sx * rx), Math.round(cropDrag.sy * ry), out.width, out.height, 0, 0, out.width, out.height);
      ensureHonState().pendingPoImg = out.toDataURL('image/jpeg', 0.82);
    }
    window.honCloseCrop();
  };
  window.honCloseCrop = () => {
    const m = document.getElementById('honCropModal'); if (m) m.style.display = 'none';
    cropDrag = null; render();
  };
  window.honSaveMpoSale = async (mpoId, btn) => {
    const tr = btn.closest('tr');
    const tp1 = Number(tr.querySelector('.hs-tp1').value || 0);
    const tp2 = Number(tr.querySelector('.hs-tp2').value || 0);
    const commit = Number(tr.querySelector('.hs-com').value || 0);
    const m = ensureHonState(); const ym = m.month;
    await modSet('honorarium', `mpoSales/${ym}/${mpoId}`, { tp1, tp2, commit });
    if (!m.mpoSales[ym]) m.mpoSales[ym] = {};
    m.mpoSales[ym][mpoId] = { tp1, tp2, commit };
    render();
    toast('MPO sale saved');
  };
  window.honAutoDistributeAll = async () => {
    const m = ensureHonState(); const ym = m.month;
    const qual = Number(m.settings?.qualifiedSales?.currentMonth || 80000);
    for (const [mpoId, s] of Object.entries(m.mpoSales?.[ym] || {})) {
      let rem = honCalcSalesWise(s.tp2, qual);
      const mpoDocs = Object.entries(m.doctors || {}).map(([id, d]) => ({ id, ...d })).filter(d => d.active !== false && honGetMpoForMonth(d, ym) === mpoId).sort((a, b) => Number(b.amount || 0) - Number(a.amount || 0));
      for (const d of mpoDocs) {
        const existing = m.salesWise?.[ym]?.[mpoId]?.[d.id];
        if (existing?.manuallyEdited) { rem -= Number(existing.amount || 0); continue; }
        const give = Math.min(Math.max(0, rem), Number(d.amount || 0));
        rem -= give;
        const obj = { amount: give, defaultAmount: Number(d.amount || 0), manuallyEdited: false };
        await modSet('honorarium', `salesWiseHonorarium/${ym}/${mpoId}/${d.id}`, obj);
        if (!m.salesWise[ym]) m.salesWise[ym] = {};
        if (!m.salesWise[ym][mpoId]) m.salesWise[ym][mpoId] = {};
        m.salesWise[ym][mpoId][d.id] = obj;
      }
    }
    render();
    toast('Sales-wise honorarium auto-distributed');
  };
  window.honUpdateSheetAlloc = async (mpoId, docId, amtVal, remVal) => {
    const m = ensureHonState(); const ym = m.month;
    if (!m.salesWise[ym]) m.salesWise[ym] = {};
    if (!m.salesWise[ym][mpoId]) m.salesWise[ym][mpoId] = {};
    const cur = m.salesWise[ym][mpoId][docId] || { amount: Number(m.doctors[docId]?.amount || 0), defaultAmount: Number(m.doctors[docId]?.amount || 0) };
    if (amtVal !== null) { cur.amount = Number(amtVal || 0); cur.manuallyEdited = true; }
    if (remVal !== null) cur.remarks = remVal;
    m.salesWise[ym][mpoId][docId] = cur;
    await modSet('honorarium', `salesWiseHonorarium/${ym}/${mpoId}/${docId}`, cur);
    toast('Saved live');
  };
  window.honToggleHold = async (docId) => {
    const m = ensureHonState(); const ym = m.month;
    if (!m.holdups[ym]) m.holdups[ym] = {};
    const next = !m.holdups[ym][docId];
    if (next) { await modSet('honorarium', `holdups/${ym}/${docId}`, true); m.holdups[ym][docId] = true; }
    else { await modRemove('honorarium', `holdups/${ym}/${docId}`); delete m.holdups[ym][docId]; }
    render();
  };
  window.honSaveDoctor = async () => {
    const m = ensureHonState();
    const name = document.getElementById('hdName')?.value.trim();
    if (!name) { toast('Doctor name required', true); return; }
    const assignedMpoId = document.getElementById('hdMpo')?.value || '';
    const prev = m.editingDocId ? m.doctors[m.editingDocId] : null;
    const mpoHistory = Array.isArray(prev?.mpoHistory) ? [...prev.mpoHistory] : [];
    if (prev && prev.assignedMpoId !== assignedMpoId) {
      mpoHistory.push({ date: todayIso(), prevMpoId: prev.assignedMpoId || '', newMpoId: assignedMpoId });
    }
    const payload = {
      doctorId: document.getElementById('hdCode')?.value.trim() || honNextDocCode(),
      name, degree: document.getElementById('hdDeg')?.value.trim() || '',
      specialty: document.getElementById('hdSpec')?.value.trim() || '',
      territory: document.getElementById('hdTer')?.value.trim() || '',
      mobile: document.getElementById('hdMob')?.value.trim() || '',
      chamber: document.getElementById('hdChamb')?.value.trim() || '',
      amount: Number(document.getElementById('hdAmt')?.value || 0),
      assignedMpoId, mpoHistory,
      bankName: document.getElementById('hdBank')?.value.trim() || '',
      acNo: document.getElementById('hdAc')?.value.trim() || '',
      branchName: document.getElementById('hdBranch')?.value.trim() || '',
      active: document.getElementById('hdAct')?.value !== 'false',
    };
    if (m.editingDocId) {
      await modSet('honorarium', `doctors/${m.editingDocId}`, payload);
      m.doctors[m.editingDocId] = payload; m.editingDocId = null;
    } else {
      const id = await modPush('honorarium', 'doctors', payload);
      m.doctors[id] = payload;
    }
    render(); toast('Doctor saved');
  };
  window.honDeleteDoctor = async (id) => { if (!confirm('Delete Doctor?')) return; await modRemove('honorarium', `doctors/${id}`); delete ensureHonState().doctors[id]; render(); };
  window.honSaveMpo = async () => {
    const m = ensureHonState();
    const name = document.getElementById('hmName')?.value.trim(); if (!name) { toast('MPO Name required', true); return; }
    const payload = { employeeId: document.getElementById('hmId')?.value.trim() || '', name, area: document.getElementById('hmArea')?.value.trim() || '', territory: document.getElementById('hmTer')?.value.trim() || '', mobile: document.getElementById('hmMob')?.value.trim() || '', joiningDate: document.getElementById('hmJoin')?.value || todayIso(), active: true };
    if (m.editingMpoId) { await modSet('honorarium', `mpos/${m.editingMpoId}`, payload); m.mpos[m.editingMpoId] = payload; m.editingMpoId = null; }
    else { const id = await modPush('honorarium', 'mpos', payload); m.mpos[id] = payload; }
    render(); toast('MPO saved');
  };
  window.honDeleteMpo = async (id) => { if (!confirm('Delete MPO?')) return; await modRemove('honorarium', `mpos/${id}`); delete ensureHonState().mpos[id]; render(); };
  window.honSaveSettings = async () => {
    const m = ensureHonState();
    const slabs = [];
    document.querySelectorAll('[data-slab]').forEach(row => {
      slabs.push({ min: Number(row.querySelector('.sl-min').value || 0), max: Number(row.querySelector('.sl-max').value || 0), commission: Number(row.querySelector('.sl-com').value || 0) });
    });
    const qual = Number(document.getElementById('hsQual')?.value || 80000);
    const nextSettings = { ...m.settings, defaultType: document.getElementById('hsDefType')?.value || 'In Favor of Doctor', commissionSlabs: slabs, qualifiedSales: { currentMonth: qual, nextMonth: qual } };
    await modSet('honorarium', 'settings', nextSettings);
    m.settings = nextSettings;
    render(); toast('Honorarium settings saved');
  };
  window.honUploadSig = async (key, input) => {
    const f = input?.files?.[0]; if (!f) return;
    const img = await compressImageFile(f, 500, 0.8);
    await modSet('honorarium', `settings/signatures/${key}`, img);
    if (!ensureHonState().settings.signatures) ensureHonState().settings.signatures = {};
    ensureHonState().settings.signatures[key] = img;
    render();
  };
  window.honAddArea = async () => {
    const name = document.getElementById('hsNewArea')?.value.trim(); if (!name) return;
    const m = ensureHonState(); m.areas.push(name);
    await modSet('honorarium', 'areas', m.areas);
    render();
  };
  window.honRemoveArea = async (idx) => { const m = ensureHonState(); m.areas.splice(idx, 1); await modSet('honorarium', 'areas', m.areas); render(); };
  window.honPrintSheet12 = () => {
    const m = ensureHonState(); const ym = m.month; const depot = getActiveDepot();
    const docs = Object.entries(m.doctors || {}).map(([id, v]) => ({ id, ...v })).filter(d => d.active !== false);
    let pagesHtml = '';
    for (let i = 0; i < docs.length; i += 12) {
      const slice = docs.slice(i, i + 12);
      const rows = slice.map((d, idx) => {
        const mpoId = honGetMpoForMonth(d, ym); const mp = m.mpos[mpoId] || {};
        const alloc = m.salesWise?.[ym]?.[mpoId]?.[d.id];
        const amt = alloc ? Number(alloc.amount || 0) : Number(d.amount || 0);
        const hold = Boolean(m.holdups?.[ym]?.[d.id]);
        const s = m.mpoSales?.[ym]?.[mpoId] || {};
        return `<tr><td>${i + idx + 1}</td><td>${esc(d.doctorId)}</td><td class="text-left">${esc(d.name)}</td><td>${esc(mp.name || '-')}</td><td class="text-right">${money(s.tp1 || 0)}</td><td class="text-right">${money(s.tp2 || 0)}</td><td class="text-right"><strong>${money(amt)}</strong></td><td>${hold ? 'HOLD UP' : esc(alloc?.remarks || '')}</td></tr>`;
      }).join('');
      pagesHtml += `<div class="depot-print-paper" style="${i + 12 < docs.length ? 'page-break-after:always;' : ''}">
        ${typeof buildBillHeaderHtml === 'function' ? buildBillHeaderHtml(`Doctor Honorarium Sheet (${monthLabel(ym)})`) : `<div class="report-header"><h3>${esc(getActiveCompany().name)}</h3><p>${esc(depot.name)} Depot — Doctor Honorarium Sheet (${esc(monthLabel(ym))})</p></div>`}
        <table class="report-table"><thead><tr><th>SL</th><th>Doc ID</th><th>Doctor Name</th><th>MPO</th><th class="text-right">TP1</th><th class="text-right">TP2</th><th class="text-right">Honorarium</th><th>Status / Remarks</th></tr></thead><tbody>${rows}</tbody></table>
        <div class="signatures"><div class="sign-box"><div class="sign-line"></div><div class="sign-label">DIC</div></div><div class="sign-box"><div class="sign-line"></div><div class="sign-label">RSM</div></div></div>
      </div>`;
    }
    openPrintDoc(`Honorarium Sheet ${ym}`, pagesHtml || '<p>No doctors</p>', true);
  };
  window.honPrintPoReport = () => {
    const m = ensureHonState(); const ym = m.month; const depot = getActiveDepot();
    const pos = Object.values(m.honorarium || {}).filter(p => (!p.month || p.month === ym) && !p.isCancelled);
    const totAmt = pos.reduce((s, p) => s + Number(p.amount || 0), 0);
    const totCv = pos.reduce((s, p) => s + Number(p.commission || 0) + Number(p.vat || 0), 0);
    const html = `<div class="depot-print-paper">
      ${typeof buildBillHeaderHtml === 'function' ? buildBillHeaderHtml(`Pay Order Report (${monthLabel(ym)})`) : `<div class="report-header"><h3>${esc(getActiveCompany().name)}</h3><p>${esc(depot.name)} Depot — Pay Order Report (${esc(monthLabel(ym))})</p></div>`}
      <table class="report-table">
        <thead><tr><th>SL</th><th>PO No</th><th>Date</th><th>Doctor</th><th>MPO</th><th class="text-right">Amount</th><th class="text-right">Comm+VAT</th><th class="text-right">Grand Total</th></tr></thead>
        <tbody>${pos.map((p, i) => `<tr><td>${i + 1}</td><td>${esc(p.payOrderNo || '-')}</td><td>${esc(p.poDate || '')}</td><td class="text-left">${esc(m.doctors[p.doctorId]?.name || '')}</td><td class="text-left">${esc(m.mpos[p.mpoId]?.name || '')}</td><td class="text-right">${money(p.amount)}</td><td class="text-right">${money(Number(p.commission || 0) + Number(p.vat || 0))}</td><td class="text-right"><strong>${money(Number(p.amount || 0) + Number(p.commission || 0) + Number(p.vat || 0))}</strong></td></tr>`).join('')}</tbody>
        <tfoot><tr><th colspan="5" class="text-right">Total (${esc(numberToWords(totAmt + totCv))} Taka Only)</th><th class="text-right">৳${money(totAmt)}</th><th class="text-right">৳${money(totCv)}</th><th class="text-right">৳${money(totAmt + totCv)}</th></tr></tfoot>
      </table>
      <div class="signatures"><div class="sign-box"><div class="sign-line"></div><div class="sign-label">DIC</div></div><div class="sign-box"><div class="sign-line"></div><div class="sign-label">RSM</div></div></div>
    </div>`;
    openPrintDoc(`PO Report ${ym}`, html, true);
  };
  window.honExportPoExcel = () => {
    const m = ensureHonState(); const ym = m.month;
    const pos = Object.values(m.honorarium || {}).filter(p => (!p.month || p.month === ym) && !p.isCancelled);
    const tbl = `<table><tr><th>SL</th><th>PO No</th><th>Date</th><th>Doctor</th><th>MPO</th><th>Amount</th><th>Commission</th><th>VAT</th><th>Total</th></tr>${pos.map((p, i) => `<tr><td>${i + 1}</td><td>${esc(p.payOrderNo || '')}</td><td>${esc(p.poDate || '')}</td><td>${esc(m.doctors[p.doctorId]?.name || '')}</td><td>${esc(m.mpos[p.mpoId]?.name || '')}</td><td>${p.amount || 0}</td><td>${p.commission || 0}</td><td>${p.vat || 0}</td><td>${Number(p.amount || 0) + Number(p.commission || 0) + Number(p.vat || 0)}</td></tr>`).join('')}</table>`;
    const blob = new Blob([tbl], { type: 'application/vnd.ms-excel' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a'); a.href = url; a.download = `PayOrders_${ym}.xls`;
    document.body.appendChild(a); a.click(); a.remove(); URL.revokeObjectURL(url);
  };
  window.honPrintLabels10Up = () => {
    const m = ensureHonState();
    const docs = Object.values(m.doctors || {}).filter(d => d.active !== false);
    const grid = `<div style="display:grid;grid-template-columns:1fr 1fr;gap:10px;">${docs.map(d => `<div style="border:1px solid #000;padding:10px;border-radius:4px;"><strong>${esc(d.name)}</strong> (${esc(d.degree || '')})<br/>${esc(d.chamber || d.territory || '')}<br/>Mobile: ${esc(d.mobile || '-')}</div>`).join('')}</div>`;
    openPrintDoc('Doctor Labels 10-Up', `<div class="depot-print-paper">${grid}</div>`, false);
  };
})();
