// Video Call app screen logic: languages, contacts, chat, calls.
const $ = id => document.getElementById(id);
const store = {
  get(k, d) { try { const v = JSON.parse(localStorage.getItem(k)); return v ?? d; } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {} }
};
// Fallback so the screens can be previewed in a normal browser.
const A = window.Android || {
  profile: () => JSON.stringify(store.get('p', {})),
  setLang: l => { const p = store.get('p', {}); p.lang = l; store.set('p', p); },
  register: (n, m) => { const p = store.get('p', {}); p.name = n; p.number = m; store.set('p', p); },
  call: (n, v) => console.log('call', n, v), join: () => console.log('join'),
  decline: () => {}, sendMsg: () => {}, inbox: () => '[]', copy: () => {}, clearNotes: () => {},
  share: t => console.log(t)
};

const APK = 'https://github.com/Abdul0952/My-app/releases/latest';
const COLORS = ['#ef4444', '#f97316', '#eab308', '#22c55e', '#14b8a6', '#3b82f6', '#8b5cf6', '#ec4899', '#0ea5e9', '#84cc16'];

const T = {
  en: {
    dir: 'ltr', welcome: 'Welcome', welcomeSub: 'Free video and voice calls with your loved ones',
    name: 'Your name', namePh: 'Type your name', phone: 'Your mobile number', start: 'Get started',
    step1: 'Name & number', step2: 'Allow permissions', step3: 'Start calling',
    regNote: 'Your number is your ID. If asked about battery, tap Allow so calls ring even when the app is closed.',
    hello: 'Assalamu alaikum 👋', dial: 'Dial a number', video: 'Video', audio: 'Voice',
    contacts: 'My contacts', newContact: 'New contact',
    empty: 'No contacts yet.<br>Tap "New contact" to save a name and number.',
    invite: 'Send the app to friends', inviteNote: 'The person you call needs this app too, registered with their own number.',
    cname: 'Name', cnamePh: 'e.g. Mom', number: 'Number', cancel: 'Back', save: 'Save',
    needName: 'Please type your name', needPhone: 'Please type the full mobile number', own: 'This is your own number',
    needBoth: 'Type a name and the full number', delQ: 'Delete {n}?',
    vin: 'Incoming video call…', ain: 'Incoming voice call…', decline: 'Decline', answer: 'Answer',
    replyMsg: 'Reply with a message', q1: "I'll call you back in a bit", q2: "I'm busy right now, please text me",
    q3: "I'm in a meeting, I'll call later", q4: '✏️ Write your own…', typeMsg: 'Type a message',
    noMsgs: 'No messages yet. Say salaam! 👋', missedV: 'Missed video call', missedA: 'Missed voice call',
    inV: 'Incoming video call', inA: 'Incoming voice call', outV: 'Outgoing video call', outA: 'Outgoing voice call',
    you: 'You', writePrompt: 'Your message',
    share: '📞 Install the "Video Call" app and call me for free (video and voice).\nMy number: {p}\n\nDownload:\n{u}'
  },
  ar: {
    dir: 'rtl', welcome: 'أهلاً وسهلاً', welcomeSub: 'مكالمات فيديو وصوت مجانية مع أحبائك',
    name: 'اسمك', namePh: 'اكتب اسمك', phone: 'رقم جوالك', start: 'ابدأ',
    step1: 'الاسم والرقم', step2: 'منح الأذونات', step3: 'ابدأ الاتصال',
    regNote: 'رقمك هو هويتك في التطبيق. عند طلب إذن البطارية اضغط «سماح» حتى يرن الهاتف والتطبيق مغلق.',
    hello: 'السلام عليكم 👋', dial: 'اتصل برقم', video: 'فيديو', audio: 'صوت',
    contacts: 'جهات الاتصال', newContact: 'جهة اتصال جديدة',
    empty: 'لا توجد جهات اتصال بعد.<br>اضغط «جهة اتصال جديدة» لحفظ اسم ورقم.',
    invite: 'أرسل التطبيق للأصدقاء', inviteNote: 'يجب أن يكون التطبيق مثبتاً لدى من تتصل به ومسجلاً برقمه.',
    cname: 'الاسم', cnamePh: 'مثلاً: أمي', number: 'الرقم', cancel: 'رجوع', save: 'حفظ',
    needName: 'اكتب اسمك', needPhone: 'اكتب رقم الجوال كاملاً', own: 'هذا رقمك أنت',
    needBoth: 'اكتب الاسم والرقم كاملاً', delQ: 'حذف {n}؟',
    vin: 'مكالمة فيديو واردة…', ain: 'مكالمة صوتية واردة…', decline: 'رفض', answer: 'رد',
    replyMsg: 'الرد برسالة', q1: 'سأتصل بك بعد قليل', q2: 'أنا مشغول الآن، راسلني',
    q3: 'أنا في اجتماع، سأتصل لاحقاً', q4: '✏️ اكتب رسالتك…', typeMsg: 'اكتب رسالة',
    noMsgs: 'لا توجد رسائل بعد. ألقِ السلام! 👋', missedV: 'مكالمة فيديو فائتة', missedA: 'مكالمة صوتية فائتة',
    inV: 'مكالمة فيديو واردة', inA: 'مكالمة صوتية واردة', outV: 'مكالمة فيديو صادرة', outA: 'مكالمة صوتية صادرة',
    you: 'أنت', writePrompt: 'رسالتك',
    share: '📞 ثبّت تطبيق «مكالمة فيديو» واتصل بي مجاناً (فيديو وصوت).\nرقمي: {p}\n\nالتحميل:\n{u}'
  },
  ur: {
    dir: 'rtl', welcome: 'خوش آمدید', welcomeSub: 'اپنوں سے مفت ویڈیو اور آڈیو کال کریں',
    name: 'آپ کا نام', namePh: 'اپنا نام لکھیں', phone: 'آپ کا موبائل نمبر', start: 'شروع کریں',
    step1: 'نام اور نمبر', step2: 'اجازتیں دیں', step3: 'کال کریں',
    regNote: 'یہی نمبر آپ کی پہچان ہوگا۔ "بیٹری" کی اجازت مانگی جائے تو Allow دبائیں تاکہ ایپ بند ہونے پر بھی گھنٹی بجے۔',
    hello: 'السلام علیکم 👋', dial: 'نمبر ملائیں', video: 'ویڈیو', audio: 'آڈیو',
    contacts: 'میرے رابطے', newContact: 'نیا رابطہ',
    empty: 'ابھی کوئی رابطہ نہیں۔<br>"نیا رابطہ" دبا کر نام اور نمبر محفوظ کریں۔',
    invite: 'ایپ دوستوں کو بھیجیں', inviteNote: 'جسے کال کرنی ہے، اس کے فون میں بھی یہ ایپ ہو اور اس نے اپنے نمبر سے رجسٹر کیا ہو۔',
    cname: 'نام', cnamePh: 'مثلاً امی جان', number: 'نمبر', cancel: 'واپس', save: 'محفوظ کریں',
    needName: 'اپنا نام لکھیں', needPhone: 'پورا موبائل نمبر لکھیں', own: 'یہ آپ کا اپنا نمبر ہے',
    needBoth: 'نام اور پورا نمبر لکھیں', delQ: '{n} کو ہٹا دیں؟',
    vin: 'ویڈیو کال آ رہی ہے…', ain: 'آڈیو کال آ رہی ہے…', decline: 'مسترد', answer: 'اٹھائیں',
    replyMsg: 'میسج سے جواب دیں', q1: 'تھوڑی دیر میں کال کرتا ہوں', q2: 'ابھی مصروف ہوں، میسج کر دیں',
    q3: 'میٹنگ میں ہوں، بعد میں بات کرتا ہوں', q4: '✏️ اپنا میسج لکھیں…', typeMsg: 'میسج لکھیں',
    noMsgs: 'ابھی کوئی میسج نہیں۔ سلام کریں! 👋', missedV: 'مسڈ ویڈیو کال', missedA: 'مسڈ آڈیو کال',
    inV: 'آنے والی ویڈیو کال', inA: 'آنے والی آڈیو کال', outV: 'کی گئی ویڈیو کال', outA: 'کی گئی آڈیو کال',
    you: 'آپ', writePrompt: 'اپنا میسج',
    share: '📞 "ویڈیو کال" ایپ انسٹال کریں، پھر مجھے فری ویڈیو اور آڈیو کال کریں۔\nمیرا نمبر: {p}\n\nایپ یہاں سے ڈاؤن لوڈ کریں:\n{u}'
  }
};

let LANG = 'ur';
const tr = k => (T[LANG] && T[LANG][k]) || T.en[k] || k;
const digits = s => (s || '').replace(/[^0-9]/g, '');
const key = s => { const d = digits(s); return d.length > 9 ? d.slice(-9) : d; };
const color = s => { let h = 0; for (const ch of String(s)) h = (h * 31 + ch.charCodeAt(0)) >>> 0; return COLORS[h % COLORS.length]; };
const initial = s => ((s || '?').trim().charAt(0) || '?');
const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const profile = () => { try { return JSON.parse(A.profile()); } catch (e) { return {}; } };
const time = ms => { const d = new Date(ms); return d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' }); };

function applyLang(l) {
  LANG = T[l] ? l : 'ur';
  A.setLang(LANG);
  store.set('lang', LANG);
  document.documentElement.lang = LANG;
  document.documentElement.dir = T[LANG].dir;
  document.querySelectorAll('[data-t]').forEach(e => e.innerHTML = tr(e.dataset.t));
  document.querySelectorAll('[data-ph]').forEach(e => e.placeholder = tr(e.dataset.ph));
  document.querySelectorAll('[data-q]').forEach(e => e.textContent = tr(e.dataset.q));
  document.querySelectorAll('.lg').forEach(b => b.classList.toggle('on', b.dataset.l === LANG));
  if (!$('home').classList.contains('hide')) renderHome();
  if (OPEN) renderChat();
}

// ---------- contacts & chats ----------
const contacts = () => store.get('contacts', []);
const saveContacts = L => store.set('contacts', L);
const chatOf = k => store.get('chat:' + k, []);
function pushChat(k, item) {
  const c = chatOf(k); c.push(item); while (c.length > 300) c.shift(); store.set('chat:' + k, c);
  const L = contacts(); const i = L.findIndex(x => key(x.number) === k);
  if (i >= 0) { L[i].last = item.time; saveContacts(L); }
}
function ensureContact(name, number) {
  const L = contacts(); const k = key(number);
  if (!k || L.some(x => key(x.number) === k)) return;
  L.unshift({ name: name || number, number: digits(number), last: Date.now() }); saveContacts(L);
}
const unread = () => store.get('unread', {});
function bumpUnread(k) { if (OPEN === k) return; const u = unread(); u[k] = (u[k] || 0) + 1; store.set('unread', u); }

function preview(k) {
  const c = chatOf(k); if (!c.length) return '';
  const m = c[c.length - 1];
  return m.sys ? tr(m.sys) : (m.me ? tr('you') + ': ' : '') + m.text;
}

const IC_V = '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#16a34a" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="14" height="12" rx="3"/><path d="M16 10l6-3v10l-6-3z"/></svg>';
const IC_A = '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/></svg>';
const IC_D = '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#b0bab5" stroke-width="2.2" stroke-linecap="round"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/></svg>';
const EMPTY_SVG = '<svg width="90" height="70" viewBox="0 0 90 70" fill="none"><circle cx="32" cy="24" r="12" fill="#d7efe2"/><circle cx="60" cy="28" r="10" fill="#e5edff"/><path d="M12 62c3-12 11-18 20-18s17 6 20 18" fill="#d7efe2"/><path d="M44 62c2-9 8-14 16-14s14 5 16 14" fill="#e5edff"/></svg>';

function show(id) { ['reg', 'home'].forEach(x => $(x).classList.toggle('hide', x !== id)); }

function renderHome() {
  const p = profile();
  $('mename').textContent = p.name || ''; $('menum').textContent = p.number || ''; $('meav').textContent = initial(p.name);
  const L = contacts().sort((a, b) => (b.last || 0) - (a.last || 0));
  const U = unread();
  $('list').innerHTML = L.length ? L.map(c => {
    const k = key(c.number), n = U[k] || 0;
    return `<div class="c" data-open="${k}"><div class="av" style="background:${color(c.number)}">${esc(initial(c.name))}</div>
      <div class="n"><b>${esc(c.name)}</b><small>${esc(preview(k) || c.number)}</small></div>
      ${n ? `<span class="badge">${n}</span>` : ''}
      <button class="cb v" data-call="${k}" data-v="1" aria-label="video">${IC_V}</button>
      <button class="cb a" data-call="${k}" data-v="0" aria-label="audio">${IC_A}</button>
      <button class="cb d" data-del="${k}" aria-label="delete">${IC_D}</button></div>`;
  }).join('') : `<div class="empty">${EMPTY_SVG}${tr('empty')}</div>`;
  document.querySelectorAll('[data-open]').forEach(e => e.onclick = ev => { if (!ev.target.closest('button')) openChat(e.dataset.open); });
  document.querySelectorAll('[data-call]').forEach(b => b.onclick = () => { const c = contacts().find(x => key(x.number) === b.dataset.call); if (c) call(c.number, b.dataset.v === '1'); });
  document.querySelectorAll('[data-del]').forEach(b => b.onclick = () => {
    const L2 = contacts(); const i = L2.findIndex(x => key(x.number) === b.dataset.del);
    if (i >= 0 && confirm(tr('delQ').replace('{n}', L2[i].name))) { L2.splice(i, 1); saveContacts(L2); renderHome(); }
  });
  show('home');
}

function call(num, video) {
  const p = profile();
  if (key(num).length < 9) { $('derr').textContent = tr('needPhone'); return; }
  if (key(num) === key(p.number)) { $('derr').textContent = tr('own'); return; }
  $('derr').textContent = '';
  const k = key(num);
  ensureContact('', num);
  pushChat(k, { sys: video ? 'outV' : 'outA', time: Date.now() });
  A.call(digits(num), video);
}

// ---------- chat ----------
let OPEN = null;
function openChat(k) {
  OPEN = k; const u = unread(); delete u[k]; store.set('unread', u); A.clearNotes();
  $('chat').classList.remove('hide'); renderChat(); setTimeout(() => $('mtext').focus(), 50);
}
function closeChat() { OPEN = null; $('chat').classList.add('hide'); renderHome(); }
function renderChat() {
  const c = contacts().find(x => key(x.number) === OPEN) || { name: OPEN, number: OPEN };
  $('chname').textContent = c.name; $('chnum').textContent = c.number;
  $('chav').textContent = initial(c.name); $('chav').style.background = color(c.number);
  const M = chatOf(OPEN);
  $('msgs').innerHTML = M.length ? M.map(m => m.sys
    ? `<div class="sys">${m.sys.startsWith('missed') ? '⚠️' : '📞'} ${esc(tr(m.sys))} · ${time(m.time)}</div>`
    : `<div class="m ${m.me ? 'me' : 'them'}">${esc(m.text).replace(/\n/g, '<br>')}<time>${time(m.time)}</time></div>`).join('')
    : `<div class="sys">${tr('noMsgs')}</div>`;
  $('msgs').scrollTop = 1e9;
}
function sendText() {
  const t = $('mtext').value.trim(); if (!t || !OPEN) return;
  const c = contacts().find(x => key(x.number) === OPEN); if (!c) return;
  A.sendMsg(c.number, t);
  pushChat(OPEN, { me: true, text: t, time: Date.now() });
  $('mtext').value = ''; renderChat();
}

// Messages and calls received by the background service.
window.onInbox = function () {
  let items = [];
  try { items = JSON.parse(A.inbox()); } catch (e) {}
  if (!items.length) return;
  items.forEach(e => {
    const k = key(e.number); if (!k) return;
    ensureContact(e.name, e.number);
    if (e.kind === 'msg') { pushChat(k, { me: false, text: e.text, time: e.time || Date.now() }); bumpUnread(k); }
    else if (e.kind === 'missed') { pushChat(k, { sys: e.video ? 'missedV' : 'missedA', time: e.time || Date.now() }); bumpUnread(k); }
    else if (e.kind === 'in') { pushChat(k, { sys: e.video ? 'inV' : 'inA', time: e.time || Date.now() }); }
  });
  if (OPEN) renderChat();
  if (!$('home').classList.contains('hide')) renderHome();
};

// ---------- incoming call ----------
let IN = null;
function incoming(o) {
  IN = o; $('inname').textContent = o.name || ''; $('inav').textContent = initial(o.name);
  $('inav').style.background = color(o.from || o.name);
  $('intype').textContent = o.video ? tr('vin') : tr('ain');
  $('qr').classList.add('hide');
  $('incoming').classList.remove('hide');
}
function closeIncoming() { $('incoming').classList.add('hide'); history.replaceState(null, '', location.pathname); }
function declineWith(text) {
  if (!IN) return;
  A.decline(IN.from || '', IN.room, text || '');
  if (text && IN.from) { ensureContact(IN.name, IN.from); pushChat(key(IN.from), { me: true, text, time: Date.now() }); }
  closeIncoming(); if (!$('home').classList.contains('hide')) renderHome();
}
function checkHash() {
  const h = location.hash;
  if (h.startsWith('#in=')) { try { incoming(JSON.parse(decodeURIComponent(h.slice(4)))); } catch (e) {} }
}

// Android back button: close chat / sheets first.
window.goBack = function () {
  if (!$('dlg').classList.contains('hide')) { $('dlg').classList.add('hide'); return true; }
  if (!$('qr').classList.contains('hide')) { $('qr').classList.add('hide'); return true; }
  if (OPEN) { closeChat(); return true; }
  if (!$('reg').classList.contains('hide') && profile().number) { renderHome(); return true; }
  return false;
};

// ---------- wiring ----------
document.querySelectorAll('.lg').forEach(b => b.onclick = () => applyLang(b.dataset.l));
$('rbtn').onclick = () => {
  const n = $('rname').value.trim(), m = digits($('rnum').value);
  if (!n) { $('rerr').textContent = tr('needName'); return; }
  if (m.length < 10) { $('rerr').textContent = tr('needPhone'); return; }
  $('rerr').textContent = ''; A.register(n, m); renderHome();
};
$('dv').onclick = () => call($('dial').value, true);
$('da').onclick = () => call($('dial').value, false);
$('addc').onclick = () => { $('cname').value = ''; $('cnum').value = $('dial').value; $('cerr').textContent = ''; $('dlg').classList.remove('hide'); };
$('ccancel').onclick = () => $('dlg').classList.add('hide');
$('dlg').onclick = e => { if (e.target.id === 'dlg') $('dlg').classList.add('hide'); };
$('csave').onclick = () => {
  const n = $('cname').value.trim(), m = digits($('cnum').value);
  if (!n || m.length < 10) { $('cerr').textContent = tr('needBoth'); return; }
  const L = contacts().filter(c => key(c.number) !== key(m));
  L.unshift({ name: n, number: m, last: Date.now() }); saveContacts(L);
  $('dlg').classList.add('hide'); renderHome();
};
$('inv').onclick = () => { const p = profile(); A.share(tr('share').replace('{p}', p.number || '').replace('{u}', APK)); };
$('edit').onclick = () => { const p = profile(); $('rname').value = p.name || ''; $('rnum').value = p.number || ''; show('reg'); };
$('chback').onclick = closeChat;
$('chv').onclick = () => { const c = contacts().find(x => key(x.number) === OPEN); if (c) call(c.number, true); };
$('cha').onclick = () => { const c = contacts().find(x => key(x.number) === OPEN); if (c) call(c.number, false); };
$('msend').onclick = sendText;
$('inyes').onclick = () => { const o = IN; closeIncoming(); if (o) A.join(o.room, !!o.video, o.from || ''); };
$('inno').onclick = () => declineWith('');
$('inmsg').onclick = () => $('qr').classList.toggle('hide');
document.querySelectorAll('[data-q]').forEach(b => b.onclick = () => {
  if (b.dataset.q === 'q4') { const t = prompt(tr('writePrompt')); if (t && t.trim()) declineWith(t.trim()); }
  else declineWith(tr(b.dataset.q));
});
window.addEventListener('hashchange', checkHash);

(function init() {
  const p = profile();
  let l = p.lang || store.get('lang', '');
  if (!l) { const n = (navigator.language || '').slice(0, 2); l = n === 'ar' ? 'ar' : n === 'en' ? 'en' : 'ur'; }
  applyLang(l);
  if (p.number) renderHome(); else show('reg');
  window.onInbox();
  setInterval(window.onInbox, 4000);
  checkHash();
})();
