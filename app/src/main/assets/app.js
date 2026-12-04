// Video Call — Royal Glass. Screens: sign up, chats, calls, settings, chat, incoming call.
const $ = id => document.getElementById(id);
const store = {
  get(k, d) { try { const v = JSON.parse(localStorage.getItem(k)); return v ?? d; } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {} }
};
// Fallback so the screens can be previewed in a normal browser.
const A = window.Android || {
  profile: () => JSON.stringify(store.get('p', {})),
  setLang: () => {}, version: () => '1.9',
  register: (n, m) => { const p = store.get('p', {}); p.name = n; p.number = m; store.set('p', p); },
  call: (n, v) => console.log('call', n, v), join: () => console.log('join'),
  decline: () => {}, sendMsg: () => {}, inbox: () => '[]', copy: () => {}, clearNotes: () => {},
  share: t => console.log(t), checkUpdate: () => {}, installUpdate: () => {}, battery: () => {},
  setName: n => { const p = store.get('p', {}); p.name = n; store.set('p', p); },
  sendVoice: (to, b64) => 'data:audio/webm;base64,' + b64,
  googleSignIn: () => { const p = { name: 'Abdul Quddus', number: 'quddusrai@gmail.com', account: 'google' }; store.set('p', p); setTimeout(() => window.onGoogle({ ok: true }), 300); }
};

const APK = 'https://github.com/Abdul0952/My-app/releases/latest';
const COLORS = ['#f97316', '#3b82f6', '#ec4899', '#22c55e', '#8b5cf6', '#14b8a6', '#eab308', '#ef4444', '#0ea5e9', '#a855f7'];
const SYS = { missedV: 'Missed video call', missedA: 'Missed voice call', inV: 'Incoming video call', inA: 'Incoming voice call', outV: 'Outgoing video call', outA: 'Outgoing voice call' };

const digits = s => (s || '').replace(/[^0-9]/g, '');
// Identity = Gmail address (lower case). Old phone-number ids use the last 9 digits.
const isMail = s => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test((s || '').trim());
const ident = s => (s || '').includes('@') ? s.trim().toLowerCase() : digits(s);
const key = s => { if ((s || '').includes('@')) return s.trim().toLowerCase(); const d = digits(s); return d.length > 9 ? d.slice(-9) : d; };
const valid = s => isMail(s) || digits(s).length >= 9;
// Guest = can look around the app; calls and messages need Google sign-in.
const isGuest = () => !!store.get('guest', 0);
const showId = n => n || '';
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
// Message ticks: 0 = waiting (clock), 1 = sent ✓, 2 = delivered ✓✓, 3 = seen (blue ✓✓)
const TICK = st => st >= 2
  ? `<svg class="tk${st >= 3 ? ' rd' : ''}" width="17" height="11" viewBox="0 0 17 11" fill="none" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M1 6l3 3 6-7.5M7.5 8.6l.9.9 6-7.5"/></svg>`
  : st === 1 ? '<svg class="tk" width="12" height="11" viewBox="0 0 12 11" fill="none" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M1.5 6l3 3 6-7.5"/></svg>'
  : '<svg class="tk" width="11" height="11" viewBox="0 0 24 24" fill="none" stroke-width="2.4" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>';
function needLogin() {
  if (!isGuest()) return false;
  $('cfmic').innerHTML = '<svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="#f0abfc" stroke-width="2" stroke-linecap="round"><rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>';
  $('cfm').querySelector('h3').textContent = 'Sign in needed';
  $('cfmtext').textContent = 'You are in guest mode. Sign in with Google to call, message and add contacts.';
  $('cfmyes').textContent = 'Sign in'; $('cfmno').textContent = 'Later';
  PENDING = { login: true }; $('cfm').classList.remove('hide');
  return true;
}
function resetCfm() { $('cfm').querySelector('h3').textContent = 'Ready to call?'; $('cfmyes').textContent = 'Yes, call'; $('cfmno').textContent = 'Not now'; }
function goLogin() { ['main', 'pset', 'chat'].forEach(x => $(x).classList.add('hide')); OPEN = null; $('reg').classList.remove('hide'); }
const color = s => { let h = 0; for (const ch of String(s)) h = (h * 31 + ch.charCodeAt(0)) >>> 0; return COLORS[h % COLORS.length]; };
const initial = s => ((s || '?').trim().charAt(0) || '?').toUpperCase();
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const profile = () => { try { return JSON.parse(A.profile()); } catch (e) { return {}; } };
const hm = ms => new Date(ms).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
function when(ms) {
  const d = new Date(ms), now = new Date();
  const day = 864e5, start = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
  if (ms >= start) return hm(ms);
  if (ms >= start - day) return 'Yesterday';
  if (ms >= start - 6 * day) return d.toLocaleDateString('en-GB', { weekday: 'short' });
  return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
}

const I = {
  video: (c, s = 18) => `<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="14" height="12" rx="3"/><path d="M16 10l6-3v10l-6-3z"/></svg>`,
  phone: (c, s = 17) => `<svg width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/></svg>`,
  add: c => `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.2" stroke-linecap="round"><circle cx="9" cy="8" r="4"/><path d="M2 21c1-4 4-6 7-6s6 2 7 6M19 8v6M16 11h6"/></svg>`,
  arrowIn: c => `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" style="display:inline;vertical-align:-2px"><path d="M17 7L7 17M7 9v8h8"/></svg>`,
  arrowOut: c => `<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" style="display:inline;vertical-align:-2px"><path d="M7 17L17 7M9 7h8v8"/></svg>`
};
const EMPTY = '<svg width="70" height="56" viewBox="0 0 90 70" fill="none"><circle cx="32" cy="24" r="12" fill="rgba(255,255,255,.25)"/><circle cx="60" cy="28" r="10" fill="rgba(240,171,252,.35)"/><path d="M12 62c3-12 11-18 20-18s17 6 20 18" fill="rgba(255,255,255,.25)"/><path d="M44 62c2-9 8-14 16-14s14 5 16 14" fill="rgba(240,171,252,.35)"/></svg>';

// ---------- data ----------
const contacts = () => store.get('contacts', []);
const saveContacts = L => store.set('contacts', L);
const findC = k => contacts().find(x => key(x.number) === k);
const chatOf = k => store.get('chat:' + k, []);
function pushChat(k, item) {
  const c = chatOf(k); c.push(item); while (c.length > 300) c.shift(); store.set('chat:' + k, c);
  const L = contacts(); const i = L.findIndex(x => key(x.number) === k);
  if (i >= 0) { L[i].last = item.time; saveContacts(L); }
}
function ensureContact(name, number) {
  const L = contacts(); const k = key(number);
  if (!k || L.some(x => key(x.number) === k)) return;
  const id = ident(number);
  L.unshift({ name: name || (id.includes('@') ? id.split('@')[0] : id), number: id, last: Date.now() }); saveContacts(L);
}
function setAv(el, name, photo) {
  el.textContent = initial(name);
  if (photo) { el.style.backgroundImage = `url("${photo}")`; el.classList.add('photo'); } else { el.style.backgroundImage = ''; el.classList.remove('photo'); }
}
const myPhoto = () => store.get('myPhoto', '') || profile().photo || '';
const unread = () => store.get('unread', {});
function bumpUnread(k) { if (OPEN === k) return; const u = unread(); u[k] = (u[k] || 0) + 1; store.set('unread', u); }

// ---------- tabs ----------
let TAB = 'tChats';
function showMain() { $('reg').classList.add('hide'); $('main').classList.remove('hide'); renderAll(); }
function setTab(t) {
  TAB = t;
  ['tChats', 'tCalls', 'tSet'].forEach(x => $(x).classList.toggle('hide', x !== t));
  document.querySelectorAll('.nav button').forEach(b => b.classList.toggle('act', b.dataset.tab === t));
  $('fab').classList.toggle('hide', t === 'tSet');
  if (t === 'tCalls') store.set('callsSeen', Date.now());
  renderAll();
}
function renderAll() { renderHeader(); renderChats(); renderCalls(); renderSettings(); renderBadges(); }

function renderHeader() {
  const p = profile();
  if (isGuest()) { $('mename').textContent = 'Guest'; $('menum').textContent = 'Not signed in'; setAv($('meav'), 'G', ''); return; }
  $('mename').textContent = p.name || ''; $('menum').textContent = p.number || ''; setAv($('meav'), p.name, myPhoto());
}

function preview(k) {
  const c = chatOf(k); if (!c.length) return { t: '', miss: false, time: 0 };
  const m = c[c.length - 1];
  return { t: m.sys ? SYS[m.sys] : (m.me ? 'You: ' : '') + (m.voice ? '🎤 Voice message' : m.text), miss: !!(m.sys && m.sys.startsWith('missed')), time: m.time };
}

function renderChats() {
  const q = $('q').value.trim().toLowerCase(), qd = digits(q);
  let L = contacts().sort((a, b) => (b.last || 0) - (a.last || 0));
  if (q) L = L.filter(c => c.name.toLowerCase().includes(q) || String(c.number).toLowerCase().includes(q));
  const U = unread();
  $('list').innerHTML = L.length ? L.map(c => {
    const k = key(c.number), n = U[k] || 0, pv = preview(k);
    return `<div class="row" data-open="${k}"><div class="av" style="background:${color(c.number)}">${esc(initial(c.name))}</div>
      <div class="n"><b>${esc(c.name)}</b><small class="${pv.miss ? 'miss' : ''}">${esc(pv.t || c.number)}</small></div>
      <div class="r"><time class="${n ? 'new' : ''}">${pv.time ? when(pv.time) : ''}</time>${n ? `<span class="badge">${n}</span>` : ''}</div>
      <button class="mini" data-call="${k}" data-v="1" aria-label="Video call">${I.video('#f0abfc')}</button>
      <button class="mini" data-call="${k}" data-v="0" aria-label="Voice call">${I.phone('#6ee7b7')}</button></div>`;
  }).join('') : `<div class="empty">${EMPTY}${q ? 'No contact found.' : 'No contacts yet.<br>Tap <b>+</b> to add family and friends.'}</div>`;
  // Typed a full number: offer to call or save it.
  const show = valid(q) && !findC(key(q));
  $('dialrow').classList.toggle('hide', !show);
  if (show) $('dialtxt').innerHTML = `<b>${esc(ident(q))}</b><small>Not in your contacts</small>`;
  $('list').classList.toggle('hide', show && !L.length);
  bindRows($('list'));
}

function bindRows(root) {
  root.querySelectorAll('[data-open]').forEach(e => e.onclick = ev => { if (!ev.target.closest('button')) openChat(e.dataset.open); });
  root.querySelectorAll('[data-call]').forEach(b => b.onclick = () => { const c = findC(b.dataset.call); call(c ? c.number : b.dataset.call, b.dataset.v === '1'); });
  root.querySelectorAll('[data-del]').forEach(b => b.onclick = () => delContact(b.dataset.del));
}

function allCalls() {
  const out = [];
  contacts().forEach(c => { const k = key(c.number); chatOf(k).forEach(m => { if (m.sys) out.push({ k, c, m }); }); });
  return out.sort((a, b) => b.m.time - a.m.time).slice(0, 100);
}
function renderCalls() {
  const L = allCalls();
  $('calls').innerHTML = L.length ? L.map(({ k, c, m }) => {
    const miss = m.sys.startsWith('missed'), out = m.sys.startsWith('out'), vid = m.sys.endsWith('V');
    const arrow = out ? I.arrowOut('#6ee7b7') : I.arrowIn(miss ? '#fda4af' : '#c4b5fd');
    return `<div class="row" data-open="${k}"><div class="av" style="background:${color(c.number)}">${esc(initial(c.name))}</div>
      <div class="n"><b style="${miss ? 'color:#fda4af' : ''}">${esc(c.name)}</b><small>${arrow} ${SYS[m.sys].replace(/ call$/, '')} · ${when(m.time)}</small></div>
      <button class="mini" data-call="${k}" data-v="${vid ? 1 : 0}" aria-label="Call back">${vid ? I.video('#f0abfc') : I.phone('#6ee7b7')}</button></div>`;
  }).join('') : `<div class="empty">${EMPTY}No calls yet.</div>`;
  bindRows($('calls'));
}

function renderBadges() {
  const U = unread(); const n = Object.values(U).reduce((a, b) => a + b, 0);
  $('nbChats').textContent = n; $('nbChats').classList.toggle('hide', !n || TAB === 'tChats');
  const seen = store.get('callsSeen', 0);
  const miss = allCalls().filter(x => x.m.sys.startsWith('missed') && x.m.time > seen).length;
  $('nbCalls').textContent = miss; $('nbCalls').classList.toggle('hide', !miss || TAB === 'tCalls');
}

function renderSettings() {
  const p = profile();
  if (isGuest()) { $('pname').textContent = 'Guest'; $('pnum').textContent = 'Sign in to call and message'; setAv($('pav'), 'G', ''); }
  else { $('pname').textContent = p.name || ''; $('pnum').textContent = p.number || ''; setAv($('pav'), p.name, myPhoto()); }
  $('sAcc').textContent = isGuest() ? 'You are in guest mode' : (p.number || '');
  $('sSwT').textContent = isGuest() ? 'Sign in with Google' : 'Switch Google account';
  $('ver').textContent = 'Q Call v' + (A.version ? A.version() : '');
}

function delContact(k) {
  const L = contacts(); const i = L.findIndex(x => key(x.number) === k);
  if (i >= 0 && confirm('Delete ' + L[i].name + '?')) { L.splice(i, 1); saveContacts(L); renderAll(); }
}

// ---------- calling ----------
let PENDING = null;
function call(num, video) {
  if (needLogin()) return;
  resetCfm();
  const p = profile();
  $('derr').textContent = '';
  if (!valid(num)) { $('derr').textContent = 'Type the full Gmail address, e.g. name@gmail.com'; return; }
  if (key(num) === key(p.number)) { $('derr').textContent = 'This is your own account'; return; }
  const c = findC(key(num)); const name = c ? c.name : ident(num);
  PENDING = { num: ident(num), video, name };
  $('cfmic').innerHTML = video ? I.video('#f0abfc', 34) : I.phone('#6ee7b7', 32);
  $('cfmtext').textContent = `You're about to start a ${video ? 'video' : 'voice'} call with ${name}. Go ahead?`;
  $('cfm').classList.remove('hide');
}
function placeCall() {
  const o = PENDING; PENDING = null; $('cfm').classList.add('hide'); if (!o) return;
  if (o.login) { resetCfm(); goLogin(); return; }
  ensureContact('', o.num);
  pushChat(key(o.num), { sys: o.video ? 'outV' : 'outA', time: Date.now() });
  $('q').value = '';
  A.call(o.num, o.video, o.name);
}

// ---------- chat ----------
let OPEN = null;
function openChat(k) {
  OPEN = k; const u = unread(); const had = u[k]; delete u[k]; store.set('unread', u); A.clearNotes();
  if (had) sendRead(k);
  $('chat').classList.remove('hide'); renderChat();
}
function sendRead(k) { const c = findC(k); if (c && A.markRead && !isGuest()) A.markRead(c.number); }
function setTick(k, id, st) {
  const c = chatOf(k); let ch = false;
  c.forEach(m => { if (m.me && m.id && (id ? m.id === id : true) && (m.st || 0) < st) { m.st = st; ch = true; } });
  if (ch) { store.set('chat:' + k, c); if (OPEN === k) renderChat(); }
}
// Native: the message server accepted my message (first tick).
window.onTick = function (to, id, st) { setTick(key(to), id, st); };
function closeChat() { if (window.Android && A.stopVoice) A.stopVoice(); OPEN = null; $('chat').classList.add('hide'); renderAll(); }
function renderChat() {
  const c = findC(OPEN) || { name: OPEN, number: OPEN };
  $('chname').textContent = c.name; $('chnum').textContent = c.number;
  $('chav').textContent = initial(c.name); $('chav').style.background = color(c.number);
  const M = chatOf(OPEN);
  let lastDay = '';
  $('msgs').innerHTML = M.length ? M.map(m => {
    const day = new Date(m.time).toDateString(); let sep = '';
    if (day !== lastDay) { lastDay = day; const d = when(m.time); sep = `<div class="sys">${/:/.test(d) ? 'Today' : d}</div>`; }
    return sep + (m.sys
      ? `<div class="sys" style="${m.sys.startsWith('missed') ? 'color:#fda4af' : ''}">${m.sys.endsWith('V') ? '🎥' : '📞'} ${esc(SYS[m.sys])} · ${hm(m.time)}</div>`
      : m.voice ? `<div class="m ${m.me ? 'me' : 'them'}"><div class="vm" data-src="${esc(m.voice)}"><button class="vp">${PLAY}</button><div class="vbar"><i></i></div><span class="vd">${mmss(m.dur || 0)}</span></div><time>${hm(m.time)}${m.me && m.id ? TICK(m.st || 0) : ''}</time></div>`
      : `<div class="m ${m.me ? 'me' : 'them'}">${esc(m.text).replace(/\n/g, '<br>')}<time>${hm(m.time)}${m.me && m.id ? TICK(m.st || 0) : ''}</time></div>`);
  }).join('') : `<div class="sys">No messages yet. Say salaam! 👋</div>`;
  $('msgs').scrollTop = 1e9;
  $('msgs').querySelectorAll('.vm').forEach(v => v.querySelector('.vp').onclick = () => playVoice(v));
}
function sendText() {
  const t = $('mtext').value.trim(); if (!t || !OPEN) return;
  const c = findC(OPEN); if (!c) return;
  if (needLogin()) return;
  const id = newId();
  pushChat(OPEN, { me: true, text: t, time: Date.now(), id, st: 0 });
  A.sendMsg(c.number, t, id);
  $('mtext').value = ''; $('mtext').oninput(); renderChat();
}

// Messages and calls received by the background service.
window.onInbox = function () {
  let items = [];
  try { items = JSON.parse(A.inbox()); } catch (e) {}
  if (!items.length) return;
  items.forEach(e => {
    const k = key(e.number); if (!k) return;
    if (e.kind === 'ack') { setTick(k, e.id, 2); return; }
    if (e.kind === 'read') { setTick(k, '', 3); return; }
    ensureContact(e.name, e.number);
    if ((e.kind === 'msg' || e.kind === 'voice') && OPEN === k) sendRead(k);
    if (e.kind === 'voice') { pushChat(k, { me: false, voice: e.file, dur: e.dur, time: e.time || Date.now() }); bumpUnread(k); }
    else if (e.kind === 'msg') { pushChat(k, { me: false, text: e.text, time: e.time || Date.now() }); bumpUnread(k); }
    else if (e.kind === 'missed') { pushChat(k, { sys: e.video ? 'missedV' : 'missedA', time: e.time || Date.now() }); bumpUnread(k); }
    else if (e.kind === 'in') { pushChat(k, { sys: e.video ? 'inV' : 'inA', time: e.time || Date.now() }); }
  });
  if (OPEN) renderChat();
  if (!$('main').classList.contains('hide')) renderAll();
};

// ---------- updates ----------
// Native code checks GitHub and calls this with {latest, url} when a newer version exists.
let UPD = null;
window.onUpdate = function (o) {
  UPD = o;
  if (!o || !o.latest) { $('sUpdS').textContent = $('rUpdS').textContent = 'You have the latest version (v' + (A.version ? A.version() : '') + ')'; $('upd').classList.add('hide'); if ($('force')) $('force').classList.add('hide'); return; }
  $('rUpdS').textContent = 'New version v' + o.latest + ' — tap to install';
  $('updT').textContent = 'New version v' + o.latest + ' available';
  $('updS').textContent = 'Tap Update — it downloads and installs';
  $('sUpdS').textContent = 'v' + o.latest + ' is ready — tap to install';
  $('upd').classList.remove('hide');
  forceUpdate(o.latest);
};
window.onUpdateProgress = function (t) { $('updS').textContent = t; $('sUpdS').textContent = t; $('rUpdS').textContent = t; if ($('fuS')) $('fuS').textContent = t; };
// A newer version exists: the app can only be used after updating.
function forceUpdate(v) {
  let f = $('force');
  if (!f) {
    f = document.createElement('div'); f.id = 'force'; f.className = 'dim';
    f.style.cssText = 'z-index:60;background:rgba(14,6,40,.92)';
    f.innerHTML = `<div class="box"><div class="cic"><svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="#f0abfc" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12M7 10l5 5 5-5M5 21h14"/></svg></div>
      <h3>Update required</h3><p id="fuT"></p><button class="btn" id="fuB">Update now</button><p id="fuS" style="margin:12px 0 0;font-size:13px"></p></div>`;
    document.body.appendChild(f);
    $('fuB').onclick = () => { $('fuS').textContent = 'Starting download…'; doUpdate(); };
  }
  $('fuT').textContent = `A new version of Q Call (v${v}) is ready. Please update to keep using the app.`;
  f.classList.remove('hide');
}
function doUpdate() { if (UPD && UPD.url) A.installUpdate(UPD.url); else { $('sUpdS').textContent = $('rUpdS').textContent = 'Checking…'; A.checkUpdate(); } }

// ---------- profile (own name + photo) ----------
function openProfile(first) {
  const p = profile();
  $('psname').value = p.name || ''; $('pserr').textContent = '';
  setAv($('psav'), p.name, myPhoto());
  $('pssave').textContent = first ? 'Continue' : 'Save';
  ['reg', 'main'].forEach(x => $(x).classList.add('hide'));
  $('pset').classList.remove('hide');
}
$('psname').oninput = () => setAv($('psav'), $('psname').value, myPhoto());
$('pfile').onchange = e => {
  const f = e.target.files && e.target.files[0]; if (!f) return;
  const r = new FileReader();
  r.onload = () => {
    const img = new Image();
    img.onload = () => {
      const c = document.createElement('canvas'), s = Math.min(img.width, img.height); c.width = c.height = 256;
      c.getContext('2d').drawImage(img, (img.width - s) / 2, (img.height - s) / 2, s, s, 0, 0, 256, 256);
      store.set('myPhoto', c.toDataURL('image/jpeg', .85)); setAv($('psav'), $('psname').value, myPhoto());
    };
    img.src = r.result;
  };
  r.readAsDataURL(f);
};
$('pssave').onclick = () => {
  const n = $('psname').value.trim();
  if (!n) { $('pserr').textContent = 'Please type your name'; return; }
  A.setName(n); store.set('profileDone', 1);
  $('pset').classList.add('hide'); showMain();
};

// ---------- voice messages ----------
const PLAY = '<svg width="14" height="14" viewBox="0 0 24 24" fill="#fff"><path d="M7 4l13 8-13 8z"/></svg>';
const PAUSE = '<svg width="14" height="14" viewBox="0 0 24 24" fill="#fff"><path d="M6 4h4v16H6zM14 4h4v16h-4z"/></svg>';
const mmss = ms => { const s = Math.round(ms / 1000); return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'); };
let player = null, playingEl = null;
function playVoice(v) {
  if (window.Android && A.playVoice) { A.playVoice(v.dataset.src); return; }
  if (playingEl === v && player && !player.paused) { player.pause(); return; }
  if (player) { player.pause(); if (playingEl) playingEl.querySelector('.vp').innerHTML = PLAY; }
  player = new Audio(v.dataset.src); playingEl = v;
  const bar = v.querySelector('.vbar i'), btn = v.querySelector('.vp'), d = v.querySelector('.vd');
  player.ontimeupdate = () => { if (player.duration && isFinite(player.duration)) bar.style.width = (player.currentTime / player.duration * 100) + '%'; d.textContent = mmss(player.currentTime * 1000); };
  player.onpause = () => { btn.innerHTML = PLAY; };
  player.onended = () => { btn.innerHTML = PLAY; bar.style.width = '0'; };
  player.play().then(() => { btn.innerHTML = PAUSE; }).catch(() => {});
}
// Native player progress (speaker, or earpiece when the phone is at the ear).
window.onVoice = function (src, state, pos, dur) {
  document.querySelectorAll('.vm').forEach(v => {
    if (v.dataset.src !== src) return;
    const bar = v.querySelector('.vbar i'), btn = v.querySelector('.vp'), d = v.querySelector('.vd');
    if (state === 'play') { btn.innerHTML = PAUSE; if (dur > 0) bar.style.width = (pos / dur * 100) + '%'; d.textContent = mmss(pos); }
    else { btn.innerHTML = PLAY; bar.style.width = '0'; }
  });
};
let rec = null, recChunks = [], recStart = 0, recTimer = null, recStream = null;
function recUI(on) {
  $('txbox').classList.toggle('hide', on); $('rec').classList.toggle('hide', !on);
  $('mic').classList.toggle('hide', on); $('msend').classList.toggle('hide', !on && !$('mtext').value.trim());
  if (on) $('msend').classList.remove('hide');
}
async function startRec() {
  if (needLogin()) return;
  try {
    recStream = await navigator.mediaDevices.getUserMedia({ audio: true });
    const type = window.MediaRecorder && MediaRecorder.isTypeSupported('audio/webm;codecs=opus') ? 'audio/webm;codecs=opus' : '';
    rec = new MediaRecorder(recStream, type ? { mimeType: type, audioBitsPerSecond: 32000 } : {});
    recChunks = []; rec.ondataavailable = e => { if (e.data.size) recChunks.push(e.data); };
    rec.start(); recStart = Date.now(); recUI(true);
    recTimer = setInterval(() => { const ms = Date.now() - recStart; $('rtime').textContent = mmss(ms) + '  · tap ➤ to send'; if (ms >= 120000) stopRec(true); }, 250);
  } catch (e) { alert('Microphone not available. Please allow the microphone for Q Call.'); }
}
function stopRec(send) {
  if (!rec) return;
  const dur = Date.now() - recStart, r = rec; rec = null; clearInterval(recTimer);
  r.onstop = () => {
    recStream && recStream.getTracks().forEach(t => t.stop());
    recUI(false);
    if (!send || dur < 700 || !OPEN) return;
    const c = findC(OPEN); if (!c) return;
    const fr = new FileReader();
    fr.onload = () => {
      const b64 = String(fr.result).split(',')[1];
      const id = newId();
      const path = A.sendVoice(c.number, b64, dur, id);
      pushChat(OPEN, { me: true, voice: path, dur, time: Date.now(), id, st: 0 }); renderChat();
    };
    fr.readAsDataURL(new Blob(recChunks, { type: 'audio/webm' }));
  };
  r.stop();
}

// ---------- incoming call ----------
let IN = null;
function incoming(o) {
  IN = o;
  const c = findC(key(o.from || ''));
  const name = c ? c.name : (o.name || o.from || '');
  $('inname').textContent = name; $('inav').textContent = initial(name);
  $('inav').style.background = color(o.from || name);
  $('intype').textContent = o.video ? 'Incoming video call' : 'Incoming voice call';
  $('qr').classList.add('hide'); resetKnob();
  $('incoming').classList.remove('hide');
}
function closeIncoming() { $('incoming').classList.add('hide'); history.replaceState(null, '', location.pathname); }
function answer() {
  const o = IN; closeIncoming();
  if (o) A.join(o.room, !!o.video, o.from || '', $('inname').textContent || o.name || '');
}
function declineWith(text) {
  if (!IN) return;
  A.decline(IN.from || '', IN.room, text || '');
  if (text && IN.from) { ensureContact(IN.name, IN.from); pushChat(key(IN.from), { me: true, text, time: Date.now() }); }
  closeIncoming(); renderAll();
}
function checkHash() {
  const h = location.hash;
  if (h.startsWith('#in=')) { try { incoming(JSON.parse(decodeURIComponent(h.slice(4)))); } catch (e) {} }
}

// Swipe the green button up to answer (stops answering by accident in a pocket).
const knob = $('knob'); let y0 = null;
function resetKnob() { knob.classList.remove('drag'); knob.style.transform = ''; y0 = null; }
knob.addEventListener('pointerdown', e => { y0 = e.clientY; knob.classList.add('drag'); knob.setPointerCapture(e.pointerId); });
knob.addEventListener('pointermove', e => { if (y0 === null) return; const dy = Math.min(0, e.clientY - y0); knob.style.transform = `translateY(${Math.max(dy, -160)}px)`; });
knob.addEventListener('pointerup', e => { if (y0 === null) return; const dy = e.clientY - y0; resetKnob(); if (dy < -90) answer(); });
knob.addEventListener('pointercancel', resetKnob);

// Android back button: close the top layer first.
window.goBack = function () {
  if (!$('cfm').classList.contains('hide')) { $('cfm').classList.add('hide'); PENDING = null; return true; }
  if (!$('dlg').classList.contains('hide')) { $('dlg').classList.add('hide'); return true; }
  if (!$('qr').classList.contains('hide')) { $('qr').classList.add('hide'); return true; }
  if (OPEN) { closeChat(); return true; }
  if (!$('reg').classList.contains('hide') && (profile().number || isGuest())) { showMain(); return true; }
  if (!$('pset').classList.contains('hide') && store.get('profileDone', 0)) { $('pset').classList.add('hide'); showMain(); return true; }
  if (!$('main').classList.contains('hide') && TAB !== 'tChats') { setTab('tChats'); return true; }
  return false;
};

// ---------- wiring ----------
(() => { const st = document.createElement('style'); st.textContent = '.tk{display:inline-block;vertical-align:-1px;margin-left:4px;stroke:rgba(255,255,255,.8)}.tk.rd{stroke:#67e8f9;stroke-width:2.2}'; document.head.appendChild(st); })();
function openNewContact(num) { $('cname').value = ''; $('cnum').value = num || ''; $('cerr').textContent = ''; $('dlg').classList.remove('hide'); }
function share() { const p = profile(); A.share(`📞 Install the "Q Call" app and call me for free (video and voice).\nThen add me: ${showId(p.number)}\n\nDownload:\n${APK}`); }

$('gbtn').onclick = () => { $('rerr').textContent = ''; $('gbtn').querySelector('span').textContent = 'Opening Google…'; A.googleSignIn(); };
// Result of the Google account picker.
window.onGoogle = function (o) {
  $('gbtn').querySelector('span').textContent = 'Continue with Google';
  if (o && o.ok) { store.set('guest', 0); openProfile(true); return; }
  if (o && o.error) $('rerr').textContent = 'Sign-in did not work: ' + o.error;
};
$('q').oninput = renderChats;
$('dv').innerHTML = I.video('#f0abfc'); $('da').innerHTML = I.phone('#6ee7b7'); $('dsave').innerHTML = I.add('#fff');
$('dv').onclick = () => call($('q').value, true);
$('da').onclick = () => call($('q').value, false);
$('dsave').onclick = () => openNewContact(ident($('q').value));
$('fab').onclick = () => needLogin() || openNewContact(valid($('q').value) ? ident($('q').value) : '');
document.querySelectorAll('.nav button').forEach(b => b.onclick = () => setTab(b.dataset.tab));
$('ccancel').onclick = () => $('dlg').classList.add('hide');
$('dlg').onclick = e => { if (e.target.id === 'dlg') $('dlg').classList.add('hide'); };
$('csave').onclick = () => {
  if (isGuest()) { $('dlg').classList.add('hide'); needLogin(); return; }
  const n = $('cname').value.trim(), m = ident($('cnum').value);
  if (!n || !valid(m)) { $('cerr').textContent = 'Type a name and a full Gmail address'; return; }
  const L = contacts().filter(c => key(c.number) !== key(m));
  L.unshift({ name: n, number: m, last: Date.now() }); saveContacts(L);
  $('dlg').classList.add('hide'); $('q').value = ''; renderAll();
};
$('share').onclick = share; $('sInvite').onclick = share;
$('updB').onclick = doUpdate; $('sUpd').onclick = doUpdate; $('rUpd').onclick = doUpdate;
// Guest: look around without signing in.
$('guestbtn').onclick = () => { store.set('guest', 1); showMain(); };
$('sBat').onclick = () => A.battery && A.battery();
$('sSwitch').onclick = goLogin;
$('chback').onclick = closeChat;
$('chv').onclick = () => { const c = findC(OPEN); if (c) call(c.number, true); };
$('cha').onclick = () => { const c = findC(OPEN); if (c) call(c.number, false); };
$('msend').onclick = () => { if (rec) stopRec(true); else sendText(); };
$('mic').onclick = startRec;
$('rcancel').onclick = () => stopRec(false);
$('mtext').oninput = () => { const t = !!$('mtext').value.trim(); $('msend').classList.toggle('hide', !t); $('mic').classList.toggle('hide', t); };
$('edit').onclick = () => isGuest() ? goLogin() : openProfile(false);
$('cfmno').onclick = () => { PENDING = null; $('cfm').classList.add('hide'); resetCfm(); };
$('cfmyes').onclick = placeCall;
$('cfm').onclick = e => { if (e.target.id === 'cfm') { PENDING = null; $('cfm').classList.add('hide'); } };
$('inno').onclick = () => declineWith('');
$('inmsg').onclick = () => $('qr').classList.toggle('hide');
document.querySelectorAll('#qr button').forEach(b => {
  if (b.dataset.q) b.textContent = b.dataset.q;
  b.onclick = () => {
    if (!b.dataset.q) { const t = prompt('Your message'); if (t && t.trim()) declineWith(t.trim()); }
    else declineWith(b.dataset.q);
  };
});
window.addEventListener('hashchange', checkHash);

(function init() {
  A.setLang('en');
  const nt = document.querySelector('#reg .note'); if (nt) nt.innerHTML = 'Friends call you on your Gmail address.<br>Guest mode lets you look around; sign in to call and message.';
  $('guestbtn').querySelector('span').textContent = 'Continue as guest';
  const p = profile();
  if (p.number && p.account === 'google' && !isGuest()) { if (store.get('profileDone', 0)) showMain(); else openProfile(true); } else if (isGuest()) showMain(); else $('reg').classList.remove('hide');
  window.onInbox();
  setInterval(window.onInbox, 4000);
  checkHash();
  if (A.checkUpdate) { A.checkUpdate(); setInterval(() => A.checkUpdate(), 20 * 60000); }
  document.addEventListener('visibilitychange', () => { if (!document.hidden && A.checkUpdate && !(UPD && UPD.latest)) A.checkUpdate(); });
})();
