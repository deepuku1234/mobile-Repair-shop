'use strict';

const STATUSES = ['RECEIVED', 'DIAGNOSING', 'IN_REPAIR', 'READY', 'DELIVERED', 'CANCELLED'];
const $ = id => document.getElementById(id);
const esc = s => { const d = document.createElement('div'); d.textContent = s ?? ''; return d.innerHTML; };
const money = n => Number(n || 0).toFixed(2);
const jsonReq = (method, body) => ({ method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });

let me = null;
let jobs = [];
let parts = [];
let billingId = null;
let currentTab = 'jobs';

async function api(url, options) {
  const res = await fetch(url, options);
  if (res.status === 401) {
    location.href = '/login.html';
    throw new Error('Session expired');
  }
  if (!res.ok) {
    let err = res.statusText;
    try { err = (await res.json()).error || err; } catch (e) { /* not JSON */ }
    throw new Error(err);
  }
  return res.status === 204 ? null : res.json();
}

function say(text, ok) {
  const m = $('msg');
  m.textContent = text;
  m.className = ok ? 'ok' : 'err';
}

async function guarded(fn) {
  try { await fn(); } catch (e) { say(e.message, false); }
}

function applyRoles(root = document) {
  root.querySelectorAll('[data-roles]').forEach(el => {
    el.hidden = !el.dataset.roles.split(',').includes(me.role);
  });
}
const can = (...roles) => roles.includes(me.role);

function fillStatusSelects() {
  $('status').innerHTML = STATUSES.map(s => `<option value="${s}">${s}</option>`).join('');
  $('filterStatus').innerHTML = '<option value="">All statuses</option>' +
    STATUSES.map(s => `<option value="${s}">${s}</option>`).join('');
}

/* ---------- tabs ---------- */
function showTab(name) {
  currentTab = name;
  document.querySelectorAll('nav [data-tab]').forEach(b =>
    b.setAttribute('aria-selected', String(b.dataset.tab === name)));
  ['jobs', 'appointments', 'customers', 'inventory', 'dashboard', 'users'].forEach(t => $('tab-' + t).hidden = t !== name);
  say('', true);
  ({ jobs: loadJobs, appointments: loadAppointments, customers: loadCustomers, inventory: loadParts,
     dashboard: loadDashboard, users: loadUsers })[name]();
}
document.querySelector('nav').addEventListener('click', ev => {
  if (ev.target.dataset.tab) showTab(ev.target.dataset.tab);
});

/* ---------- jobs ---------- */
const JOB_FIELDS = ['customerName', 'phone', 'deviceBrand', 'deviceModel', 'imei', 'issue', 'assignedTo', 'status'];

function resetJobForm() {
  $('jobForm').reset();
  $('id').value = '';
  $('formTitle').textContent = 'New repair job';
  $('cancelBtn').hidden = true;
}

function loadJobs() {
  return guarded(async () => {
    const params = new URLSearchParams({ q: $('q').value, status: $('filterStatus').value });
    jobs = await api(`/api/repairs?${params}`);
    $('rows').innerHTML = jobs.map(j => `
      <tr>
        <td>${j.id}</td><td>${esc(j.customerName)}</td><td>${esc(j.phone)}</td>
        <td>${esc(j.deviceBrand)} ${esc(j.deviceModel)}${j.imei ? `<br><small>${esc(j.imei)}</small>` : ''}</td>
        <td>${esc(j.issue)}</td><td>${esc(j.assignedTo)}</td>
        <td><select data-status="${j.id}" aria-label="Status for job ${j.id}">
          ${STATUSES.map(s => `<option ${s === j.status ? 'selected' : ''}>${s}</option>`).join('')}</select></td>
        <td><div class="row-actions">
          <button class="small" data-edit="${j.id}">Edit</button>
          <button class="small" data-bill="${j.id}">Billing</button>
          ${can('ADMIN') ? `<button class="small danger" data-del="${j.id}">Delete</button>` : ''}
        </div></td>
      </tr>`).join('') || '<tr><td colspan="8">No repair jobs found.</td></tr>';
    const stats = await api('/api/repairs/stats');
    $('stats').innerHTML = Object.entries(stats).map(([k, v]) => `<span class="stat">${k}: ${v}</span>`).join('');
    const staff = await api('/api/staff');
    $('staffList').innerHTML = staff.map(s => `<option value="${esc(s)}">`).join('');
  });
}

$('jobForm').addEventListener('submit', ev => {
  ev.preventDefault();
  guarded(async () => {
    const body = {};
    JOB_FIELDS.forEach(f => body[f] = $(f).value);
    body.estimatedCost = Number($('estimatedCost').value || 0);
    body.laborCharge = Number($('laborCharge').value || 0);
    const id = $('id').value;
    await api(id ? `/api/repairs/${id}` : '/api/repairs', jsonReq(id ? 'PUT' : 'POST', body));
    say(id ? 'Repair job updated.' : 'Repair job created.', true);
    resetJobForm();
    await loadJobs();
    if (billingId) await renderBilling();
  });
});
$('cancelBtn').addEventListener('click', resetJobForm);
$('q').addEventListener('input', loadJobs);
$('filterStatus').addEventListener('change', loadJobs);

$('rows').addEventListener('click', ev => {
  const { edit, del, bill } = ev.target.dataset;
  if (edit) {
    const j = jobs.find(x => String(x.id) === edit);
    JOB_FIELDS.forEach(f => $(f).value = j[f] ?? '');
    $('estimatedCost').value = j.estimatedCost;
    $('laborCharge').value = j.laborCharge;
    $('id').value = j.id;
    $('formTitle').textContent = `Edit repair job #${j.id}`;
    $('cancelBtn').hidden = false;
    $('customerName').focus();
  } else if (bill) {
    billingId = bill;
    guarded(async () => { await loadPartsList(); await renderBilling(); $('billing').hidden = false; $('billing').scrollIntoView(); });
  } else if (del && confirm(`Delete repair job #${del}? Parts used will be returned to stock.`)) {
    guarded(async () => {
      await api(`/api/repairs/${del}`, { method: 'DELETE' });
      if (billingId === del) closeBilling();
      say('Deleted.', true);
      loadJobs();
    });
  }
});
$('rows').addEventListener('change', ev => {
  const id = ev.target.dataset.status;
  if (!id) return;
  guarded(async () => {
    await api(`/api/repairs/${id}/status`, jsonReq('PATCH', { status: ev.target.value }));
    say('Status updated.', true);
    loadJobs();
  });
});

/* ---------- billing ---------- */
function closeBilling() {
  billingId = null;
  $('billing').hidden = true;
}
$('closeBilling').addEventListener('click', closeBilling);

async function loadPartsList() {
  parts = await api('/api/parts');
}

async function renderBilling() {
  const inv = await api(`/api/repairs/${billingId}/invoice`);
  $('billingTitle').textContent = `Billing for job #${inv.jobId} - ${inv.customerName} (${inv.device})`;
  $('billingBody').innerHTML = `
    <table>
      <thead><tr><th>Item</th><th class="num">Qty</th><th class="num">Unit price</th><th class="num">Total</th><th></th></tr></thead>
      <tbody>
        <tr><td>Labor</td><td class="num">1</td><td class="num">${money(inv.laborCharge)}</td><td class="num">${money(inv.laborCharge)}</td><td></td></tr>
        ${inv.parts.map(p => `<tr><td>${esc(p.partName)}</td><td class="num">${p.quantity}</td>
          <td class="num">${money(p.unitPrice)}</td><td class="num">${money(p.lineTotal)}</td>
          <td><button class="small danger" data-rmpart="${p.id}" data-roles="ADMIN,TECHNICIAN">Remove</button></td></tr>`).join('')}
      </tbody>
      <tfoot>
        <tr><th colspan="3" class="num">Total</th><th class="num">${money(inv.total)}</th><td></td></tr>
        <tr><th colspan="3" class="num">Paid</th><th class="num">${money(inv.paid)}</th><td></td></tr>
        <tr><th colspan="3" class="num">Balance due</th><th class="num">${money(inv.balance)}</th><td></td></tr>
      </tfoot>
    </table>
    <form id="addPartForm" class="inline" data-roles="ADMIN,TECHNICIAN">
      <label>Add part <select id="addPartId" required>
        ${parts.map(p => `<option value="${p.id}" ${p.quantity <= 0 ? 'disabled' : ''}>${esc(p.name)} (${p.quantity} in stock, ${money(p.unitPrice)})</option>`).join('')}
      </select></label>
      <label>Qty <input id="addPartQty" type="number" min="1" step="1" value="1" required></label>
      <button type="submit" class="small">Add</button>
    </form>
    <form id="payForm" class="inline" data-roles="ADMIN,FRONTDESK">
      <label>Payment amount <input id="payAmount" type="number" min="0.01" step="0.01" max="${inv.balance}" value="${inv.balance > 0 ? inv.balance : ''}" required></label>
      <label>Method <select id="payMethod"><option>CASH</option><option>CARD</option><option>UPI</option><option>OTHER</option></select></label>
      <button type="submit" class="small">Record payment</button>
    </form>
    ${inv.payments.length ? `<h3>Payments</h3><ul>${inv.payments.map(p =>
      `<li>${new Date(p.paidAt).toLocaleString()} - ${esc(p.method)} - ${money(p.amount)}</li>`).join('')}</ul>` : ''}
    <p><a href="/invoice.html?id=${inv.jobId}" target="_blank" rel="noopener">Open printable invoice</a></p>`;
  applyRoles($('billingBody'));
}

$('billingBody').addEventListener('submit', ev => {
  ev.preventDefault();
  guarded(async () => {
    if (ev.target.id === 'addPartForm') {
      await api(`/api/repairs/${billingId}/parts`, jsonReq('POST',
        { partId: Number($('addPartId').value), quantity: Number($('addPartQty').value) }));
      say('Part added.', true);
      await loadPartsList();
    } else if (ev.target.id === 'payForm') {
      await api(`/api/repairs/${billingId}/payments`, jsonReq('POST',
        { amount: $('payAmount').value, method: $('payMethod').value }));
      say('Payment recorded.', true);
    }
    await renderBilling();
  });
});
$('billingBody').addEventListener('click', ev => {
  const line = ev.target.dataset.rmpart;
  if (!line) return;
  guarded(async () => {
    await api(`/api/repairs/${billingId}/parts/${line}`, { method: 'DELETE' });
    say('Part removed and returned to stock.', true);
    await loadPartsList();
    await renderBilling();
  });
});

/* ---------- appointments ---------- */
const APPT_STATUSES = ['BOOKED', 'ARRIVED', 'CANCELLED', 'NO_SHOW'];

function loadAppointments() {
  return guarded(async () => {
    const date = $('apptDate').value;
    const list = await api('/api/appointments' + (date ? `?date=${encodeURIComponent(date)}` : ''));
    const manage = can('ADMIN', 'FRONTDESK');
    $('apptRows').innerHTML = list.map(a => `
      <tr>
        <td>${a.id}</td><td>${esc(a.appointmentDate)}</td><td>${esc(a.slotTime.slice(0, 5))}</td>
        <td>${esc(a.customerName)}</td><td>${esc(a.phone)}</td>
        <td>${esc(a.deviceBrand)} ${esc(a.deviceModel)}</td><td>${esc(a.issue)}</td>
        <td>${esc(a.status)}${a.repairJobId ? `<br><small>Job #${a.repairJobId}</small>` : ''}</td>
        <td><div class="row-actions">${manage && a.status === 'BOOKED' ? `
          <button class="small" data-convert="${a.id}">Arrived - create job</button>
          <button class="small secondary" data-astatus="NO_SHOW" data-aid="${a.id}">No-show</button>
          <button class="small danger" data-astatus="CANCELLED" data-aid="${a.id}">Cancel</button>` : ''}
        </div></td>
      </tr>`).join('') || '<tr><td colspan="9">No appointments found.</td></tr>';
  });
}
$('apptDate').addEventListener('change', loadAppointments);
$('apptUpcoming').addEventListener('click', () => { $('apptDate').value = ''; loadAppointments(); });
$('apptRows').addEventListener('click', ev => {
  const { convert, astatus, aid } = ev.target.dataset;
  if (convert) {
    guarded(async () => {
      const job = await api(`/api/appointments/${convert}/convert`, { method: 'POST' });
      say(`Repair job #${job.id} created from the appointment.`, true);
      loadAppointments();
    });
  } else if (astatus && confirm(`Mark appointment #${aid} as ${astatus}?`)) {
    guarded(async () => {
      await api(`/api/appointments/${aid}/status`, jsonReq('PATCH', { status: astatus }));
      say('Appointment updated.', true);
      loadAppointments();
    });
  }
});

/* ---------- customers ---------- */
function loadCustomers() {
  return guarded(async () => {
    const list = await api(`/api/customers?q=${encodeURIComponent($('cq').value)}`);
    $('customerRows').innerHTML = list.map(c => `
      <tr><td>${esc(c.name)}</td><td>${esc(c.phone)}</td><td>${esc(c.email)}</td><td>${c.jobCount}</td>
      <td><div class="row-actions">
        <button class="small" data-history="${c.id}" data-name="${esc(c.name)}">History</button>
        <button class="small secondary" data-cedit="${c.id}" data-name="${esc(c.name)}" data-email="${esc(c.email)}">Edit</button>
      </div></td></tr>`).join('') || '<tr><td colspan="5">No customers yet.</td></tr>';
  });
}
$('cq').addEventListener('input', loadCustomers);
$('customerRows').addEventListener('click', ev => {
  const d = ev.target.dataset;
  if (d.history) {
    guarded(async () => {
      const list = await api(`/api/repairs?customerId=${d.history}`);
      $('historyTitle').textContent = `Repair history for ${d.name}`;
      $('historyRows').innerHTML = list.map(j => `
        <tr><td>${j.id}</td><td>${esc(j.deviceBrand)} ${esc(j.deviceModel)}</td><td>${esc(j.issue)}</td>
        <td>${esc(j.status)}</td><td>${new Date(j.createdAt).toLocaleDateString()}</td></tr>`).join('')
        || '<tr><td colspan="5">No jobs.</td></tr>';
      $('history').hidden = false;
    });
  } else if (d.cedit) {
    const name = prompt('Customer name', d.name);
    if (name === null) return;
    const email = prompt('Email (optional)', d.email);
    if (email === null) return;
    guarded(async () => {
      await api(`/api/customers/${d.cedit}`, jsonReq('PUT', { name, email }));
      say('Customer updated.', true);
      loadCustomers();
    });
  }
});

/* ---------- inventory ---------- */
function resetPartForm() {
  $('partForm').reset();
  $('partId').value = '';
  $('partFormTitle').textContent = 'Add part';
  $('partCancel').hidden = true;
}
function loadParts() {
  return guarded(async () => {
    await loadPartsList();
    $('partRows').innerHTML = parts.map(p => `
      <tr class="${p.quantity <= p.minQuantity ? 'low' : ''}">
        <td>${esc(p.name)}</td><td>${esc(p.sku)}</td>
        <td class="num">${p.quantity}${p.quantity <= p.minQuantity ? ' (low)' : ''}</td>
        <td class="num">${p.minQuantity}</td><td class="num">${money(p.unitPrice)}</td>
        <td><div class="row-actions">
          ${can('ADMIN', 'TECHNICIAN') ? `<button class="small" data-pedit="${p.id}">Edit</button>` : ''}
          ${can('ADMIN') ? `<button class="small danger" data-pdel="${p.id}">Delete</button>` : ''}
        </div></td></tr>`).join('') || '<tr><td colspan="6">No parts yet.</td></tr>';
  });
}
$('partForm').addEventListener('submit', ev => {
  ev.preventDefault();
  guarded(async () => {
    const id = $('partId').value;
    const body = {
      name: $('partName').value, sku: $('partSku').value,
      quantity: Number($('partQty').value), minQuantity: Number($('partMin').value),
      unitPrice: Number($('partPrice').value)
    };
    await api(id ? `/api/parts/${id}` : '/api/parts', jsonReq(id ? 'PUT' : 'POST', body));
    say('Part saved.', true);
    resetPartForm();
    loadParts();
  });
});
$('partCancel').addEventListener('click', resetPartForm);
$('partRows').addEventListener('click', ev => {
  const { pedit, pdel } = ev.target.dataset;
  if (pedit) {
    const p = parts.find(x => String(x.id) === pedit);
    $('partId').value = p.id; $('partName').value = p.name; $('partSku').value = p.sku;
    $('partQty').value = p.quantity; $('partMin').value = p.minQuantity; $('partPrice').value = p.unitPrice;
    $('partFormTitle').textContent = `Edit part #${p.id}`;
    $('partCancel').hidden = false;
    $('partName').focus();
  } else if (pdel && confirm('Delete this part?')) {
    guarded(async () => { await api(`/api/parts/${pdel}`, { method: 'DELETE' }); say('Part deleted.', true); loadParts(); });
  }
});

/* ---------- dashboard ---------- */
function loadDashboard() {
  return guarded(async () => {
    const d = await api('/api/dashboard');
    const metric = (label, value) => `<div class="metric"><div class="v">${value}</div><div class="l">${label}</div></div>`;
    $('metrics').innerHTML =
      metric('Revenue today', money(d.revenueToday)) +
      metric('Revenue this month', money(d.revenueMonth)) +
      metric('Open jobs', d.openJobs) +
      metric('Total jobs', d.totalJobs) +
      metric('Outstanding balance', money(d.outstandingBalance));
    $('dashStatus').innerHTML = Object.entries(d.jobsByStatus)
      .map(([k, v]) => `<span class="stat">${k}: ${v}</span>`).join('');
    $('dashBrands').innerHTML = d.topBrands.map(b => `<span class="stat">${esc(b.brand)}: ${b.count}</span>`).join('')
      || 'No data yet.';
    $('dashLow').innerHTML = d.lowStock.length
      ? `<ul>${d.lowStock.map(p => `<li>${esc(p.name)} (${esc(p.sku)}): ${p.quantity} left, alert at ${p.minQuantity}</li>`).join('')}</ul>`
      : 'All parts are above their low-stock level.';
  });
}

/* ---------- users ---------- */
function loadUsers() {
  return guarded(async () => {
    const list = await api('/api/users');
    $('userRows').innerHTML = list.map(u => `
      <tr><td>${esc(u.username)}</td><td>${esc(u.role)}</td>
      <td>${u.username === me.username ? '' : `<button class="small danger" data-udel="${u.id}">Delete</button>`}</td></tr>`).join('');
  });
}
$('userForm').addEventListener('submit', ev => {
  ev.preventDefault();
  guarded(async () => {
    await api('/api/users', jsonReq('POST',
      { username: $('newUser').value, password: $('newPass').value, role: $('newRole').value }));
    say('User created.', true);
    $('userForm').reset();
    loadUsers();
  });
});
$('userRows').addEventListener('click', ev => {
  const id = ev.target.dataset.udel;
  if (id && confirm('Delete this user?')) {
    guarded(async () => { await api(`/api/users/${id}`, { method: 'DELETE' }); say('User deleted.', true); loadUsers(); });
  }
});

/* ---------- start ---------- */
(async function init() {
  me = await api('/api/me');
  $('who').textContent = `${me.username} (${me.role})`;
  fillStatusSelects();
  applyRoles();
  showTab('jobs');
})();
