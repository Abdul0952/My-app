// Q Call screen, placed on top of the call service page (meet.ffmuc.net) inside the app.
(function () {
  if (window.__qcall) return; window.__qcall = 1;
  const P = window.__QP || {};
  const A = window.Android || { hangup() {}, connected() {}, remoteLeft() {}, speaker() {}, logs() { return ''; } };
  const COLORS = ['#f97316', '#3b82f6', '#ec4899', '#22c55e', '#8b5cf6', '#14b8a6', '#eab308', '#ef4444', '#0ea5e9', '#a855f7'];
  const color = s => { let h = 0; for (const ch of String(s)) h = (h * 31 + ch.charCodeAt(0)) >>> 0; return COLORS[h % COLORS.length]; };
  const css = `
#qc-cover{position:fixed;inset:0;z-index:2147483600;background:radial-gradient(circle at 15% 10%,rgba(217,70,239,.35),transparent 40%),radial-gradient(circle at 90% 35%,rgba(139,92,246,.45),transparent 45%),linear-gradient(160deg,#1b1240,#3b1f7a 55%,#6d28d9);display:flex;flex-direction:column;align-items:center;transition:opacity .45s;color:#fff;font-family:system-ui,-apple-system,'Segoe UI',Roboto,sans-serif}
#qc-cover.gone{opacity:0;pointer-events:none}
#qc-cover .lbl{margin-top:96px;font-size:15px;color:#c4b5fd}
#qc-cover .nm{font-size:30px;font-weight:700;margin:6px 24px 0;text-align:center;line-height:1.3}
#qc-cover .ring{position:relative;width:176px;height:176px;margin-top:84px;flex:none}
#qc-cover .ring span{position:absolute;inset:0;border-radius:50%;border:2px solid rgba(240,171,252,.45);animation:qcrip 2.6s ease-out infinite}
#qc-cover .ring span:nth-child(2){animation-delay:.85s}#qc-cover .ring span:nth-child(3){animation-delay:1.7s}
#qc-cover.live .ring span{display:none}
@keyframes qcrip{from{transform:scale(1);opacity:.9}to{transform:scale(1.8);opacity:0}}
#qc-cover .av{position:absolute;inset:0;border-radius:50%;display:flex;align-items:center;justify-content:center;font-size:70px;font-weight:600;border:4px solid rgba(255,255,255,.9);box-shadow:0 18px 40px rgba(0,0,0,.35)}
#qc-cover .tm{margin-top:22px;font-size:17px;opacity:.85;font-variant-numeric:tabular-nums;min-height:22px}
#qc-log{margin:10px 14px 0;max-height:150px;overflow:auto;font-size:10.5px;line-height:1.35;white-space:pre-wrap;word-break:break-all;background:rgba(0,0,0,.35);border-radius:12px;padding:8px 10px;color:#e9d5ff;align-self:stretch;font-family:monospace}
#qc-top{position:fixed;top:0;left:0;right:0;z-index:2147483601;padding:40px 16px;display:flex;justify-content:center;pointer-events:none;color:#fff;font-family:system-ui,sans-serif}
#qc-top .pill{display:flex;gap:6px;background:rgba(0,0,0,.35);border-radius:20px;padding:5px 14px;font-size:15px;font-variant-numeric:tabular-nums}
#qc-bar{position:fixed;left:14px;right:14px;bottom:26px;z-index:2147483602;padding:10px;border-radius:34px;display:flex;justify-content:space-between;align-items:center;background:rgba(40,24,90,.6);border:1px solid rgba(255,255,255,.14);backdrop-filter:blur(18px);-webkit-backdrop-filter:blur(18px)}
#qc-bar button{width:54px;height:54px;border-radius:50%;border:0;background:rgba(255,255,255,.14);display:flex;align-items:center;justify-content:center;padding:0;transition:background .2s}
#qc-bar button svg{stroke:#fff}
#qc-bar button.on{background:#fff}#qc-bar button.on svg{stroke:#6d28d9}
#qc-bar button.end{background:#f43f5e;width:58px;height:58px}#qc-bar button.end svg{fill:#fff;stroke:none}
#qc-peek{position:fixed;left:50%;bottom:118px;transform:translateX(-50%);z-index:2147483603;white-space:nowrap;font-size:13px;color:#f0abfc;background:rgba(40,24,90,.8);border:1px solid rgba(255,255,255,.25);border-radius:16px;padding:7px 14px}
#qc-msg{position:fixed;left:50%;bottom:120px;transform:translateX(-50%);z-index:2147483603;background:rgba(0,0,0,.6);color:#fff;padding:8px 16px;border-radius:16px;font-size:14px;opacity:0;transition:opacity .3s;white-space:nowrap;font-family:system-ui,sans-serif}
#qc-msg.show{opacity:1}
.qc-hide{display:none!important}`;
  const IC = {
    cam: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="6" width="14" height="12" rx="3"/><path d="M16 10l6-3v10l-6-3z"/></svg>',
    camOff: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 16v1a3 3 0 0 1-3 3H5a3 3 0 0 1-3-3V9a3 3 0 0 1 3-3h1M10 6h3a3 3 0 0 1 3 3v1l6-3v10"/><path d="M2 2l20 20"/></svg>',
    mic: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="2" width="6" height="12" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v4"/></svg>',
    micOff: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 9.3V5a3 3 0 0 0-5.7-1.3M9 9v2a3 3 0 0 0 5.1 2.1M19 11a7 7 0 0 1-1.1 3.8M5 11a7 7 0 0 0 11 5.7M12 18v4"/><path d="M2 2l20 20"/></svg>',
    spk: '<svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 5L6 9H3v6h3l5 4z"/><path d="M15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13"/></svg>',
    end: '<svg width="30" height="30" viewBox="0 0 24 24"><path d="M12 9c-2.4 0-4.6.4-6.6 1.2-.8.3-1.3 1-1.3 1.9v2.3c0 .7.6 1.2 1.3 1.1l2.9-.5c.6-.1 1-.6 1-1.2v-1.6c1.7-.5 3.7-.5 5.4 0v1.6c0 .6.4 1.1 1 1.2l2.9.5c.7.1 1.3-.4 1.3-1.1v-2.3c0-.9-.5-1.6-1.3-1.9C16.6 9.4 14.4 9 12 9z"/></svg>'
  };
  const st = document.createElement('style'); st.textContent = css; document.head.appendChild(st);
  const root = document.createElement('div');
  root.innerHTML = `<div id="qc-cover"><div class="lbl" id="qc-lbl"></div><div class="nm" id="qc-nm"></div>
    <div class="ring"><span></span><span></span><span></span><div class="av" id="qc-av"></div></div><div class="tm" id="qc-tm"></div><pre id="qc-log" class="qc-hide"></pre></div>
    <div id="qc-top" class="qc-hide"><div class="pill"><b id="qc-pn"></b><span id="qc-ptm">00:00</span></div></div>
    <button id="qc-peek" class="qc-hide">Taking long? Tap to see what's happening</button>
    <div id="qc-bar"><button id="qc-cam"></button><button id="qc-mic"></button><button id="qc-spk"></button><button class="end" id="qc-end">${IC.end}</button></div>
    <div id="qc-msg"></div>`;
  document.body.appendChild(root);
  const $ = id => document.getElementById(id);
  const out = !!P.out, isVideo = !!P.video;
  let mic = true, cam = isVideo, spk = isVideo, joined = false, videoMode = isVideo, t0 = 0, peeking = false, sawOther = false;
  $('qc-nm').textContent = P.name || ''; $('qc-pn').textContent = P.name || '';
  $('qc-av').textContent = ((P.name || '?').trim().charAt(0) || '?').toUpperCase();
  $('qc-av').style.background = color(P.peer || P.name || '?');
  $('qc-lbl').textContent = out ? (isVideo ? 'Video calling' : 'Calling') : (isVideo ? 'Video call' : 'Voice call');
  $('qc-tm').textContent = out ? 'Ringing…' : 'Connecting…';
  const fmt = ms => { const s = Math.floor(ms / 1000), m = Math.floor(s / 60), h = Math.floor(m / 60), p = n => String(n).padStart(2, '0'); return (h ? h + ':' + p(m % 60) : p(m)) + ':' + p(s % 60); };
  function toast(t) { $('qc-msg').textContent = t; $('qc-msg').classList.add('show'); clearTimeout(toast.h); toast.h = setTimeout(() => $('qc-msg').classList.remove('show'), 2200); }
  function render() {
    $('qc-cam').innerHTML = cam ? IC.cam : IC.camOff; $('qc-cam').classList.toggle('on', videoMode && !cam);
    $('qc-mic').innerHTML = mic ? IC.mic : IC.micOff; $('qc-mic').classList.toggle('on', !mic);
    $('qc-spk').innerHTML = IC.spk; $('qc-spk').classList.toggle('on', spk);
    const cover = (!joined || !videoMode) && !peeking;
    $('qc-cover').classList.toggle('gone', !cover); $('qc-cover').classList.toggle('live', joined);
    $('qc-top').classList.toggle('qc-hide', cover);
  }
  function connected() { if (joined) return; joined = true; t0 = Date.now(); $('qc-lbl').textContent = isVideo ? 'Video call' : 'Voice call'; peeking = false; $('qc-peek').classList.add('qc-hide'); $('qc-log').classList.add('qc-hide'); A.connected(); render(); }
  const conf = () => window.APP && window.APP.conference;
  function count(c) {
    try { if (typeof c.membersCount === 'number') return c.membersCount; } catch (e) {}
    try { return c._room.getParticipants().length + 1; } catch (e) {}
    return 1;
  }
  function key(k) { try { document.dispatchEvent(new KeyboardEvent('keydown', { key: k, bubbles: true })); document.dispatchEvent(new KeyboardEvent('keyup', { key: k, bubbles: true })); } catch (e) {} }
  $('qc-end').onclick = () => { try { const c = conf(); c && c.hangup && c.hangup(false); } catch (e) {} A.hangup(); };
  $('qc-mic').onclick = () => { const c = conf(); try { if (c && c.muteAudio) c.muteAudio(mic); else key('m'); } catch (e) { key('m'); } };
  $('qc-cam').onclick = () => { const c = conf(); try { if (c && c.muteVideo) c.muteVideo(cam); else key('v'); } catch (e) { key('v'); } };
  $('qc-spk').onclick = () => { spk = !spk; A.speaker(spk); render(); toast(spk ? 'Speaker on' : 'Speaker off'); };
  $('qc-peek').onclick = () => { peeking = !peeking; $('qc-peek').textContent = peeking ? 'Back to call screen' : "Taking long? Tap to see what's happening"; render(); };
  setInterval(() => {
    if (joined) { const t = fmt(Date.now() - t0); $('qc-tm').textContent = t; $('qc-ptm').textContent = t; }
    const c = conf(); if (!c) return;
    let me = false; try { me = c.isJoined ? c.isJoined() : !!c._room; } catch (e) {}
    const n = count(c);
    if (n > 1) { sawOther = true; connected(); }
    else if (me && !out) connected();
    if (joined && sawOther && n <= 1) { sawOther = false; toast('Call ended'); setTimeout(() => A.remoteLeft(), 900); }
    try { mic = !c.isLocalAudioMuted(); } catch (e) {}
    try { const v = !c.isLocalVideoMuted(); if (v) videoMode = true; cam = v; } catch (e) {}
    render();
  }, 500);
  setTimeout(() => { if (!joined) { $('qc-tm').textContent = out ? 'Still ringing…' : 'Still connecting…'; $('qc-peek').classList.remove('qc-hide'); } }, 15000);
  setTimeout(() => {
    const show = () => { if (joined || !A.logs) return; const L = String(A.logs() || '').trim().split('\n').filter(x => !/^L: /.test(x)).slice(-8).join('\n'); $('qc-log').textContent = L || 'No messages from the call service'; $('qc-log').classList.remove('qc-hide'); };
    show(); const h = setInterval(() => { if (joined) clearInterval(h); else show(); }, 3000);
  }, 20000);
  if (out) setTimeout(() => { if (!joined) { toast('No answer'); setTimeout(() => A.hangup(), 1200); } }, 60000);
  render();
})();
