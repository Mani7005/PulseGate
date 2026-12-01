(() => {
  const main = document.querySelector('[data-quota-id]');
  const quotaId = main.dataset.quotaId;
  const opensAt = Number(main.dataset.opensAt);
  const fare = Number(main.dataset.fare);
  const maxPax = Number(main.dataset.max);
  const userName = main.dataset.userName || '';
  const departed = main.dataset.departed === 'true';
  const ticketEl = document.querySelector('.ticket');
  const $ = (id) => document.getElementById(id);
  const baseTitle = document.title;

  let serverOffset = 0;                      // server clock minus browser clock
  const now = () => Date.now() + serverOffset;

  const state = {
    view: 'starting', ticket: null, firstPosition: null, position: null,
    token: null, expiresAt: null, rate: null, connected: false, checking: false,
  };
  let openingTimer = null;
  let turnTimer = null;

  // =========================================================== passengers

  const STORAGE_KEY = 'pulsegate.passengers';
  const list = $('pax-list');
  const template = $('pax-template');

  function addPassenger(data = {}) {
    if (list.children.length >= maxPax) return;
    const row = template.content.firstElementChild.cloneNode(true);
    row.querySelector('[name="name"]').value = data.name || '';
    row.querySelector('[name="age"]').value = data.age || '';
    if (data.gender) row.querySelector('[name="gender"]').value = data.gender;
    const pref = row.querySelector('[name="preference"]');
    if (data.preference && [...pref.options].some((o) => o.value === data.preference)) pref.value = data.preference;
    row.querySelector('[data-remove]').addEventListener('click', () => {
      row.remove();
      refreshPassengers();
    });
    row.addEventListener('input', refreshPassengers);
    row.addEventListener('change', refreshPassengers);
    list.appendChild(row);
    refreshPassengers();
  }

  function readPassengers() {
    return [...list.children].map((row) => ({
      name: row.querySelector('[name="name"]').value.trim(),
      age: Number(row.querySelector('[name="age"]').value),
      gender: row.querySelector('[name="gender"]').value,
      preference: row.querySelector('[name="preference"]').value,
    }));
  }

  function refreshPassengers() {
    const rows = [...list.children];
    rows.forEach((row, i) => {
      row.querySelector('.pax__no').textContent = i + 1;
      row.querySelectorAll('label').forEach((label) => {
        const input = label.parentElement.querySelector('input, select');
        const id = `pax-${i}-${input.name}`;
        input.id = id;
        label.htmlFor = id;
      });
      row.querySelector('[data-remove]').hidden = rows.length === 1;
    });
    $('add-pax').disabled = rows.length >= maxPax;
    $('total').textContent = PG.rupees(fare * rows.length);
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(readPassengers())); } catch { /* storage blocked */ }
  }

  function problemWithPassengers(people) {
    if (!people.length) return 'Add at least one passenger.';
    for (let i = 0; i < people.length; i++) {
      const p = people[i];
      const who = `Passenger ${i + 1}`;
      if (p.name.length < 2) return `${who}: enter a full name.`;
      if (!Number.isInteger(p.age) || p.age < 1 || p.age > 125) return `${who}: enter an age between 1 and 125.`;
    }
    return null;
  }

  $('add-pax').addEventListener('click', () => {
    addPassenger();
    list.lastElementChild?.querySelector('[name="name"]').focus();
  });

  let saved = [];
  try { saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]'); } catch { saved = []; }
  if (Array.isArray(saved) && saved.length) saved.slice(0, maxPax).forEach(addPassenger);
  else addPassenger({ name: userName });

  // =========================================================== views

  const STEP_FOR_VIEW = {
    starting: [1, 'current'], closed: [1, 'current'], joining: [2, 'current'], waiting: [2, 'current'],
    admitted: [3, 'current'], soldout: [2, 'stopped'], expired: [3, 'stopped'], departed: [1, 'stopped'],
    'booked-already': [4, 'done'], error: [1, 'stopped'],
  };

  const HINTS = {
    closed: 'You can book when Tatkal opens and it\'s your turn.',
    joining: 'You can book when it\'s your turn in the queue.',
    waiting: 'You can book when it\'s your turn in the queue.',
    admitted: 'Your berths are allotted the moment you confirm.',
  };

  function setView(view) {
    state.view = view;
    ticketEl.dataset.state = view;
    document.querySelectorAll('[data-view]').forEach((el) => { el.hidden = el.dataset.view !== view; });

    const [active, kind] = STEP_FOR_VIEW[view] || [1, 'current'];
    document.querySelectorAll('.steps li').forEach((li) => {
      const n = Number(li.dataset.step);
      li.dataset.status = n < active ? 'done' : n === active ? kind : 'upcoming';
      if (n === active) li.setAttribute('aria-current', 'step'); else li.removeAttribute('aria-current');
    });

    $('confirm').disabled = view !== 'admitted';
    $('confirm-hint').textContent = HINTS[view] || 'Booking isn\'t available right now.';
    document.title = view === 'admitted' ? 'Your turn: confirm now | PulseGate' : baseTitle;

    if (view === 'closed') {
      $('stub-label').textContent = 'Tatkal opens at';
      $('stub-number').textContent = new Date(opensAt).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit', hour12: false, timeZone: 'Asia/Kolkata' });
    } else if (state.ticket) {
      $('stub-label').textContent = 'Your place in the queue';
      $('stub-number').textContent = state.ticket;
    }
  }

  function showError(message) {
    $('error-text').textContent = message;
    setView('error');
  }

  // =========================================================== before opening

  function clock(ms) {
    const s = Math.max(0, Math.ceil(ms / 1000));
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const sec = s % 60;
    return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(sec).padStart(2, '0')}`;
  }

  function waitForOpening() {
    setView('closed');
    clearInterval(openingTimer);
    const tick = () => {
      const left = opensAt - now();
      $('opens-countdown').textContent = clock(left);
      if (left <= 0) {
        clearInterval(openingTimer);
        join();
      }
    };
    tick();
    openingTimer = setInterval(tick, 250);
  }

  // =========================================================== queue

  function formatEta(position, rate) {
    if (!rate) return 'Working it out';
    const secs = Math.ceil(position / rate);
    if (secs < 5) return 'Seconds';
    if (secs < 60) return `${secs} sec`;
    return `About ${Math.ceil(secs / 60)} min`;
  }

  function renderWaiting() {
    const ahead = Math.max(0, state.position - 1);
    $('stub-number').textContent = state.ticket;
    $('ahead').textContent = ahead.toLocaleString('en-IN');
    $('eta').textContent = formatEta(state.position, state.rate);
    if (state.firstPosition == null || state.position > state.firstPosition) state.firstPosition = state.position;
    const span = state.firstPosition - 1;
    const pct = Math.max(0, Math.min(100, span > 0 ? Math.round((1 - ahead / span) * 100) : 100));
    $('progress-fill').style.width = `${pct}%`;
    document.querySelector('.progress').setAttribute('aria-valuenow', String(pct));
    $('progress-label').textContent = ahead === 0 ? "You're next. Get ready to confirm." : `${pct}% of the way to the front`;
  }

  function handleStatus(status) {
    if (status.state === 'ADMITTED') {
      const wasWaiting = state.view === 'waiting' || state.view === 'joining';
      state.token = status.token;
      state.expiresAt = Date.now() + status.tokenExpiresInSeconds * 1000;
      setView('admitted');
      startTurnTimer();
      if (wasWaiting) chime();
      $('confirm').focus();
      return;
    }
    if (status.state === 'WAITING') {
      state.ticket = status.ticket;
      state.position = status.position;
      if (state.view !== 'waiting') setView('waiting');
      renderWaiting();
      return;
    }
    if (state.view === 'joining') return showError("You couldn't be added to the queue. Refresh the page to try again.");
    if (state.view === 'waiting' || state.view === 'admitted' || state.view === 'soldout') setView('expired');
  }

  async function join() {
    setView('joining');
    state.firstPosition = null;
    try {
      handleStatus(await PG.api(`/api/queue/${quotaId}/join`, { method: 'POST' }));
    } catch (err) {
      if (err.status === 401) { location.href = '/login?continue'; return; }
      if (err.code === 'NOT_OPEN') { setTimeout(join, 1000); setView('closed'); return; }
      if (err.code === 'DEPARTED') return setView('departed');
      showError(err.message);
    }
  }

  async function refreshStatus() {
    if (state.checking) return;
    state.checking = true;
    try { handleStatus(await PG.api(`/api/queue/${quotaId}/status`)); }
    catch { /* try again on the next update */ }
    finally { state.checking = false; }
  }

  function startTurnTimer() {
    clearInterval(turnTimer);
    const tick = () => {
      const left = Math.max(0, Math.round((state.expiresAt - Date.now()) / 1000));
      $('turn-countdown').textContent = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, '0')}`;
      if (left <= 0) {
        clearInterval(turnTimer);
        if (state.view === 'admitted') setView('expired');
      }
    };
    tick();
    turnTimer = setInterval(tick, 1000);
  }

  function chime() {
    try {
      const ctx = new (window.AudioContext || window.webkitAudioContext)();
      [660, 880].forEach((freq, i) => {
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.frequency.value = freq;
        gain.gain.setValueAtTime(0.15, ctx.currentTime + i * 0.18);
        gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + i * 0.18 + 0.3);
        osc.connect(gain).connect(ctx.destination);
        osc.start(ctx.currentTime + i * 0.18);
        osc.stop(ctx.currentTime + i * 0.18 + 0.3);
      });
    } catch { /* no audio */ }
  }

  // =========================================================== confirm

  $('confirm').addEventListener('click', async () => {
    const people = readPassengers();
    const problem = problemWithPassengers(people);
    $('form-error').textContent = problem || '';
    if (problem) return;

    const btn = $('confirm');
    btn.disabled = true;
    btn.textContent = 'Booking…';
    try {
      const ticket = await PG.api(`/api/queue/${quotaId}/book`, {
        method: 'POST',
        body: JSON.stringify({ token: state.token, passengers: people }),
      });
      clearInterval(turnTimer);
      location.href = `/tickets/${ticket.pnr}?new`;
    } catch (err) {
      btn.textContent = 'Confirm and book';
      if (err.code === 'TURN_EXPIRED') return setView('expired');
      if (err.code === 'SOLD_OUT') return setView('soldout');
      if (err.code === 'ALREADY_BOOKED') return setView('booked-already');
      $('form-error').textContent = err.message;
      btn.disabled = state.view !== 'admitted';
    }
  });

  $('rejoin').addEventListener('click', join);

  // =========================================================== live updates

  function onUpdate(u) {
    if (u.serverTime) serverOffset = u.serverTime - Date.now();
    state.rate = u.admitRatePerSecond;
    if (u.remainingSeats != null) $('stat-seats').textContent = u.remainingSeats.toLocaleString('en-IN');
    $('stat-waiting').textContent = u.waiting.toLocaleString('en-IN');
    $('stat-rate').textContent = u.admitRatePerSecond.toLocaleString('en-IN');

    if (state.view === 'soldout' && !u.soldOut && u.remainingSeats > 0) {
      refreshStatus();
      return;
    }
    if (state.view !== 'waiting') return;
    if (u.soldOut) return setView('soldout');
    const position = state.ticket - u.admittedUpTo;   // one broadcast for all; each browser works out its own place
    if (position <= 0) refreshStatus();
    else { state.position = position; renderWaiting(); }
  }

  function setConnected(on) {
    state.connected = on;
    $('conn').dataset.on = String(on);
    $('conn-text').textContent = on ? 'Live updates on' : 'Reconnecting…';
  }

  function connect() {
    if (!window.StompJs) { setConnected(false); return; }
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
    const client = new StompJs.Client({ brokerURL: `${scheme}://${location.host}/ws`, reconnectDelay: 2000 });
    client.onConnect = () => {
      setConnected(true);
      client.subscribe(`/topic/queue/${quotaId}`, (msg) => onUpdate(JSON.parse(msg.body)));
    };
    client.onWebSocketClose = () => setConnected(false);
    client.activate();
  }

  setInterval(async () => {
    if (state.view !== 'soldout' && (state.view !== 'waiting' || state.connected)) return;
    try { onUpdate(await PG.api(`/api/queue/${quotaId}/snapshot`)); } catch { /* ignore */ }
  }, 3000);
  setInterval(() => { if (state.view === 'waiting') refreshStatus(); }, 10000);

  // =========================================================== start

  connect();
  PG.api(`/api/queue/${quotaId}/snapshot`)
    .then(onUpdate)
    .catch(() => {})
    .finally(() => {
      if (departed) setView('departed');
      else if (now() < opensAt) waitForOpening();
      else join();
    });
})();
