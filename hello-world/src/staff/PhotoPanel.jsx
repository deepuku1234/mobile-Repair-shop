import { useCallback, useEffect, useRef, useState } from 'react';
import { api } from '../api.js';
import { useFlash } from '../Flash.jsx';
import { can } from '../format.js';
import { shrinkImage } from '../image.js';
import { useScrollIntoView } from '../scroll.js';

/** View, add and delete the photos of one phone for sale. */
export default function PhotoPanel({ phone, me, onChanged, onClose }) {
  const { say, guard } = useFlash();
  const [ids, setIds] = useState([]);
  const [busy, setBusy] = useState(false);
  const fileInput = useRef(null);
  const panelRef = useScrollIntoView(phone.id);

  const refresh = useCallback(() => guard(async () => {
    setIds(await api(`/api/used-phones/${phone.id}/photos`));
  }), [guard, phone.id]);

  useEffect(() => { refresh(); }, [refresh]);

  const manage = can(me, 'ADMIN', 'FRONTDESK');

  async function upload(ev) {
    ev.preventDefault();
    const files = [...fileInput.current.files];
    if (!files.length) return;
    setBusy(true);
    let added = 0;
    await guard(async () => {
      for (const file of files) {
        const blob = await shrinkImage(file);
        const form = new FormData();
        form.append('file', blob, 'photo.jpg');
        try {
          await api(`/api/used-phones/${phone.id}/photos`, { method: 'POST', body: form });
          added += 1;
        } catch (e) {
          if (e.status === 401) throw e;
          say(`${added} uploaded. ${e.message}`, false);
          return;
        }
      }
      say(`${added} photo(s) uploaded.`);
    });
    fileInput.current.value = '';
    setBusy(false);
    await refresh();
    onChanged();
  }

  function remove(id) {
    if (!window.confirm('Delete this photo?')) return;
    guard(async () => {
      await api(`/api/used-phone-photos/${id}`, { method: 'DELETE' });
      say('Photo deleted.');
      await refresh();
      onChanged();
    });
  }

  return (
    <section className="card" aria-label="Phone photos" ref={panelRef}>
      <h2>Photos for {phone.brand} {phone.model} (#{phone.id})</h2>
      <div className="photo-strip">
        {ids.map((id, i) => (
          <div className="photo-item" key={id}>
            <img src={`/api/used-phone-photos/${id}`} alt={`Photo ${i + 1} of ${phone.brand} ${phone.model}`} />
            {manage && <button className="small danger" onClick={() => remove(id)}>Delete</button>}
          </div>
        ))}
        {ids.length === 0 && <p>No photos yet.</p>}
      </div>
      {manage && (
        <form className="inline" onSubmit={upload}>
          {/* Any image the browser can open is accepted (including iPhone HEIC photos): it is
              shrunk and converted to JPEG on the phone before upload. On a phone this offers
              the camera as well as the gallery. */}
          <label>Take or choose photos (up to 4 per phone)
            <input ref={fileInput} type="file" accept="image/*" multiple required />
          </label>
          <button type="submit" className="small" disabled={busy}>Upload</button>
        </form>
      )}
      <button type="button" className="secondary small" onClick={onClose}>Close</button>
    </section>
  );
}
