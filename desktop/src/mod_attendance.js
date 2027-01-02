// ---- AccuDesk Upgraded Module 1: Attendance & Payroll ----
(function () {
  function attDefaultCfg() {
    return { startTime: '08:30', lateTime: '09:10', endTime: '19:00', checkoutUnlockTime: '19:00' };
  }

  const DESIG_ORDER = ['Depot In-Charge', 'Asst. Depot In-Charge', 'Delivery Assistant'];
  const DEPARTMENTS = ['Distribution', 'Sales'];

  function attRoleFromDesig(desig) {
    const d = String(desig || '').trim().toLowerCase();
    if (d === 'depot in-charge' || d === 'dic') return 'DIC';
    if (d === 'asst. depot in-charge' || d === 'adic') return 'ADIC';
    return 'DA';
  }

  function attDeptOf(u) {
    return String(u?.department || '').trim() === 'Sales' ? 'Sales' : 'Distribution';
  }

  function attDesigSort(a, b) {
    const ai = DESIG_ORDER.indexOf(a?.designation || '');
    const bi = DESIG_ORDER.indexOf(b?.designation || '');
    const ao = ai >= 0 ? ai : 99;
    const bo = bi >= 0 ? bi : 99;
    if (ao !== bo) return ao - bo;
    return String(a?.name || a?.id || '').localeCompare(String(b?.name || b?.id || ''), undefined, { numeric: true });
  }

  function ensureAttState() {
    if (!state.attMod) state.attMod = {};
    const m = state.attMod;
    if (!m.subTab) m.subTab = 'overview';
    if (!m.config) m.config = attDefaultCfg();
    if (!m.users) m.users = {};
    if (!m.userImages) m.userImages = {};
    if (!m.holidays) m.holidays = {};
    if (!m.signatures) m.signatures = {};
    if (!m.monthAtt) m.monthAtt = {};
    if (!m.selectedMonth) m.selectedMonth = state.globalMonth || todayIso().slice(0, 7);
    if (!m.singleDate) m.singleDate = todayIso();
    if (!m.bulkDate) m.bulkDate = todayIso();
    if (!m.modalMonth) m.modalMonth = m.selectedMonth;
    if (!m.recStart) m.recStart = m.selectedMonth + '-01';
    if (!m.recEnd) m.recEnd = todayIso();
    if (m.recStatus === undefined) m.recStatus = '';
    if (m.recUid === undefined) m.recUid = '';
    if (!m.recDept) m.recDept = 'All';
    if (!m.repDept) m.repDept = 'All';
    if (!m.salDept) m.salDept = 'All';
    if (m.apprStart === undefined) m.apprStart = '';
    if (m.apprEnd === undefined) m.apprEnd = '';
    if (m.apprUid === undefined) m.apprUid = '';
    if (m.editingRec === undefined) m.editingRec = null;
    return m;
  }

  async function syncAttendanceModule() {
    const m = ensureAttState();
    const ym = m.selectedMonth || state.globalMonth || todayIso().slice(0, 7);
    const [cfg, users, userImgs, holidays, sigs, attAll] = await Promise.all([
      modGet('attendance', 'config', 8000).catch(() => null),
      modGet('attendance', 'users', 8000).catch(() => null),
      modGet('attendance', 'userImages', 8000).catch(() => null),
      modGet('attendance', 'holidays', 8000).catch(() => null),
      modGet('attendance', 'signatures', 8000).catch(() => null),
      modGet('attendance', 'attendance', 9000).catch(() => null),
    ]);
    if (cfg && typeof cfg === 'object') m.config = { ...attDefaultCfg(), ...cfg };
    if (users && typeof users === 'object') m.users = users;
    if (userImgs && typeof userImgs === 'object') m.userImages = userImgs;
    if (holidays && typeof holidays === 'object') m.holidays = holidays;
    if (sigs && typeof sigs === 'object') m.signatures = sigs;
    if (attAll && typeof attAll === 'object') m.monthAtt = attAll;
    m.loadedMonth = ym;
    m.loaded = true;
    return m;
  }

  function attDaysInMonth(ym) {
    const [y, mo] = String(ym || todayIso().slice(0, 7)).split('-').map(Number);
    if (!y || !mo) return 30;
    return new Date(y, mo, 0).getDate();
  }

  function attIsFriday(dateStr) {
    const d = new Date(dateStr + 'T00:00:00');
    return !isNaN(d.getTime()) && d.getDay() === 5;
  }

  function attStaffList(includeInactive = true) {
    const m = ensureAttState();
    const list = Object.entries(m.users || {}).map(([uid, u]) => ({ uid, ...u, department: attDeptOf(u) }));
    const filtered = includeInactive ? list : list.filter(u => u && u.active !== false);
    return filtered.sort(attDesigSort);
  }

  function attHasMonthData(uid, ym) {
    const m = ensureAttState();
    const prefix = String(ym || todayIso().slice(0, 7));
    return Object.entries(m.monthAtt || {}).some(([ds, dayMap]) =>
      ds.startsWith(prefix) && dayMap && dayMap[uid] && dayMap[uid].status
    );
  }

  function attReportStaffList(ym, deptFilter) {
    const dept = deptFilter || 'All';
    return attStaffList(true).filter(u => {
      if (dept !== 'All' && attDeptOf(u) !== dept) return false;
      if (u.active === false) return attHasMonthData(u.uid, ym);
      return true;
    });
  }

  function attDeptSelectHtml(id, val, onChangeJs, includeAll = true) {
    const opts = includeAll ? ['All', ...DEPARTMENTS] : DEPARTMENTS;
    return `<select id="${id}" onchange="${onChangeJs}" style="min-width:140px;">${opts.map(d =>
      `<option value="${d}" ${(val || (includeAll ? 'All' : 'Distribution')) === d ? 'selected' : ''}>${d === 'All' ? 'All Departments' : d}</option>`
    ).join('')}</select>`;
  }

  function attFormatTime12(t) {
    if (!t) return '';
    const p = String(t).split(':');
    let h = parseInt(p[0], 10);
    const min = p[1] || '00';
    if (isNaN(h)) return String(t);
    const ap = h >= 12 ? 'PM' : 'AM';
    h = h % 12;
    if (h === 0) h = 12;
    return `${h}:${min} ${ap}`;
  }

  function attFormatJoinBD(ds) {
    if (!ds) return '--';
    const d = new Date(ds + 'T00:00:00');
    if (isNaN(d.getTime())) return ds;
    return d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
  }

  function attFormatPrintDate(ds) {
    if (!ds) return '';
    const p = String(ds).split('-');
    return p.length === 3 ? `${p[2]}/${p[1]}/${p[0]}` : ds;
  }

  function attGetHolidayName(dateStr) {
    const m = ensureAttState();
    const raw = m.holidays && m.holidays[dateStr];
    if (raw) return typeof raw === 'string' ? raw : (raw.name || 'Holiday');
    return attIsFriday(dateStr) ? 'Friday' : '';
  }

  function attResolveDayCell(uid, u, dateStr) {
    const m = ensureAttState();
    const today = todayIso();
    const dayObj = (m.monthAtt && m.monthAtt[dateStr]) || {};
    const rec = dayObj[uid] || null;
    const customHol = m.holidays && m.holidays[dateStr] ? (typeof m.holidays[dateStr] === 'string' ? m.holidays[dateStr] : (m.holidays[dateStr].name || 'Holiday')) : '';
    const isFri = attIsFriday(dateStr);
    const isHol = Boolean(customHol || isFri);
    const holidayName = customHol || (isFri ? 'Friday' : '');
    const isActive = u?.active !== false;
    const join = u?.joinDate || '';

    if (join && dateStr < join) {
      return { status: '', isAuto: true, isFri, isHol, holidayName, hasRec: false };
    }
    if (rec && rec.status) {
      const lateTime = m.config?.lateTime || '09:10';
      const isLate = Boolean((rec.status === 'P' || rec.status === 'T') && rec.inTime && rec.inTime > lateTime);
      const isFull = rec.approved !== false && rec.status !== 'L' && rec.status !== 'H' && Boolean(rec.inTime) && Boolean(rec.outTime);
      const noOutPending = !isFull && (rec.status === 'P' || rec.status === 'T') && !rec.outTime;
      return { ...rec, isLate, isFull, noOutPending, isFri, isHol, holidayName, isAuto: false, hasRec: true };
    }
    if (!isActive) {
      return { status: isHol ? 'H' : '', approved: true, isAuto: true, isFri, isHol, holidayName, hasRec: false };
    }
    if (dateStr > today) return { status: '', isAuto: true, isFri, isHol, holidayName, hasRec: false };
    if (isHol) {
      return { status: 'H', approved: true, isAuto: true, isFri, isHol, holidayName, hasRec: false };
    }
    return { status: 'A', approved: true, isAuto: true, isFri, isHol, holidayName: '', hasRec: false };
  }

  function attComputeUserMonthStats(uid, u, ym) {
    const days = attDaysInMonth(ym);
    const isActive = u?.active !== false;
    let P = 0, A = 0, T = 0, L = 0, H = 0, LET = 0, incomplete = 0;
    const cells = [];
    for (let d = 1; d <= days; d++) {
      const dateStr = `${ym}-${String(d).padStart(2, '0')}`;
      const c = attResolveDayCell(uid, u, dateStr);
      cells.push({ day: d, dateStr, ...c });
      const st = c.status;
      if (c.isFull) {
        P++;
      } else if (st === 'P' || st === 'A' || st === 'T' || st === 'L' || st === 'H') {
        if (isActive || c.hasRec || st === 'H') {
          if (st === 'P') P++;
          else if (st === 'A') A++;
          else if (st === 'T') T++;
          else if (st === 'L') L++;
          else if (st === 'H') H++;
        }
      }
      if (c.isLate) LET++;
      if (c.noOutPending) incomplete++;
    }
    const basic = Number(u?.salary || 0);
    const dailyRate = days > 0 ? Math.round(basic / days) : 0;
    const absentDeduct = Math.round(dailyRate * A);
    const letDeductDays = Math.floor(LET / 3);
    const letDeductAmount = Math.round(dailyRate * letDeductDays);
    const netSalary = Math.max(0, basic - absentDeduct - letDeductAmount);
    return { days, P, A, T, L, H, LET, incomplete, basic, dailyRate, absentDeduct, letDeductDays, letDeductAmount, netSalary, cells };
  }

  function attSubTabBtn(key, label) {
    const m = ensureAttState();
    const active = m.subTab === key;
    return `<button class="btn ${active ? 'btn-teal' : 'btn-outline'} btn-sm" onclick="state.attMod.subTab='${key}';render();">${esc(label)}</button>`;
  }

  function attStatusPill(st, approved, isLate) {
    if (!st) return '<span style="color:#94A3B8;">-</span>';
    if (approved === false) return `<span class="pill pill-orange">${esc(st)} (Pending)</span>`;
    const cls = st === 'P' ? (isLate ? 'pill-orange' : 'pill-green') : st === 'T' ? 'pill-cyan' : st === 'L' ? 'pill-indigo' : st === 'H' ? 'pill-indigo' : 'pill-red';
    return `<span class="pill ${cls}">${esc(st)}${isLate ? ' • LATE' : ''}</span>`;
  }

  function viewAttendance() {
    const m = ensureAttState();
    if (!m.loaded && !m._loading) {
      m._loading = true;
      syncAttendanceModule().finally(() => { m._loading = false; render(); });
    }
    const depot = getActiveDepot();
    const dbUrl = getModuleDbUrl('attendance', depot);
    const ym = m.selectedMonth || todayIso().slice(0, 7);
    const today = todayIso();
    const staffAll = attStaffList(true);
    const staffActive = staffAll.filter(u => u.active !== false);

    // Count today KPIs
    let todayP = 0, todayT = 0, todayL = 0, todayA = 0, todayLate = 0, pendingApprovals = 0;
    staffActive.forEach(u => {
      const c = attResolveDayCell(u.uid, u, today);
      if (c.status === 'P') todayP++;
      else if (c.status === 'T') todayT++;
      else if (c.status === 'L') todayL++;
      else if (c.status === 'A') todayA++;
      if (c.isLate) todayLate++;
    });
    Object.values(m.monthAtt || {}).forEach(dayMap => {
      if (dayMap && typeof dayMap === 'object') {
        Object.values(dayMap).forEach(r => { if (r && r.approved === false) pendingApprovals++; });
      }
    });

    const navBar = `
      <div class="card" style="padding:12px 16px;margin-bottom:14px;">
        <div class="toolbar" style="margin-bottom:8px;">
          <div>
            <h3 style="margin:0;">Attendance &amp; Payroll — ${esc(depot.name)} Depot</h3>
            <div style="font-size:11.5px;color:#64748B;margin-top:2px;">Auto DB: <span class="mono">${esc(dbUrl)}</span></div>
          </div>
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
            <input type="month" value="${esc(ym)}" onchange="attChangeMonth(this.value)" style="width:155px;" />
            <button class="btn btn-outline btn-sm" onclick="attRefreshNow()">↻ Sync Att DB</button>
          </div>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;">
          ${attSubTabBtn('overview', 'Overview')}
          ${attSubTabBtn('entry', 'Entry & Check-IN/OUT')}
          ${attSubTabBtn('approvals', `Approvals (${pendingApprovals})`)}
          ${attSubTabBtn('records', 'All Records')}
          ${attSubTabBtn('reports', '3-Row Report')}
          ${attSubTabBtn('salary', 'Salary Sheet')}
          ${attSubTabBtn('users', `Staff (${staffAll.length})`)}
          ${attSubTabBtn('holidays', 'Holidays')}
          ${attSubTabBtn('settings', 'Time & Signatures')}
        </div>
      </div>`;

    let body = '';
    if (m.subTab === 'overview') {
      const todayRows = staffActive.map(u => {
        const c = attResolveDayCell(u.uid, u, today);
        const dept = attDeptOf(u);
        return `<tr>
          <td class="mono">${esc(u.id || u.uid)}</td>
          <td><strong>${esc(u.name)}</strong><div style="font-size:11px;color:#64748B;">${esc(u.designation || u.role || 'DA')} • <span class="pill ${dept === 'Sales' ? 'pill-cyan' : 'pill-indigo'}" style="font-size:9.5px;padding:1px 6px;">${esc(dept)}</span></div></td>
          <td class="mono">${esc(c.inTime || '-')}</td>
          <td class="mono">${esc(c.outTime || '-')}</td>
          <td>${attStatusPill(c.status, c.approved, c.isLate)}</td>
          <td style="font-size:11.5px;color:#64748B;">${esc(c.inLocation || c.holidayName || (c.isAuto ? 'Auto' : ''))}</td>
          <td>${isSafeImageSrc(c.image) ? `<button class="btn btn-outline btn-sm" onclick="openImageLightbox(['${esc(c.image)}'],0)">Photo</button>` : '-'}</td>
        </tr>`;
      }).join('');
      body = `
        <div class="kpi-grid">
          <div class="kpi" style="border-left-color:#2563EB;"><div class="lbl">Active Staff</div><div class="val">${staffActive.length}</div></div>
          <div class="kpi" style="border-left-color:#10B981;"><div class="lbl">Present Today</div><div class="val">${todayP}</div></div>
          <div class="kpi" style="border-left-color:#0891B2;"><div class="lbl">On Tour (T)</div><div class="val">${todayT}</div></div>
          <div class="kpi" style="border-left-color:#6366F1;"><div class="lbl">On Leave (L)</div><div class="val">${todayL}</div></div>
          <div class="kpi" style="border-left-color:#DC2626;"><div class="lbl">Absent (A)</div><div class="val">${todayA}</div></div>
          <div class="kpi" style="border-left-color:#F59E0B;"><div class="lbl">Late Arrivals (&gt;${esc(m.config.lateTime)})</div><div class="val">${todayLate}</div></div>
        </div>
        <div class="card">
          <div class="toolbar">
            <h3>Today's Live Attendance (${esc(fmtDateDMY(today))})</h3>
            <div class="row-actions">
              <button class="btn btn-teal btn-sm" onclick="state.attMod.subTab='entry';render();">Go to Entry</button>
              <button class="btn btn-primary btn-sm" onclick="printAttReport3Row()">Print 3-Row Sheet</button>
            </div>
          </div>
          <div class="table-wrap"><table>
            <thead><tr><th>ID</th><th>Employee</th><th>IN</th><th>OUT</th><th>Status</th><th>Location / Note</th><th>Proof</th></tr></thead>
            <tbody>${todayRows || '<tr><td colspan="7" class="c" style="color:#64748B;">No active staff in Attendance DB. Open Staff tab to add or sync from Depot Users.</td></tr>'}</tbody>
          </table></div>
        </div>`;
    } else if (m.subTab === 'entry') {
      const staffOpts = staffActive.map(u => `<option value="${esc(u.uid)}">${esc(u.id ? u.id + ' — ' : '')}${esc(u.name)}</option>`).join('');
      const sDate = m.singleDate || today;
      const bDate = m.bulkDate || today;
      const modalUser = m.modalUid ? (m.users[m.modalUid] || null) : null;
      const modalYm = m.modalMonth || ym;

      const bStats = { P: 0, A: 0, T: 0, L: 0, H: 0 };
      staffActive.forEach(u => {
        const r = attResolveDayCell(u.uid, u, bDate);
        const s = r.status || 'P';
        if (bStats[s] !== undefined) bStats[s]++;
      });

      body = `
        <div class="two-col">
          <div class="card">
            <h3>Single Day Entry &amp; Self Check-IN / OUT</h3>
            <div class="grid">
              <div><label>Date *</label><input id="attSDate" type="date" value="${esc(sDate)}" onchange="state.attMod.singleDate=this.value;" /></div>
              <div><label>Employee *</label><select id="attSUid">${staffOpts || '<option value="">No active staff</option>'}</select></div>
              <div><label>Status</label><select id="attSStatus" onchange="attOnSingleStatusChange(this.value)">
                <option value="P">P — Present</option>
                <option value="T">T — Tour</option>
                <option value="L">L — Leave</option>
                <option value="A">A — Absent</option>
                <option value="H">H — Holiday</option>
              </select></div>
              <div><label>IN Time</label><input id="attSIn" type="time" value="09:00" /></div>
              <div><label>OUT Time</label><input id="attSOut" type="time" value="18:00" /></div>
              <div><label>Location / Remarks</label><input id="attSRem" placeholder="Location or note" /></div>
              <div style="grid-column:span 2;"><label>Tour / Check-In Photo (optional)</label><input id="attSPhoto" type="file" accept="image/*" /></div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
              <button class="btn btn-teal" onclick="attSaveSingle(true)">Save Approved</button>
              <button class="btn btn-outline btn-sm" onclick="attSetSingleFixedTime()">Preset 09:00 / 18:00</button>
              <button class="btn btn-outline btn-sm" onclick="attSelfCheckIn()">Self Check-IN (Now)</button>
              <button class="btn btn-outline btn-sm" onclick="attSelfCheckOut()">Self Check-OUT (Now)</button>
              <button class="btn btn-warn btn-sm" onclick="attSaveSingle(false)">Submit for Approval</button>
            </div>
          </div>

          <div class="card">
            <div class="toolbar">
              <h3>Bulk Attendance (${esc(fmtDateDMY(bDate))})</h3>
              <input id="attBDate" type="date" value="${esc(bDate)}" onchange="state.attMod.bulkDate=this.value;render();" style="width:155px;" />
            </div>
            <div id="attBulkSummary" style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:8px;">
              <span class="pill pill-green">P: ${bStats.P}</span>
              <span class="pill pill-red">A: ${bStats.A}</span>
              <span class="pill pill-cyan">T: ${bStats.T}</span>
              <span class="pill pill-indigo">L: ${bStats.L}</span>
              <span class="pill pill-orange">H: ${bStats.H}</span>
            </div>
            <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:10px;padding:8px;background:#F8FAFC;border-radius:8px;border:1px solid var(--border);align-items:end;">
              <div><label>Apply Status</label><select id="attBulkApplySt" style="width:110px;"><option value="P">Present</option><option value="T">Tour</option><option value="L">Leave</option><option value="H">Holiday</option><option value="A">Absent</option></select></div>
              <div><label>All IN</label><input id="attBulkApplyIn" type="time" value="${esc(m.config.startTime || '08:30')}" style="width:115px;" /></div>
              <div><label>All OUT</label><input id="attBulkApplyOut" type="time" value="${esc(m.config.endTime || '19:00')}" style="width:115px;" /></div>
              <button class="btn btn-outline btn-sm" onclick="attApplyBulkDefaults()">Apply to All Rows</button>
              <button class="btn btn-teal btn-sm" onclick="attSaveBulk()">Save All</button>
            </div>
            <div class="table-wrap" style="max-height:360px;overflow:auto;"><table>
              <thead><tr><th>Staff</th><th>Status</th><th>IN</th><th>OUT</th><th>1–31</th></tr></thead>
              <tbody>
                ${staffActive.map(u => {
                  const rec = attResolveDayCell(u.uid, u, bDate);
                  const stVal = rec.status || 'P';
                  const disIn = stVal === 'A' || stVal === 'H' || stVal === 'L';
                  const disOut = stVal === 'A' || stVal === 'H' || stVal === 'L';
                  return `<tr data-bulk-uid="${esc(u.uid)}">
                    <td><strong>${esc(u.name)}</strong><div style="font-size:11px;color:#64748B;">${esc(u.id || '')} • ${esc(attDeptOf(u))}</div></td>
                    <td><select class="att-b-st" onchange="attOnBulkRowChange(this)" style="width:88px;">${['P','T','L','A','H'].map(x => `<option value="${x}" ${stVal === x ? 'selected' : ''}>${x}</option>`).join('')}</select></td>
                    <td><input class="att-b-in" type="time" value="${esc(disIn ? '' : (rec.inTime || m.config.startTime || '08:30'))}" ${disIn ? 'disabled' : ''} style="width:105px;" /></td>
                    <td><input class="att-b-out" type="time" value="${esc(disOut ? '' : (rec.outTime || m.config.endTime || '19:00'))}" ${disOut ? 'disabled' : ''} style="width:105px;" /></td>
                    <td><button class="btn btn-outline btn-sm" onclick="state.attMod.modalUid='${esc(u.uid)}';state.attMod.modalMonth='${esc(bDate.slice(0,7))}';render();">1-31</button></td>
                  </tr>`;
                }).join('') || '<tr><td colspan="5" class="c">No active staff</td></tr>'}
              </tbody>
            </table></div>
          </div>
        </div>
        ${modalUser ? attRenderMonthlyModal(m.modalUid, modalUser, modalYm) : ''}`;
    } else if (m.subTab === 'approvals') {
      const aS = m.apprStart || '', aE = m.apprEnd || '', aU = m.apprUid || '';
      const pending = [];
      Object.entries(m.monthAtt || {}).forEach(([dateStr, dayMap]) => {
        if (aS && dateStr < aS) return;
        if (aE && dateStr > aE) return;
        if (!dayMap || typeof dayMap !== 'object') return;
        Object.entries(dayMap).forEach(([uid, rec]) => {
          if (aU && uid !== aU) return;
          if (rec && rec.approved === false) pending.push({ dateStr, uid, rec, user: m.users[uid] || { name: uid } });
        });
      });
      pending.sort((a, b) => String(b.dateStr).localeCompare(String(a.dateStr)));
      body = `<div class="card">
        <div class="toolbar">
          <h3>Pending Check-IN / Tour / Leave Approvals (${pending.length})</h3>
          <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
            <input type="date" value="${esc(aS)}" onchange="state.attMod.apprStart=this.value;render();" style="width:140px;" title="From Date" />
            <input type="date" value="${esc(aE)}" onchange="state.attMod.apprEnd=this.value;render();" style="width:140px;" title="To Date" />
            <select onchange="state.attMod.apprUid=this.value;render();" style="width:155px;">
              <option value="">All Users</option>
              ${staffAll.map(u => `<option value="${esc(u.uid)}" ${aU === u.uid ? 'selected' : ''}>${esc(u.name)}</option>`).join('')}
            </select>
            ${pending.length ? `<button class="btn btn-success btn-sm" onclick="attApproveAllFiltered()">✓ Approve All (${pending.length})</button>` : ''}
          </div>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>Date</th><th>Employee</th><th>Type</th><th>IN / OUT</th><th>Location / By</th><th>Photo</th><th>Actions</th></tr></thead>
          <tbody>
            ${pending.map(p => `<tr>
              <td class="mono">${esc(fmtDateDMY(p.dateStr))}</td>
              <td><strong>${esc(p.user.name)}</strong><div style="font-size:10.5px;color:#64748B;">${esc(attDeptOf(p.user))}</div></td>
              <td><span class="pill pill-orange">${esc(p.rec.status)}</span></td>
              <td class="mono">${esc(p.rec.inTime || '-')} / ${esc(p.rec.outTime || '-')}</td>
              <td>${esc(p.rec.inLocation || '')} ${p.rec.submittedBy ? `(${esc(p.rec.submittedBy)})` : ''}</td>
              <td>${isSafeImageSrc(p.rec.image) ? `<button class="btn btn-outline btn-sm" onclick="openImageLightbox(['${esc(p.rec.image)}'],0)">View</button>` : '-'}</td>
              <td><div class="row-actions">
                <button class="btn btn-success btn-sm" onclick="attApproveItem('${esc(p.dateStr)}','${esc(p.uid)}',true)">Approve</button>
                <button class="btn btn-danger btn-sm" onclick="attApproveItem('${esc(p.dateStr)}','${esc(p.uid)}',false)">Reject</button>
              </div></td>
            </tr>`).join('') || '<tr><td colspan="7" class="c" style="color:#059669;">All requests are approved.</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
    } else if (m.subTab === 'records') {
      const rs = m.recStart || '', re = m.recEnd || '', stF = m.recStatus || '', uidF = m.recUid || '', dF = m.recDept || 'All';
      const rows = [];
      Object.entries(m.monthAtt || {}).forEach(([dateStr, dayMap]) => {
        if (rs && dateStr < rs) return;
        if (re && dateStr > re) return;
        if (!dayMap || typeof dayMap !== 'object') return;
        Object.entries(dayMap).forEach(([uid, rec]) => {
          if (!rec) return;
          if (uidF && uid !== uidF) return;
          if (stF && rec.status !== stF) return;
          const u = m.users[uid] || { name: uid, department: 'Distribution' };
          if (dF !== 'All' && attDeptOf(u) !== dF) return;
          const isLate = Boolean(rec.inTime && rec.inTime > (m.config.lateTime || '09:10') && rec.status === 'P');
          rows.push({ dateStr, uid, rec, u, isLate });
        });
      });
      rows.sort((a, b) => String(b.dateStr).localeCompare(String(a.dateStr)));
      const er = m.editingRec;
      const editModal = er ? `<div class="card" style="border:2px solid #0D9488;margin-top:12px;">
        <div class="toolbar"><h3>Edit Attendance Record — ${esc(er.name)} (${esc(fmtDateDMY(er.dateStr))})</h3><button class="btn btn-outline btn-sm" onclick="state.attMod.editingRec=null;render();">Close</button></div>
        <div class="grid">
          <div><label>Status</label><select id="erStatus">${['P','T','L','A','H'].map(s => `<option value="${s}" ${er.status === s ? 'selected' : ''}>${s}</option>`).join('')}</select></div>
          <div><label>IN Time</label><input id="erIn" type="time" value="${esc(er.inTime || '')}" /></div>
          <div><label>OUT Time</label><input id="erOut" type="time" value="${esc(er.outTime || '')}" /></div>
          <div><label>IN Location (Locked)</label><input value="${esc(er.inLocation || '-')}" disabled style="background:#F1F5F9;color:#64748B;" /></div>
          <div><label>OUT Location (Locked)</label><input value="${esc(er.outLocation || '-')}" disabled style="background:#F1F5F9;color:#64748B;" /></div>
        </div>
        <button class="btn btn-teal" style="margin-top:8px;" onclick="attSaveEditRec()">Save Changes</button>
      </div>` : '';
      body = `<div class="card">
        <div class="toolbar">
          <h3>Saved Attendance Records (${rows.length})</h3>
          <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
            <input type="date" value="${esc(rs)}" onchange="state.attMod.recStart=this.value;render();" style="width:140px;" />
            <input type="date" value="${esc(re)}" onchange="state.attMod.recEnd=this.value;render();" style="width:140px;" />
            ${attDeptSelectHtml('recDeptFilter', dF, 'state.attMod.recDept=this.value;render();', true)}
            <select onchange="state.attMod.recUid=this.value;render();" style="width:155px;">
              <option value="">All Staff</option>
              ${staffAll.map(u => `<option value="${esc(u.uid)}" ${uidF === u.uid ? 'selected' : ''}>${esc(u.name)}</option>`).join('')}
            </select>
            <select onchange="state.attMod.recStatus=this.value;render();" style="width:105px;">
              <option value="">All Status</option>
              ${['P','T','L','A','H'].map(s => `<option value="${s}" ${stF === s ? 'selected' : ''}>${s}</option>`).join('')}
            </select>
          </div>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>Date</th><th>Staff</th><th>Dept</th><th>Status</th><th>IN</th><th>OUT</th><th>Location</th><th>Actions</th></tr></thead>
          <tbody>
            ${rows.map(r => `<tr>
              <td class="mono">${esc(fmtDateDMY(r.dateStr))}</td>
              <td><strong>${esc(r.u.name)}</strong></td>
              <td><span class="pill ${attDeptOf(r.u) === 'Sales' ? 'pill-cyan' : 'pill-indigo'}">${esc(attDeptOf(r.u))}</span></td>
              <td>${attStatusPill(r.rec.status, r.rec.approved, r.isLate)}</td>
              <td class="mono">${esc(r.rec.inTime || '-')}</td>
              <td class="mono">${esc(r.rec.outTime || '-')}</td>
              <td style="font-size:11.5px;">${esc(r.rec.inLocation || '')}${r.rec.outLocation ? ` / ${esc(r.rec.outLocation)}` : ''}</td>
              <td><div class="row-actions">
                <button class="btn btn-outline btn-sm" onclick="attOpenEditRec('${esc(r.dateStr)}','${esc(r.uid)}')">Edit</button>
                <button class="btn btn-danger btn-sm" onclick="attDeleteRec('${esc(r.dateStr)}','${esc(r.uid)}')">Del</button>
              </div></td>
            </tr>`).join('') || '<tr><td colspan="8" class="c" style="color:#64748B;">No saved records in filter</td></tr>'}
          </tbody>
        </table></div>
      </div>${editModal}`;
    } else if (m.subTab === 'reports') {
      const days = attDaysInMonth(ym);
      const repDept = m.repDept || 'All';
      const repStaff = attReportStaffList(ym, repDept);
      const dayHeaders = Array.from({ length: days }, (_, i) => {
        const ds = `${ym}-${String(i + 1).padStart(2, '0')}`;
        const fri = attIsFriday(ds);
        const hol = fri || Boolean(m.holidays && m.holidays[ds]);
        const style = hol
          ? `background:${fri ? 'rgba(217,119,6,0.08)' : 'rgba(147,51,234,0.08)'};color:${fri ? '#d97706' : '#9333ea'};`
          : '';
        return `<th class="c" style="min-width:36px;font-size:10px;${style}" title="${esc(attFormatJoinBD(ds))}${fri ? ' (Fri)' : ''}">${i + 1}</th>`;
      }).join('');
      const holidayChips = Array.from({ length: days }, (_, i) => {
        const ds = `${ym}-${String(i + 1).padStart(2, '0')}`;
        const hn = attGetHolidayName(ds);
        if (!hn) return '';
        const fri = attIsFriday(ds);
        return `<span class="pill ${fri ? 'pill-orange' : 'pill-indigo'}" style="font-size:10.5px;">${i + 1}: ${esc(hn)}</span>`;
      }).filter(Boolean).join(' ');
      const statusColorMap = { P: '#0d6e3f', A: '#dc2626', T: '#2563eb', L: '#d97706', H: '#9333ea' };
      const statusBgMap = { P: '#dcfce7', A: '#fee2e2', T: '#dbeafe', L: '#fef3c7', H: '#f3e8ff' };
      const reportRows = repStaff.map((u, idx) => {
        const stats = attComputeUserMonthStats(u.uid, u, ym);
        const isActive = u.active !== false;
        const img = m.userImages[u.uid] || '';
        const imgHtml = isSafeImageSrc(img)
          ? `<img src="${img}" style="width:38px;height:38px;border-radius:8px;object-fit:cover;border:1px solid var(--border);display:block;margin:0 auto;" alt="" />`
          : `<div style="width:38px;height:38px;border-radius:8px;background:#F1F5F9;display:flex;align-items:center;justify-content:center;margin:0 auto;color:#94A3B8;font-size:12px;">👤</div>`;
        const inCells = stats.cells.map(c => {
          const bg = c.isFri ? 'rgba(217,119,6,0.04)' : (c.isHol ? 'rgba(147,51,234,0.04)' : '');
          const inT = c.inTime ? attFormatTime12(c.inTime) : '';
          return `<td class="c" style="font-size:9px;white-space:nowrap;${bg ? `background:${bg};` : ''}${c.isLate ? 'color:#d97706;font-weight:700;' : 'color:#334155;'}">${esc(inT)}</td>`;
        }).join('');
        const outCells = stats.cells.map(c => {
          const bg = c.isFri ? 'rgba(217,119,6,0.04)' : (c.isHol ? 'rgba(147,51,234,0.04)' : '');
          const outT = c.outTime ? attFormatTime12(c.outTime) : (c.status === 'L' ? '-' : '');
          return `<td class="c" style="font-size:9px;white-space:nowrap;${bg ? `background:${bg};` : ''}color:#334155;">${esc(outT)}</td>`;
        }).join('');
        const attCells = stats.cells.map(c => {
          const st = c.status || '';
          const cellBg = c.isFri ? 'rgba(217,119,6,0.04)' : (c.isHol ? 'rgba(147,51,234,0.04)' : '');
          const badge = st
            ? `<span style="display:inline-block;padding:1px 5px;border-radius:4px;font-size:9.5px;font-weight:800;color:${statusColorMap[st] || '#334155'};background:${statusBgMap[st] || '#F1F5F9'};">${esc(st)}</span>`
            : '';
          const camBtn = (st === 'T' && isSafeImageSrc(c.image))
            ? ` <span title="View Tour Photo" style="cursor:pointer;color:#2563eb;font-size:9px;" onclick="openImageLightbox(['${esc(c.image)}'],0)">📷</span>` : '';
          const lateDot = c.isLate ? `<span title="Late Entry" style="color:#d97706;font-weight:900;font-size:10px;">•</span>` : '';
          const noOutMark = c.noOutPending ? `<span title="OUT Pending" style="color:#d97706;font-weight:800;font-size:9px;">!</span>` : '';
          return `<td class="c" style="white-space:nowrap;${cellBg ? `background:${cellBg};` : ''}">${badge}${camBtn}${lateDot}${noOutMark}</td>`;
        }).join('');
        return `
          <tr>
            <td rowspan="3" class="c" style="font-weight:700;vertical-align:middle;">${idx + 1}</td>
            <td rowspan="3" class="c" style="vertical-align:middle;padding:4px;">${imgHtml}</td>
            <td rowspan="3" style="font-weight:700;vertical-align:middle;text-align:left;min-width:130px;">${esc(u.name)}<div style="margin-top:3px;"><button class="btn btn-outline btn-sm" style="font-size:9.5px;padding:2px 6px;" onclick="state.attMod.subTab='entry';state.attMod.modalUid='${esc(u.uid)}';state.attMod.modalMonth='${esc(ym)}';render();">Edit 1-31</button></div></td>
            <td rowspan="3" style="vertical-align:middle;text-align:left;color:#475569;min-width:100px;">${esc(u.designation || '')}<div style="font-size:9.5px;color:#64748B;">${esc(attDeptOf(u))}</div></td>
            <td rowspan="3" class="c mono" style="font-size:10px;color:#475569;vertical-align:middle;white-space:nowrap;">${esc(attFormatJoinBD(u.joinDate))}</td>
            <td rowspan="3" class="c" style="vertical-align:middle;">${isActive ? '<span class="pill pill-green" style="font-size:10px;">Active</span>' : '<span class="pill pill-red" style="font-size:10px;">Inactive</span>'}</td>
            <td class="c"><span style="color:#0d6e3f;font-size:9.5px;font-weight:800;letter-spacing:.4px;">IN</span></td>${inCells}<td colspan="6"></td>
          </tr>
          <tr><td class="c"><span style="color:#2563eb;font-size:9.5px;font-weight:800;letter-spacing:.4px;">OUT</span></td>${outCells}<td colspan="6"></td></tr>
          <tr style="border-bottom:2px solid #cbd5e1;">
            <td class="c"><span style="color:#475569;font-size:9.5px;font-weight:800;letter-spacing:.4px;">ATT</span></td>${attCells}
            <td class="c mono" style="font-weight:800;color:#0d6e3f;">${stats.P}</td>
            <td class="c mono" style="font-weight:800;color:#dc2626;">${stats.A}</td>
            <td class="c mono" style="font-weight:800;color:#2563eb;">${stats.T}</td>
            <td class="c mono" style="font-weight:800;color:#d97706;">${stats.L}</td>
            <td class="c mono" style="font-weight:800;color:#d97706;background:rgba(217,119,6,0.06);">${stats.LET}</td>
            <td class="c mono" style="font-weight:800;color:#9333ea;">${stats.H}</td>
          </tr>`;
      }).join('');
      body = `<div class="card">
        <div class="toolbar">
          <div>
            <h3 style="margin:0;">Attendance Report — ${esc(monthLabel(ym))}</h3>
            <div style="font-size:11px;color:#64748B;margin-top:2px;">${esc(depot.name)} Depot • Showing ${repStaff.length} staff • Filter: ${esc(repDept)}</div>
          </div>
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
            ${attDeptSelectHtml('repDeptFilter', repDept, 'state.attMod.repDept=this.value;render();', true)}
            <button class="btn btn-primary btn-sm" onclick="printAttReport3Row()">🖨 Print A4 Landscape</button>
          </div>
        </div>
        ${holidayChips ? `<div style="margin-bottom:10px;display:flex;flex-wrap:wrap;gap:4px;">${holidayChips}</div>` : ''}
        <div class="table-wrap"><table>
          <thead><tr>
            <th class="c" style="min-width:36px;">Sl</th>
            <th class="c" style="min-width:48px;">Image</th>
            <th style="min-width:130px;text-align:left;">Name</th>
            <th style="min-width:100px;text-align:left;">Designation</th>
            <th class="c" style="min-width:85px;">Join Date</th>
            <th class="c" style="min-width:68px;">Status</th>
            <th class="c" style="min-width:58px;">Attendance</th>
            ${dayHeaders}
            <th class="c" style="color:#0d6e3f;">P</th>
            <th class="c" style="color:#dc2626;">A</th>
            <th class="c" style="color:#2563eb;">T</th>
            <th class="c" style="color:#d97706;">L</th>
            <th class="c" style="color:#d97706;background:rgba(217,119,6,0.06);">LET</th>
            <th class="c" style="color:#9333ea;">H</th>
          </tr></thead>
          <tbody>${reportRows || `<tr><td colspan="${days + 13}" class="c">No attendance data found for this month.</td></tr>`}</tbody>
        </table></div>
        <div style="margin-top:12px;display:flex;gap:14px;flex-wrap:wrap;align-items:center;font-size:11px;color:#475569;">
          <span><b style="color:#0d6e3f;">P</b>=Present (IN+OUT Approved)</span>
          <span><b style="color:#dc2626;">A</b>=Absent</span>
          <span><b style="color:#2563eb;">T</b>=Tour</span>
          <span><b style="color:#d97706;">L</b>=Leave</span>
          <span><b style="color:#d97706;">LET</b>=Late Entry (&gt;${esc(attFormatTime12(m.config.lateTime))})</span>
          <span><b style="color:#9333ea;">H</b>=Holiday</span>
          <span><b style="color:#d97706;">!</b> = OUT Pending</span>
          <span><span class="pill pill-red" style="font-size:9.5px;padding:1px 6px;">Inactive</span> = Previous attendance retained</span>
        </div>
      </div>`;
    } else if (m.subTab === 'salary') {
      const salDept = m.salDept || 'All';
      const salStaff = attReportStaffList(ym, salDept);
      const days = attDaysInMonth(ym);
      let totBasic = 0, totAbs = 0, totLet = 0, totNet = 0;
      const sRows = salStaff.map((u, idx) => {
        const s = attComputeUserMonthStats(u.uid, u, ym);
        totBasic += s.basic; totAbs += s.absentDeduct; totLet += s.letDeductAmount; totNet += s.netSalary;
        return `<tr>
          <td class="c" style="font-weight:700;">${idx + 1}</td>
          <td style="font-weight:600;text-align:left;white-space:nowrap;">${esc(u.name)}</td>
          <td style="text-align:left;color:#475569;white-space:nowrap;">${esc(u.designation || '')}<div style="font-size:9.5px;color:#64748B;">${esc(attDeptOf(u))}</div></td>
          <td style="text-align:left;white-space:nowrap;">${esc(u.depot || depot.name)}</td>
          <td class="c mono" style="font-size:10px;white-space:nowrap;">${esc(attFormatJoinBD(u.joinDate))}</td>
          <td class="r mono">৳${money(s.basic)}</td>
          <td class="r mono">৳${money(s.dailyRate)}</td>
          <td class="c mono" style="color:#0d6e3f;font-weight:700;">${s.P}</td>
          <td class="c mono" style="color:#dc2626;font-weight:700;">${s.A}</td>
          <td class="c mono" style="color:#2563eb;font-weight:700;">${s.T}</td>
          <td class="c mono" style="color:#d97706;font-weight:700;">${s.L}</td>
          <td class="c mono" style="color:#d97706;font-weight:800;background:rgba(217,119,6,0.06);">${s.LET}</td>
          <td class="c mono" style="color:#9333ea;font-weight:700;">${s.H}</td>
          <td class="c mono">${days}</td>
          <td class="r mono" style="color:#dc2626;">৳${money(s.absentDeduct)}</td>
          <td class="r mono" style="color:#d97706;background:rgba(217,119,6,0.06);">৳${money(s.letDeductAmount)}<div style="font-size:9.5px;">${s.letDeductDays} day(s)</div></td>
          <td class="r mono"><strong style="color:#0d6e3f;">৳${money(s.netSalary)}</strong></td>
          <td style="min-width:56px;">&nbsp;</td>
          <td style="min-width:72px;">&nbsp;</td>
        </tr>`;
      }).join('');
      body = `<div class="card">
        <div class="toolbar">
          <div>
            <h3 style="margin:0;">Salary Sheet — ${esc(monthLabel(ym))}</h3>
            <div style="font-size:11px;color:#64748B;margin-top:2px;">Showing ${salStaff.length} staff • Department: ${esc(salDept)} • Days: ${days}</div>
          </div>
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
            ${attDeptSelectHtml('salDeptFilter', salDept, 'state.attMod.salDept=this.value;render();', true)}
            <button class="btn btn-primary btn-sm" onclick="printAttSalarySheet()">🖨 Print Salary Sheet</button>
          </div>
        </div>
        <div class="table-wrap"><table>
          <thead><tr>
            <th class="c">Sl</th><th style="text-align:left;">Name</th><th style="text-align:left;">Designation</th><th style="text-align:left;">Depot</th><th class="c">Join Date</th>
            <th class="r">Basic (৳)</th><th class="r">Daily Rate</th><th class="c">Present</th><th class="c">Absent</th><th class="c">Tour</th><th class="c">Leave</th>
            <th class="c" style="background:rgba(217,119,6,0.06);">LET</th><th class="c">Holiday</th><th class="c">Days</th>
            <th class="r">Absent Deduct (৳)</th><th class="r" style="background:rgba(217,119,6,0.06);">LET Deduct (৳)</th>
            <th class="r">Net Salary (৳)</th><th class="c">Received</th><th class="c">Signature</th>
          </tr></thead>
          <tbody>${sRows || '<tr><td colspan="19" class="c">No staff in selected department</td></tr>'}</tbody>
          <tfoot><tr style="background:#F8FAFC;font-weight:800;border-top:2px solid #cbd5e1;">
            <td colspan="5" class="r">TOTAL</td>
            <td class="r mono" style="color:#0d6e3f;">৳${money(totBasic)}</td>
            <td colspan="8"></td>
            <td class="r mono" style="color:#dc2626;">৳${money(totAbs)}</td>
            <td class="r mono" style="color:#d97706;background:rgba(217,119,6,0.04);">৳${money(totLet)}</td>
            <td class="r mono" style="color:#0d6e3f;font-size:13.5px;">৳${money(totNet)}</td>
            <td colspan="2"></td>
          </tr></tfoot>
        </table></div>
        <div style="margin-top:12px;padding:10px 14px;background:rgba(217,119,6,0.04);border:1px solid rgba(217,119,6,0.16);border-radius:8px;font-size:11.5px;color:#334155;">
          <strong style="color:#d97706;">LET Rule:</strong> Every <strong>3 LET = 1 Day Salary Deduction</strong> &nbsp;|&nbsp;
          Daily Rate = Basic / ${days} &nbsp;|&nbsp; Net = Basic - Absent Deduct - LET Deduct<br/>
          Present = IN + OUT Both Approved &nbsp;|&nbsp; Leave = No OUT Required &nbsp;|&nbsp;
          Office End: ${esc(attFormatTime12(m.config.endTime))} &nbsp;|&nbsp; After ${esc(attFormatTime12(m.config.lateTime))} = LET &nbsp;|&nbsp; Checkout unlocks at ${esc(attFormatTime12(m.config.checkoutUnlockTime || m.config.endTime))}
        </div>
      </div>`;
    } else if (m.subTab === 'users') {
      const eu = m.editingUid ? m.users[m.editingUid] : null;
      const curDesig = DESIG_ORDER.includes(eu?.designation) ? eu.designation : 'Delivery Assistant';
      const curDept = attDeptOf(eu);
      const curRole = eu?.role || attRoleFromDesig(curDesig);
      body = `<div class="two-col">
        <div class="card">
          <div class="toolbar"><h3>${eu ? 'Edit Attendance Staff' : 'Add Attendance Staff'}</h3>${eu ? `<button class="btn btn-outline btn-sm" onclick="state.attMod.editingUid=null;render();">Cancel</button>` : ''}</div>
          <div class="grid">
            <div><label>Employee ID *</label><input id="auId" value="${esc(eu?.id || '')}" placeholder="KS-01" /></div>
            <div><label>Full Name *</label><input id="auName" value="${esc(eu?.name || '')}" placeholder="Full Name" /></div>
            <div><label>Designation</label><select id="auDesig" onchange="attSyncRoleFromDesig(this.value)">${DESIG_ORDER.map(d => `<option value="${esc(d)}" ${curDesig === d ? 'selected' : ''}>${esc(d)}</option>`).join('')}</select></div>
            <div><label>Department *</label>${attDeptSelectHtml('auDept', curDept, '', false)}</div>
            <div><label>Depot</label><input id="auDepot" value="${esc(eu?.depot || depot.name)}" /></div>
            <div><label>Join Date</label><input id="auJoin" type="date" value="${esc(eu?.joinDate || ym + '-01')}" /></div>
            <div><label>Basic Salary (৳)</label><input id="auSal" type="number" value="${esc(eu?.salary || 0)}" /></div>
            <div><label>Mobile</label><input id="auMob" value="${esc(eu?.mobile || '')}" /></div>
            <div><label>Role (Auto)</label><select id="auRole">${['DA','ADIC','DIC'].map(r => `<option ${curRole === r ? 'selected' : ''}>${r}</option>`).join('')}</select></div>
            <div><label>Active</label><select id="auActive"><option value="true" ${eu?.active !== false ? 'selected' : ''}>Active</option><option value="false" ${eu?.active === false ? 'selected' : ''}>Inactive</option></select></div>
            <div style="grid-column:span 2;"><label>Photo</label><input id="auPhoto" type="file" accept="image/*" /></div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
            <button class="btn btn-teal" onclick="attSaveStaff()">${eu ? 'Update Staff' : 'Save Staff'}</button>
            <button class="btn btn-outline btn-sm" onclick="attImportDepotUsers()">Import From Depot Users</button>
          </div>
        </div>
        <div class="card">
          <h3>Staff Directory (${staffAll.length})</h3>
          <div class="table-wrap"><table>
            <thead><tr><th>Photo</th><th>ID / Name</th><th>Dept / Role</th><th class="r">Salary</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
              ${staffAll.map(u => {
                const img = m.userImages[u.uid] || '';
                const dept = attDeptOf(u);
                return `<tr>
                  <td>${isSafeImageSrc(img) ? `<img src="${img}" class="table-thumb" alt="Staff" />` : '<span class="pill pill-indigo">NO IMG</span>'}</td>
                  <td><strong>${esc(u.name)}</strong><div class="mono" style="font-size:11px;color:#64748B;">${esc(u.id || '-')} • ${esc(u.designation || '')}</div></td>
                  <td style="font-size:11.5px;"><span class="pill ${dept === 'Sales' ? 'pill-cyan' : 'pill-indigo'}">${esc(dept)}</span> <strong>${esc(u.role || 'DA')}</strong><div class="mono" style="font-size:10.5px;color:#64748B;">Join: ${esc(u.joinDate || '-')}</div></td>
                  <td class="r mono">৳${money(u.salary || 0)}</td>
                  <td><span class="pill ${u.active !== false ? 'pill-green' : 'pill-red'}">${u.active !== false ? 'Active' : 'Inactive'}</span></td>
                  <td><div class="row-actions">
                    <button class="btn btn-outline btn-sm" onclick="state.attMod.editingUid='${esc(u.uid)}';render();">Edit</button>
                    <button class="btn btn-warn btn-sm" onclick="attToggleStaffActive('${esc(u.uid)}')">${u.active !== false ? 'Deact' : 'Act'}</button>
                    <button class="btn btn-danger btn-sm" onclick="attDeleteStaff('${esc(u.uid)}')">Del</button>
                  </div></td>
                </tr>`;
              }).join('') || '<tr><td colspan="6" class="c">No staff yet</td></tr>'}
            </tbody>
          </table></div>
        </div>
      </div>`;
    } else if (m.subTab === 'holidays') {
      const hRows = Object.entries(m.holidays || {}).sort((a, b) => a[0].localeCompare(b[0]));
      body = `<div class="two-col">
        <div class="card">
          <h3>Add / Update Holiday</h3>
          <div class="grid">
            <div><label>Date *</label><input id="ahDate" type="date" value="${esc(m.holidayDate || today)}" /></div>
            <div><label>Holiday Name *</label><input id="ahName" placeholder="Eid / Victory Day..." /></div>
          </div>
          <button class="btn btn-teal" onclick="attSaveHoliday()">Save Holiday</button>
        </div>
        <div class="card">
          <h3>Configured Holidays (${hRows.length})</h3>
          <div class="table-wrap"><table>
            <thead><tr><th>Date</th><th>Holiday Name</th><th>Actions</th></tr></thead>
            <tbody>
              ${hRows.map(([d, v]) => `<tr>
                <td class="mono">${esc(fmtDateDMY(d))}</td>
                <td><strong>${esc(typeof v === 'string' ? v : (v?.name || ''))}</strong></td>
                <td><button class="btn btn-danger btn-sm" onclick="attDeleteHoliday('${esc(d)}')">Del</button></td>
              </tr>`).join('') || '<tr><td colspan="3" class="c">No custom holidays added (Fridays are automatic)</td></tr>'}
            </tbody>
          </table></div>
        </div>
      </div>`;
    } else if (m.subTab === 'settings') {
      const cfg = m.config || attDefaultCfg();
      const sigDic = m.signatures?.dic || '';
      const sigRsm = m.signatures?.rsm || '';
      body = `<div class="two-col">
        <div class="card">
          <h3>Office Time Configuration</h3>
          <div class="grid">
            <div><label>Office Start Time</label><input id="acStart" type="time" value="${esc(cfg.startTime)}" /></div>
            <div><label>Late Threshold Time</label><input id="acLate" type="time" value="${esc(cfg.lateTime)}" /></div>
            <div><label>Office End Time</label><input id="acEnd" type="time" value="${esc(cfg.endTime)}" /></div>
            <div><label>Check-Out Unlock Time</label><input id="acUnlock" type="time" value="${esc(cfg.checkoutUnlockTime || cfg.endTime)}" /></div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
            <button class="btn btn-teal" onclick="attSaveConfig()">Save Time Config</button>
            <button class="btn btn-outline btn-sm" onclick="attResetConfig()">Reset Defaults (08:30 / 09:10 / 19:00)</button>
          </div>
          <hr style="border:none;border-top:1px solid var(--border);margin:14px 0;" />
          <h4 style="margin:0 0 6px;color:#B91C1C;">Danger Zone</h4>
          <button class="btn btn-danger btn-sm" onclick="attClearModuleData()">Clear Attendance, Holidays &amp; Signatures</button>
        </div>
        <div class="card">
          <h3>Report &amp; Salary Signatures</h3>
          <div class="grid">
            <div>
              <label>DIC Signature Image</label>
              <input type="file" accept="image/*" onchange="attUploadSignature('dic', this)" />
              ${isSafeImageSrc(sigDic) ? `<div style="margin-top:8px;"><img src="${sigDic}" style="max-height:60px;border:1px solid var(--border);border-radius:6px;padding:4px;" /> <button class="btn btn-danger btn-sm" onclick="attClearSignature('dic')">Remove</button></div>` : ''}
            </div>
            <div>
              <label>RSM Signature Image</label>
              <input type="file" accept="image/*" onchange="attUploadSignature('rsm', this)" />
              ${isSafeImageSrc(sigRsm) ? `<div style="margin-top:8px;"><img src="${sigRsm}" style="max-height:60px;border:1px solid var(--border);border-radius:6px;padding:4px;" /> <button class="btn btn-danger btn-sm" onclick="attClearSignature('rsm')">Remove</button></div>` : ''}
            </div>
          </div>
          <h4 style="margin:14px 0 8px;font-size:12px;color:#475569;">Live Print Footer Preview</h4>
          <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:8px;padding:12px;background:#F8FAFC;border:1px solid var(--border);border-radius:8px;text-align:center;font-size:10.5px;">
            <div>${isSafeImageSrc(sigDic) ? `<img src="${sigDic}" style="max-height:30px;margin:0 auto 2px;display:block;" />` : '<div style="height:32px;"></div>'}<div style="border-top:1px solid #334155;padding-top:3px;">Prepared by<br/>Depot In-Charge</div></div>
            <div>${isSafeImageSrc(sigRsm) ? `<img src="${sigRsm}" style="max-height:30px;margin:0 auto 2px;display:block;" />` : '<div style="height:32px;"></div>'}<div style="border-top:1px solid #334155;padding-top:3px;">Rechecked by<br/>RSM/Sr.RSM</div></div>
            <div><div style="height:32px;"></div><div style="border-top:1px solid #334155;padding-top:3px;">Recommended by</div></div>
            <div><div style="height:32px;"></div><div style="border-top:1px solid #334155;padding-top:3px;">Approved by</div></div>
          </div>
        </div>
      </div>`;
    }

    return navBar + body;
  }

  function attRenderMonthlyModal(uid, u, ym) {
    const days = attDaysInMonth(ym);
    const m = ensureAttState();
    const join = u?.joinDate || '';
    const rows = Array.from({ length: days }, (_, i) => {
      const ds = `${ym}-${String(i + 1).padStart(2, '0')}`;
      const beforeJoin = Boolean(join && ds < join);
      const isHol = attIsFriday(ds) || Boolean(m.holidays && m.holidays[ds]);
      const c = attResolveDayCell(uid, u, ds);
      const st = beforeJoin ? '' : (c.status || '');
      const disTime = beforeJoin || st === 'A' || st === 'H' || st === 'L';
      return `<tr data-m-date="${esc(ds)}" data-before-join="${beforeJoin ? '1' : '0'}" style="${beforeJoin ? 'background:#F1F5F9;color:#94A3B8;' : isHol ? 'background:#FEF2F2;' : ''}">
        <td class="mono">${i + 1} (${esc(fmtDateDMY(ds))})${beforeJoin ? ' <span class="pill pill-indigo" style="font-size:9px;">Before Join</span>' : isHol ? ' <span class="pill pill-red" style="font-size:9px;">Holiday</span>' : ''}</td>
        <td><select class="att-m-st" ${beforeJoin ? 'disabled' : ''} onchange="attOnModalRowChange(this)">${['P','T','L','A','H',''].map(s => `<option value="${s}" ${st === s ? 'selected' : ''}>${s || '-'}</option>`).join('')}</select></td>
        <td><input class="att-m-in" type="time" value="${esc(disTime ? '' : (c.inTime || ''))}" ${disTime ? 'disabled' : ''} /></td>
        <td><input class="att-m-out" type="time" value="${esc(disTime ? '' : (c.outTime || ''))}" ${disTime ? 'disabled' : ''} /></td>
      </tr>`;
    }).join('');
    return `<div class="card" style="border:2px solid #0D9488;margin-top:12px;">
      <div class="toolbar">
        <h3>1–31 Monthly Editor: ${esc(u.name)} (${esc(monthLabel(ym))})</h3>
        <div class="row-actions">
          <input type="month" value="${esc(ym)}" onchange="state.attMod.modalMonth=this.value;render();" style="width:150px;" />
          <button class="btn btn-outline btn-sm" onclick="state.attMod.modalUid=null;render();">Close</button>
        </div>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;align-items:end;">
        <div><label>Apply All Status</label><select id="amAllSt"><option value="P">P</option><option value="T">T</option><option value="L">L</option><option value="A">A</option><option value="H">H</option></select></div>
        <div><label>Apply All IN</label><input id="amAllIn" type="time" value="${esc(m.config.startTime || '08:30')}" /></div>
        <div><label>Apply All OUT</label><input id="amAllOut" type="time" value="${esc(m.config.endTime || '19:00')}" /></div>
        <button class="btn btn-outline btn-sm" onclick="attModalApplyAll()">Apply All Days (excl. Fri/Join)</button>
        <button class="btn btn-teal btn-sm" onclick="attModalSaveAll('${esc(uid)}')">Save 1–31 Changes</button>
      </div>
      <div class="table-wrap" style="max-height:360px;overflow:auto;"><table>
        <thead><tr><th>Date</th><th>Status</th><th>IN</th><th>OUT</th></tr></thead>
        <tbody>${rows}</tbody>
      </table></div>
    </div>`;
  }

  window.syncAttendanceModule = syncAttendanceModule;
  window.viewAttendance = viewAttendance;
  window.attChangeMonth = async (ym) => { ensureAttState().selectedMonth = ym; ensureAttState().recStart = ym + '-01'; await syncAttendanceModule(); render(); };
  window.attRefreshNow = async () => { await syncAttendanceModule(); render(); toast('Attendance DB synced'); };

  window.attSaveSingle = async (approved) => {
    const m = ensureAttState();
    const date = document.getElementById('attSDate')?.value;
    const uid = document.getElementById('attSUid')?.value;
    const status = document.getElementById('attSStatus')?.value || 'P';
    const inTime = document.getElementById('attSIn')?.value || '';
    const outTime = document.getElementById('attSOut')?.value || '';
    const inLocation = document.getElementById('attSRem')?.value?.trim() || '';
    const fileInput = document.getElementById('attSPhoto');
    if (!date || !uid) { toast('Select date and employee', true); return; }
    let image = '';
    if (fileInput && fileInput.files && fileInput.files[0]) {
      image = await compressImageFile(fileInput.files[0], 900, 0.72);
    }
    const payload = { status, approved: Boolean(approved), submittedBy: state.currentUser?.name || '', inTime, outTime, inLocation, image };
    await modSet('attendance', `attendance/${date}/${uid}`, payload);
    if (!m.monthAtt[date]) m.monthAtt[date] = {};
    m.monthAtt[date][uid] = payload;
    render();
    toast(approved ? 'Attendance saved' : 'Submitted for approval');
  };

  window.attSelfCheckIn = async () => {
    const now = new Date();
    const hhmm = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
    const el = document.getElementById('attSIn'); if (el) el.value = hhmm;
    await window.attSaveSingle(false);
  };

  window.attSelfCheckOut = async () => {
    const m = ensureAttState();
    const date = document.getElementById('attSDate')?.value || todayIso();
    const uid = document.getElementById('attSUid')?.value;
    if (!uid) { toast('Select employee', true); return; }
    const now = new Date();
    const hhmm = `${String(now.getHours()).padStart(2, '0')}:${String(now.getMinutes()).padStart(2, '0')}`;
    await modUpdate('attendance', `attendance/${date}/${uid}`, { outTime: hhmm, outLocation: 'Desktop Self Check-OUT' });
    if (!m.monthAtt[date]) m.monthAtt[date] = {};
    m.monthAtt[date][uid] = { ...(m.monthAtt[date][uid] || { status: 'P', approved: true }), outTime: hhmm, outLocation: 'Desktop Self Check-OUT' };
    render();
    toast(`Checked OUT at ${hhmm}`);
  };

  window.attSyncRoleFromDesig = (desig) => {
    const rEl = document.getElementById('auRole');
    if (rEl) rEl.value = attRoleFromDesig(desig);
  };

  window.attOnSingleStatusChange = (st) => {
    const iEl = document.getElementById('attSIn');
    const oEl = document.getElementById('attSOut');
    if (!iEl || !oEl) return;
    if (st === 'P' || st === 'T') {
      iEl.disabled = false; oEl.disabled = false;
      if (!iEl.value) iEl.value = '09:00';
      if (!oEl.value) oEl.value = '18:00';
    } else {
      iEl.value = ''; oEl.value = '';
      iEl.disabled = true; oEl.disabled = true;
    }
  };

  window.attSetSingleFixedTime = () => {
    const sEl = document.getElementById('attSStatus');
    const iEl = document.getElementById('attSIn');
    const oEl = document.getElementById('attSOut');
    if (sEl && (sEl.value === 'A' || sEl.value === 'L' || sEl.value === 'H')) sEl.value = 'P';
    if (iEl) { iEl.disabled = false; iEl.value = '09:00'; }
    if (oEl) { oEl.disabled = false; oEl.value = '18:00'; }
  };

  window.attUpdateBulkSummary = () => {
    const sumEl = document.getElementById('attBulkSummary');
    if (!sumEl) return;
    const c = { P: 0, A: 0, T: 0, L: 0, H: 0 };
    document.querySelectorAll('tr[data-bulk-uid] .att-b-st').forEach(sel => {
      if (c[sel.value] !== undefined) c[sel.value]++;
    });
    sumEl.innerHTML = `<span class="pill pill-green">P: ${c.P}</span><span class="pill pill-red">A: ${c.A}</span><span class="pill pill-cyan">T: ${c.T}</span><span class="pill pill-indigo">L: ${c.L}</span><span class="pill pill-orange">H: ${c.H}</span>`;
  };

  window.attOnBulkRowChange = (sel) => {
    const tr = sel?.closest('tr');
    if (!tr) return;
    const st = sel.value;
    const iEl = tr.querySelector('.att-b-in');
    const oEl = tr.querySelector('.att-b-out');
    const m = ensureAttState();
    const dis = st === 'A' || st === 'H' || st === 'L';
    if (iEl) { iEl.disabled = dis; if (dis) iEl.value = ''; else if (!iEl.value) iEl.value = m.config.startTime || '08:30'; }
    if (oEl) { oEl.disabled = dis; if (dis) oEl.value = ''; else if (!oEl.value) oEl.value = m.config.endTime || '19:00'; }
    window.attUpdateBulkSummary();
  };

  window.attOnModalRowChange = (sel) => {
    const tr = sel?.closest('tr');
    if (!tr) return;
    const st = sel.value;
    const iEl = tr.querySelector('.att-m-in');
    const oEl = tr.querySelector('.att-m-out');
    const dis = st === 'A' || st === 'H' || st === 'L' || !st;
    if (iEl) { iEl.disabled = dis; if (dis) iEl.value = ''; }
    if (oEl) { oEl.disabled = dis; if (dis) oEl.value = ''; }
  };

  window.attApplyBulkDefaults = () => {
    const st = document.getElementById('attBulkApplySt')?.value || 'P';
    const iv = document.getElementById('attBulkApplyIn')?.value || '08:30';
    const ov = document.getElementById('attBulkApplyOut')?.value || '19:00';
    const dis = st === 'A' || st === 'H' || st === 'L';
    document.querySelectorAll('tr[data-bulk-uid]').forEach(tr => {
      tr.querySelector('.att-b-st').value = st;
      const iEl = tr.querySelector('.att-b-in');
      const oEl = tr.querySelector('.att-b-out');
      iEl.disabled = dis; oEl.disabled = dis;
      iEl.value = dis ? '' : iv;
      oEl.value = dis ? '' : ov;
    });
    window.attUpdateBulkSummary();
  };

  window.attSaveBulk = async () => {
    const m = ensureAttState();
    const date = document.getElementById('attBDate')?.value || todayIso();
    const dayPatch = {};
    document.querySelectorAll('tr[data-bulk-uid]').forEach(tr => {
      const uid = tr.getAttribute('data-bulk-uid');
      const status = tr.querySelector('.att-b-st').value;
      const inTime = status === 'A' || status === 'H' || status === 'L' ? '' : tr.querySelector('.att-b-in').value;
      const outTime = status === 'A' || status === 'H' || status === 'L' ? '' : tr.querySelector('.att-b-out').value;
      dayPatch[uid] = { status, approved: true, submittedBy: state.currentUser?.name || '', inTime, outTime };
    });
    await modUpdate('attendance', `attendance/${date}`, dayPatch);
    m.monthAtt[date] = { ...(m.monthAtt[date] || {}), ...dayPatch };
    render();
    toast(`Saved bulk attendance for ${fmtDateDMY(date)}`);
  };

  window.attModalApplyAll = () => {
    const st = document.getElementById('amAllSt')?.value || 'P';
    const iv = document.getElementById('amAllIn')?.value || '';
    const ov = document.getElementById('amAllOut')?.value || '';
    const dis = st === 'A' || st === 'H' || st === 'L';
    const m = ensureAttState();
    document.querySelectorAll('tr[data-m-date]').forEach(tr => {
      if (tr.getAttribute('data-before-join') === '1') return;
      const ds = tr.getAttribute('data-m-date');
      if (attIsFriday(ds) || (m.holidays && m.holidays[ds])) return;
      tr.querySelector('.att-m-st').value = st;
      const iEl = tr.querySelector('.att-m-in');
      const oEl = tr.querySelector('.att-m-out');
      iEl.disabled = dis; oEl.disabled = dis;
      iEl.value = dis ? '' : iv;
      oEl.value = dis ? '' : ov;
    });
  };

  window.attModalSaveAll = async (uid) => {
    const m = ensureAttState();
    const tasks = [];
    document.querySelectorAll('tr[data-m-date]').forEach(tr => {
      if (tr.getAttribute('data-before-join') === '1') return;
      const ds = tr.getAttribute('data-m-date');
      const status = tr.querySelector('.att-m-st').value;
      const dis = status === 'A' || status === 'H' || status === 'L';
      const inTime = dis ? '' : tr.querySelector('.att-m-in').value;
      const outTime = dis ? '' : tr.querySelector('.att-m-out').value;
      if (!status && !inTime && !outTime) return;
      const payload = { status: status || 'P', approved: true, submittedBy: state.currentUser?.name || '', inTime, outTime };
      if (!m.monthAtt[ds]) m.monthAtt[ds] = {};
      m.monthAtt[ds][uid] = payload;
      tasks.push(modSet('attendance', `attendance/${ds}/${uid}`, payload));
    });
    await Promise.all(tasks);
    m.modalUid = null;
    render();
    toast('Monthly 1–31 records saved');
  };

  window.attApproveItem = async (dateStr, uid, approve) => {
    const m = ensureAttState();
    if (approve) {
      await modUpdate('attendance', `attendance/${dateStr}/${uid}`, { approved: true });
      if (m.monthAtt[dateStr]?.[uid]) m.monthAtt[dateStr][uid].approved = true;
      toast('Approved');
    } else {
      await modRemove('attendance', `attendance/${dateStr}/${uid}`);
      if (m.monthAtt[dateStr]) delete m.monthAtt[dateStr][uid];
      toast('Rejected & removed');
    }
    render();
  };

  window.attApproveAllFiltered = async () => {
    const m = ensureAttState();
    const aS = m.apprStart || '', aE = m.apprEnd || '', aU = m.apprUid || '';
    const targets = [];
    Object.entries(m.monthAtt || {}).forEach(([dateStr, dayMap]) => {
      if (aS && dateStr < aS) return;
      if (aE && dateStr > aE) return;
      if (!dayMap || typeof dayMap !== 'object') return;
      Object.entries(dayMap).forEach(([uid, rec]) => {
        if (aU && uid !== aU) return;
        if (rec && rec.approved === false) targets.push({ dateStr, uid });
      });
    });
    if (!targets.length) return;
    if (!confirm(`Approve all ${targets.length} pending attendance records?`)) return;
    await Promise.all(targets.map(t => modUpdate('attendance', `attendance/${t.dateStr}/${t.uid}`, { approved: true })));
    targets.forEach(t => { if (m.monthAtt[t.dateStr]?.[t.uid]) m.monthAtt[t.dateStr][t.uid].approved = true; });
    render();
    toast(`Approved ${targets.length} records`);
  };

  window.attOpenEditRec = (dateStr, uid) => {
    const m = ensureAttState();
    const rec = m.monthAtt?.[dateStr]?.[uid];
    if (!rec) return;
    const u = m.users?.[uid] || { name: uid };
    m.editingRec = {
      dateStr, uid,
      name: u.name || uid,
      status: rec.status || 'P',
      inTime: rec.inTime || '',
      outTime: rec.outTime || '',
      inLocation: rec.inLocation || '',
      outLocation: rec.outLocation || '',
    };
    render();
  };

  window.attSaveEditRec = async () => {
    const m = ensureAttState();
    const er = m.editingRec; if (!er) return;
    const status = document.getElementById('erStatus')?.value || er.status;
    const dis = status === 'A' || status === 'H' || status === 'L';
    const inTime = dis ? '' : (document.getElementById('erIn')?.value || '');
    const outTime = dis ? '' : (document.getElementById('erOut')?.value || '');
    await modUpdate('attendance', `attendance/${er.dateStr}/${er.uid}`, { status, inTime, outTime });
    if (m.monthAtt?.[er.dateStr]?.[er.uid]) {
      Object.assign(m.monthAtt[er.dateStr][er.uid], { status, inTime, outTime });
    }
    m.editingRec = null;
    render();
    toast('Record updated (locations preserved)');
  };

  window.attDeleteRec = async (dateStr, uid) => {
    if (!confirm('Delete this attendance entry?')) return;
    await modRemove('attendance', `attendance/${dateStr}/${uid}`);
    const m = ensureAttState();
    if (m.monthAtt[dateStr]) delete m.monthAtt[dateStr][uid];
    render();
    toast('Deleted');
  };

  window.attSaveStaff = async () => {
    const m = ensureAttState();
    const id = document.getElementById('auId')?.value.trim();
    const name = document.getElementById('auName')?.value.trim();
    if (!id || !name) { toast('Employee ID and Name required', true); return; }
    const uid = m.editingUid || sanitizeKey(id);
    const active = document.getElementById('auActive')?.value !== 'false';
    const designation = document.getElementById('auDesig')?.value || 'Delivery Assistant';
    const department = document.getElementById('auDept')?.value === 'Sales' ? 'Sales' : 'Distribution';
    const prev = m.users[uid] || {};
    const payload = {
      id, name,
      designation,
      department,
      depot: document.getElementById('auDepot')?.value.trim() || getActiveDepot().name,
      joinDate: document.getElementById('auJoin')?.value || todayIso(),
      salary: Number(document.getElementById('auSal')?.value || 0),
      mobile: document.getElementById('auMob')?.value.trim() || '',
      role: document.getElementById('auRole')?.value || attRoleFromDesig(designation),
      active,
      deactivatedAt: !active ? (prev.deactivatedAt || todayIso()) : '',
    };
    await modSet('attendance', `users/${uid}`, payload);
    m.users[uid] = payload;
    const f = document.getElementById('auPhoto')?.files?.[0];
    if (f) {
      const img = await compressImageFile(f, 500, 0.72);
      await modSet('attendance', `userImages/${uid}`, img);
      m.userImages[uid] = img;
    }
    m.editingUid = null;
    render();
    toast('Attendance staff saved');
  };

  window.attImportDepotUsers = async () => {
    const m = ensureAttState();
    const entries = Object.entries(state.users || {}).filter(([, u]) => u && u.isActive !== false && u.role !== 'systemadmin' && u.role !== 'poweradmin');
    if (!entries.length) { toast('No active Depot Users found', true); return; }
    let added = 0;
    for (const [k, u] of entries) {
      if (m.users[k]) continue;
      const desig = u.role === 'admin' ? 'Depot In-Charge' : u.role === 'superadmin' ? 'Asst. Depot In-Charge' : 'Delivery Assistant';
      const obj = {
        id: u.userId || k,
        name: u.name || u.userId || k,
        designation: desig,
        department: u.department === 'Sales' ? 'Sales' : 'Distribution',
        depot: u.depot || getActiveDepot().name,
        joinDate: todayIso().slice(0, 8) + '01',
        salary: 0,
        mobile: u.phone || '',
        role: attRoleFromDesig(desig),
        active: true,
      };
      await modSet('attendance', `users/${k}`, obj);
      m.users[k] = obj;
      added++;
    }
    render();
    toast(added ? `Imported ${added} staff from Depot Users` : 'All Depot Users already in Attendance Staff');
  };

  window.attToggleStaffActive = async (uid) => {
    const m = ensureAttState();
    const u = m.users[uid]; if (!u) return;
    const next = u.active === false;
    const patch = { active: next, deactivatedAt: next ? '' : todayIso() };
    await modUpdate('attendance', `users/${uid}`, patch);
    Object.assign(u, patch);
    render();
    toast(next ? 'Activated' : 'Deactivated');
  };

  window.attDeleteStaff = async (uid) => {
    if (!confirm('Delete this staff from Attendance?')) return;
    await modRemove('attendance', `users/${uid}`);
    delete ensureAttState().users[uid];
    render();
    toast('Staff removed');
  };

  window.attSaveHoliday = async () => {
    const date = document.getElementById('ahDate')?.value;
    const name = document.getElementById('ahName')?.value.trim();
    if (!date || !name) { toast('Enter date & holiday name', true); return; }
    await modSet('attendance', `holidays/${date}`, name);
    ensureAttState().holidays[date] = name;
    render();
    toast('Holiday saved');
  };

  window.attDeleteHoliday = async (date) => {
    await modRemove('attendance', `holidays/${date}`);
    delete ensureAttState().holidays[date];
    render();
    toast('Holiday deleted');
  };

  window.attSaveConfig = async () => {
    const cfg = {
      startTime: document.getElementById('acStart')?.value || '08:30',
      lateTime: document.getElementById('acLate')?.value || '09:10',
      endTime: document.getElementById('acEnd')?.value || '19:00',
      checkoutUnlockTime: document.getElementById('acUnlock')?.value || '19:00',
    };
    await modSet('attendance', 'config', cfg);
    ensureAttState().config = cfg;
    render();
    toast('Attendance time configuration saved');
  };

  window.attUploadSignature = async (key, input) => {
    const f = input?.files?.[0]; if (!f) return;
    const img = await compressImageFile(f, 500, 0.8);
    await modSet('attendance', `signatures/${key}`, img);
    ensureAttState().signatures[key] = img;
    render();
    toast(`${key.toUpperCase()} signature saved`);
  };

  window.attClearSignature = async (key) => {
    await modRemove('attendance', `signatures/${key}`);
    delete ensureAttState().signatures[key];
    render();
  };

  window.attResetConfig = async () => {
    const cfg = attDefaultCfg();
    await modSet('attendance', 'config', cfg);
    ensureAttState().config = cfg;
    render();
    toast('Time config reset to defaults (08:30 / 09:10 / 19:00)');
  };

  window.attClearModuleData = async () => {
    if (!confirm('Clear ALL attendance logs, custom holidays, and signatures for this depot? Staff profiles will stay intact.')) return;
    if (!confirm('Are you sure? This action cannot be undone.')) return;
    const m = ensureAttState();
    await Promise.all([
      modRemove('attendance', 'attendance'),
      modRemove('attendance', 'holidays'),
      modRemove('attendance', 'signatures'),
    ]);
    m.monthAtt = {};
    m.holidays = {};
    m.signatures = {};
    render();
    toast('Attendance, holidays & signatures cleared');
  };

  function attPrintFooterHtml(m) {
    const dicSig = isSafeImageSrc(m.signatures?.dic) ? `<img src="${m.signatures.dic}" style="height:45px;max-width:120px;object-fit:contain;margin-bottom:2px;" />` : '<div style="margin-bottom:45px">&nbsp;</div>';
    const rsmSig = isSafeImageSrc(m.signatures?.rsm) ? `<img src="${m.signatures.rsm}" style="height:45px;max-width:120px;object-fit:contain;margin-bottom:2px;" />` : '<div style="margin-bottom:45px">&nbsp;</div>';
    return `<div style="width:100%;margin-top:34px;padding-top:8px;">
      <table style="width:100%;border:none;border-collapse:collapse;">
        <tr>
          <td style="width:25%;text-align:center;vertical-align:bottom;border:none!important;padding:0 8px;">${dicSig}<div style="border-top:1px solid #000;width:82%;margin:0 auto;font-size:8px;padding-top:2px;color:#000!important;">Prepared by Depot In-Charge</div></td>
          <td style="width:25%;text-align:center;vertical-align:bottom;border:none!important;padding:0 8px;">${rsmSig}<div style="border-top:1px solid #000;width:82%;margin:0 auto;font-size:8px;padding-top:2px;color:#000!important;">Rechecked by RSM/Sr.RSM</div></td>
          <td style="width:25%;text-align:center;vertical-align:bottom;border:none!important;padding:0 8px;"><div style="margin-bottom:45px">&nbsp;</div><div style="border-top:1px solid #000;width:82%;margin:0 auto;font-size:8px;padding-top:2px;color:#000!important;">Recommended by</div></td>
          <td style="width:25%;text-align:center;vertical-align:bottom;border:none!important;padding:0 8px;"><div style="margin-bottom:45px">&nbsp;</div><div style="border-top:1px solid #000;width:82%;margin:0 auto;font-size:8px;padding-top:2px;color:#000!important;">Approved by</div></td>
        </tr>
      </table>
    </div>`;
  }

  function attPrintHeaderHtml(heading, depot, ym, deptFilter, extra) {
    const comp = typeof getActiveCompany === 'function' ? getActiveCompany() : { name: 'Monico Pharma Ltd', logo: '' };
    const logo = isSafeImageSrc(comp.logo)
      ? `<div style="text-align:center;margin-bottom:4px;"><img src="${comp.logo}" style="height:46px;object-fit:contain;" alt="${esc(comp.name)}" /></div>`
      : `<div style="text-align:center;font-size:12px;font-weight:800;margin-bottom:2px;color:#000;">${esc(comp.name)}</div>`;
    const deptLine = deptFilter && deptFilter !== 'All' ? ` | Dept: ${deptFilter}` : '';
    return `${logo}
      <h2 style="text-align:center;font-size:12px;margin:0 0 2px 0;color:#000;">${esc(heading)}</h2>
      <h3 style="text-align:center;font-size:9px;color:#000;margin:0 0 1px 0;">${esc(depot.name)} Depot</h3>
      <h3 style="text-align:center;font-size:9px;color:#000;margin:0 0 4px 0;">${esc(monthLabel(ym).toUpperCase())}${esc(deptLine)}${extra ? ` | ${esc(extra)}` : ''}</h3>`;
  }

  window.printAttReport3Row = () => {
    const m = ensureAttState();
    const ym = m.selectedMonth || todayIso().slice(0, 7);
    const repDept = m.repDept || 'All';
    const days = attDaysInMonth(ym);
    const depot = getActiveDepot();
    const staffAll = attReportStaffList(ym, repDept);
    const thS = 'border:1px solid #000;padding:1px 1px;font-size:6px;background:#bbb;color:#000;text-align:center;white-space:nowrap;';
    const tdS = 'border:1px solid #000;padding:1px 1px;font-size:6px;color:#000;text-align:center;white-space:nowrap;';
    let phCells = `<th style="${thS}">Sl</th><th style="${thS}">Img</th><th style="${thS}text-align:left;">Name</th><th style="${thS}text-align:left;">Desig</th><th style="${thS}">Join</th><th style="${thS}">Status</th><th style="${thS}">Att</th>`;
    for (let i = 1; i <= days; i++) {
      phCells += `<th style="border:1px solid #000;padding:1px 0px;font-size:6px;background:#bbb;color:#000;text-align:center;white-space:nowrap;">${i}</th>`;
    }
    phCells += `<th style="${thS}">P</th><th style="${thS}">A</th><th style="${thS}">T</th><th style="${thS}">L</th><th style="${thS}background:#ddd;">LET</th><th style="${thS}">H</th>`;

    const pbRows = staffAll.map((u, ui) => {
      const s = attComputeUserMonthStats(u.uid, u, ym);
      const isActive = u.active !== false;
      const img = m.userImages[u.uid] || '';
      const printImgHTML = isSafeImageSrc(img) ? `<img src="${img}" style="width:26px;height:26px;object-fit:cover;border-radius:3px;" />` : '';
      let inCells =
        `<td rowspan="3" style="${tdS}font-weight:700;vertical-align:middle;">${ui + 1}</td>` +
        `<td rowspan="3" style="border:1px solid #000;padding:1px;text-align:center;vertical-align:middle;">${printImgHTML}</td>` +
        `<td rowspan="3" style="${tdS}font-weight:600;text-align:left;vertical-align:middle;">${esc(u.name)}</td>` +
        `<td rowspan="3" style="${tdS}text-align:left;vertical-align:middle;">${esc(u.designation || '')}</td>` +
        `<td rowspan="3" style="border:1px solid #000;padding:1px;font-size:5px;color:#000;text-align:center;white-space:nowrap;vertical-align:middle;">${esc(attFormatPrintDate(u.joinDate))}</td>` +
        `<td rowspan="3" style="${tdS}vertical-align:middle;">${isActive ? 'Active' : 'Inactive'}</td>` +
        `<td style="${tdS}font-weight:700;">IN</td>`;
      let outCells = `<td style="${tdS}font-weight:700;">OUT</td>`;
      let attCells = `<td style="${tdS}font-weight:700;">ATT</td>`;
      s.cells.forEach(c => {
        const bg = c.isFri ? '#eee' : '#fff';
        const inT = c.inTime ? attFormatTime12(c.inTime) : '';
        const outT = c.outTime ? attFormatTime12(c.outTime) : (c.status === 'L' ? '-' : '');
        const noOutMark = c.noOutPending ? '‡' : '';
        inCells += `<td style="border:1px solid #000;padding:0px 1px;font-size:5px;color:#000;text-align:center;white-space:nowrap;background:${bg};">${esc(inT)}</td>`;
        outCells += `<td style="border:1px solid #000;padding:0px 1px;font-size:5px;color:#000;text-align:center;white-space:nowrap;background:${bg};">${esc(outT)}</td>`;
        attCells += `<td style="border:1px solid #000;padding:0px 1px;font-size:6px;color:#000;font-weight:700;text-align:center;white-space:nowrap;background:${bg};">${esc((c.status || '') + (c.isLate ? '*' : '') + noOutMark)}</td>`;
      });
      inCells += `<td colspan="6" style="border:1px solid #000;padding:1px;font-size:6px;color:#000;"></td>`;
      outCells += `<td colspan="6" style="border:1px solid #000;padding:1px;font-size:6px;color:#000;"></td>`;
      attCells +=
        `<td style="${tdS}font-weight:700;">${s.P}</td>` +
        `<td style="${tdS}font-weight:700;">${s.A}</td>` +
        `<td style="${tdS}font-weight:700;">${s.T}</td>` +
        `<td style="${tdS}font-weight:700;">${s.L}</td>` +
        `<td style="border:1px solid #000;padding:1px;font-size:6px;color:#000;font-weight:800;background:#eee;text-align:center;white-space:nowrap;">${s.LET}</td>` +
        `<td style="${tdS}font-weight:700;">${s.H}</td>`;
      return `<tr>${inCells}</tr><tr>${outCells}</tr><tr>${attCells}</tr>`;
    }).join('');

    const html = `<div style="font-family:Arial,Helvetica,sans-serif;color:#000;padding:4mm;background:#fff;">
      ${attPrintHeaderHtml('ATTENDANCE REPORT', depot, ym, repDept, '')}
      <table style="width:100%;border-collapse:collapse;table-layout:auto;"><thead><tr>${phCells}</tr></thead><tbody>${pbRows}</tbody></table>
      <div style="margin-top:4px;font-size:7px;display:flex;gap:8px;flex-wrap:wrap;color:#000;">
        <span><b>P</b>=Present (IN+OUT Approved)</span><span><b>A</b>=Absent</span><span><b>T</b>=Tour</span><span><b>L</b>=Leave</span><span><b>*</b>=LET</span><span><b>‡</b>=OUT Pending</span><span><b>H</b>=Holiday</span>
      </div>
      <div style="margin-top:2px;font-size:7px;color:#000;">Inactive user-এর পূর্বে submit করা attendance retained থাকবে; deactivation-এর পর missing days blank থাকবে। IN+OUT Both Approved = Present | LET = Entry after ${esc(attFormatTime12(m.config.lateTime))} | 3 LET = 1 Day Deduction | Leave = No OUT required | Checkout unlocks at ${esc(attFormatTime12(m.config.checkoutUnlockTime || m.config.endTime))}</div>
      ${attPrintFooterHtml(m)}
    </div>`;
    openPrintDoc(`Attendance Report - ${monthLabel(ym)} ${repDept}`, html, true, '', true, '4mm');
  };

  window.printAttSalarySheet = () => {
    const m = ensureAttState();
    const ym = m.selectedMonth || todayIso().slice(0, 7);
    const salDept = m.salDept || 'All';
    const days = attDaysInMonth(ym);
    const depot = getActiveDepot();
    const staffAll = attReportStaffList(ym, salDept);
    const thS = 'border:1px solid #000;padding:2px 1px;font-size:7px;background:#bbb;color:#000;text-align:center;white-space:nowrap;';
    const tdS = 'border:1px solid #000;padding:2px 1px;font-size:7px;color:#000;text-align:center;white-space:nowrap;';
    let totB = 0, totA = 0, totL = 0, totN = 0;
    const printRows = staffAll.map((u, i) => {
      const s = attComputeUserMonthStats(u.uid, u, ym);
      totB += s.basic; totA += s.absentDeduct; totL += s.letDeductAmount; totN += s.netSalary;
      return `<tr>
        <td style="${tdS}font-weight:700;">${i + 1}</td>
        <td style="${tdS}font-weight:600;text-align:left;">${esc(u.name)}</td>
        <td style="${tdS}text-align:left;">${esc(u.designation || '')}</td>
        <td style="${tdS}text-align:left;">${esc(u.depot || depot.name)}</td>
        <td style="border:1px solid #000;padding:1px;font-size:6px;color:#000;text-align:center;white-space:nowrap;">${esc(attFormatPrintDate(u.joinDate))}</td>
        <td style="${tdS}text-align:right;">${money(s.basic)}</td>
        <td style="${tdS}text-align:right;">${money(s.dailyRate)}</td>
        <td style="${tdS}">${s.P}</td><td style="${tdS}">${s.A}</td><td style="${tdS}">${s.T}</td><td style="${tdS}">${s.L}</td>
        <td style="border:1px solid #000;padding:2px 1px;font-size:7px;color:#000;font-weight:800;background:#eee;text-align:center;white-space:nowrap;">${s.LET}</td>
        <td style="${tdS}">${s.H}</td><td style="${tdS}">${days}</td>
        <td style="${tdS}text-align:right;">${money(s.absentDeduct)}</td>
        <td style="border:1px solid #000;padding:2px 1px;font-size:7px;color:#000;text-align:right;background:#eee;white-space:nowrap;">${money(s.letDeductAmount)} (${s.letDeductDays}d)</td>
        <td style="border:1px solid #000;padding:2px 1px;font-size:8px;color:#000;font-weight:800;text-align:right;white-space:nowrap;">${money(s.netSalary)}</td>
        <td style="${tdS}min-width:30px;">&nbsp;</td>
        <td style="${tdS}min-width:40px;">&nbsp;</td>
      </tr>`;
    }).join('');
    const html = `<div style="font-family:Arial,Helvetica,sans-serif;color:#000;padding:4mm;background:#fff;">
      ${attPrintHeaderHtml('SALARY SHEET', depot, ym, salDept, `Days: ${days}`)}
      <table style="width:100%;border-collapse:collapse;table-layout:auto;">
        <thead><tr>
          <th style="${thS}">Sl</th><th style="${thS}text-align:left;">Name</th><th style="${thS}text-align:left;">Desig</th><th style="${thS}text-align:left;">Depot</th><th style="${thS}">Join</th>
          <th style="${thS}">Basic</th><th style="${thS}">Rate</th><th style="${thS}">P</th><th style="${thS}">A</th><th style="${thS}">T</th><th style="${thS}">L</th>
          <th style="${thS}background:#eee;">LET</th><th style="${thS}">H</th><th style="${thS}">Days</th><th style="${thS}">Abs Ded</th>
          <th style="${thS}background:#eee;">LET Ded</th><th style="${thS}">Net Pay</th><th style="${thS}">Recv</th><th style="${thS}">Sign</th>
        </tr></thead>
        <tbody>${printRows}</tbody>
        <tfoot><tr style="font-weight:bold;">
          <td colspan="5" style="border:1px solid #000;padding:2px;text-align:right;font-size:7px;background:#ddd;color:#000;">TOTAL</td>
          <td style="border:1px solid #000;padding:2px;text-align:right;font-size:7px;background:#ddd;color:#000;">${money(totB)}</td>
          <td colspan="8" style="border:1px solid #000;padding:2px;font-size:7px;background:#ddd;color:#000;"></td>
          <td style="border:1px solid #000;padding:2px;text-align:right;font-size:7px;background:#ddd;color:#000;">${money(totA)}</td>
          <td style="border:1px solid #000;padding:2px;text-align:right;font-size:7px;background:#eee;color:#000;">${money(totL)}</td>
          <td style="border:1px solid #000;padding:2px;text-align:right;font-size:9px;font-weight:800;background:#ddd;color:#000;">${money(totN)}</td>
          <td colspan="2" style="border:1px solid #000;padding:2px;font-size:7px;background:#ddd;color:#000;"></td>
        </tr></tfoot>
      </table>
      <div style="margin-top:4px;font-size:7px;color:#000;">Present = IN+OUT Both Approved | Daily Rate = Basic / ${days} | Absent Ded. = Rate × Absent | LET Ded. = Rate × Floor(LET/3) | Net = Basic - Absent Ded. - LET Ded. | Leave = No OUT Required</div>
      <div style="margin-top:2px;font-size:7px;color:#000;">Office End: ${esc(attFormatTime12(m.config.endTime))} | LET = Entry after ${esc(attFormatTime12(m.config.lateTime))} | 3 LET = 1 Day Deduction | Checkout unlocks at ${esc(attFormatTime12(m.config.checkoutUnlockTime || m.config.endTime))}</div>
      ${attPrintFooterHtml(m)}
    </div>`;
    openPrintDoc(`Salary Sheet - ${monthLabel(ym)} ${salDept}`, html, true, '', true, '4mm');
  };
})();
