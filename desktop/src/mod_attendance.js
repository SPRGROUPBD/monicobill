// ---- AccuDesk Upgraded Module 1: Attendance & Payroll ----
(function () {
  function attDefaultCfg() {
    return { startTime: '08:30', lateTime: '09:10', endTime: '19:00', checkoutUnlockTime: '19:00' };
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
    const list = Object.entries(m.users || {}).map(([uid, u]) => ({ uid, ...u }));
    const filtered = includeInactive ? list : list.filter(u => u && u.active !== false);
    return filtered.sort((a, b) => String(a.id || a.name || '').localeCompare(String(b.id || b.name || ''), undefined, { numeric: true }));
  }

  function attResolveDayCell(uid, u, dateStr) {
    const m = ensureAttState();
    const today = todayIso();
    const dayObj = (m.monthAtt && m.monthAtt[dateStr]) || {};
    const rec = dayObj[uid] || null;
    const holidayName = m.holidays && m.holidays[dateStr] ? (typeof m.holidays[dateStr] === 'string' ? m.holidays[dateStr] : (m.holidays[dateStr].name || 'Holiday')) : '';
    const isFri = attIsFriday(dateStr);

    if (rec && rec.status) {
      const lateTime = m.config?.lateTime || '09:10';
      const isLate = Boolean(rec.inTime && rec.inTime > lateTime && rec.status !== 'L' && rec.status !== 'H' && rec.status !== 'A');
      const isFull = rec.approved !== false && rec.status !== 'L' && rec.status !== 'H' && rec.status !== 'A' && Boolean(rec.inTime) && Boolean(rec.outTime);
      return { ...rec, isLate, isFull, holidayName, isAuto: false };
    }
    if (dateStr > today) return { status: '', isAuto: true, holidayName };
    if (holidayName || isFri) {
      return { status: 'H', approved: true, isAuto: true, holidayName: holidayName || 'Friday' };
    }
    const isActive = u?.active !== false;
    const join = u?.joinDate || '';
    const deact = u?.deactivatedAt || '';
    if (join && dateStr < join) return { status: '', isAuto: true };
    if (!isActive && deact && dateStr > deact) return { status: '', isAuto: true };
    if (isActive && dateStr <= today) {
      return { status: 'A', approved: true, isAuto: true };
    }
    return { status: '', isAuto: true };
  }

  function attComputeUserMonthStats(uid, u, ym) {
    const days = attDaysInMonth(ym);
    let P = 0, A = 0, T = 0, L = 0, H = 0, LET = 0, incomplete = 0;
    const cells = [];
    for (let d = 1; d <= days; d++) {
      const dateStr = `${ym}-${String(d).padStart(2, '0')}`;
      const c = attResolveDayCell(uid, u, dateStr);
      cells.push({ day: d, dateStr, ...c });
      const st = c.status;
      if (st === 'P') { P++; if (c.isLate) LET++; if (c.approved !== false && (!c.inTime || !c.outTime)) incomplete++; }
      else if (st === 'T') { T++; if (c.isLate) LET++; }
      else if (st === 'A') { A++; }
      else if (st === 'L') { L++; }
      else if (st === 'H') { H++; }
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
        return `<tr>
          <td class="mono">${esc(u.id || u.uid)}</td>
          <td><strong>${esc(u.name)}</strong><div style="font-size:11px;color:#64748B;">${esc(u.designation || u.role || 'DA')}</div></td>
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

      body = `
        <div class="two-col">
          <div class="card">
            <h3>Single Day Entry &amp; Self Check-IN / OUT</h3>
            <div class="grid">
              <div><label>Date *</label><input id="attSDate" type="date" value="${esc(sDate)}" onchange="state.attMod.singleDate=this.value;" /></div>
              <div><label>Employee *</label><select id="attSUid">${staffOpts || '<option value="">No active staff</option>'}</select></div>
              <div><label>Status</label><select id="attSStatus">
                <option value="P">P — Present</option>
                <option value="T">T — Tour</option>
                <option value="L">L — Leave</option>
                <option value="A">A — Absent</option>
                <option value="H">H — Holiday</option>
              </select></div>
              <div><label>IN Time</label><input id="attSIn" type="time" value="${esc(m.config.startTime || '08:30')}" /></div>
              <div><label>OUT Time</label><input id="attSOut" type="time" value="${esc(m.config.endTime || '19:00')}" /></div>
              <div><label>Location / Remarks</label><input id="attSRem" placeholder="Location or note" /></div>
              <div style="grid-column:span 2;"><label>Tour / Check-In Photo (optional)</label><input id="attSPhoto" type="file" accept="image/*" /></div>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:6px;">
              <button class="btn btn-teal" onclick="attSaveSingle(true)">Save Approved</button>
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
                  return `<tr data-bulk-uid="${esc(u.uid)}">
                    <td><strong>${esc(u.name)}</strong><div style="font-size:11px;color:#64748B;">${esc(u.id || '')}</div></td>
                    <td><select class="att-b-st" style="width:88px;">${['P','T','L','A','H'].map(x => `<option value="${x}" ${stVal === x ? 'selected' : ''}>${x}</option>`).join('')}</select></td>
                    <td><input class="att-b-in" type="time" value="${esc(rec.inTime || m.config.startTime || '08:30')}" style="width:105px;" /></td>
                    <td><input class="att-b-out" type="time" value="${esc(rec.outTime || m.config.endTime || '19:00')}" style="width:105px;" /></td>
                    <td><button class="btn btn-outline btn-sm" onclick="state.attMod.modalUid='${esc(u.uid)}';state.attMod.modalMonth='${esc(bDate.slice(0,7))}';render();">1-31</button></td>
                  </tr>`;
                }).join('') || '<tr><td colspan="5" class="c">No active staff</td></tr>'}
              </tbody>
            </table></div>
          </div>
        </div>
        ${modalUser ? attRenderMonthlyModal(m.modalUid, modalUser, modalYm) : ''}`;
    } else if (m.subTab === 'approvals') {
      const pending = [];
      Object.entries(m.monthAtt || {}).forEach(([dateStr, dayMap]) => {
        if (!dayMap || typeof dayMap !== 'object') return;
        Object.entries(dayMap).forEach(([uid, rec]) => {
          if (rec && rec.approved === false) pending.push({ dateStr, uid, rec, user: m.users[uid] || { name: uid } });
        });
      });
      pending.sort((a, b) => String(b.dateStr).localeCompare(String(a.dateStr)));
      body = `<div class="card">
        <div class="toolbar"><h3>Pending Check-IN / Tour / Leave Approvals (${pending.length})</h3></div>
        <div class="table-wrap"><table>
          <thead><tr><th>Date</th><th>Employee</th><th>Type</th><th>IN / OUT</th><th>Location / By</th><th>Photo</th><th>Actions</th></tr></thead>
          <tbody>
            ${pending.map(p => `<tr>
              <td class="mono">${esc(fmtDateDMY(p.dateStr))}</td>
              <td><strong>${esc(p.user.name)}</strong></td>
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
      const rs = m.recStart || '', re = m.recEnd || '', stF = m.recStatus || '', uidF = m.recUid || '';
      const rows = [];
      Object.entries(m.monthAtt || {}).forEach(([dateStr, dayMap]) => {
        if (rs && dateStr < rs) return;
        if (re && dateStr > re) return;
        if (!dayMap || typeof dayMap !== 'object') return;
        Object.entries(dayMap).forEach(([uid, rec]) => {
          if (!rec) return;
          if (uidF && uid !== uidF) return;
          if (stF && rec.status !== stF) return;
          const u = m.users[uid] || { name: uid };
          const isLate = Boolean(rec.inTime && rec.inTime > (m.config.lateTime || '09:10') && rec.status === 'P');
          rows.push({ dateStr, uid, rec, u, isLate });
        });
      });
      rows.sort((a, b) => String(b.dateStr).localeCompare(String(a.dateStr)));
      body = `<div class="card">
        <div class="toolbar">
          <h3>Saved Attendance Records (${rows.length})</h3>
          <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center;">
            <input type="date" value="${esc(rs)}" onchange="state.attMod.recStart=this.value;render();" style="width:140px;" />
            <input type="date" value="${esc(re)}" onchange="state.attMod.recEnd=this.value;render();" style="width:140px;" />
            <select onchange="state.attMod.recUid=this.value;render();" style="width:160px;">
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
          <thead><tr><th>Date</th><th>Staff</th><th>Status</th><th>IN</th><th>OUT</th><th>Location</th><th>Actions</th></tr></thead>
          <tbody>
            ${rows.map(r => `<tr>
              <td class="mono">${esc(fmtDateDMY(r.dateStr))}</td>
              <td><strong>${esc(r.u.name)}</strong></td>
              <td>${attStatusPill(r.rec.status, r.rec.approved, r.isLate)}</td>
              <td class="mono">${esc(r.rec.inTime || '-')}</td>
              <td class="mono">${esc(r.rec.outTime || '-')}</td>
              <td>${esc(r.rec.inLocation || '')}</td>
              <td><button class="btn btn-danger btn-sm" onclick="attDeleteRec('${esc(r.dateStr)}','${esc(r.uid)}')">Del</button></td>
            </tr>`).join('') || '<tr><td colspan="7" class="c" style="color:#64748B;">No saved records in filter</td></tr>'}
          </tbody>
        </table></div>
      </div>`;
    } else if (m.subTab === 'reports') {
      const days = attDaysInMonth(ym);
      const dayHeaders = Array.from({ length: days }, (_, i) => {
        const ds = `${ym}-${String(i + 1).padStart(2, '0')}`;
        const fri = attIsFriday(ds) || (m.holidays && m.holidays[ds]);
        return `<th class="c" style="min-width:30px;font-size:10px;${fri ? 'background:#FEE2E2;color:#B91C1C;' : ''}">${i + 1}</th>`;
      }).join('');
      const reportRows = staffAll.map((u, idx) => {
        const stats = attComputeUserMonthStats(u.uid, u, ym);
        const inCells = stats.cells.map(c => `<td class="c mono" style="font-size:9.5px;${c.isLate ? 'background:#FEF3C7;color:#92400E;font-weight:700;' : ''}">${esc(c.inTime ? c.inTime.slice(0, 5) : '-')}</td>`).join('');
        const outCells = stats.cells.map(c => `<td class="c mono" style="font-size:9.5px;">${esc(c.outTime ? c.outTime.slice(0, 5) : '-')}</td>`).join('');
        const attCells = stats.cells.map(c => {
          const st = c.status || '';
          const bg = st === 'P' ? (c.isLate ? '#FEF3C7' : '#DCFCE7') : st === 'T' ? '#E0F2FE' : st === 'L' ? '#E0E7FF' : st === 'H' ? '#F3F4F6' : st === 'A' ? '#FEE2E2' : '';
          return `<td class="c" style="font-size:10px;font-weight:700;background:${bg};">${esc(st)}</td>`;
        }).join('');
        return `
          <tr>
            <td rowspan="3" class="c">${idx + 1}</td>
            <td rowspan="3"><strong>${esc(u.name)}</strong><div style="font-size:10.5px;color:#64748B;">${esc(u.id || '')} ${esc(u.designation || '')}</div><button class="btn btn-outline btn-sm" style="margin-top:4px;" onclick="state.attMod.subTab='entry';state.attMod.modalUid='${esc(u.uid)}';state.attMod.modalMonth='${esc(ym)}';render();">Edit 1-31</button></td>
            <td style="font-size:10px;font-weight:700;">IN</td>${inCells}
            <td rowspan="3" class="c mono" style="color:#059669;font-weight:700;">${stats.P}</td>
            <td rowspan="3" class="c mono" style="color:#DC2626;font-weight:700;">${stats.A}</td>
            <td rowspan="3" class="c mono" style="color:#0284C7;font-weight:700;">${stats.T}</td>
            <td rowspan="3" class="c mono" style="color:#4F46E5;font-weight:700;">${stats.L}</td>
            <td rowspan="3" class="c mono" style="color:#475569;font-weight:700;">${stats.H}</td>
            <td rowspan="3" class="c mono" style="color:#B45309;font-weight:700;">${stats.LET}</td>
          </tr>
          <tr><td style="font-size:10px;font-weight:700;">OUT</td>${outCells}</tr>
          <tr style="border-bottom:2px solid #94A3B8;"><td style="font-size:10px;font-weight:700;">ATT</td>${attCells}</tr>`;
      }).join('');
      body = `<div class="card">
        <div class="toolbar">
          <h3>Monthly 3-Row IN / OUT / ATT Report — ${esc(monthLabel(ym))}</h3>
          <button class="btn btn-primary btn-sm" onclick="printAttReport3Row()">🖨 Print A4 Landscape</button>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>SL</th><th>Employee</th><th>Row</th>${dayHeaders}<th>P</th><th>A</th><th>T</th><th>L</th><th>H</th><th>LET</th></tr></thead>
          <tbody>${reportRows || `<tr><td colspan="${days + 9}" class="c">No staff configured</td></tr>`}</tbody>
        </table></div>
      </div>`;
    } else if (m.subTab === 'salary') {
      let totBasic = 0, totAbs = 0, totLet = 0, totNet = 0;
      const sRows = staffAll.map((u, idx) => {
        const s = attComputeUserMonthStats(u.uid, u, ym);
        totBasic += s.basic; totAbs += s.absentDeduct; totLet += s.letDeductAmount; totNet += s.netSalary;
        return `<tr>
          <td>${idx + 1}</td>
          <td class="mono">${esc(u.id || '-')}</td>
          <td><strong>${esc(u.name)}</strong><div style="font-size:11px;color:#64748B;">${esc(u.designation || '')}</div></td>
          <td class="r mono">৳${money(s.basic)}</td>
          <td class="c mono">${s.P}</td>
          <td class="c mono" style="color:#DC2626;">${s.A}</td>
          <td class="c mono">${s.L}</td>
          <td class="c mono" style="color:#D97706;">${s.LET} (${s.letDeductDays}d)</td>
          <td class="r mono">৳${money(s.dailyRate)}</td>
          <td class="r mono" style="color:#DC2626;">৳${money(s.absentDeduct)}</td>
          <td class="r mono" style="color:#D97706;">৳${money(s.letDeductAmount)}</td>
          <td class="r mono"><strong style="color:#047857;">৳${money(s.netSalary)}</strong></td>
        </tr>`;
      }).join('');
      body = `<div class="card">
        <div class="toolbar">
          <h3>Monthly Salary Sheet — ${esc(monthLabel(ym))}</h3>
          <button class="btn btn-primary btn-sm" onclick="printAttSalarySheet()">🖨 Print Salary Sheet</button>
        </div>
        <div class="table-wrap"><table>
          <thead><tr><th>SL</th><th>ID</th><th>Employee</th><th class="r">Basic</th><th class="c">P</th><th class="c">A</th><th class="c">L</th><th class="c">LET (LET/3)</th><th class="r">Daily</th><th class="r">Abs Deduct</th><th class="r">LET Deduct</th><th class="r">Net Salary</th></tr></thead>
          <tbody>${sRows || '<tr><td colspan="12" class="c">No staff</td></tr>'}</tbody>
          <tfoot><tr style="background:#F8FAFC;font-weight:700;"><th colspan="3" class="r">Total</th><th class="r mono">৳${money(totBasic)}</th><th colspan="5"></th><th class="r mono">৳${money(totAbs)}</th><th class="r mono">৳${money(totLet)}</th><th class="r mono">৳${money(totNet)}</th></tr></tfoot>
        </table></div>
      </div>`;
    } else if (m.subTab === 'users') {
      const eu = m.editingUid ? m.users[m.editingUid] : null;
      body = `<div class="two-col">
        <div class="card">
          <div class="toolbar"><h3>${eu ? 'Edit Attendance Staff' : 'Add Attendance Staff'}</h3>${eu ? `<button class="btn btn-outline btn-sm" onclick="state.attMod.editingUid=null;render();">Cancel</button>` : ''}</div>
          <div class="grid">
            <div><label>Employee ID *</label><input id="auId" value="${esc(eu?.id || '')}" placeholder="KS-01" /></div>
            <div><label>Full Name *</label><input id="auName" value="${esc(eu?.name || '')}" placeholder="Full Name" /></div>
            <div><label>Designation</label><input id="auDesig" value="${esc(eu?.designation || 'Delivery Assistant')}" /></div>
            <div><label>Depot</label><input id="auDepot" value="${esc(eu?.depot || depot.name)}" /></div>
            <div><label>Join Date</label><input id="auJoin" type="date" value="${esc(eu?.joinDate || ym + '-01')}" /></div>
            <div><label>Basic Salary (৳)</label><input id="auSal" type="number" value="${esc(eu?.salary || 0)}" /></div>
            <div><label>Mobile</label><input id="auMob" value="${esc(eu?.mobile || '')}" /></div>
            <div><label>Role</label><select id="auRole">${['DA','ADIC','DIC'].map(r => `<option ${(eu?.role || 'DA') === r ? 'selected' : ''}>${r}</option>`).join('')}</select></div>
            <div><label>Active</label><select id="auActive"><option value="true" ${eu?.active !== false ? 'selected' : ''}>Active</option><option value="false" ${eu?.active === false ? 'selected' : ''}>Inactive</option></select></div>
            <div><label>Photo</label><input id="auPhoto" type="file" accept="image/*" /></div>
          </div>
          <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px;">
            <button class="btn btn-teal" onclick="attSaveStaff()">${eu ? 'Update Staff' : 'Save Staff'}</button>
            <button class="btn btn-outline btn-sm" onclick="attImportDepotUsers()">Import From Depot Users</button>
          </div>
        </div>
        <div class="card">
          <h3>Staff Directory (${staffAll.length})</h3>
          <div class="table-wrap"><table>
            <thead><tr><th>Photo</th><th>ID / Name</th><th>Role / Join</th><th class="r">Salary</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
              ${staffAll.map(u => {
                const img = m.userImages[u.uid] || '';
                return `<tr>
                  <td>${isSafeImageSrc(img) ? `<img src="${img}" class="table-thumb" alt="Staff" />` : '<span class="pill pill-indigo">NO IMG</span>'}</td>
                  <td><strong>${esc(u.name)}</strong><div class="mono" style="font-size:11px;color:#64748B;">${esc(u.id || '-')} • ${esc(u.designation || '')}</div></td>
                  <td style="font-size:11.5px;">${esc(u.role || 'DA')}<div class="mono">${esc(u.joinDate || '-')}</div></td>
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
          <button class="btn btn-teal" onclick="attSaveConfig()">Save Time Config</button>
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
        </div>
      </div>`;
    }

    return navBar + body;
  }

  function attRenderMonthlyModal(uid, u, ym) {
    const days = attDaysInMonth(ym);
    const m = ensureAttState();
    const rows = Array.from({ length: days }, (_, i) => {
      const ds = `${ym}-${String(i + 1).padStart(2, '0')}`;
      const c = attResolveDayCell(uid, u, ds);
      return `<tr data-m-date="${esc(ds)}">
        <td class="mono">${i + 1} (${esc(fmtDateDMY(ds))})</td>
        <td><select class="att-m-st">${['P','T','L','A','H',''].map(s => `<option value="${s}" ${(c.status || '') === s ? 'selected' : ''}>${s || '-'}</option>`).join('')}</select></td>
        <td><input class="att-m-in" type="time" value="${esc(c.inTime || '')}" /></td>
        <td><input class="att-m-out" type="time" value="${esc(c.outTime || '')}" /></td>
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
        <button class="btn btn-outline btn-sm" onclick="attModalApplyAll()">Apply All Days (excl. Fri)</button>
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

  window.attApplyBulkDefaults = () => {
    const st = document.getElementById('attBulkApplySt')?.value || 'P';
    const iv = document.getElementById('attBulkApplyIn')?.value || '08:30';
    const ov = document.getElementById('attBulkApplyOut')?.value || '19:00';
    document.querySelectorAll('tr[data-bulk-uid]').forEach(tr => {
      tr.querySelector('.att-b-st').value = st;
      tr.querySelector('.att-b-in').value = iv;
      tr.querySelector('.att-b-out').value = ov;
    });
  };

  window.attSaveBulk = async () => {
    const m = ensureAttState();
    const date = document.getElementById('attBDate')?.value || todayIso();
    const dayPatch = {};
    document.querySelectorAll('tr[data-bulk-uid]').forEach(tr => {
      const uid = tr.getAttribute('data-bulk-uid');
      const status = tr.querySelector('.att-b-st').value;
      const inTime = tr.querySelector('.att-b-in').value;
      const outTime = tr.querySelector('.att-b-out').value;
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
    const m = ensureAttState();
    document.querySelectorAll('tr[data-m-date]').forEach(tr => {
      const ds = tr.getAttribute('data-m-date');
      if (attIsFriday(ds) || (m.holidays && m.holidays[ds])) return;
      tr.querySelector('.att-m-st').value = st;
      tr.querySelector('.att-m-in').value = iv;
      tr.querySelector('.att-m-out').value = ov;
    });
  };

  window.attModalSaveAll = async (uid) => {
    const m = ensureAttState();
    const tasks = [];
    document.querySelectorAll('tr[data-m-date]').forEach(tr => {
      const ds = tr.getAttribute('data-m-date');
      const status = tr.querySelector('.att-m-st').value;
      const inTime = tr.querySelector('.att-m-in').value;
      const outTime = tr.querySelector('.att-m-out').value;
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
    const prev = m.users[uid] || {};
    const payload = {
      id, name,
      designation: document.getElementById('auDesig')?.value.trim() || 'DA',
      depot: document.getElementById('auDepot')?.value.trim() || getActiveDepot().name,
      joinDate: document.getElementById('auJoin')?.value || todayIso(),
      salary: Number(document.getElementById('auSal')?.value || 0),
      mobile: document.getElementById('auMob')?.value.trim() || '',
      role: document.getElementById('auRole')?.value || 'DA',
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
      const obj = {
        id: u.userId || k,
        name: u.name || u.userId || k,
        designation: u.role === 'admin' ? 'DIC' : u.role === 'superadmin' ? 'RSM' : 'Delivery Assistant',
        depot: u.depot || getActiveDepot().name,
        joinDate: todayIso().slice(0, 8) + '01',
        salary: 0,
        mobile: u.phone || '',
        role: u.role === 'admin' ? 'DIC' : 'DA',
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

  window.printAttReport3Row = () => {
    const m = ensureAttState();
    const ym = m.selectedMonth || todayIso().slice(0, 7);
    const days = attDaysInMonth(ym);
    const depot = getActiveDepot();
    const staffAll = attStaffList(true);
    const dayThs = Array.from({ length: days }, (_, i) => `<th>${i + 1}</th>`).join('');
    const rows = staffAll.map((u, idx) => {
      const s = attComputeUserMonthStats(u.uid, u, ym);
      const rIn = s.cells.map(c => `<td style="font-size:7px;">${esc(c.inTime ? c.inTime.slice(0, 5) : '-')}</td>`).join('');
      const rOut = s.cells.map(c => `<td style="font-size:7px;">${esc(c.outTime ? c.outTime.slice(0, 5) : '-')}</td>`).join('');
      const rAtt = s.cells.map(c => `<td style="font-weight:700;">${esc(c.status || '')}</td>`).join('');
      return `<tr><td rowspan="3">${idx + 1}</td><td rowspan="3" class="text-left">${esc(u.name)}</td><td>IN</td>${rIn}<td rowspan="3">${s.P}</td><td rowspan="3">${s.A}</td><td rowspan="3">${s.T}</td><td rowspan="3">${s.L}</td><td rowspan="3">${s.H}</td><td rowspan="3">${s.LET}</td></tr>
        <tr><td>OUT</td>${rOut}</tr><tr><td>ATT</td>${rAtt}</tr>`;
    }).join('');
    const dicSig = isSafeImageSrc(m.signatures?.dic) ? `<img src="${m.signatures.dic}" style="max-height:42px;display:block;margin:0 auto 4px;" />` : '';
    const rsmSig = isSafeImageSrc(m.signatures?.rsm) ? `<img src="${m.signatures.rsm}" style="max-height:42px;display:block;margin:0 auto 4px;" />` : '';
    const html = `<div class="depot-print-paper">
      ${typeof buildBillHeaderHtml === 'function' ? buildBillHeaderHtml(`Monthly 3-Row Attendance Report (${monthLabel(ym)})`) : `<div class="report-header"><h3>${esc(getActiveCompany().name)}</h3><p>${esc(depot.name)} Depot — Monthly 3-Row Attendance Report (${esc(monthLabel(ym))})</p></div>`}
      <table class="report-table" style="font-size:8px;">
        <thead><tr><th>SL</th><th>Employee</th><th>Row</th>${dayThs}<th>P</th><th>A</th><th>T</th><th>L</th><th>H</th><th>LET</th></tr></thead>
        <tbody>${rows}</tbody>
      </table>
      <div class="signatures"><div class="sign-box">${dicSig}<div class="sign-line"></div><div class="sign-label">Depot In-Charge (DIC)</div></div><div class="sign-box">${rsmSig}<div class="sign-line"></div><div class="sign-label">Regional Sales Manager (RSM)</div></div></div>
    </div>`;
    openPrintDoc(`Attendance 3-Row ${ym}`, html, true, '', true, '6mm');
  };

  window.printAttSalarySheet = () => {
    const m = ensureAttState();
    const ym = m.selectedMonth || todayIso().slice(0, 7);
    const depot = getActiveDepot();
    const staffAll = attStaffList(true);
    let totB = 0, totA = 0, totL = 0, totN = 0;
    const rows = staffAll.map((u, idx) => {
      const s = attComputeUserMonthStats(u.uid, u, ym);
      totB += s.basic; totA += s.absentDeduct; totL += s.letDeductAmount; totN += s.netSalary;
      return `<tr><td>${idx + 1}</td><td>${esc(u.id || '-')}</td><td class="text-left">${esc(u.name)}</td><td class="text-right">${money(s.basic)}</td><td>${s.P}</td><td>${s.A}</td><td>${s.L}</td><td>${s.LET} (${s.letDeductDays}d)</td><td class="text-right">${money(s.dailyRate)}</td><td class="text-right">${money(s.absentDeduct)}</td><td class="text-right">${money(s.letDeductAmount)}</td><td class="text-right"><strong>${money(s.netSalary)}</strong></td></tr>`;
    }).join('');
    const dicSig = isSafeImageSrc(m.signatures?.dic) ? `<img src="${m.signatures.dic}" style="max-height:42px;display:block;margin:0 auto 4px;" />` : '';
    const rsmSig = isSafeImageSrc(m.signatures?.rsm) ? `<img src="${m.signatures.rsm}" style="max-height:42px;display:block;margin:0 auto 4px;" />` : '';
    const html = `<div class="depot-print-paper">
      ${typeof buildBillHeaderHtml === 'function' ? buildBillHeaderHtml(`Monthly Salary Sheet (${monthLabel(ym)})`) : `<div class="report-header"><h3>${esc(getActiveCompany().name)}</h3><p>${esc(depot.name)} Depot — Monthly Salary Sheet (${esc(monthLabel(ym))})</p></div>`}
      <table class="report-table">
        <thead><tr><th>SL</th><th>ID</th><th>Employee</th><th class="text-right">Basic</th><th>P</th><th>A</th><th>L</th><th>LET (LET/3)</th><th class="text-right">Daily</th><th class="text-right">Abs Deduct</th><th class="text-right">LET Deduct</th><th class="text-right">Net Payable</th></tr></thead>
        <tbody>${rows}</tbody>
        <tfoot><tr><th colspan="3" class="text-right">Total</th><th class="text-right">৳${money(totB)}</th><th colspan="5"></th><th class="text-right">৳${money(totA)}</th><th class="text-right">৳${money(totL)}</th><th class="text-right">৳${money(totN)}</th></tr></tfoot>
      </table>
      <div class="signatures"><div class="sign-box">${dicSig}<div class="sign-line"></div><div class="sign-label">Depot In-Charge (DIC)</div></div><div class="sign-box">${rsmSig}<div class="sign-line"></div><div class="sign-label">Regional Sales Manager (RSM)</div></div></div>
    </div>`;
    openPrintDoc(`Salary Sheet ${ym}`, html, true, '', true, '7mm');
  };
})();
