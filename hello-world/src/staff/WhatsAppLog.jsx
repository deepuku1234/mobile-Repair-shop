import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { localDateTime } from '../format.js';

export default function WhatsAppLog() {
  const { guard } = useFlash();
  const [rows, setRows] = useState([]);
  const [onlyFailed, setOnlyFailed] = useState(false);

  const load = useCallback(() => guard(async () => setRows(await api('/api/whatsapp-messages?limit=200'))), [guard]);
  useEffect(() => { load(); }, [load]);

  const shown = onlyFailed ? rows.filter(r => r.status === 'FAILED') : rows;

  return (
    <section className="card" aria-label="WhatsApp messages">
      <h2>WhatsApp messages</h2>
      <p>
        <strong>Sent</strong> means WhatsApp&apos;s provider accepted the message. It does not prove the phone
        received it: check the provider&apos;s dashboard for delivery. <strong>Failed</strong> messages show the
        reason the provider gave.
      </p>
      <div className="filters">
        <label>
          <input type="checkbox" checked={onlyFailed} onChange={ev => setOnlyFailed(ev.target.checked)} />
          {' '}Only failed
        </label>
        <button type="button" className="secondary small" onClick={load}>Refresh</button>
      </div>
      <table>
        <thead>
          <tr><th>When</th><th>To</th><th>Message</th><th>From</th><th>Status</th><th>Tries</th><th>Provider answer</th></tr>
        </thead>
        <tbody>
          {shown.map(r => (
            <tr key={r.id} className={r.status === 'FAILED' ? 'low' : ''}>
              <td>{localDateTime(r.createdAt)}</td>
              <td>+{r.phone}</td>
              <td>{r.template}</td>
              <td>{r.source}</td>
              <td>{r.status}</td>
              <td className="num">{r.attempts}</td>
              <td>
                {r.httpStatus ? `HTTP ${r.httpStatus}. ` : ''}{r.error && r.status === 'FAILED' ? `${r.error}. ` : ''}
                <small>{r.response}</small>
              </td>
            </tr>
          ))}
          {shown.length === 0 && <tr><td colSpan="7">No messages{onlyFailed ? ' have failed' : ' yet'}.</td></tr>}
        </tbody>
      </table>
    </section>
  );
}
