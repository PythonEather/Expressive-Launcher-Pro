// Small canvas and timer runtime. Drawing calls are recorded and replayed natively by the launcher.
(() => {
  let now = 0, cmds = [], dirty = false, happ = false, nextId = 1;
  const timers = new Map(), frames = new Map(), listeners = {};
  const push = (...c) => { if (cmds.length > 4000) cmds.splice(0, 1000); cmds.push(c); dirty = true; };
  const names = { black: '#000000', white: '#ffffff', red: '#ff0000', transparent: '#00000000' };
  const color = (value) => {
    let s = String(value).trim().toLowerCase(); s = names[s] || s;
    let r = 0, g = 0, b = 0, a = 255;
    if (s[0] === '#') {
      if (s.length === 4 || s.length === 5) s = '#' + [...s.slice(1)].map(c => c + c).join('');
      r = parseInt(s.slice(1, 3), 16); g = parseInt(s.slice(3, 5), 16); b = parseInt(s.slice(5, 7), 16);
      if (s.length === 9) a = parseInt(s.slice(7, 9), 16);
    } else {
      const p = (s.match(/[\d.]+/g) || []).map(Number);
      [r = 0, g = 0, b = 0] = p; if (p.length > 3) a = Math.round(p[3] * 255);
    }
    return (a << 24) | (r << 16) | (g << 8) | b;
  };
  const font = (v) => {
    const size = (/([\d.]+)px/.exec(v) || [0, 10])[1];
    const weight = (/(?:^|\s)([1-9]00)(?=\s)/.exec(v) || [0, /bold/.test(v) ? 700 : 400])[1];
    return [Number(size), Number(weight)];
  };
  const defaults = { fillStyle: '#000000', strokeStyle: '#000000', lineWidth: 1, lineCap: 'butt',
    globalAlpha: 1, font: '10px sans-serif', textAlign: 'start' };
  let state = { ...defaults };
  const stack = [];
  const emitProp = (k) => {
    const v = state[k];
    if (k === 'fillStyle' || k === 'strokeStyle') push('p', k, color(v));
    else if (k === 'font') push('p', k, ...font(v));
    else push('p', k, v);
  };
  const ctx = {
    save() { stack.push({ ...state }); push('sv'); },
    restore() { if (stack.length) { state = stack.pop(); push('rs'); } },
    translate(x, y) { push('tr', x, y); }, scale(x, y) { push('sc', x, y); }, rotate(a) { push('ro', a * 180 / Math.PI); },
    beginPath() { push('bp'); }, closePath() { push('cp'); }, fill() { push('fl'); }, stroke() { push('st'); },
    moveTo(x, y) { push('mt', x, y); }, lineTo(x, y) { push('lt', x, y); },
    quadraticCurveTo(a, b, x, y) { push('qt', a, b, x, y); }, bezierCurveTo(a, b, c, d, x, y) { push('bt', a, b, c, d, x, y); },
    arc(x, y, r, from, to, ccw) {
      const turn = Math.PI * 2;
      let sweep = to - from;
      if (!ccw) sweep = sweep >= turn ? turn : ((sweep % turn) + turn) % turn;
      else sweep = sweep <= -turn ? -turn : -(((-sweep % turn) + turn) % turn);
      push('arc', x, y, r, from * 180 / Math.PI, sweep * 180 / Math.PI);
    },
    rect(x, y, w, h) { push('rc', x, y, w, h); },
    roundRect(x, y, w, h, r) { push('rr', x, y, w, h, Number(Array.isArray(r) ? r[0] : r) || 0); },
    fillRect(x, y, w, h) { push('fr', x, y, w, h); }, strokeRect(x, y, w, h) { push('sr', x, y, w, h); },
    fillText(t, x, y, max) { push('tx', String(t), x, y, max || 0); },
    // Only a full clear is supported: it starts a new picture.
    clearRect(x, y, w, h) {
      if (x <= 0 && y <= 0 && w >= 240 && h >= 240) { cmds = []; Object.keys(state).forEach(emitProp); }
    },
  };
  for (const k of Object.keys(defaults)) {
    Object.defineProperty(ctx, k, { get: () => state[k], set: (v) => { state[k] = v; emitProp(k); } });
  }
  const target = (map) => ({
    addEventListener(type, fn) { (map[type] = map[type] || []).push(fn); },
    removeEventListener(type, fn) { map[type] = (map[type] || []).filter(f => f !== fn); },
  });
  const media = {};
  const query = (q) => {
    if (!media[q]) { const map = {}; media[q] = { matches: false, map, ...target(map) }; }
    return media[q];
  };
  const fail = (e) => console.error(String(e && e.stack || e));
  const run = (fn, arg) => { try { fn(arg); } catch (e) { fail(e); } };
  globalThis.window = globalThis;
  globalThis.console = { log() {}, warn() {}, info() {}, error() {} };
  globalThis.canvas = { width: 240, height: 240, getContext: () => ctx, ...target(listeners) };
  globalThis.performance = { now: () => now };
  globalThis.navigator = { language: 'en' };
  globalThis.matchMedia = query;
  globalThis.setTimeout = (fn, ms) => { timers.set(nextId, { fn, at: now + (ms || 0) }); return nextId++; };
  globalThis.setInterval = (fn, ms) => { const every = Math.max(16, ms || 0); timers.set(nextId, { fn, at: now + every, every }); return nextId++; };
  globalThis.clearTimeout = globalThis.clearInterval = (id) => { timers.delete(id); };
  globalThis.requestAnimationFrame = (fn) => { frames.set(nextId, fn); return nextId++; };
  globalThis.cancelAnimationFrame = (id) => { frames.delete(id); };
  globalThis.__env = (time, dark, reduced, language) => {
    now = time; navigator.language = language;
    for (const [q, v] of [['(prefers-color-scheme: dark)', dark], ['(prefers-reduced-motion: reduce)', reduced]]) {
      const m = query(q);
      if (m.matches !== v) { m.matches = v; (m.map.change || []).forEach(f => run(f, m)); }
    }
  };
  globalThis.__emit = (time, type, detail) => {
    now = time;
    if (type === 'launchertap') detail.requestHappToggle = () => { happ = true; };
    (listeners[type] || []).forEach(f => run(f, { type, detail }));
  };
  globalThis.__tick = (time) => {
    now = time;
    for (const [id, t] of [...timers]) {
      if (t.at > now || !timers.has(id)) continue;
      if (t.every) t.at = now + t.every; else timers.delete(id);
      run(t.fn);
    }
    const due = [...frames.values()]; frames.clear(); due.forEach(f => run(f, now));
    let wait = frames.size ? 0 : -1;
    if (wait) for (const t of timers.values()) { const d = Math.max(1, t.at - now); if (wait < 0 || d < wait) wait = d; }
    const out = JSON.stringify({ d: dirty ? cmds : null, w: wait, h: happ });
    dirty = false; happ = false;
    return out;
  };
})();
