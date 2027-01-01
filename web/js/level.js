// 關卡：黑板出題、柴柴和鈴鈴老師在旁邊、答案放在講桌上
import { h, icon, zt, glyph, isZhuyin, pup, fit, sleep, pick, shuffle, P } from './util.js';
import { speak, stop, sfx, ear, matches, preload, song } from './audio.js';

export const chip = (kids, onclick, label) => h(onclick ? 'button' : 'div', { class: 'chip', onclick, 'aria-label': label }, kids);
export const round = (ic, label, onclick) => h('button', { class: 'chip round', 'aria-label': label, onclick }, icon(ic));
/** 作業簿按鈕 */
const nbtn = (text, ic, cls, onclick, disabled) => h('button', { class: `nb ${cls}`, onclick, disabled }, ic && icon(ic), zt(text));
export const big = (text, ic, cls, onclick, disabled) => h('button', { class: `big ${cls}`, onclick, disabled }, h('span', { class: 'disc' }, icon(ic)), zt(text));
export const stars = (n) => h('span', { class: 'stars', role: 'img', 'aria-label': `${n} 顆星` }, [1, 2, 3].map((i) => icon('star', i <= n ? '' : 'off')));

/** 3D 鈴鈴老師：柴柴歡呼她就歡呼，說話時嘴巴會動，答錯了陪小朋友想一想 */
export function teacher() {
  const img = pup(h('img', { alt: '鈴鈴老師' }), 't_idle');
  let mood = '';
  const show = () => { const n = mood === 'star' ? 't_cheer' : document.body.classList.contains('talking') ? 't_talk' : mood === 'shock' ? 't_think' : 't_idle'; if (img.dataset.n !== n) pup(img, n); };
  const watch = new MutationObserver(show); watch.observe(document.body, { attributes: true, attributeFilter: ['class'] });
  ['t_talk', 't_cheer', 't_think'].forEach((n) => { new Image().src = `img/still_${n}.webp`; }); // 換動作時不會閃一下
  return { el: h('div', { class: 'teacher' }, img), feel(m) { mood = m; show(); }, stop() { watch.disconnect(); } };
}

export function playLevel(root, content, ci, li, at, { no, onExit, onNext, onPlace }) {
  const ch = content.chapters[ci], level = ch.levels[li], total = level.steps.length;
  let idx = at?.idx || 0, mistakes = at?.mistakes || 0, line = null, run = 0, alive = true, faceTimer = 0;
  preload('common'); preload(ch.id); song('lesson');
  document.body.classList.toggle('upper', ch.grade > 3); // 四年級以上，課文不標注音

  const seg = h('div', { class: 'seg', role: 'progressbar', 'aria-label': '進度' });
  const board = h('div', { class: 'board-in' }), desk = h('div', { class: 'desk-row' });
  const say = h('div', { class: 'say-text', 'aria-live': 'polite' });
  const shiba = pup(h('img', { alt: '柴柴' }), 'teacher'), ling = teacher();
  root.replaceChildren(h('div', { class: 'level' },
    h('div', { class: 'top' }, h('button', { class: 'sq', 'aria-label': '離開關卡', onclick: exit }, icon('close')), seg, h('span', { class: 'no' }, `第 ${no} 關`)),
    h('div', { class: 'stage' },
      h('div', { class: 'side' },
        h('div', { class: 'talk' }, h('div', { class: 'note-bubble' }, say), h('button', { class: 'sq gold', 'aria-label': '再聽一次', onclick: () => go(() => talk(line)) }, icon('voice'))),
        h('div', { class: 'pals' }, ling.el, h('div', { class: 'shiba' }, shiba))),
      h('div', { class: 'work' }, h('div', { class: 'sheet' }, board), desk))));

  function exit() { alive = false; ling.stop(); run++; ear.cancel(); stop(); onExit(); }
  /** 一次只做一件事：開始新的，舊的就停 */
  function go(fn) { const me = ++run; ear.cancel(); stop(); fn(() => alive && me === run); }
  function bubble(l) { line = l; say.replaceChildren(zt(l.text)); }
  async function talk(l) { bubble(l); await speak(l.tts); }
  const common = (k) => talk(pick(content.common[k]));
  function face(n) {
    pup(shiba, n); ling.feel(n); clearTimeout(faceTimer);
    shiba.classList.remove('hop'); void shiba.offsetWidth; shiba.classList.add('hop');
    faceTimer = setTimeout(() => { pup(shiba, 'teacher'); ling.feel(''); }, 2200);
  }
  function openArticle(r) {
    const o = h('div', { class: 'overlay', onclick: (e) => { if (e.target === o) o.remove(); } }, h('div', { class: 'dialog paper-d', role: 'dialog', 'aria-label': '文章' }, h('div', { class: 'item read' }, article(r)), nbtn('回到題目', 'back', 'gold', () => o.remove())));
    root.append(o); o.querySelector('.nb').focus();
  }
  function show(b, d, cls = '', dcls = '') {
    desk.className = 'desk-row ' + dcls;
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
  const card = (kids, cls = '') => h('div', { class: 'item ' + cls }, kids);
  const listen = (label, tts) => h('button', { class: 'chalk-btn', onclick: () => go(() => speak(tts)) }, icon('voice'), zt(label));
  const nextBtn = (off) => nbtn('下一步', 'next', 'gold', next, off);
  const article = (s) => [h('div', { class: 'title' }, zt(s.title)), s.lines.map((l) => (/[\u4e00-\u9fff]/.test(l) ? h('p', null, zt(l, '', true)) : glyph(l)))];

  const VIEW = {
    say(s) {
      show([h('div', { class: 'scene' }, ch.emoji), h('div', { class: 'hint-t' }, zt(ch.title)), h('div', { class: 'lv-t' }, zt(level.title))], nextBtn());
      go(() => talk(s));
    },
    card(s) {
      show([s.sub && h('div', { class: 'hint-t' }, s.sub),
        card([h('div', { class: 'main' }, glyph(s.main, s.zhuyin)), (s.emoji || s.word) && h('div', { class: 'word' }, s.emoji && h('span', { class: 'emo' }, s.emoji), s.word && zt(s.word))])],
      [nbtn('再聽一次', 'voice', '', () => go(() => talk(s))), nextBtn()]);
      go(() => talk(s));
    },
    read(s) {
      show(card(article(s), 'read'),
        [nbtn('唸給我聽', 'voice', '', () => go(() => speak(s.passage))), nbtn('讀完了', 'next', 'gold', next)]);
      go(() => talk(s));
    },
    speak(s) {
      const nb = nextBtn(true), msg = h('div', { class: 'hint-t msg' }), box = card(h('div', { class: 'main' }, glyph(s.show, s.zhuyin)));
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
      show([box, ear.ok && mic, msg], [nbtn('聽老師唸', 'voice', '', () => go(async () => { await speak(s.model); if (!ear.ok) nb.disabled = false; })), nb], 'speaking');
      if (ear.ok) tell('按麥克風，唸給老師聽'); else noMic();
      go(async (ok) => {
        await talk(s);
        if (ear.ok || !ok()) return;
        nb.disabled = false;
      });
    },
    pick(s) {
      const HAN = /[\u4e00-\u9fff]/, han = s.show && HAN.test(s.show), long = s.show && s.show.length > 6;
      const plain = s.options.some((o) => isZhuyin(o.replaceAll(' ', ''))); // 選注音的題目：題目上的字不能標注音
      const phrase = s.options.some((o) => o.includes(' ') || (!isZhuyin(o) && o.length > 1)), max = Math.max(...s.options.map((o) => (HAN.test(o) ? o.length : o.split(' ').length)));
      const tags = shuffle(s.options).map((o) => {
        const b = h('button', { class: 'ans', onclick() {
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
        } }, HAN.test(o) && o.length > 1 ? zt(o) : glyph(o));
        return b;
      });
      const size = !s.show ? '' : han ? (s.show.length === 1 ? 'one' : s.show.length > 24 ? 'txt small' : long ? 'txt' : 'mid') : s.show.split(' ').length > 3 ? 'txt small' : isZhuyin(s.show) ? 'zh' : 'mid';
      const read = s.ref && level.steps.find((x) => x.t === 'read');
      show([(s.show || s.emoji) ? h('div', { class: 'item ' + (long ? '' : 'row') + (plain ? ' plain' : '') }, s.emoji && h('span', { class: 'emo big-emo' }, s.emoji), s.show && h('div', { class: 'q ' + size }, han ? zt(s.show) : glyph(s.show))) : h('div', { class: 'huh' }, icon('voice')),
        (s.sound || s.hint || read) && h('div', { class: 'row-btns' }, s.sound && listen('再聽一次', s.sound), s.hint && listen('唸給我聽', s.hint),
          read && h('button', { class: 'chalk-btn', onclick: () => openArticle(read) }, icon('book'), zt('看文章')))], tags, '',
      max > 7 ? 'rows' : phrase && max > 3 ? 'words' : tags.length === 4 ? 'four' : phrase ? 'short' : '');
      go(async (ok) => { await talk(s); if (s.sound && ok()) { await sleep(250); if (ok()) await speak(s.sound); } });
    },
    trace(s) {
      const nb = nextBtn(true), msg = h('div', { class: 'hint-t msg' });
      const n = s.strokes.length;
      const tell = () => msg.replaceChildren(zt(pad.done >= n ? '完成了！' : `第 ${pad.done + 1} 畫，共 ${n} 畫`));
      const pad = tracePad(s.strokes, (ok) => {
        tell();
        if (!ok) { face('shock'); go(() => common('traceWrong')); return; }
        if (pad.done >= n) { nb.disabled = false; face('happy'); sfx('ok'); go(() => common('traceDone')); }
      });
      const redo = () => { pad.reset(); nb.disabled = true; tell(); };
      show([msg, pad.el], [nbtn('看示範', 'eye', '', () => { redo(); go((ok) => pad.demo(ok)); }), nbtn('重寫', 'replay', '', () => go(redo)), nb], 'tracing');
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
    show([h('div', { class: 'lv-t done' }, zt('過關了！')), stars(n), h('div', { class: 'hint-t' }, zt(level.title))],
      [nbtn('選關卡', 'list', '', exit), nbtn('再玩一次', 'replay', '', () => { idx = 0; mistakes = 0; step(); }),
        onNext && nbtn('下一關', 'next', 'gold', () => { alive = false; run++; ling.stop(); stop(); onNext(); })]);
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
      poly([[50, 0], [50, 100]], '#C8D9C5', 0.4, [2, 2]); poly([[0, 50], [100, 50]], '#C8D9C5', 0.4, [2, 2]);
      strokes.forEach((s) => poly(s, '#DCE6D8', 9));
      if (demoAt >= 0) { strokes.forEach((s, i) => poly(part(s, demoAt - i), '#446E4B', 9)); return; }
      strokes.slice(0, pad.done).forEach((s) => poly(s, '#263B33', 9));
      const s = strokes[pad.done];
      if (s) { poly(s, '#446E4BCC', 1.2, [2.4, 2.6]); dot(s.at(-1), 2.4, '#B54F4388'); dot(s[0], 4.4, '#3F8F3A'); dot(s[0], 1.7, '#fff'); }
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
