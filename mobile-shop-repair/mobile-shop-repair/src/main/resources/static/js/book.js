'use strict';

const $ = id => document.getElementById(id);
const esc = s => { const d = document.createElement('div'); d.textContent = s ?? ''; return d.innerHTML; };
const jsonReq = body => ({ method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });

async function api(url, options) {
  const res = await fetch(url, options);
  if (!res.ok) {
    let err = 'Something went wrong. Please try again.';
    try { err = (await res.json()).error || err; } catch (e) { /* not JSON */ }
    throw new Error(err);
  }
  return res.json();
}

function say(text, ok) {
  const m = $('msg');
  m.textContent = text;
  m.className = ok ? 'ok' : 'err';
}

const fmtTime = t => t.slice(0, 5);
const fmtDate = d => new Date(d + 'T00:00:00').toLocaleDateString(undefined,
  { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });

let info = null;

async function init() {
  try {
    info = await api('/api/public/booking-info');
    const days = info.days.map(d => d.charAt(0) + d.slice(1).toLowerCase()).join(', ');
    $('hours').textContent = `Open ${fmtTime(info.open)} to ${fmtTime(info.close)} on ${days}. ` +
      `Each appointment is ${info.slotMinutes} minutes.` +
      (info.whatsappNotifications ? ' We will send your confirmation on WhatsApp to the number you enter.' : '');
    $('date').min = info.minDate;
    $('date').max = info.maxDate;
  } catch (e) { say(e.message, false); }
}

async function loadSlots() {
  const date = $('date').value;
  const box = $('slots');
  if (!date) { box.textContent = 'Choose a date to see available times.'; return; }
  try {
    const slots = await api(`/api/public/slots?date=${encodeURIComponent(date)}`);
    say('', true);
    const anyFree = slots.some(s => s.available);
    box.innerHTML = (anyFree ? '' : '<p>No times left on this day. Please choose another date.</p>') +
      '<div class="slot-grid">' + slots.map(s => `
        <label class="slot ${s.available ? '' : 'taken'}">
          <input type="radio" name="slot" value="${esc(s.time)}" ${s.available ? '' : 'disabled'}>
          <span>${fmtTime(s.time)}</span>
        </label>`).join('') + '</div>';
  } catch (e) {
    box.textContent = '';
    say(e.message, false);
  }
}
$('date').addEventListener('change', loadSlots);

$('bookForm').addEventListener('submit', async ev => {
  ev.preventDefault();
  const chosen = document.querySelector('input[name="slot"]:checked');
  const body = {
    customerName: $('customerName').value, phone: $('phone').value,
    deviceBrand: $('deviceBrand').value, deviceModel: $('deviceModel').value,
    issue: $('issue').value, date: $('date').value, time: chosen ? chosen.value : null
  };
  if (!body.customerName.trim() || !body.phone.trim() || !body.deviceBrand.trim()
      || !body.deviceModel.trim() || !body.issue.trim()) {
    say('Please fill in all the fields.', false); return;
  }
  if (!body.date || !body.time) { say('Please choose a date and a time.', false); return; }
  $('submitBtn').disabled = true;
  try {
    const a = await api('/api/public/appointments', jsonReq(body));
    say('', true);
    $('confirmBody').innerHTML = `
      <p><strong>Booking number: ${a.id}</strong> (keep this if you need to cancel)</p>
      ${info && info.whatsappNotifications ? '<p>A confirmation is being sent to your WhatsApp.</p>' : ''}
      <p>${esc(fmtDate(a.appointmentDate))} at ${esc(fmtTime(a.slotTime))}</p>
      <p>${esc(a.customerName)} - ${esc(a.deviceBrand)} ${esc(a.deviceModel)}<br>${esc(a.issue)}</p>`;
    $('confirmation').hidden = false;
    $('bookingCard').hidden = true;
    $('confirmation').scrollIntoView();
  } catch (e) {
    say(e.message, false);
    loadSlots();
  } finally {
    $('submitBtn').disabled = false;
  }
});

$('newBooking').addEventListener('click', () => {
  $('bookForm').reset();
  $('slots').textContent = 'Choose a date to see available times.';
  $('confirmation').hidden = true;
  $('bookingCard').hidden = false;
});

$('cancelForm').addEventListener('submit', async ev => {
  ev.preventDefault();
  try {
    const a = await api('/api/public/appointments/cancel',
      jsonReq({ id: Number($('cancelId').value), phone: $('cancelPhone').value }));
    say(`Booking ${a.id} for ${fmtDate(a.appointmentDate)} at ${fmtTime(a.slotTime)} has been cancelled.`, true);
    $('cancelForm').reset();
    if ($('date').value) loadSlots();
  } catch (e) { say(e.message, false); }
});

init();
