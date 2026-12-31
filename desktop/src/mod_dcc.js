// ---- AccuDesk Upgraded Module 3: DCC Application ----
(function () {
  function ensureDccState() {
    if (!state.dccMod) state.dccMod = {};
    const m = state.dccMod;
    if (!m.subTab) m.subTab = 'history';
    if (!Array.isArray(m.forms)) m.forms = [];
    if (!m.applicants) m.applicants = {};
    if (!m.amList) m.amList = {};
    if (!m.rsmList) m.rsmList = {};
    if (!m.dccUsers) m.dccUsers = {};
    if (!m.form) m.form = dccEmptyForm();
    if (m.statusFilter === undefined) m.statusFilter = 'ALL';
    if (m.searchQuery === undefined) m.searchQuery = '';
    if (!m.mgmtTab) m.mgmtTab = 'applicants';
    return m;
  }

  function dccEmptyForm() {
    const depot = typeof getActiveDepot === 'function' ? getActiveDepot() : { name: 'Kushtia', code: 'KS' };
    return {
      formNumber: '', formId: '', dateBangla: todayIso(), chemistCode: '',
      pharmacyName: '', pharmacyAddress: '', dccName: '', dccMobile: '',
      startDate: todayIso(), endDate: todayIso(), salesAmount: '', discountPercent: '',
      applicantId: '', depotName: (depot.name || 'KUSHTIA').toUpperCase(), region: '', territory: '',
      mpoName: '', amName: '', rsmName: '', dicName: '', dicDate: todayIso(), chemistSignText: '',
      signatures: { mpo: '', am: '', rsm: '', pmd: '', hop: '', it: '', dic: '' },
      status: 'Pending at AM', remarks: ''
    };
  }

  async function syncDccModule() {
    const m = ensureDccState();
    const [forms, applicants, am, rsm, dccUsers] = await Promise.all([
      modGet('dcc', 'forms', 9000).catch(() => null),
      modGet('dcc', 'applicants', 8000).catch(() => null),
      modGet('dcc', 'management/am', 8000).catch(() => null),
      modGet('dcc', 'management/rsm', 8000).catch(() => null),
      modGet('dcc', 'users', 8000).catch(() => null),
    ]);
    if (forms && typeof forms === 'object') {
      m.forms = Object.entries(forms).map(([key, v]) => ({ key, ...v })).sort((a, b) => String(b.updatedAt || b.createdAt || '').localeCompare(String(a.updatedAt || a.createdAt || '')));
    }
    if (applicants && typeof applicants === 'object') m.applicants = applicants;
    if (am && typeof am === 'object') m.amList = am;
    if (rsm && typeof rsm === 'object') m.rsmList = rsm;
    if (dccUsers && typeof dccUsers === 'object') m.dccUsers = dccUsers;
    m.loaded = true;
    return m;
  }

  function dccNextFormNumber() {
    const m = ensureDccState();
    const code = (getActiveDepot().code || 'KS').toUpperCase();
    const ym = todayIso().slice(0, 7).replace('-', '');
    const prefix = `${code}-DCC${ym}`;
    const existing = m.forms.filter(f => String(f.formNumber || '').startsWith(prefix)).length;
    return `${prefix}${String(existing + 1).padStart(2, '0')}`;
  }

  function dccSubTabBtn(key, label) {
    const active = ensureDccState().subTab === key;
    return `<button class="btn ${active ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.dccMod.subTab='${key}';render();">${esc(label)}</button>`;
  }

  function dccStatusPill(st) {
    const s = st || 'Pending at AM';
    const cls = s === 'Approved' ? 'pill-green' : (s === 'Rejected' || s.startsWith('Returned')) ? 'pill-red' : 'pill-orange';
    return `<span class="pill ${cls}">${esc(s)}</span>`;
  }

  function viewDccApplications() {
    const m = ensureDccState();
    if (!m.loaded && !m._loading) {
      m._loading = true;
      syncDccModule().finally(() => { m._loading = false; render(); });
    }
    const depot = getActiveDepot();
    const dbUrl = getModuleDbUrl('dcc', depot);
    const cnts = {
      am: m.forms.filter(f => (f.status || '') === 'Pending at AM').length,
      rsm: m.forms.filter(f => (f.status || '') === 'Pending at RSM').length,
      dic: m.forms.filter(f => (f.status || '') === 'Pending at DIC').length,
      app: m.forms.filter(f => (f.status || '') === 'Approved').length,
      ret: m.forms.filter(f => String(f.status || '').startsWith('Returned') || f.status === 'Rejected').length,
    };

    const nav = `<div class="card" style="padding:12px 16px;margin-bottom:14px;">
      <div class="toolbar" style="margin-bottom:8px;">
        <div>
          <h3 style="margin:0;">DCC Application System — ${esc(depot.name)} Depot</h3>
          <div style="font-size:11.5px;color:#64748B;margin-top:2px;">Auto DB: <span class="mono">${esc(dbUrl)}</span></div>
        </div>
        <button class="btn btn-outline btn-sm" onclick="dccRefreshNow()">↻ Sync DCC DB</button>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;">
        ${dccSubTabBtn('dashboard', 'Dashboard')}
        ${dccSubTabBtn('form', m.editingKey ? 'Edit Application' : '+ New DCC Form')}
        ${dccSubTabBtn('history', `Applications (${m.forms.length})`)}
        ${dccSubTabBtn('management', 'Master Management')}
      </div>
    </div>`;

    let body = '';
    if (m.subTab === 'dashboard') {
      body = `
        <div class="kpi-grid">
          <div class="kpi" style="border-left-color:#2563EB;"><div class="lbl">Total DCC Forms</div><div class="val">${m.forms.length}</div></div>
          <div class="kpi" style="border-left-color:#F59E0B;"><div class="lbl">Pending at AM</div><div class="val">${cnts.am}</div></div>
          <div class="kpi" style="border-left-color:#EA580C;"><div class="lbl">Pending at RSM</div><div class="val">${cnts.rsm}</div></div>
          <div class="kpi" style="border-left-color:#7C3AED;"><div class="lbl">Pending at DIC</div><div class="val">${cnts.dic}</div></div>
          <div class="kpi" style="border-left-color:#10B981;"><div class="lbl">Approved</div><div class="val">${cnts.app}</div></div>
          <div class="kpi" style="border-left-color:#DC2626;"><div class="lbl">Returned / Rejected</div><div class="val">${cnts.ret}</div></div>
        </div>
        <div class="card">
          <div class="toolbar"><h3>Action Queue</h3><button class="btn btn-teal btn-sm" onclick="dccNewForm()">+ New DCC Form</button></div>
          <div class="table-wrap"><table>
            <thead><tr><th>Form No</th><th>Chemist / Pharmacy</th><th>Territory / MPO</th><th class="r">Sales</th><th class="r">Disc %</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>
              ${m.forms.filter(f => f.status !== 'Approved').slice(0, 10).map(f => `<tr>
                <td class="mono"><strong>${esc(f.formNumber)}</strong></td>
                <td><strong>${esc(f.pharmacyName)}</strong><div style="font-size:11px;color:#64748B;">${esc(f.chemistCode)} • ${esc(f.dccName)}</div></td>
                <td>${esc(f.territory)}<div style="font-size:11px;color:#64748B;">MPO: ${esc(f.mpoName)}</div></td>
                <td class="r mono">৳${money(f.salesAmount || 0)}</td>
                <td class="r mono">${Number(f.discountPercent || 0).toFixed(2)}%</td>
                <td>${dccStatusPill(f.status)}</td>
                <td><button class="btn btn-outline btn-sm" onclick="dccEditForm('${esc(f.key)}')">Open</button></td>
              </tr>`).join('') || '<tr><td colspan="7" class="c" style="color:#059669;">No pending DCC applications</td></tr>'}
            </tbody>
          </table></div>
        </div>`;
    } else if (m.subTab === 'form') {
      const f = m.form || dccEmptyForm();
      const amOpts = Object.values(m.amList || {}).map(x => `<option value="${esc(x.name)}"></option>`).join('');
      const rsmOpts = Object.values(m.rsmList || {}).map(x => `<option value="${esc(x.name)}"></option>`).join('');
      const sigRoles = [['mpo','MPO'],['am','AM'],['rsm','RSM'],['pmd','PMD'],['hop','HOP'],['it','IT'],['dic','DIC']];

      body = `<div class="card">
        <div class="toolbar">
          <h3>${m.editingKey ? 'Edit DCC Application — ' + esc(f.formNumber) : 'New DCC Application Form'}</h3>
          <div class="row-actions">
            <button class="btn btn-outline btn-sm" onclick="dccLoadLocalDraft()">Load Draft</button>
            <button class="btn btn-outline btn-sm" onclick="dccNewForm()">Clear</button>
          </div>
        </div>
        <div class="grid">
          <div><label>Form Number</label><input id="dcNum" value="${esc(f.formNumber || dccNextFormNumber())}" oninput="dccBind('formNumber',this.value.toUpperCase())" style="text-transform:uppercase;" /></div>
          <div><label>Form ID</label><input id="dcFid" value="${esc(f.formId)}" oninput="dccBind('formId',this.value.toUpperCase())" /></div>
          <div><label>Date</label><input type="date" value="${esc(f.dateBangla)}" oninput="dccBind('dateBangla',this.value)" /></div>
          <div><label>Applicant ID (Auto Lookup)</label>
            <div style="display:flex;gap:4px;">
              <input id="dcAppId" value="${esc(f.applicantId)}" oninput="dccBind('applicantId',this.value.toUpperCase())" placeholder="Type Applicant ID" />
              <button class="btn btn-outline btn-sm" type="button" onclick="dccLookupApplicant()">Find</button>
            </div>
          </div>
          <div><label>Chemist Code *</label><input value="${esc(f.chemistCode)}" oninput="dccBind('chemistCode',this.value.toUpperCase())" /></div>
          <div><label>Pharmacy Name *</label><input value="${esc(f.pharmacyName)}" oninput="dccBind('pharmacyName',this.value.toUpperCase())" /></div>
          <div style="grid-column:span 2;"><label>Pharmacy Address</label><input value="${esc(f.pharmacyAddress)}" oninput="dccBind('pharmacyAddress',this.value.toUpperCase())" /></div>
          <div><label>DCC Name (Doctor/Contact)</label><input value="${esc(f.dccName)}" oninput="dccBind('dccName',this.value.toUpperCase())" /></div>
          <div><label>Mobile</label><input value="${esc(f.dccMobile)}" oninput="dccBind('dccMobile',this.value)" /></div>
          <div><label>Start Date</label><input type="date" value="${esc(f.startDate)}" oninput="dccBind('startDate',this.value)" /></div>
          <div><label>End Date</label><input type="date" value="${esc(f.endDate)}" oninput="dccBind('endDate',this.value)" /></div>
          <div><label>Target / Sales Amount (৳)</label><input type="number" value="${esc(f.salesAmount)}" oninput="dccBind('salesAmount',this.value)" /></div>
          <div><label>Discount %</label><input type="number" step="0.01" value="${esc(f.discountPercent)}" oninput="dccBind('discountPercent',this.value)" /></div>
          <div><label>Depot</label><input value="${esc(f.depotName)}" oninput="dccBind('depotName',this.value.toUpperCase())" /></div>
          <div><label>Region</label><input value="${esc(f.region)}" oninput="dccBind('region',this.value.toUpperCase())" /></div>
          <div><label>Territory</label><input value="${esc(f.territory)}" oninput="dccBind('territory',this.value.toUpperCase())" /></div>
          <div><label>MPO Name</label><input value="${esc(f.mpoName)}" oninput="dccBind('mpoName',this.value.toUpperCase())" /></div>
          <div><label>AM Name</label><input list="dccAmDL" value="${esc(f.amName)}" oninput="dccBind('amName',this.value.toUpperCase())" /><datalist id="dccAmDL">${amOpts}</datalist></div>
          <div><label>RSM Name</label><input list="dccRsmDL" value="${esc(f.rsmName)}" oninput="dccBind('rsmName',this.value.toUpperCase())" /><datalist id="dccRsmDL">${rsmOpts}</datalist></div>
          <div><label>DIC Name</label><input value="${esc(f.dicName)}" oninput="dccBind('dicName',this.value.toUpperCase())" /></div>
          <div><label>Status</label><select onchange="dccBind('status',this.value)">
            ${['Pending at AM','Pending at RSM','Pending at DIC','Approved','Returned to MPO','Returned to AM','Returned to RSM','Rejected'].map(s => `<option ${f.status === s ? 'selected' : ''}>${s}</option>`).join('')}
          </select></div>
        </div>
        <div style="margin:10px 0;"><label>Remarks</label><input value="${esc(f.remarks)}" oninput="dccBind('remarks',this.value)" /></div>
        <h4 style="margin:12px 0 8px;">Digital Signatures (Draw or Upload)</h4>
        <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(165px,1fr));gap:8px;margin-bottom:12px;">
          ${sigRoles.map(([rk, rl]) => {
            const sig = f.signatures?.[rk] || '';
            return `<div style="border:1px solid var(--border);border-radius:8px;padding:8px;text-align:center;background:#F8FAFC;">
              <strong style="font-size:12px;">${rl} Signature</strong>
              <div style="height:48px;display:flex;align-items:center;justify-content:center;margin:4px 0;background:#fff;border-radius:6px;border:1px dashed #CBD5E1;">
                ${isSafeImageSrc(sig) ? `<img src="${sig}" style="max-height:44px;" />` : '<span style="font-size:11px;color:#94A3B8;">Empty</span>'}
              </div>
              <div style="display:flex;gap:4px;justify-content:center;">
                <button class="btn btn-outline btn-sm" type="button" onclick="dccOpenSignPad('${rk}')">Draw</button>
                <label class="btn btn-outline btn-sm" style="margin:0;cursor:pointer;">Up<input type="file" accept="image/*" style="display:none;" onchange="dccUploadSig('${rk}',this)" /></label>
                ${sig ? `<button class="btn btn-danger btn-sm" type="button" onclick="dccClearSig('${rk}')">×</button>` : ''}
              </div>
            </div>`;
          }).join('')}
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button class="btn btn-teal" onclick="dccSaveForm()">${m.editingKey ? 'Update Application' : 'Submit DCC Application'}</button>
          ${m.editingKey ? `<button class="btn btn-primary" onclick="dccPrintFormKey('${esc(m.editingKey)}')">Print Official Form</button>` : ''}
        </div>
      </div>
      <div id="dccSignModal" style="display:none;position:fixed;inset:0;background:rgba(15,23,42,.55);z-index:200;align-items:center;justify-content:center;">
        <div class="card" style="width:420px;max-width:95vw;">
          <div class="toolbar"><h3 id="dccSignTitle">Draw Signature</h3><button class="btn btn-outline btn-sm" onclick="dccCloseSignPad()">Close</button></div>
          <canvas id="dccSignCanvas" width="380" height="160" style="width:100%;height:160px;border:1px solid #94A3B8;border-radius:8px;background:#fff;touch-action:none;"></canvas>
          <div style="display:flex;gap:8px;margin-top:8px;">
            <button class="btn btn-outline btn-sm" onclick="dccClearCanvas()">Clear</button>
            <button class="btn btn-teal btn-sm" onclick="dccSaveCanvasSig()">Apply Signature</button>
          </div>
        </div>
      </div>`;
    } else if (m.subTab === 'history') {
      const sf = m.statusFilter || 'ALL';
      const q = (m.searchQuery || '').toLowerCase().trim();
      const shown = m.forms.filter(f => (sf === 'ALL' || f.status === sf) && (!q || `${f.formNumber} ${f.pharmacyName} ${f.chemistCode} ${f.mpoName} ${f.territory}`.toLowerCase().includes(q)));
      body = `<div class="card">
        <div class="toolbar">
          <h3>DCC Applications (${shown.length})</h3>
          <div style="display:flex;gap:6px;flex-wrap:wrap;">
            <select onchange="state.dccMod.statusFilter=this.value;render();" style="width:165px;">
              <option value="ALL">All Statuses</option>
              ${['Pending at AM','Pending at RSM','Pending at DIC','Approved','Returned to MPO','Returned to AM','Returned to RSM','Rejected'].map(s => `<option ${sf === s ? 'selected' : ''}>${s}</option>`).join('')}
            </select>
            <input placeholder="Search Form No, Pharmacy, MPO..." value="${esc(m.searchQuery)}" oninput="state.dccMod.searchQuery=this.value;render();" style="width:220px;" />
          </div>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>Form No</th><th>Chemist / Pharmacy</th><th>Territory / MPO</th><th class="r">Sales</th><th class="r">Disc %</th><th>Status</th><th>Workflow &amp; Actions</th></tr></thead>
          <tbody>
            ${shown.map(f => `<tr>
              <td class="mono"><strong>${esc(f.formNumber)}</strong><div style="font-size:11px;color:#64748B;">${esc(f.dateBangla || '')}</div></td>
              <td><strong>${esc(f.pharmacyName)}</strong><div style="font-size:11px;color:#64748B;">${esc(f.chemistCode)} • ${esc(f.dccName)}</div></td>
              <td>${esc(f.territory)}<div style="font-size:11px;color:#64748B;">MPO: ${esc(f.mpoName)}</div></td>
              <td class="r mono">৳${money(f.salesAmount || 0)}</td>
              <td class="r mono">${Number(f.discountPercent || 0).toFixed(2)}%</td>
              <td>${dccStatusPill(f.status)}</td>
              <td><div class="row-actions">
                ${f.status === 'Pending at AM' ? `<button class="btn btn-teal btn-sm" onclick="dccTransition('${esc(f.key)}','Pending at RSM')">AM → RSM</button>` : ''}
                ${f.status === 'Pending at RSM' ? `<button class="btn btn-teal btn-sm" onclick="dccTransition('${esc(f.key)}','Pending at DIC')">RSM → DIC</button>` : ''}
                ${f.status === 'Pending at DIC' ? `<button class="btn btn-success btn-sm" onclick="dccTransition('${esc(f.key)}','Approved')">DIC Approve</button>` : ''}
                ${f.status !== 'Approved' ? `<button class="btn btn-warn btn-sm" onclick="dccReturnOrReject('${esc(f.key)}')">Return/Reject</button>` : ''}
                <button class="btn btn-primary btn-sm" onclick="dccPrintFormKey('${esc(f.key)}')">Print</button>
                <button class="btn btn-outline btn-sm" onclick="dccEditForm('${esc(f.key)}')">Edit</button>
                <button class="btn btn-danger btn-sm" onclick="dccDeleteForm('${esc(f.key)}')">Del</button>
              </div></td>
            </tr>`).join('') || '<tr><td colspan="7" class="c" style="color:#64748B;">No DCC applications found</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
    } else if (m.subTab === 'management') {
      const mt = m.mgmtTab || 'applicants';
      const tabMap = { applicants: Object.entries(m.applicants || {}), am: Object.entries(m.amList || {}), rsm: Object.entries(m.rsmList || {}), users: Object.entries(m.dccUsers || {}) };
      const rows = tabMap[mt] || [];
      body = `<div class="card">
        <div class="toolbar">
          <h3>DCC Master Directory</h3>
          <div class="row-actions">
            ${[['applicants','Applicants'],['am','AM List'],['rsm','RSM List'],['users','DCC Users']].map(([k, l]) => `<button class="btn ${mt === k ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.dccMod.mgmtTab='${k}';render();">${l}</button>`).join('')}
          </div>
        </div>
        <div class="grid" style="margin-bottom:10px;padding:10px;background:#F8FAFC;border-radius:8px;border:1px solid var(--border);">
          <div><label>ID / Code *</label><input id="dmKey" placeholder="ID" /></div>
          <div><label>Name *</label><input id="dmName" placeholder="Full Name" /></div>
          <div><label>${mt === 'users' ? 'Role (MPO/AM/RSM/DIC)' : 'Region / Territory'}</label><input id="dmExtra1" /></div>
          <div><label>${mt === 'users' ? 'Password' : 'Mobile'}</label><input id="dmExtra2" /></div>
          <div style="display:flex;align-items:end;"><button class="btn btn-teal btn-sm" onclick="dccSaveMgmt('${mt}')">+ Add</button></div>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>ID</th><th>Name</th><th>Detail 1</th><th>Detail 2</th><th>Del</th></tr></thead>
          <tbody>
            ${rows.map(([k, v]) => `<tr>
              <td class="mono">${esc(v.id || v.username || k)}</td>
              <td><strong>${esc(v.name || '')}</strong></td>
              <td>${esc(v.region || v.territory || v.role || '')}</td>
              <td>${esc(v.mobile || v.phone || (mt === 'users' ? '••••' : ''))}</td>
              <td><button class="btn btn-danger btn-sm" onclick="dccDelMgmt('${mt}','${esc(k)}')">Del</button></td>
            </tr>`).join('') || '<tr><td colspan="5" class="c">No entries</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
    }
    return nav + body;
  }

  let activeSignRole = '';
  let drawing = false;

  window.syncDccModule = syncDccModule;
  window.viewDccApplications = viewDccApplications;
  window.dccRefreshNow = async () => { await syncDccModule(); render(); toast('DCC Database synced'); };
  window.dccNewForm = () => { const m = ensureDccState(); m.editingKey = null; m.form = dccEmptyForm(); m.form.formNumber = dccNextFormNumber(); m.subTab = 'form'; render(); };
  window.dccBind = (field, val) => {
    const m = ensureDccState();
    m.form[field] = val;
    try { localStorage.setItem('dcc_draft_' + getActiveDepot().id, JSON.stringify(m.form)); } catch {}
  };
  window.dccLoadLocalDraft = () => {
    try {
      const raw = localStorage.getItem('dcc_draft_' + getActiveDepot().id);
      if (!raw) { toast('No saved local draft', true); return; }
      ensureDccState().form = { ...dccEmptyForm(), ...JSON.parse(raw) };
      render();
      toast('Draft loaded');
    } catch { toast('Could not load draft', true); }
  };
  window.dccLookupApplicant = () => {
    const m = ensureDccState();
    const q = (m.form.applicantId || '').trim().toUpperCase();
    const app = m.applicants[q] || Object.values(m.applicants || {}).find(x => String(x.id || '').toUpperCase() === q);
    if (!app) { toast(`Applicant "${q}" not found`, true); return; }
    m.form.mpoName = app.name || m.form.mpoName;
    m.form.depotName = app.depotName || m.form.depotName;
    m.form.region = app.region || m.form.region;
    m.form.territory = app.territory || m.form.territory;
    render();
    toast('Applicant profile auto-filled');
  };
  window.dccSaveForm = async () => {
    const m = ensureDccState();
    const f = { ...m.form };
    if (!f.pharmacyName || !f.chemistCode) { toast('Chemist Code and Pharmacy Name required', true); return; }
    if (!f.formNumber) f.formNumber = dccNextFormNumber();
    const key = m.editingKey || sanitizeKey(f.formNumber) || newId('DCC');
    const now = new Date().toISOString();
    const payload = { ...f, salesAmount: Number(f.salesAmount || 0), discountPercent: Number(f.discountPercent || 0), createdBy: f.createdBy || state.currentUser?.name || '', createdAt: f.createdAt || now, updatedAt: now };
    await modSet('dcc', `forms/${key}`, payload);
    const idx = m.forms.findIndex(x => x.key === key);
    if (idx >= 0) m.forms[idx] = { key, ...payload }; else m.forms.unshift({ key, ...payload });
    m.editingKey = key;
    render();
    toast('DCC Application saved');
  };
  window.dccEditForm = (key) => {
    const m = ensureDccState();
    const f = m.forms.find(x => x.key === key); if (!f) return;
    m.editingKey = key;
    m.form = JSON.parse(JSON.stringify(f));
    m.subTab = 'form';
    render();
  };
  window.dccTransition = async (key, nextStatus) => {
    const m = ensureDccState();
    const patch = { status: nextStatus, updatedAt: new Date().toISOString() };
    await modUpdate('dcc', `forms/${key}`, patch);
    const idx = m.forms.findIndex(x => x.key === key);
    if (idx >= 0) Object.assign(m.forms[idx], patch);
    render();
    toast(`Status updated: ${nextStatus}`);
  };
  window.dccReturnOrReject = async (key) => {
    const choice = prompt('Type "MPO", "AM", "RSM" to Return, or "REJECT" to Reject application:', 'MPO');
    if (!choice) return;
    const c = choice.trim().toUpperCase();
    const nextStatus = c === 'REJECT' ? 'Rejected' : `Returned to ${c === 'AM' ? 'AM' : c === 'RSM' ? 'RSM' : 'MPO'}`;
    const remarks = prompt('Remarks / Reason for return or rejection:', '') || '';
    await modUpdate('dcc', `forms/${key}`, { status: nextStatus, remarks, updatedAt: new Date().toISOString() });
    const f = ensureDccState().forms.find(x => x.key === key);
    if (f) { f.status = nextStatus; f.remarks = remarks; }
    render();
    toast(`Updated: ${nextStatus}`);
  };
  window.dccDeleteForm = async (key) => {
    if (!confirm('Delete this DCC form?')) return;
    await modRemove('dcc', `forms/${key}`);
    ensureDccState().forms = ensureDccState().forms.filter(f => f.key !== key);
    render();
    toast('DCC form deleted');
  };
  window.dccSaveMgmt = async (mt) => {
    const k = sanitizeKey(document.getElementById('dmKey')?.value.trim());
    const name = document.getElementById('dmName')?.value.trim();
    const e1 = document.getElementById('dmExtra1')?.value.trim();
    const e2 = document.getElementById('dmExtra2')?.value.trim();
    if (!k || !name) { toast('ID and Name required', true); return; }
    const m = ensureDccState();
    const path = mt === 'applicants' ? `applicants/${k}` : mt === 'am' ? `management/am/${k}` : mt === 'rsm' ? `management/rsm/${k}` : `users/${k}`;
    const obj = mt === 'users' ? { username: k, name, role: e1 || 'MPO', password: e2 } : { id: k, name, region: e1, territory: e1, mobile: e2, phone: e2 };
    await modSet('dcc', path, obj);
    if (mt === 'applicants') m.applicants[k] = obj;
    else if (mt === 'am') m.amList[k] = obj;
    else if (mt === 'rsm') m.rsmList[k] = obj;
    else m.dccUsers[k] = obj;
    render();
    toast('Saved');
  };
  window.dccDelMgmt = async (mt, k) => {
    const m = ensureDccState();
    const path = mt === 'applicants' ? `applicants/${k}` : mt === 'am' ? `management/am/${k}` : mt === 'rsm' ? `management/rsm/${k}` : `users/${k}`;
    await modRemove('dcc', path);
    if (mt === 'applicants') delete m.applicants[k];
    else if (mt === 'am') delete m.amList[k];
    else if (mt === 'rsm') delete m.rsmList[k];
    else delete m.dccUsers[k];
    render();
  };
  window.dccUploadSig = async (rk, input) => {
    const f = input?.files?.[0]; if (!f) return;
    ensureDccState().form.signatures[rk] = await compressImageFile(f, 450, 0.8);
    render();
  };
  window.dccClearSig = (rk) => { ensureDccState().form.signatures[rk] = ''; render(); };
  window.dccOpenSignPad = (rk) => {
    activeSignRole = rk;
    const modal = document.getElementById('dccSignModal');
    const c = document.getElementById('dccSignCanvas');
    document.getElementById('dccSignTitle').textContent = `Draw ${rk.toUpperCase()} Signature`;
    modal.style.display = 'flex';
    const ctx = c.getContext('2d');
    ctx.clearRect(0, 0, c.width, c.height);
    ctx.lineWidth = 2.5; ctx.lineCap = 'round'; ctx.strokeStyle = '#0B2545';
    const pos = (ev) => { const r = c.getBoundingClientRect(); const p = ev.touches ? ev.touches[0] : ev; return { x: (p.clientX - r.left) * (c.width / r.width), y: (p.clientY - r.top) * (c.height / r.height) }; };
    c.onpointerdown = (ev) => { drawing = true; const p = pos(ev); ctx.beginPath(); ctx.moveTo(p.x, p.y); };
    c.onpointermove = (ev) => { if (!drawing) return; const p = pos(ev); ctx.lineTo(p.x, p.y); ctx.stroke(); };
    c.onpointerup = c.onpointerleave = () => { drawing = false; };
  };
  window.dccCloseSignPad = () => { const m = document.getElementById('dccSignModal'); if (m) m.style.display = 'none'; };
  window.dccClearCanvas = () => { const c = document.getElementById('dccSignCanvas'); c.getContext('2d').clearRect(0, 0, c.width, c.height); };
  window.dccSaveCanvasSig = () => {
    const c = document.getElementById('dccSignCanvas');
    ensureDccState().form.signatures[activeSignRole] = c.toDataURL('image/png');
    window.dccCloseSignPad();
    render();
  };
  window.dccPrintFormKey = (key) => {
    const f = ensureDccState().forms.find(x => x.key === key) || ensureDccState().form;
    const depot = getActiveDepot();
    const s = f.signatures || {};
    const sigBox = (img, lbl) => `<div class="sign-box">${isSafeImageSrc(img) ? `<img src="${img}" style="max-height:38px;display:block;margin:0 auto 3px;" />` : '<div style="height:38px;"></div>'}<div class="sign-line"></div><div class="sign-label">${lbl}</div></div>`;
    const html = `<div class="depot-print-paper">
      ${typeof buildBillHeaderHtml === 'function' ? buildBillHeaderHtml('DCC APPLICATION FORM (ডি সি সি আবেদন পত্র)') : `<div class="report-header"><h3>${esc(getActiveCompany().name)}</h3><p>${esc(f.depotName || depot.name)} Depot — DCC APPLICATION FORM (ডি সি সি আবেদন পত্র)</p></div>`}
      <div class="report-meta"><span>Form No: <strong>${esc(f.formNumber)}</strong></span><span>Date: <strong>${esc(f.dateBangla || '')}</strong></span><span>Status: <strong>${esc(f.status)}</strong></span></div>
      <table class="report-table">
        <tbody>
          <tr><th>Chemist Code</th><td>${esc(f.chemistCode)}</td><th>Pharmacy Name</th><td class="text-left">${esc(f.pharmacyName)}</td></tr>
          <tr><th>Address</th><td class="text-left" colspan="3">${esc(f.pharmacyAddress)}</td></tr>
          <tr><th>DCC Name</th><td class="text-left">${esc(f.dccName)}</td><th>Mobile</th><td>${esc(f.dccMobile)}</td></tr>
          <tr><th>Effective Period</th><td>${esc(f.startDate)} → ${esc(f.endDate)}</td><th>Sales Target / Disc %</th><td>৳${money(f.salesAmount || 0)} (${Number(f.discountPercent || 0)}%)</td></tr>
          <tr><th>Region / Territory</th><td>${esc(f.region)} / ${esc(f.territory)}</td><th>Applicant ID</th><td>${esc(f.applicantId)}</td></tr>
          <tr><th>MPO</th><td>${esc(f.mpoName)}</td><th>AM / RSM</th><td>${esc(f.amName)} / ${esc(f.rsmName)}</td></tr>
          <tr><th>Remarks</th><td class="text-left" colspan="3">${esc(f.remarks || '-')}</td></tr>
        </tbody>
      </table>
      <div class="signatures">${sigBox(s.mpo,'MPO')}${sigBox(s.am,'AM')}${sigBox(s.rsm,'RSM')}${sigBox(s.dic,'DIC')}</div>
      <div class="signatures" style="margin-top:14px;">${sigBox(s.pmd,'PMD')}${sigBox(s.hop,'HOP')}${sigBox(s.it,'IT Dept')}</div>
    </div>`;
    openPrintDoc(`DCC ${f.formNumber}`, html, false);
  };
})();
