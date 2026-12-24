// 關卡：黑板出題、柴柴和鈴鈴老師在旁邊、答案放在講桌上
import { h, icon, zt, glyph, fit, sleep, pick, shuffle, P } from './util.js';
import { speak, stop, sfx, ear, matches, preload } from './audio.js';

export const chip = (kids, onclick, label) => h(onclick ? 'button' : 'div', { class: 'chip', onclick, 'aria-label': label }, kids);
export const round = (ic, label, onclick) => h('button', { class: 'chip round', 'aria-label': label, onclick }, icon(ic));
export const big = (text, ic, cls, onclick, disabled) => h('button', { class: `big ${cls}`, onclick, disabled }, h('span', { class: 'disc' }, icon(ic)), zt(text));
export const stars = (n) => h('span', { class: 'stars', role: 'img', 'aria-label': `${n} 顆星` }, [1, 2, 3].map((i) => icon('star', i <= n ? '' : 'off')));

/** 鈴鈴老師：說話時嘴巴會動 */
export function teacher() {
  const el = h('div', { class: 'teacher', role: 'img', 'aria-label': '鈴鈴老師' });
  el.innerHTML = `<svg viewBox="10 8 80 92"><rect x="22" y="78" width="56" height="30" rx="22" fill="#8E6BD8"/><path d="M40 78l10 10 10-10z" fill="#fff"/>
<circle cx="50" cy="44" r="33" fill="#5B3A29"/><rect x="17" y="44" width="66" height="34" rx="14" fill="#5B3A29"/><circle cx="50" cy="47" r="26" fill="#FFE0C7"/>
<path d="M23 44Q26 16 52 18 78 18 77 44 66 30 54 33 44 26 34 36 28 40 23 44z" fill="#5B3A29"/><circle cx="72" cy="24" r="6" fill="#FFC93C"/><path d="M66 19h12" stroke="#FF6F91" stroke-width="3" stroke-linecap="round"/>
<g class="eyes" fill="#3E1D0C"><ellipse cx="40" cy="47" rx="3" ry="2.4"/><ellipse cx="60" cy="47" rx="3" ry="2.4"/></g><g fill="#FF6F91" opacity=".35"><circle cx="34" cy="56" r="4.5"/><circle cx="66" cy="56" r="4.5"/></g>
<path class="smile" d="M44 58q6 6 12 0" fill="none" stroke="#C2185B" stroke-width="2.4" stroke-linecap="round"/><ellipse class="mouth" cx="50" cy="61" rx="5" ry="4" fill="#C2185B"/></svg>`;
  return el;
}

export function playLevel(root, content, ci, li, at, { onExit, onNext, onPlace }) {
  const ch = content.chapters[ci], level = ch.levels[li], total = level.steps.length;
  let idx = at?.idx || 0, mistakes = at?.mistakes || 0, line = null, run = 0, alive = true, faceTimer = 0;
  preload('common'); preload(ch.id);

  const seg = h('div', { class: 'seg', role: 'progressbar', 'aria-label': '進度' });
  const board = h('div', { class: 'board-in' }), desk = h('div', { class: 'desk-row' });
  const say = h('div', { class: 'say-text', 'aria-live': 'polite' });
  const shiba = h('img', { src: 'img/teacher.webp', alt: '柴柴' });
  root.replaceChildren(h('div', { class: 'level' },
    h('div', { class: 'top' }, round('close', '離開關卡', exit), seg, chip(zt(`${ch.short} 第${li + 1}關`))),
    h('div', { class: 'stage' },
      h('div', { class: 'board' }, board),
      h('div', { class: 'side' },
        h('div', { class: 'bubble' }, say, h('button', { class: 'again', 'aria-label': '再聽一次', onclick: () => go(() => talk(line)) }, icon('voice'))),
        h('div', { class: 'pals' }, teacher(), h('div', { class: 'shiba' }, shiba)))),
    h('div', { class: 'desk' }, desk)));

  function exit() { alive = false; run++; ear.cancel(); stop(); onExit(); }
  /** 一次只做一件事：開始新的，舊的就停 */
  function go(fn) { const me = ++run; ear.cancel(); stop(); fn(() => alive && me === run); }
  function bubble(l) { line = l; say.replaceChildren(zt(l.text)); }
  async function talk(l) { bubble(l); await speak(l.tts); }
  const common = (k) => talk(pick(content.common[k]));
  function face(n) {
    shiba.src = `img/${n}.webp`; clearTimeout(faceTimer);
    shiba.classList.remove('hop'); void shiba.offsetWidth; shiba.classList.add('hop');
    faceTimer = setTimeout(() => { shiba.src = 'img/teacher.webp'; }, 2200);
  }
  function show(b, d, cls = '') {
    board.className = 'board-in ' + cls; board.replaceChildren(...[b].flat(9).filter(Boolean)); desk.replaceChildren(...[d].flat(9).filter(Boolean));
    board.scrollTop = 0; fit(root);
  }
  function next() { idx++; step(); }
  function step() {
    run++; ear.cancel(); stop();
    const n = Math.min(total, 24), done = Math.ceil(Math.min(idx, total) * n / total);
    seg.replaceChildren(...Array.from({ length: n }, (_, i) => h('i', { class: i < done ? 'on' : '' })));
    onPlace(idx < total ? { ci, li, idx, mistakes } : null);
    const s = level.steps[idx];
    if (!s) return result();
    bubble(s);
    VIEW[s.t](s);
  }
  const card = (kids, cls = '') => h('div', { class: 'card ' + cls }, kids);
  const listen = (label, tts) => h('button', { class: 'chalk-btn', onclick: () => go(() => speak(tts)) }, icon('voice'), zt(label));
  const nextBtn = (off) => big('下一步', 'next', 'green', next, off);

  const VIEW = {
    say(s) {
      show([h('div', { class: 'scene' }, ch.emoji), h('div', { class: 'chalk' }, zt(ch.title))], nextBtn());
      go(() => talk(s));
    },
    card(s) {
      show([s.sub && h('div', { class: 'chalk sub' }, s.sub),
        card([h('div', { class: 'main' }, glyph(s.main, s.zhuyin)), (s.emoji || s.word) && h('div', { class: 'word' }, s.emoji && h('span', { class: 'emo' }, s.emoji), s.word)])],
      [big('再聽一次', 'voice', 'blue', () => go(() => talk(s))), nextBtn()]);
      go(() => talk(s));
    },
    read(s) {
      show(card([h('div', { class: 'title' }, glyph(s.title)), s.lines.map((l) => glyph(l))], 'read'),
        [big('唸給我聽', 'voice', 'blue', () => go(() => speak(s.passage))), big('讀完了', 'next', 'green', next)]);
      go(() => talk(s));
    },
    speak(s) {
      const nb = nextBtn(true), msg = h('div', { class: 'chalk msg' }), box = card(h('div', { class: 'main' }, glyph(s.show, s.zhuyin)));
      let tries = 0;
      const mic = h('button', { class: 'mic', 'aria-label': '按這裡，唸給老師聽', onclick: hear }, h('span', null, icon('mic')));
      const tell = (t) => { msg.replaceChildren(zt(t)); };
      const noMic = () => { mic.remove(); tell('跟著老師大聲唸一次，再按下一步'); };
      function hear() {
        go(async (ok) => {
          mic.classList.add('on'); mic.disabled = true; tell('老師在聽，請大聲唸出來！');
          const r = await ear.listen();
          mic.classList.remove('on'); mic.disabled = false;
          if (!ok()) { if (mic.isConnected && nb.disabled) tell('按麥克風，唸給老師聽'); return; }
          if (r.off) { noMic(); await speak(s.model); if (ok()) nb.disabled = false; return; }
          if (r.heard && matches(r.heard, s.accept, s.lenient)) {
            mic.remove(); box.classList.add('good'); tell('唸對了！'); nb.disabled = false;
            face('star'); sfx('ok'); await common('speakGood'); return;
          }
          tell(r.heard?.length ? `老師聽到「${r.heard[0]}」，再試一次` : '沒有聽到聲音，再試一次');
          tries++; face('shock');
          if (tries >= 2) { await common('speakGiveUp'); if (ok()) await sleep(200); if (ok()) await speak(s.model); } else await common('speakRetry');
        });
      }
      show([box, ear.ok && mic, msg], [big('聽老師唸', 'voice', 'blue', () => go(async () => { await speak(s.model); if (!ear.ok) nb.disabled = false; })), nb], 'speaking');
      if (ear.ok) tell('按麥克風，唸給老師聽'); else noMic();
      go(async (ok) => {
        await talk(s);
        if (ear.ok || !ok()) return;
        nb.disabled = false;
      });
    },
    pick(s) {
      const hasHan = s.show && /[\u4e00-\u9fff]/.test(s.show), long = s.show && !hasHan && s.show.split(' ').length > 3;
      const tags = shuffle(s.options).map((o, i) => {
        const b = h('button', { class: `tag t${i % 4}` + (o.includes(' ') ? ' multi' : ''), onclick() {
          if (o === s.answer) {
            tags.forEach((t) => { t.disabled = true; }); b.classList.add('win');
            face('star'); sfx('ok');
            go(async (ok) => { await common('praise'); if (ok()) await sleep(250); if (ok()) next(); });
          } else {
            b.disabled = true; b.classList.add('no'); mistakes++;
            onPlace({ ci, li, idx, mistakes });
            face('shock'); sfx('bad');
            go(async (ok) => { await common('wrong'); if (s.sound && ok()) { await sleep(200); if (ok()) await speak(s.sound); } });
          }
        } }, glyph(o));
        return b;
      });
      show([(s.show || s.emoji) ? card([s.emoji && h('span', { class: 'emo big-emo' }, s.emoji), s.show && h('div', { class: long ? 'sentence' : 'main small' }, glyph(s.show))], long ? 'wide' : 'row') : h('div', { class: 'huh' }, '？'),
        (s.sound || s.hint) && h('div', { class: 'row-btns' }, s.sound && listen('再聽一次', s.sound), s.hint && listen('唸給我聽', s.hint))], tags);
      go(async (ok) => { await talk(s); if (s.sound && ok()) { await sleep(250); if (ok()) await speak(s.sound); } });
    },
    trace(s) {
      const nb = nextBtn(true), msg = h('div', { class: 'chalk msg' });
      const n = s.strokes.length;
      const tell = () => msg.replaceChildren(zt(pad.done >= n ? '完成了！' : `第 ${pad.done + 1} 畫，共 ${n} 畫`));
      const pad = tracePad(s.strokes, (ok) => {
        tell();
        if (!ok) { face('shock'); go(() => common('traceWrong')); return; }
        if (pad.done >= n) { nb.disabled = false; face('happy'); sfx('ok'); go(() => common('traceDone')); }
      });
      const redo = () => { pad.reset(); nb.disabled = true; tell(); };
      show([msg, pad.el], [big('看示範', 'eye', 'board-c', () => { redo(); go((ok) => pad.demo(ok)); }), big('重寫', 'replay', 'blue', () => go(redo)), nb], 'tracing');
      tell(); pad.draw();
      go(async (ok) => {
        await talk(s); if (!ok()) return;
        await common('demo'); if (!ok()) return;
        await pad.demo(ok); if (ok()) await common('yourTurn');
      });
    },
  };

  function result() {
    const n = mistakes <= 1 ? 3 : mistakes <= 4 ? 2 : 1;
    P.finish(level.id, n);
    show([h('div', { class: 'chalk done' }, zt('過關了！')), stars(n), h('div', { class: 'chalk sub' }, zt(level.title))],
      [big('關卡清單', 'list', 'blue', exit), big('再玩一次', 'replay', 'board-c', () => { idx = 0; mistakes = 0; step(); }),
        onNext && big('下一關', 'next', 'red', () => { alive = false; run++; stop(); onNext(); })]);
    face('star'); sfx('ok');
    go(() => common('levelDone'));
  }
  step();
  return exit;
}

// ─────────── 寫字板：田字格、描紅、筆順示範 ───────────
const dist = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);
const length = (l) => l.slice(1).reduce((s, p, i) => s + dist(l[i], p), 0);
function toSeg(p, a, b) {
  const dx = b[0] - a[0], dy = b[1] - a[1], l = dx * dx + dy * dy;
  const t = l ? Math.min(1, Math.max(0, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / l)) : 0;
  return dist(p, [a[0] + dx * t, a[1] + dy * t]);
}
/** 這一筆寫對了嗎：起點、終點、方向、貼近程度 */
export function strokeOk(user, st) {
  if (user.length < 3) return false;
  const len = length(st), tol = Math.min(22, Math.max(12, len * 0.45));
  if (dist(user[0], st[0]) > tol || dist(user.at(-1), st.at(-1)) > tol + 4) return false;
  const avg = user.reduce((s, p) => s + Math.min(...st.slice(1).map((b, i) => toSeg(p, st[i], b))), 0) / user.length;
  return avg <= 11 && length(user) >= len * 0.5;
}
function part(l, f) {
  if (f >= 1) return l;
  if (f <= 0) return [];
  let left = length(l) * f; const out = [l[0]];
  for (let i = 1; i < l.length; i++) {
    const d = dist(l[i - 1], l[i]);
    if (d >= left) { const t = left / d; out.push([l[i - 1][0] + (l[i][0] - l[i - 1][0]) * t, l[i - 1][1] + (l[i][1] - l[i - 1][1]) * t]); return out; }
    left -= d; out.push(l[i]);
  }
  return out;
}
function tracePad(strokes, onStroke) {
  const el = h('canvas', { class: 'pad', width: 720, height: 720, role: 'img', 'aria-label': '寫字板，用手指或滑鼠照著筆順寫' });
  const g = el.getContext('2d'); g.scale(7.2, 7.2); g.lineCap = g.lineJoin = 'round';
  let user = [], demoAt = -1, drawing = false;
  const poly = (l, color, w, dash = []) => {
    if (l.length < 2) return;
    g.strokeStyle = color; g.lineWidth = w; g.setLineDash(dash); g.beginPath();
    l.forEach((p, i) => (i ? g.lineTo(...p) : g.moveTo(...p))); g.stroke(); g.setLineDash([]);
  };
  const dot = (p, r, c) => { g.fillStyle = c; g.beginPath(); g.arc(...p, r, 0, 7); g.fill(); };
  const pad = {
    el, done: 0,
    draw() {
      g.clearRect(0, 0, 100, 100);
      poly([[50, 0], [50, 100]], '#E9A9A0', 0.4, [2, 2]); poly([[0, 50], [100, 50]], '#E9A9A0', 0.4, [2, 2]);
      strokes.forEach((s) => poly(s, '#EADFC8', 9));
      if (demoAt >= 0) { strokes.forEach((s, i) => poly(part(s, demoAt - i), '#2E5E4E', 9)); return; }
      strokes.slice(0, pad.done).forEach((s) => poly(s, '#3E1D0C', 9));
      const s = strokes[pad.done];
      if (s) { poly(s, '#D9381E99', 1.2, [2.4, 2.6]); dot(s.at(-1), 2.4, '#D9381E88'); dot(s[0], 4.4, '#3F8F3A'); dot(s[0], 1.7, '#fff'); }
      poly(user, '#2F7FC1', 7);
    },
    reset() { pad.done = 0; user = []; demoAt = -1; pad.draw(); },
    async demo(ok) {
      const t0 = performance.now(), ms = 900 * strokes.length;
      while (ok()) {
        const t = (performance.now() - t0) / ms; demoAt = Math.min(1, t) * strokes.length; pad.draw();
        if (t >= 1.1) break;
        await sleep(16);
      }
      demoAt = -1; pad.draw();
    },
  };
  const at = (e) => { const r = el.getBoundingClientRect(); return [(e.clientX - r.left) / r.width * 100, (e.clientY - r.top) / r.height * 100]; };
  el.addEventListener('pointerdown', (e) => { if (demoAt >= 0 || pad.done >= strokes.length || drawing) return; e.preventDefault(); el.setPointerCapture(e.pointerId); drawing = true; user = [at(e)]; pad.draw(); });
  el.addEventListener('pointermove', (e) => { if (drawing) { user.push(at(e)); pad.draw(); } });
  el.addEventListener('pointerup', () => {
    if (!drawing) return;
    drawing = false; const u = user; user = [];
    if (u.length > 1) { const ok = strokeOk(u, strokes[pad.done]); if (ok) pad.done++; onStroke(ok); }
    pad.draw();
  });
  el.addEventListener('pointercancel', () => { drawing = false; user = []; pad.draw(); });
  return pad;
}
