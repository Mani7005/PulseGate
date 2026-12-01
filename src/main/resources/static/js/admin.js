(() => {
  const rows = document.getElementById('rows');
  const note = document.getElementById('admin-note');
  const tabs = document.getElementById('date-tabs');
  const $ = (id) => document.getElementById(id);
  let date = null;

  function say(message, isError = false) {
    note.textContent = message;
    note.classList.toggle('note--error', isError);
  }

  function renderTabs(dates, current) {
    if (tabs.dataset.built === dates.join(',')) {
      tabs.querySelectorAll('button').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.date === current)));
      return;
    }
    tabs.dataset.built = dates.join(',');
    tabs.innerHTML = dates.map((d) => {
      const label = new Date(d + 'T00:00:00').toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
      return `<button class="btn btn--small" type="button" data-date="${d}" aria-pressed="${d === current}">Journey ${label}</button>`;
    }).join('');
  }

  function render(o) {
    date = o.date;
    renderTabs(o.dates, o.date);
    $('current-rate').textContent = o.admitRatePerSecond;
    document.querySelectorAll('#speed [data-rate]').forEach((b) => {
      b.setAttribute('aria-pressed', String(Number(b.dataset.rate) === o.admitRatePerSecond));
    });

    if (!o.rows.length) {
      rows.innerHTML = '<tr><td colspan="10">No trains on this date yet.</td></tr>';
      return;
    }
    rows.innerHTML = o.rows.map((r) => `
      <tr>
        <td><strong>${PG.escape(r.trainNumber)}</strong> ${PG.escape(r.trainName)}<br><span class="muted">${PG.escape(r.route)}</span></td>
        <td>${PG.escape(r.classCode)} <span class="muted">${PG.escape(r.coach)}</span></td>
        <td>${r.open ? '<span class="open-yes">Open now</span>' : PG.escape(r.opensAt)}</td>
        <td class="n">${r.total}</td>
        <td class="n">${r.available}</td>
        <td class="n">${r.redisSeats == null ? '–' : r.redisSeats}</td>
        <td class="n">${r.waiting.toLocaleString('en-IN')}</td>
        <td class="n">${r.admitted.toLocaleString('en-IN')}</td>
        <td class="n">${r.tickets}</td>
        <td>
          <div class="row-actions">
            <button class="btn btn--small" type="button" data-act="open" data-secs="0" data-id="${r.quotaId}">Open now</button>
            <button class="btn btn--small btn--quiet" type="button" data-act="open" data-secs="60" data-id="${r.quotaId}">Open in 1 min</button>
            <button class="btn btn--small btn--quiet" type="button" data-act="rush" data-id="${r.quotaId}">Rush 300</button>
            <button class="btn btn--small btn--danger" type="button" data-act="reset" data-id="${r.quotaId}">Reset</button>
            <a class="btn btn--small btn--quiet" href="/book/${r.quotaId}" target="_blank" rel="noopener">Booking page</a>
          </div>
        </td>
      </tr>`).join('');
  }

  async function refresh() {
    try {
      render(await PG.api(`/api/admin/overview${date ? `?date=${date}` : ''}`));
    } catch (err) {
      say(`Couldn't refresh: ${err.message}`, true);
    }
  }

  tabs.addEventListener('click', (e) => {
    const b = e.target.closest('[data-date]');
    if (!b) return;
    date = b.dataset.date;
    refresh();
  });

  $('speed').addEventListener('click', async (e) => {
    const b = e.target.closest('[data-rate]');
    if (!b) return;
    try {
      const res = await PG.api(`/api/admin/admission-rate?perSecond=${b.dataset.rate}`, { method: 'PUT' });
      say(`Queues now let in ${res.admitRatePerSecond} people per second.`);
      refresh();
    } catch (err) { say(`Couldn't change the speed: ${err.message}`, true); }
  });

  rows.addEventListener('click', async (e) => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const id = b.dataset.id;
    let path;
    if (b.dataset.act === 'open') path = `/api/admin/quotas/${id}/open?inSeconds=${b.dataset.secs}`;
    if (b.dataset.act === 'rush') path = `/api/admin/quotas/${id}/rush?users=300`;
    if (b.dataset.act === 'reset') {
      if (!confirm('Cancel every booking for this train and class, and clear its queue? Use this to rerun a demo.')) return;
      path = `/api/admin/quotas/${id}/reset`;
    }
    b.disabled = true;
    try {
      const res = await PG.api(path, { method: 'POST' });
      say(res.message);
      refresh();
    } catch (err) {
      say(err.message, true);
    } finally {
      b.disabled = false;
    }
  });

  refresh();
  setInterval(refresh, 1000);
})();

// Tatkal fares editor
(() => {
  const body = document.getElementById('fare-rows');
  const note = document.getElementById('fare-note');

  function say(message, isError = false) {
    note.textContent = message;
    note.classList.toggle('note--error', isError);
  }

  async function load() {
    try {
      const rows = await PG.api('/api/admin/fares');
      body.innerHTML = rows.map((f) => `
        <tr>
          <td><strong>${PG.escape(f.trainNumber)}</strong> ${PG.escape(f.trainName)}</td>
          <td>${PG.escape(f.classCode)} <span class="muted">${PG.escape(f.classLabel)}</span></td>
          <td><input class="fare-input" type="number" min="1" max="100000" value="${f.fare}" data-fare-id="${f.fareId}"
                     aria-label="Tatkal fare for ${PG.escape(f.trainNumber)} ${PG.escape(f.classCode)}"></td>
          <td><button class="btn btn--small" type="button" data-save="${f.fareId}">Save</button></td>
        </tr>`).join('');
    } catch (err) {
      body.innerHTML = `<tr><td colspan="4">Fares couldn't load: ${PG.escape(err.message)}</td></tr>`;
    }
  }

  body.addEventListener('click', async (e) => {
    const b = e.target.closest('[data-save]');
    if (!b) return;
    const input = body.querySelector(`[data-fare-id="${b.dataset.save}"]`);
    const fare = Number(input.value);
    if (!Number.isInteger(fare) || fare < 1) {
      say('Enter a whole number of rupees, greater than 0.', true);
      input.focus();
      return;
    }
    b.disabled = true;
    try {
      const res = await PG.api('/api/admin/fares', {
        method: 'PUT',
        body: JSON.stringify({ fareId: Number(b.dataset.save), fare }),
      });
      say(res.message);
    } catch (err) {
      say(err.message, true);
    } finally {
      b.disabled = false;
    }
  });

  load();
})();
