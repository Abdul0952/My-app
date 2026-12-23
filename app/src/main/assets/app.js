// AQ Plan — businesses with contact lists: call, WhatsApp, response, comment, OK.
const $ = id => document.getElementById(id);
const store = {
  get(k, d) { try { const v = JSON.parse(localStorage.getItem(k)); return v ?? d; } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) { alert('Phone storage is full'); } }
};
const A = window.Android || {
  profile: () => JSON.stringify(store.get('p', {})), version: () => 'web', setName: n => { const p = store.get('p', {}); p.name = n; store.set('p', p); },
  googleSignIn: () => { store.set('p', { name: 'Test', email: 'test', account: 'google' }); setTimeout(() => onGoogle({ ok: true, email: 'test' }), 200); },
  signOut: () => store.set('p', {}), checkUpdate: () => {}, installUpdate: () => {},
  asset: p => { const x = new XMLHttpRequest(); x.open('GET', p, false); try { x.send(); return x.responseText; } catch (e) { return ''; } },
  open: u => window.open(u), saveFile: (n, t) => console.log(n, t.length), pickFile: () => {}, share: t => console.log(t), copy: () => {}, toast: t => console.log(t)
};
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const prof = () => { try { return JSON.parse(A.profile()) || {}; } catch (e) { return {}; } };
const today = () => new Date().toISOString().slice(0, 10);
const fmt = t => { if (!t) return ''; const d = new Date(t); return d.getDate() + '/' + (d.getMonth() + 1); };
const RESP = ['Interested', 'Not interested', 'Call back', 'No answer', 'Booked'];
const I = {
  phone: c => `<svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"/></svg>`,
  wa: c => `<svg width="20" height="20" viewBox="0 0 24 24" fill="${c}"><path d="M12 2a10 10 0 0 0-8.6 15.1L2 22l5-1.3A10 10 0 1 0 12 2zm0 18.2c-1.5 0-3-.4-4.2-1.2l-.3-.2-3 .8.8-2.9-.2-.3A8.2 8.2 0 1 1 12 20.2zm4.5-6.1c-.2-.1-1.5-.7-1.7-.8-.2-.1-.4-.1-.6.1l-.8 1c-.1.2-.3.2-.5.1a6.7 6.7 0 0 1-3.3-2.9c-.2-.4.2-.4.7-1.3.1-.2 0-.3 0-.4l-.8-1.8c-.2-.5-.4-.4-.6-.4h-.5a1 1 0 0 0-.7.3 3 3 0 0 0-.9 2.2c0 1.3.9 2.5 1 2.7.1.2 1.8 2.8 4.4 3.9 1.6.7 2.3.8 3.1.6.5-.1 1.5-.6 1.7-1.2.2-.6.2-1.1.2-1.2-.1-.1-.3-.2-.6-.3z"/></svg>`,
  mail: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/></svg>`,
  web: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></svg>`,
  pin: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s7-6.3 7-12a7 7 0 0 0-14 0c0 5.7 7 12 7 12z"/><circle cx="12" cy="10" r="2.5"/></svg>`,
  biz: `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="7" width="18" height="13" rx="2"/><path d="M8 7V5a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2M3 13h18"/></svg>`
};

// ---------- data ----------
// A business: {id, name, builtin?, msg?}. Rows of built-in lists come from the app; others are saved here.
// State per row: {c: called time, w: WhatsApp time, ok: time, r: response, cm: comment, f: follow-up date}
let BIZ = store.get('biz', null);
if (!BIZ) { BIZ = [{ id: 'travel', name: 'Travel Agents', builtin: 'travel' }]; store.set('biz', BIZ); }
const saveBiz = () => store.set('biz', BIZ);
const CACHE = {};
function rowsOf(b) {
  if (CACHE[b.id]) return CACHE[b.id];
  let R = [];
  if (b.builtin === 'travel') {
    for (let i = 1; i <= 40; i++) {
      const t = A.asset('data/travel' + i + '.tsv'); if (!t) break;
      const L = t.split('\n'); const H = i === 1 ? L.shift().split('\t') : null;
      if (H) rowsOf.H = H;
      L.forEach(l => { if (!l.trim()) return; const v = l.split('\t'), o = {}; rowsOf.H.forEach((k, j) => { if (v[j]) o[k] = v[j]; }); R.push({ id: o.id, name: o.n, short: o.s || o.n, city: o.c, phone: o.p, email: o.e, land: o.t === 'L', umrah: o.u === '1', web: o.w, rating: o.rt, reviews: o.rv, map: o.m, group: (o.id || '').split('-')[0] }); });
    }
  } else R = store.get('rows_' + b.id, []);
  return CACHE[b.id] = R;
}
const stOf = b => store.get('st_' + b.id, {});
const saveSt = (b, S) => store.set('st_' + b.id, S);

// ---------- WhatsApp message ----------
const BODY = [
  ['ہم عمرہ ایجنٹوں کو مکہ و مدینہ کے ہوٹل، عمرہ ویزا اور ٹرانسپورٹ B2B ریٹ پر دیتے ہیں۔ آپ کا اگلا گروپ کب جا رہا ہے؟', 'We provide Makkah & Madinah hotels, Umrah visa and transport to agents at B2B rates. When is your next group?'],
  ['اگر آپ کو عمرہ گروپ کے لیے مکہ یا مدینہ کے ہوٹل، ویزا یا ٹرانسپورٹ چاہیے تو ہم اچھے B2B ریٹ دے سکتے ہیں۔ کیا میں تفصیل بھیجوں؟', 'If you need Makkah or Madinah hotels, visa or transport for your Umrah groups, we can offer good B2B rates. Shall I share details?'],
  ['ہم صرف ایجنٹوں کے ساتھ کام کرتے ہیں: ہوٹل HCN کے ساتھ، عمرہ ویزا اور ٹرانسپورٹ۔ کیا آنے والے دنوں میں آپ کا کوئی گروپ ہے؟', 'We work only with agents: hotels with HCN, Umrah visa and transport. Do you have any groups coming up?'],
  ['ہم مکہ و مدینہ کے ہوٹل 1 سے 2 دن کی آپشن ڈیٹ کے ساتھ دیتے ہیں، اور ادائیگی ریال یا روپے میں ہو سکتی ہے۔ دلچسپی ہو تو بتائیں۔', 'We offer Makkah & Madinah hotels with a 1–2 day option date, and payment can be in SAR or PKR. Let me know if you are interested.'],
  ['عمرہ کے ہوٹل، ویزا اور ٹرانسپورٹ کے B2B ریٹ کے لیے ہمیں یاد رکھیں۔ آپ عموماً کس مہینے زیادہ گروپ بھیجتے ہیں؟', 'Keep us in mind for B2B rates on Umrah hotels, visa and transport. Which months do you usually send most groups?']
];
function message(b, r, i) {
  const n = r.short || r.name || '';
  if (b.msg) return b.msg.split('{name}').join(n);
  if (b.builtin !== 'travel') return 'Assalam o Alaikum ' + n;
  const x = BODY[i % 5];
  return `السلام علیکم ${n}\nمیں عبدالقدوس، مدینہ منورہ سے، الشیخ ریزرویشن کی طرف سے۔\n${x[0]}\n\nAssalam o Alaikum ${n}\nI am Abdul Quddus from Madinah, Al Sheikh Reservation.\n${x[1]}`;
}
// Ready messages for travel agents, each in Urdu, Roman Urdu and English. {n} = agency name.
const MSG_LANGS = [['ur', 'اردو'], ['ro', 'Roman'], ['en', 'English']];
const READY = [
  ['Group invite', {
    ur: `آپ کی آسانی کے لیے میں الشیخ ریزرویشن کی ٹیم کے ساتھ {n} کا ایک الگ واٹس ایپ گروپ بنا دیتا ہوں۔ ہوٹل، ویزا یا ٹرانسپورٹ کا جو بھی ریٹ یا تفصیل چاہیے، ہماری ٹیم وہیں فوراً بتا دے گی۔ گروپ بنا دوں؟`,
    ro: `Aap ki aasani ke liye main Al Sheikh Reservation ki team ke saath {n} ka ek alag WhatsApp group bana deta hoon. Hotel, visa ya transport ka jo bhi rate ya tafseel chahiye, hamari team wahin foran bata degi. Group bana doon?`,
    en: `JazakAllah! Shall I create a WhatsApp group for {n} with the Al Sheikh Reservation team? Our team will share all rates and details for hotels, visa and transport there.`
  }],
  ['Ask for rate details', {
    ur: `جی ضرور، میں آپ کو بہترین ریٹ سینڈ کرتا ہوں۔ بس یہ تفصیل بھیج دیں:\n\n1. مکہ، مدینہ یا دونوں؟\n2. چیک اِن اور چیک آؤٹ کی تاریخیں\n3. کتنے کمرے، اور کس قسم کے (ڈبل، ٹرپل یا کواڈ)؟\n4. کوئی خاص ہوٹل چاہیے تو اس کا نام بتا دیں۔ ورنہ بتائیں کہ حرم کے قریب چاہیے یا بجٹ ہوٹل\n5. کیا عمرہ ویزا یا ٹرانسپورٹ بھی چاہیے؟`,
    ro: `Ji zaroor, main aap ko best rate send krta hoon. Bas ye details bhej dein:\n\n1. Makkah, Madinah ya dono?\n2. Check-in aur check-out ki dates\n3. Kitne rooms, aur kis type ke (double, triple ya quad)?\n4. Koi specific hotel chahiye to us ka naam bata dein. Warna batayein Haram ke qareeb chahiye ya budget hotel\n5. Kya Umrah visa ya transport bhi chahiye?`,
    en: `Sure, I will get you the best rate. Please share:\n\n1. Makkah, Madinah or both?\n2. Check-in and check-out dates\n3. Number of rooms and type (double, triple or quad)\n4. If you need a specific hotel, please share its name. Otherwise, let me know if you prefer near the Haram or a budget hotel\n5. Do you also need Umrah visa or transport?`
  }],
  ['About Al Sheikh Reservation', {
    ur: `السلام علیکم ورحمۃ اللہ وبرکاتہ\nمحترم {n}،\n\nالشیخ ریزرویشن کا تعارف:\nہم ایک B2B کمپنی ہیں جو پاکستان کے عمرہ اور ٹریول ایجنٹوں کو سعودی عرب کی سروسز دیتی ہے، ہمارے دفاتر مدینہ اور کراچی میں ہیں۔ ہم صرف ایجنٹوں کے ساتھ کام کرتے ہیں اور آپ کے مسافروں سے کبھی رابطہ نہیں کرتے۔\n\nہماری سروسز:\n🏨 مکہ اور مدینہ کے ہوٹل، حرم کے قریب سے لے کر بجٹ تک\n🛂 ہمارے مجاز پارٹنر کے ذریعے عمرہ ویزا\n🚐 ٹرانسپورٹ (اسٹاریا، ہائی ایس، بسیں): ایئرپورٹ، مکہ–مدینہ، زیارات\n\nبکنگ کا طریقہ:\n✅ ہر بکنگ کے ساتھ HCN (ہوٹل کنفرمیشن نمبر)، جس کی ہوٹل سے تصدیق کی جا سکتی ہے\n✅ مسافروں سے کنفرم کرنے کے لیے 1–2 دن کی آپشن ڈیٹ\n✅ آپشن ڈیٹ کے اندر 500–1,000 ریال ڈپازٹ، باقی رقم چیک اِن سے 2 دن پہلے\n✅ ادائیگی ریال یا پاکستانی روپے میں\n✅ مدینہ میں ہماری ٹیم قیام کے دوران آپ کے مسافروں کی مدد کرتی ہے\n\nآپ کا اگلا گروپ کب جا رہا ہے؟ تاریخیں اور کمروں کی تفصیل بھیج دیں، میں ریٹ بھیج دیتا ہوں۔\n\nعبدالقدوس\nبزنس ڈویلپمنٹ مینیجر – پاکستان\nالشیخ ریزرویشن`,
    ro: `Assalam o Alaikum wa Rahmatullahi wa Barakatuh\nMohtaram {n},\n\nAl Sheikh Reservation ka taaruf:\nHum ek B2B company hain jo Pakistan ke Umrah aur travel agents ko Saudi services deti hai, hamare offices Madinah aur Karachi mein hain. Hum sirf agents ke saath kaam karte hain aur aap ke passengers se kabhi rabta nahin karte.\n\nHamari services:\n🏨 Makkah aur Madinah ke hotels, Haram ke qareeb se le kar budget tak\n🛂 Hamare authorized partner ke zariye Umrah visa\n🚐 Transport (Staria, Hiace, buses): airport, Makkah–Madinah, ziyarat\n\nBooking ka tareeqa:\n✅ Har booking ke saath HCN (Hotel Confirmation Number), jis ki hotel se tasdeeq ki ja sakti hai\n✅ Passengers se confirm karne ke liye 1–2 din ki option date\n✅ Option date ke andar SAR 500–1,000 deposit, baqi raqam check-in se 2 din pehle\n✅ Payment SAR ya PKR mein\n✅ Madinah mein hamari team qayam ke dauran aap ke passengers ki madad karti hai\n\nAap ka agla group kab ja raha hai? Dates aur rooms ki tafseel bhej dein, main rates bhej deta hoon.\n\nAbdul Quddus\nBusiness Development Manager – Pakistan\nAl Sheikh Reservation`,
    en: `السلام عليكم ورحمة الله وبركاته\nDear {n},\n\nAbout Al Sheikh Reservation:\nWe are a B2B company providing Saudi services to Umrah and travel agents in Pakistan, with offices in Madinah and Karachi. We work only with agents and never contact your passengers.\n\nOur services:\n🏨 Makkah & Madinah hotels, from near the Haram to budget\n🛂 Umrah visa through our authorized partner\n🚐 Transport (Staria, Hiace, buses): airport, Makkah–Madinah, ziyarat\n\nHow booking works:\n✅ HCN (Hotel Confirmation Number) with every booking, verifiable with the hotel\n✅ Option date of 1–2 days to confirm with your passengers\n✅ Deposit of SAR 500–1,000 within the option date; balance 2 days before check-in\n✅ Pay in SAR or PKR\n✅ Our Madinah team supports your passengers during their stay\n\nWhen is your next group? Send the dates and rooms, and I will share the rates.\n\nAbdul Quddus\nBusiness Development Manager – Pakistan\nAl Sheikh Reservation`
  }]
];
function templates(b, r, i) {
  const n = r.short || r.name || '';
  const T = [['First message', message(b, r, i)]];
  if (b.builtin !== 'travel') return T;
  const L = store.get('mlang', 'ur');
  READY.forEach(m => T.push([m[0], (m[1][L] || m[1].ur).split('{n}').join(n)]));
  return T;
}
function waNum(p) { let d = (p || '').replace(/\D/g, ''); if (d.startsWith('00')) d = d.slice(2); if (d.startsWith('0')) d = '92' + d.slice(1); return d; }

// ---------- screens ----------
let CUR = null, FIL = { s: 'all', city: '', group: '', umrah: 0 }, SHOWN = 80;
function show(id) { ['login', 'home', 'biz'].forEach(s => $(s).classList.toggle('hide', s !== id)); }
function setAv(el, name, photo) {
  el.textContent = (name || '?').trim().charAt(0).toUpperCase();
  if (photo) { el.classList.add('photo'); el.style.background = `url("${photo}")`; } else { el.classList.remove('photo'); el.style.background = ''; }
}
// Only the owner's Google accounts can use the app (checked in the app's native code).
function allowed() { const p = prof(); return p.account === 'google' && (A.allowed ? A.allowed() : true); }

function goHome() {
  CUR = null; show('home'); const p = prof();
  $('hname').textContent = p.name || 'B2B'; setAv($('hav'), p.name, p.photo);
  $('blist').innerHTML = BIZ.map((b, i) => {
    const R = rowsOf(b), S = stOf(b); const ok = Object.values(S).filter(s => s.ok).length, act = Object.values(S).filter(s => s.c || s.w).length;
    const pc = R.length ? Math.round(ok * 100 / R.length) : 0;
    return `<div class="bcard glass" data-i="${i}"><div class="ic">${I.biz}</div><div class="t"><b>${esc(b.name)}</b><small>${R.length} contacts · ${act} contacted · ${ok} OK</small><div class="bar"><i style="width:${pc}%"></i></div></div></div>`;
  }).join('');
  document.querySelectorAll('.bcard').forEach(c => c.onclick = () => openBiz(BIZ[+c.dataset.i]));
}

function openBiz(b) {
  CUR = b; FIL = { s: 'todo', city: '', group: '', umrah: 0 }; SHOWN = 80; $('q').value = '';
  show('biz'); $('btitle').textContent = b.name;
  const R = rowsOf(b);
  const cities = [...new Set(R.map(r => r.city).filter(Boolean))].sort();
  const groups = [...new Set(R.map(r => r.group).filter(Boolean))];
  const chips = [['todo', 'To do'], ['all', 'All'], ['new', 'Not contacted'], ['c', 'Called'], ['w', 'WhatsApp'], ['open', 'Not OK'], ['ok', 'OK'], ['f', 'Follow-up'], ['ng', 'Interested, no group'], ['g', 'Group made']];
  $('fl').innerHTML = chips.map(c => `<button class="chip${c[0] === 'todo' ? ' on' : ''}" data-s="${c[0]}">${c[1]}</button>`).join('')
    + (b.builtin === 'travel' ? '<button class="chip" id="fum">Umrah</button>' : '')
    + (cities.length > 1 ? `<select id="fcity"><option value="">All cities</option>${cities.map(c => `<option>${esc(c)}</option>`).join('')}</select>` : '')
    + (groups.length > 1 ? `<select id="fgrp"><option value="">All groups</option>${groups.map(c => `<option>${esc(c)}</option>`).join('')}</select>` : '');
  document.querySelectorAll('#fl .chip[data-s]').forEach(c => c.onclick = () => { document.querySelectorAll('#fl .chip[data-s]').forEach(x => x.classList.remove('on')); c.classList.add('on'); FIL.s = c.dataset.s; SHOWN = 80; renderRows(); });
  if ($('fum')) $('fum').onclick = () => { FIL.umrah = !FIL.umrah; $('fum').classList.toggle('on', FIL.umrah); SHOWN = 80; renderRows(); };
  if ($('fcity')) $('fcity').onchange = e => { FIL.city = e.target.value; SHOWN = 80; renderRows(); };
  if ($('fgrp')) $('fgrp').onchange = e => { FIL.group = e.target.value; SHOWN = 80; renderRows(); };
  renderRows();
}

function filtered() {
  const R = rowsOf(CUR), S = stOf(CUR), q = $('q').value.trim().toLowerCase(), qd = q.replace(/\D/g, '');
  return R.map((r, i) => [r, i, S[r.id] || {}]).filter(([r, i, s]) => {
    if (FIL.city && r.city !== FIL.city) return false;
    if (FIL.group && r.group !== FIL.group) return false;
    if (FIL.umrah && !r.umrah) return false;
    const f = FIL.s;
    if (f === 'todo' && s.ok) return false;
    if (f === 'ng' && !(s.r === 'Interested' && !s.g)) return false;
    if (f === 'g' && !s.g) return false;
    if (f === 'new' && (s.c || s.w || s.ok)) return false;
    if (f === 'c' && !s.c) return false;
    if (f === 'w' && !s.w) return false;
    if (f === 'open' && (s.ok || !(s.c || s.w))) return false;
    if (f === 'ok' && !s.ok) return false;
    if (f === 'f' && !(s.f && !s.ok)) return false;
    if (q) { const h = ((r.name || '') + ' ' + (r.id || '') + ' ' + (r.city || '') + ' ' + (r.email || '') + ' ' + (s.cm || '')).toLowerCase(); if (!h.includes(q) && !(qd.length >= 3 && (r.phone || '').replace(/\D/g, '').includes(qd))) return false; }
    return true;
  });
}

function renderStats() {
  const R = rowsOf(CUR), S = stOf(CUR), V = Object.values(S);
  const c = V.filter(s => s.c).length, w = V.filter(s => s.w).length, ok = V.filter(s => s.ok).length;
  $('stats').innerHTML = [[R.length, 'Total'], [c, 'Called'], [w, 'WhatsApp'], [ok, 'OK'], [R.length - ok, 'Left']].map(x => `<div class="stat glass"><b>${x[0]}</b><small>${x[1]}</small></div>`).join('');
}

function rowHtml([r, i, s]) {
  const tags = [];
  if (s.c) tags.push(`<span class="tag c">Called ${fmt(s.c)}</span>`);
  if (s.w) tags.push(`<span class="tag w">WhatsApp ${fmt(s.w)}</span>`);
  if (s.r) tags.push(`<span class="tag r">${esc(s.r)}</span>`);
  if (s.f && !s.ok) tags.push(`<span class="tag">Follow-up ${esc(s.f.slice(5).split('-').reverse().join('/'))}</span>`);
  if (s.g) tags.push(`<span class="tag w">Group</span>`);
  if (s.ok) tags.push(`<span class="tag k">OK</span>`);
  return `<div class="row${s.ok ? ' ok' : ''}" data-i="${i}"><div class="n"><b>${r.id ? `<span class="code">${esc(r.id)}</span>` : ''}${esc(r.name)}</b><small>${esc([r.city, r.phone].filter(Boolean).join(' · '))}${s.cm ? ' · ' + esc(s.cm) : ''}</small>${tags.length ? `<div class="tags">${tags.join('')}</div>` : ''}</div>
  <button class="act call${s.c ? ' done' : ''}" data-a="c">${I.phone('#93c5fd')}</button><button class="act wa${s.w ? ' done' : ''}" data-a="w">${I.wa('#4ade80')}</button></div>`;
}

function renderRows() {
  renderStats();
  const F = filtered();
  $('bsub').textContent = F.length + ' shown';
  $('rows').innerHTML = F.length ? F.slice(0, SHOWN).map(rowHtml).join('') : '<div class="empty">Nothing here</div>';
  $('more').classList.toggle('hide', F.length <= SHOWN);
  $('more').textContent = `Show more (${F.length - SHOWN} left)`;
}
$('rows').onclick = e => {
  const row = e.target.closest('.row'); if (!row) return;
  const i = +row.dataset.i, a = e.target.closest('.act');
  if (a) doAct(i, a.dataset.a); else openRow(i);
};
function mark(i, k, v) {
  const r = rowsOf(CUR)[i], S = stOf(CUR), s = S[r.id] || {};
  if (v === undefined || v === null || v === '') delete s[k]; else s[k] = v;
  if (Object.keys(s).length) S[r.id] = s; else delete S[r.id];
  saveSt(CUR, S);
}
function doAct(i, a) {
  const r = rowsOf(CUR)[i];
  if (a === 'c') { mark(i, 'c', Date.now()); A.open('tel:' + (r.phone || '').replace(/[^\d+]/g, '')); }
  if (a === 'w') { mark(i, 'w', Date.now()); A.open('https://wa.me/' + waNum(r.phone) + '?text=' + encodeURIComponent(message(CUR, r, i))); }
  if (a === 'e' && r.email) A.open('mailto:' + r.email);
  renderRows(); if (OPENROW === i) openRow(i);
}

// ---------- one contact ----------
let OPENROW = null;
function openRow(i) {
  OPENROW = i;
  const r = rowsOf(CUR)[i], s = stOf(CUR)[r.id] || {};
  const info = [];
  if (r.city) info.push(esc(r.city));
  if (r.phone) info.push(esc(r.phone) + (r.land ? ' (landline)' : ''));
  // Email, website and map as small buttons (only the ones this contact has).
  const links = [];
  if (r.email) links.push([`mailto:${r.email}`, I.mail, 'Email']);
  if (r.web) links.push([/^https?:/i.test(r.web) ? r.web : 'https://' + r.web, I.web, 'Website']);
  if (r.map) links.push([/^https?:/.test(r.map) ? r.map : 'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent((r.name || '') + ' ' + (r.city || '')) + '&query_place_id=' + encodeURIComponent(r.map), I.pin, 'Maps']);
  if (r.rating) info.push('Rating ' + esc(r.rating) + (r.reviews ? ` (${esc(r.reviews)})` : ''));
  if (r.extra) Object.entries(r.extra).forEach(([k, v]) => v && info.push(esc(k) + ': ' + esc(v)));
  sheet(`<div class="grab"></div><h3>${r.id ? `<span style="color:#f0abfc;font-size:14px">${esc(r.id)}</span> ` : ''}${esc(r.name)}</h3><div class="sub">${info.join(' · ')}</div>${links.length ? `<div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:10px">${links.map(l => `<a class="chip" data-u="${esc(l[0])}" style="display:inline-flex;align-items:center;gap:6px;text-decoration:none">${l[1]}${l[2]}</a>`).join('')}</div>` : ''}
  <div class="two"><button class="btn soft" id="xc">${I.phone('#93c5fd')}Call</button><button class="btn soft" id="xw">${I.wa('#4ade80')}WhatsApp</button></div>
  <div class="tg${s.c ? ' on' : ''}" id="tc"><div class="box2"></div><div class="t">Called<small>${s.c ? new Date(s.c).toLocaleString() : 'Not yet'}</small></div></div>
  <div class="tg${s.w ? ' on' : ''}" id="tw"><div class="box2"></div><div class="t">WhatsApp sent<small>${s.w ? new Date(s.w).toLocaleString() : 'Not yet'}</small></div></div>
  <div class="tg${s.g ? ' on' : ''}" id="tgp"><div class="box2"></div><div class="t">WhatsApp group made<small>${s.g ? new Date(s.g).toLocaleString() : 'Not yet'}</small></div></div>
  <span class="lbl">Response</span><div class="resp">${RESP.map(x => `<button class="chip${s.r === x ? ' on' : ''}" data-r="${x}">${x}</button>`).join('')}</div>
  <span class="lbl">Comment / note</span><textarea id="xcm" placeholder="What did they say?">${esc(s.cm || '')}</textarea>
  <span class="lbl">Next follow-up</span><input type="date" class="inp" id="xf" value="${esc(s.f || '')}">
  <span class="lbl">Ready messages</span>${CUR.builtin === 'travel' ? `<div class="mlg" style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:8px">${MSG_LANGS.map(x => `<button class="chip${store.get('mlang', 'ur') === x[0] ? ' on' : ''}" data-ml="${x[0]}">${x[1]}</button>`).join('')}</div>` : ''}${templates(CUR, r, i).map((t, k) => `<div class="tg" style="display:block"><div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap"><b style="flex:1;font-size:14px">${t[0]}</b><button class="chip" data-full="${k}">Full</button><button class="chip" data-cp="${k}">Copy</button><button class="chip" data-sw="${k}">WhatsApp</button></div><div class="sub" id="msg${k}" data-full="${k}" style="white-space:pre-line;max-height:90px;overflow:hidden">${esc(t[1])}</div></div>`).join('')}
  <div style="margin-top:16px">${s.ok ? '<button class="btn soft" id="xok">Undo OK</button>' : '<button class="btn green" id="xok">OK — clear</button>'}</div>`);
  $('xc').onclick = () => doAct(i, 'c'); $('xw').onclick = () => doAct(i, 'w');
  $('tc').onclick = () => { mark(i, 'c', s.c ? null : Date.now()); renderRows(); openRow(i); };
  $('tgp').onclick = () => { mark(i, 'g', s.g ? null : Date.now()); renderRows(); openRow(i); };
  const TT = templates(CUR, r, i);
  document.querySelectorAll('[data-cp]').forEach(c => c.onclick = () => A.copy(TT[+c.dataset.cp][1]));
  // Full: show or hide the whole message. Language chips switch all ready messages.
  document.querySelectorAll('[data-full]').forEach(c => c.onclick = () => { const m = $('msg' + c.dataset.full), open = m.style.maxHeight === 'none'; m.style.maxHeight = open ? '90px' : 'none'; const b = document.querySelector('button[data-full="' + c.dataset.full + '"]'); if (b) b.textContent = open ? 'Full' : 'Less'; });
  document.querySelectorAll('[data-ml]').forEach(c => c.onclick = () => { mark(i, 'cm', $('xcm').value.trim()); store.set('mlang', c.dataset.ml); openRow(i); });
  document.querySelectorAll('[data-sw]').forEach(c => c.onclick = () => { mark(i, 'w', Date.now()); A.open('https://wa.me/' + waNum(r.phone) + '?text=' + encodeURIComponent(TT[+c.dataset.sw][1])); renderRows(); });
  $('tw').onclick = () => { mark(i, 'w', s.w ? null : Date.now()); renderRows(); openRow(i); };
  document.querySelectorAll('.resp .chip').forEach(c => c.onclick = () => { mark(i, 'r', s.r === c.dataset.r ? null : c.dataset.r); renderRows(); openRow(i); });
  $('xcm').onchange = () => { mark(i, 'cm', $('xcm').value.trim()); renderRows(); };
  $('xf').onchange = () => { mark(i, 'f', $('xf').value); renderRows(); };
  $('xok').onclick = () => {
    mark(i, 'cm', $('xcm').value.trim()); const was = s.ok; mark(i, 'ok', was ? null : Date.now()); OPENROW = null; $('dim').classList.add('hide'); renderRows();
    if (was) return;
    // Go on to the next agent in the list that is not OK yet.
    const F = filtered(), S2 = stOf(CUR); const pos = F.findIndex(x => x[1] > i); const nx = (pos >= 0 ? F.slice(pos) : []).concat(F).find(x => !(S2[x[0].id] || {}).ok && x[1] !== i);
    if (nx) openRow(nx[1]); else A.toast('All done in this list');
  };
  document.querySelectorAll('#sheet a[data-u]').forEach(a => a.onclick = () => A.open(a.dataset.u));
}

// ---------- sheets ----------
function sheet(html) {
  $('sheet').innerHTML = html.replace('<div class="grab"></div>', '<div id="grabz" style="padding:12px 0 6px;margin:-12px 0 0"><div class="grab"></div></div>');
  $('dim').classList.remove('hide');
  // The bar at the top closes the sheet: tap it, or pull it down.
  const g = $('grabz'); if (!g) return; let y0 = null;
  g.onclick = () => closeSheet();
  g.addEventListener('touchstart', e => { y0 = e.touches[0].clientY; }, { passive: true });
  g.addEventListener('touchend', e => { if (y0 !== null && e.changedTouches[0].clientY - y0 > 40) closeSheet(); y0 = null; });
}
function closeSheet() {
  if ($('xcm') && OPENROW !== null) { mark(OPENROW, 'cm', $('xcm').value.trim()); if (CUR) renderRows(); }
  OPENROW = null; $('dim').classList.add('hide');
}
$('dim').onclick = e => { if (e.target.id === 'dim') closeSheet(); };
function menu(items) {
  sheet('<div class="grab"></div><div class="menu">' + items.map((m, k) => `<button class="mi" data-k="${k}"><div><b>${m[0]}</b>${m[1] ? `<small>${m[1]}</small>` : ''}</div></button>`).join('') + '</div>');
  document.querySelectorAll('.mi').forEach(b => b.onclick = () => { const f = items[+b.dataset.k][2]; closeSheet(); f(); });
}

// ---------- CSV ----------
function parseCSV(t) {
  t = t.replace(/^\uFEFF/, ''); const rows = []; let row = [], f = '', q = false;
  const sep = (t.split('\n')[0].split('\t').length > t.split('\n')[0].split(',').length) ? '\t' : ',';
  for (let i = 0; i < t.length; i++) {
    const c = t[i];
    if (q) { if (c === '"') { if (t[i + 1] === '"') { f += '"'; i++; } else q = false; } else f += c; }
    else if (c === '"') q = true; else if (c === sep) { row.push(f); f = ''; } else if (c === '\n') { row.push(f); rows.push(row); row = []; f = ''; } else if (c !== '\r') f += c;
  }
  if (f || row.length) { row.push(f); rows.push(row); }
  return rows.filter(r => r.some(x => x.trim()));
}
function csvRows(text) {
  const P = parseCSV(text); if (P.length < 2) return [];
  const H = P.shift().map(h => h.trim());
  const find = re => H.findIndex(h => re.test(h));
  const ix = { name: find(/agency|name|company|business|نام|ایجنسی/i), phone: find(/phone|mobile|number|cell|whats|فون|نمبر/i), city: find(/city|شہر/i), email: find(/mail/i), code: find(/^code$|کوڈ/i) };
  return P.map((v, k) => {
    const o = { id: ix.code >= 0 && v[ix.code] ? v[ix.code].trim() : '', name: (v[ix.name >= 0 ? ix.name : 0] || '').trim(), phone: ix.phone >= 0 ? (v[ix.phone] || '').trim() : '', city: ix.city >= 0 ? (v[ix.city] || '').trim() : '', email: ix.email >= 0 ? (v[ix.email] || '').trim() : '', extra: {} };
    H.forEach((h, j) => { if (!Object.values(ix).includes(j) && v[j] && v[j].trim()) o.extra[h] = v[j].trim(); });
    return o;
  }).filter(o => o.name || o.phone);
}
const csvCell = v => /[",\n]/.test(v = String(v ?? '')) ? '"' + v.replace(/"/g, '""') + '"' : v;
function exportCSV(b) {
  const R = rowsOf(b), S = stOf(b);
  const L = [['Code', 'Name', 'City', 'Phone', 'Email', 'Called', 'WhatsApp', 'Response', 'Comment', 'Follow-up', 'OK'].join(',')];
  R.forEach(r => { const s = S[r.id] || {}; L.push([r.id, r.name, r.city, r.phone, r.email, s.c ? new Date(s.c).toLocaleString() : '', s.w ? new Date(s.w).toLocaleString() : '', s.r, s.cm, s.f, s.ok ? 'OK' : ''].map(csvCell).join(',')); });
  A.saveFile(b.name + ' ' + today() + '.csv', '\uFEFF' + L.join('\n'), 'text/csv');
}
// Picked files go to whoever asked for them.
let ONFILE = null;
window.onFile = (name, text) => { const f = ONFILE; ONFILE = null; if (f) f(name, text); };
function pick(f) { ONFILE = f; A.pickFile(); }

function addRows(b, list) {
  const R = rowsOf(b), have = new Set(R.map(r => (r.phone || '').replace(/\D/g, '').slice(-9)).filter(Boolean));
  let n = 0, k = R.length;
  list.forEach(o => { const d = (o.phone || '').replace(/\D/g, '').slice(-9); if (d && have.has(d)) return; have.add(d); k++; if (!o.id) o.id = 'R' + k; R.push(o); n++; });
  store.set('rows_' + b.id, R); return n;
}
function addBusiness() {
  sheet(`<div class="grab"></div><h3>New business</h3><span class="lbl">Name</span><input class="inp" id="nb" placeholder="e.g. Hotels, Transport, Shop">
  <div class="sub" style="margin-top:10px">You can start empty and add contacts one by one, or bring a CSV file (Excel / Google Sheet → Download as CSV). Columns like Name, Phone, City, Email are found by themselves.</div>
  <div class="two"><button class="btn soft" id="nbe">Start empty</button><button class="btn" id="nbc">Import CSV</button></div>`);
  const make = () => { const n = $('nb').value.trim(); if (!n) { $('nb').focus(); return null; } const b = { id: 'b' + Date.now(), name: n }; BIZ.push(b); saveBiz(); store.set('rows_' + b.id, []); delete CACHE[b.id]; return b; };
  $('nbe').onclick = () => { const b = make(); if (b) { closeSheet(); openBiz(b); } };
  $('nbc').onclick = () => { const b = make(); if (!b) return; closeSheet(); openBiz(b); importInto(b); };
}
function importInto(b) {
  pick((name, text) => { const n = addRows(b, csvRows(text)); A.toast(n + ' contacts added'); openBiz(b); });
}
function addOne(b) {
  sheet(`<div class="grab"></div><h3>Add contact</h3><span class="lbl">Name</span><input class="inp" id="an"><span class="lbl">Phone</span><input class="inp" id="ap" type="tel" placeholder="+92…"><span class="lbl">City</span><input class="inp" id="ac"><span class="lbl">Email</span><input class="inp" id="ae" type="email"><div style="margin-top:16px"><button class="btn" id="asv">Save</button></div>`);
  $('asv').onclick = () => { const o = { name: $('an').value.trim(), phone: $('ap').value.trim(), city: $('ac').value.trim(), email: $('ae').value.trim() }; if (!o.name && !o.phone) return; const n = addRows(b, [o]); closeSheet(); A.toast(n ? 'Added' : 'This phone is already in the list'); openBiz(b); };
}
function editMsg(b) {
  sheet(`<div class="grab"></div><h3>WhatsApp message</h3><div class="sub">{name} is replaced with the contact's name.${b.builtin === 'travel' ? ' Leave empty to use the 5 Al Sheikh messages in turn.' : ''}</div><textarea id="mm" style="min-height:160px;margin-top:12px">${esc(b.msg || '')}</textarea><div style="margin-top:14px"><button class="btn" id="msv">Save</button></div>`);
  $('msv').onclick = () => { b.msg = $('mm').value.trim(); saveBiz(); closeSheet(); };
}
$('bmenu').onclick = () => {
  const b = CUR, items = [];
  if (!b.builtin) items.push(['Add contact', '', () => addOne(b)]);
  items.push(['Import more from CSV', 'Phones already in the list are skipped', () => importInto(b)]);
  items.push(['Export to CSV', 'With ticks, responses and comments — opens in Google Sheets', () => exportCSV(b)]);
  items.push(['WhatsApp message', '', () => editMsg(b)]);
  items.push(['Rename', '', () => { const n = prompt('Business name', b.name); if (n && n.trim()) { b.name = n.trim(); saveBiz(); $('btitle').textContent = b.name; } }]);
  items.push(['Clear all ticks and notes', 'Starts this list fresh', () => { if (confirm('Remove all ticks, responses and comments in ' + b.name + '?')) { saveSt(b, {}); renderRows(); } }]);
  if (!b.builtin) items.push(['Delete business', '', () => { if (confirm('Delete ' + b.name + ' and all its contacts?')) { BIZ = BIZ.filter(x => x !== b); saveBiz(); localStorage.removeItem('rows_' + b.id); localStorage.removeItem('st_' + b.id); goHome(); } }]);
  menu(items);
};

// ---------- settings / backup ----------
function backup() {
  const o = { app: 'AQ Plan', v: 1, at: Date.now(), biz: BIZ, data: {} };
  BIZ.forEach(b => { o.data['st_' + b.id] = stOf(b); if (!b.builtin) o.data['rows_' + b.id] = rowsOf(b); });
  A.saveFile('AQ Plan backup ' + today() + '.json', JSON.stringify(o), 'application/json');
}
function restore() {
  pick((name, text) => {
    try {
      const o = JSON.parse(text); if (o.app !== 'AQ Plan') throw 0;
      if (!confirm('Replace everything on this phone with this backup?')) return;
      BIZ = o.biz; saveBiz(); Object.entries(o.data).forEach(([k, v]) => store.set(k, v)); Object.keys(CACHE).forEach(k => delete CACHE[k]);
      A.toast('Backup restored'); goHome();
    } catch (e) { alert('This is not an AQ Plan backup file'); }
  });
}
$('hset').onclick = () => {
  const p = prof();
  menu([
    ['Change my name', p.email || '', () => { const n = prompt('Your name', p.name || ''); if (n && n.trim()) { A.setName(n.trim()); goHome(); } }],
    ['Backup', 'Save all ticks, notes and lists to a file', backup],
    ['Restore backup', 'Load a backup file', restore],
    ['Check for update', 'Version ' + A.version(), () => { A.toast('Checking…'); A.checkUpdate(); }],
    ['Sign out', '', () => { A.signOut(); show('login'); }]
  ]);
};
$('badd').onclick = addBusiness;
$('bback').onclick = goHome;
$('q').oninput = () => { SHOWN = 80; renderRows(); };
$('more').onclick = () => { SHOWN += 120; renderRows(); };

// ---------- sign in ----------
$('gbtn').onclick = () => { $('lerr').textContent = ''; $('gbtn').querySelector('span').textContent = 'Opening Google…'; A.googleSignIn(); };
window.onGoogle = function (o) {
  $('gbtn').querySelector('span').textContent = 'Continue with Google';
  if (o && o.ok) {
    if (!allowed()) { A.signOut(); $('lerr').textContent = 'This account (' + (o.email || '') + ') is not allowed to use B2B.'; return; }
    goHome(); return;
  }
  if (o && o.error) $('lerr').textContent = 'Sign-in did not work: ' + o.error;
};

// ---------- updates ----------
let UPD = null;
window.onUpdate = function (o) {
  UPD = o;
  if (!o || !o.latest) { $('upd').classList.add('hide'); if ($('force')) $('force').classList.add('hide'); return; }
  $('updT').textContent = 'New version v' + o.latest + ' available';
  $('upd').classList.remove('hide');
  forceUpdate(o.latest);
};
window.onUpdateProgress = t => { $('updS').textContent = t; if ($('fuS')) $('fuS').textContent = t; };
function forceUpdate(v) {
  let f = $('force');
  if (!f) {
    f = document.createElement('div'); f.id = 'force'; f.className = 'dim'; f.style.cssText = 'z-index:60;background:rgba(14,6,40,.94)';
    f.innerHTML = `<div class="box"><h3>Update required</h3><p id="fuT"></p><button class="btn" id="fuB">Update now</button><p id="fuS" style="margin:12px 0 0;font-size:13px"></p></div>`;
    document.body.appendChild(f);
    $('fuB').onclick = () => { $('fuS').textContent = 'Starting download…'; doUpdate(); };
  }
  $('fuT').textContent = `A new version of B2B (v${v}) is ready. Please update to keep using the app.`;
  f.classList.remove('hide');
}
function doUpdate() { if (UPD && UPD.url) A.installUpdate(UPD.url); else A.checkUpdate(); }
$('updB').onclick = doUpdate;

// Back button: sheet → list → home.
window.goBack = function () {
  if (!$('dim').classList.contains('hide')) { closeSheet(); return true; }
  if (!$('biz').classList.contains('hide')) { goHome(); return true; }
  return false;
};
window.onResumeApp = () => { if (CUR && !$('biz').classList.contains('hide')) renderRows(); };

(function init() {
  if (allowed()) goHome(); else { if (prof().account) A.signOut(); show('login'); }
  A.checkUpdate(); setInterval(() => A.checkUpdate(), 20 * 60000);
})();
