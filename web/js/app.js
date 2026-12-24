// 注音國字大冒險 網頁版：首頁、關卡清單、獎章、設定
import { h, icon, zt, fit, getJson, setZy, P } from './util.js';
import { loadVoice, preload, speak, stop, unlock, music } from './audio.js';
import { playLevel, chip, round, big, stars } from './level.js';

const root = document.getElementById('app');
let C, leave = null, redraw = () => {};
const screen = (el, again) => { leave?.(); leave = null; root.replaceChildren(el); redraw = again; fit(root); scrollTo(0, 0); };
const maxStars = () => C.chapters.reduce((n, c) => n + c.levels.length * 3, 0);
const starChip = (t) => chip([icon('star'), t]);

function nextTarget() {
  for (const [ci, ch] of C.chapters.entries()) for (const li of ch.levels.keys()) if (P.unlocked(ch, li) && !P.stars(ch.levels[li].id)) return { ci, li };
  return null;
}

// ── 記住玩到哪裡，重新整理後可以接著玩 ──
const PLACE = 'zhuyinquest.place';
const setPlace = (p) => { try { p ? sessionStorage.setItem(PLACE, JSON.stringify(p)) : sessionStorage.removeItem(PLACE); } catch { /* 不能存就算了 */ } };
const getPlace = () => { try { return JSON.parse(sessionStorage.getItem(PLACE)); } catch { return null; } };

function play(ci, li, at) {
  stop(); leave?.(); leave = null; redraw = () => {};
  const ch = C.chapters[ci];
  const to = li + 1 < ch.levels.length ? [ci, li + 1] : ci + 1 < C.chapters.length ? [ci + 1, 0] : null;
  playLevel(root, C, ci, li, at, { onPlace: setPlace, onExit: () => { setPlace(null); list(ci); }, onNext: to && (() => play(...to)) });
  scrollTo(0, 0);
}

function home() {
  const t = nextTarget(), welcome = C.common.welcome[0], done = P.today() > 0;
  const where = t || { ci: 0, li: 0 }, ch = C.chapters[where.ci];
  preload('common'); preload(ch.id);
  const tag = (i, ic, text, go) => h('button', { class: `tag menu t${i}`, onclick: () => { stop(); go(); } }, icon(ic), h('span', { class: 'fit' }, zt(text)));
  screen(h('div', { class: 'home' },
    h('div', { class: 'blackboard' }, starChip(`${P.total()} / ${maxStars()}`), h('span', { class: 'bpmf', 'aria-hidden': 'true' }, 'ㄅㄆㄇㄈ'),
      chip([zt(`第${where.ci + 1}站 ${ch.short}`), icon('down')], () => { stop(); list(where.ci); }), round('gear', '設定', settings)),
    h('div', { class: 'boss' }, h('div', { class: 'bubble' }, h('div', { class: 'say-text' }, zt(welcome.text)), h('button', { class: 'again', 'aria-label': '聽老師說', onclick: () => speak(welcome.tts) }, icon('voice'))),
      h('div', { class: 'boss-img' }, h('img', { src: 'img/boss.webp', alt: '柴柴站在講桌後面' }))),
    h('div', { class: 'go' }, h('h1', { class: 'fit' }, zt('注音國字大冒險')),
      h('button', { class: 'start', onclick: () => (t ? play(t.ci, t.li) : list(0)) }, icon('play_white'), h('span', { class: 'start-text' }, h('span', { class: 'fit big-t' }, zt('開始冒險')),
        h('span', { class: 'fit' }, zt(t ? `第 ${t.li + 1} 關 ${ch.levels[t.li].title}` : '全部過關了！')))),
      h('div', { class: 'task' }, zt(done ? '今天任務完成了！' : '今天任務：完成 1 關'), h('div', { class: 'bar' }, h('i', { style: `width:${done ? 100 : 5}%` })), done && icon('star'))),
    h('div', { class: 'desk' }, h('div', { class: 'tags' }, tag(0, 'list', '關卡清單', () => list(0)), tag(1, 'pencil', '練習寫字', () => list(5)), tag(2, 'paper', '考卷練習', () => list(6)), tag(3, 'medal', '我的獎章', badges)))), home);
}

const page = (title, end, body) => h('div', { class: 'page' }, h('div', { class: 'top' }, round('back', '回首頁', home), h('h1', { class: 'chip' }, zt(title)), h('span', { class: 'grow' }), end), body);

function list(focus = 0) {
  const secs = C.chapters.map((ch, ci) => h('section', { class: 'chapter' },
    h('header', null, h('span', { class: 'emo' }, ch.emoji), h('div', { class: 'ct' }, h('h2', null, zt(`第${ci + 1}站 ${ch.title}`)), h('p', null, ch.subtitle)),
      h('div', { class: 'got' }, icon('star'), `${ch.levels.reduce((n, l) => n + P.stars(l.id), 0)}/${ch.levels.length * 3}`)),
    h('div', { class: 'levels' }, ch.levels.map((l, li) => {
      const open = P.unlocked(ch, li);
      return h('button', { class: `tag lv t${li % 4}`, disabled: !open, onclick: () => play(ci, li), 'aria-label': `第 ${li + 1} 關 ${l.title}${open ? '' : '，還沒開放'}` },
        open ? h('b', null, li + 1) : icon('lock'), h('span', { class: 'fit' }, zt(l.title)), stars(P.stars(l.id)));
    }))));
  screen(page('關卡清單', starChip(`${P.total()} / ${maxStars()}`), h('div', { class: 'body' }, secs)), () => list(focus));
  if (focus) secs[focus].scrollIntoView();
}

function badges() {
  const t = P.total(), m = maxStars(), all = (c) => c.levels.every((l) => P.stars(l.id) > 0);
  const B = [['🌱', '第一步', '完成第一個關卡', t > 0], ['⭐', '十顆星', '收集 10 顆星星', t >= 10], ['🌟', '三十顆星', '收集 30 顆星星', t >= 30], ['💫', '六十顆星', '收集 60 顆星星', t >= 60], ['👑', '星星大王', `收集全部 ${m} 顆星星`, t >= m],
    ...C.chapters.map((c) => [c.emoji, `${c.short}畢業`, `完成${c.title}全部關卡`, all(c)]),
    ['🏅', '完美三星', '任何一站全部拿到三顆星', C.chapters.some((c) => c.levels.every((l) => P.stars(l.id) === 3))], ['📅', '今天好認真', '一天內完成 3 關', P.today() >= 3], ['🔥', '連續三天', '連續 3 天都有過關', P.best() >= 3], ['🏆', '連續一週', '連續 7 天都有過關', P.best() >= 7]];
  screen(page('我的獎章', starChip(`${B.filter((b) => b[3]).length} / ${B.length}`), h('div', { class: 'body badges' }, B.map(([e, n, d, ok]) => h('div', { class: 'badge' + (ok ? ' got' : '') }, ok ? h('span', { class: 'emo' }, e) : icon('lock'), h('b', { class: 'fit' }, zt(n)), h('p', null, d))))), badges);
}

function settings() {
  const row = (ic, text, on, fn) => {
    const b = h('button', { class: 'set-row', role: 'switch', 'aria-checked': String(on()), onclick: () => { fn(); b.setAttribute('aria-checked', String(on())); } }, icon(ic), zt(text), h('span', { class: 'sw' }));
    return b;
  };
  const close = () => { dlg.remove(); redraw(); };
  const wipe = h('button', { class: 'link', onclick: () => {
    const yes = big('全部清除', 'close', 'red', () => { P.reset(); close(); });
    wipe.replaceWith(h('p', { class: 'warn' }, '所有星星都會歸零，不能復原。'), yes);
  } }, '清除全部進度（給爸媽）');
  const dlg = h('div', { class: 'overlay', onclick: (e) => { if (e.target === dlg) close(); } }, h('div', { class: 'dialog', role: 'dialog', 'aria-label': '設定' },
    h('h2', null, zt('設定')),
    row('book', '國字旁邊標注音', () => P.zhuyin, () => { P.zhuyin = !P.zhuyin; look(); }),
    row('music', '音樂', () => P.music, () => { P.music = !P.music; unlock(); music(); }),
    h('p', { class: 'note' }, '進度只存在這台裝置的瀏覽器裡，換裝置或清除瀏覽資料就會重新開始。「唸給老師聽」要用 Chrome、Edge 或 Safari 打開，並允許麥克風。'),
    h('claude-share'), big('好了', 'check', 'green', close), wipe));
  root.append(dlg); dlg.querySelector('button').focus();
}
const look = () => { document.body.classList.toggle('nozy', !P.zhuyin); fit(root); };

/** 重新整理後接著玩（也讓瀏覽器在點一下之後可以出聲） */
function resume(p) {
  const ch = C.chapters[p.ci];
  home();
  const dlg = h('div', { class: 'overlay' }, h('div', { class: 'dialog', role: 'dialog', 'aria-label': '繼續玩' }, h('img', { src: 'img/happy.webp', alt: '' }), h('h2', null, zt('要繼續剛剛的關卡嗎？')), h('p', null, zt(`${ch.short} 第${p.li + 1}關`)),
    big('繼續玩', 'play', 'red', () => { dlg.remove(); play(p.ci, p.li, p); }), big('回首頁', 'home', 'blue', () => { setPlace(null); dlg.remove(); })));
  root.append(dlg);
}

addEventListener('pointerdown', unlock, true);
addEventListener('keydown', unlock, true);
addEventListener('resize', () => fit(root));
document.fonts?.ready.then(() => fit(root));

const bar = document.getElementById('load');
let n = 0;
const tick = (p) => p.then((v) => { n++; if (bar) bar.style.width = `${n / 4 * 100}%`; return v; });
try {
  const font = document.fonts ? Promise.race([document.fonts.load('20px Huninn', '注ㄅ'), new Promise((r) => setTimeout(r, 4000))]).catch(() => {}) : Promise.resolve();
  let zy;
  [C, zy] = await Promise.all([tick(getJson('content.json')), tick(getJson('zy.json')), tick(loadVoice().catch(() => {})), tick(font)]);
  setZy(zy); look();
  const p = getPlace(), lv = p && C.chapters[p.ci]?.levels[p.li];
  if (lv && p.idx < lv.steps.length) resume(p); else home();
} catch (e) {
  root.replaceChildren(h('div', { class: 'loading' }, h('p', null, '題目載入失敗，請檢查網路後再試一次。'), h('button', { class: 'big red', onclick: () => location.reload() }, '再試一次')));
}
