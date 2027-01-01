// 注音國字大冒險 網頁版：首頁、關卡清單、獎章、設定
import { h, icon, zt, fit, getJson, setZy, P, pup } from './util.js';
import { loadVoice, preload, speak, stop, unlock, music, song } from './audio.js';
import { playLevel, teacher, chip, round, big, stars } from './level.js';

const root = document.getElementById('app');
let C, leave = null, redraw = () => {};
const screen = (el, again) => { leave?.(); leave = null; root.replaceChildren(el); redraw = again; fit(root); scrollTo(0, 0); };
const GN = ['', '一年級', '二年級', '三年級', '四年級', '五年級', '六年級'];
/** 這個年級的單元（封測期間六個年級都有；正式上架後網頁版只有一年級，二年級以上在 App 的 PRO 版） */
const unitsOf = (g) => [...C.chapters.entries()].filter(([, c]) => c.grade === g);
const numberOf = (ci, li) => unitsOf(C.chapters[ci].grade).findIndex(([i]) => i === ci) * 5 + li + 1;
const starChip = (t) => chip([icon('star'), t]);

function nextTarget(g = P.grade) {
  for (const [ci, ch] of unitsOf(g)) for (const li of ch.levels.keys()) if (P.unlocked(ch, li) && !P.stars(ch.levels[li].id)) return { ci, li };
  return null;
}

// ── 記住玩到哪裡，重新整理後可以接著玩 ──
const PLACE = 'zhuyinquest.place';
const setPlace = (p) => { try { p ? sessionStorage.setItem(PLACE, JSON.stringify(p)) : sessionStorage.removeItem(PLACE); } catch { /* 不能存就算了 */ } };
const getPlace = () => { try { return JSON.parse(sessionStorage.getItem(PLACE)); } catch { return null; } };

function play(ci, li, at) {
  stop(); leave?.(); leave = null; redraw = () => {};
  const ch = C.chapters[ci];
  const to = li + 1 < ch.levels.length ? [ci, li + 1] : C.chapters[ci + 1]?.grade === ch.grade ? [ci + 1, 0] : null;
  playLevel(root, C, ci, li, at, { no: numberOf(ci, li), onPlace: setPlace, onExit: () => { setPlace(null); song('bgm'); list(ch.grade); }, onNext: to && (() => play(...to)) });
  scrollTo(0, 0);
}

function home() {
  const t = nextTarget(), welcome = C.common.welcome[0], done = P.today() > 0;
  const where = t || { ci: unitsOf(P.grade)[0][0], li: 0 }, ch = C.chapters[where.ci];
  preload('common'); preload(ch.id);
  const ling = teacher();
  const tag = (i, ic, text, go) => h('button', { class: `tag menu t${i}`, onclick: () => { stop(); go(); } }, icon(ic), h('span', { class: 'fit' }, zt(text)));
  screen(h('div', { class: 'home' },
    h('div', { class: 'blackboard' }, starChip(P.total()), h('span', { class: 'bpmf', 'aria-hidden': 'true' }, 'ㄅㄆㄇㄈ'),
      chip([zt(GN[P.grade]), icon('down')], () => { stop(); list(); }), round('gear', '設定', settings)),
    h('div', { class: 'boss' }, h('div', { class: 'bubble' }, h('div', { class: 'say-text' }, zt(welcome.text)), h('button', { class: 'again', 'aria-label': '聽老師說', onclick: () => speak(welcome.tts) }, icon('voice'))),
      h('div', { class: 'boss-img' }, pup(h('img', { alt: '柴柴站在講桌後面' }), 'boss'), ling.el)),
    h('div', { class: 'go' }, h('h1', { class: 'fit' }, zt('注音國字大冒險')),
      h('button', { class: 'start', onclick: () => (t ? play(t.ci, t.li) : list()) }, icon('play_white'), h('span', { class: 'start-text' }, h('span', { class: 'fit big-t' }, zt('開始冒險')),
        h('span', { class: 'fit' }, zt(t ? `第 ${numberOf(t.ci, t.li)} 關 ${ch.levels[t.li].title}` : '全部過關了！')))),
      h('div', { class: 'task' }, zt(done ? '今天任務完成了！' : '今天任務：完成 1 關'), h('div', { class: 'bar' }, h('i', { style: `width:${done ? 100 : 5}%` })), done && icon('star'))),
    h('div', { class: 'desk' }, h('div', { class: 'tags' }, tag(0, 'list', '選關卡', () => list()), tag(1, 'pencil', '練習寫字', () => list(1, 8)), tag(2, 'paper', '考卷挑戰', () => list(1, 9)), tag(3, 'medal', '我的獎章', badges)))), home);
  leave = ling.stop;
}

const page = (title, end, body) => h('div', { class: 'page' }, h('div', { class: 'top' }, round('back', '回首頁', home), h('h1', { class: 'chip' }, zt(title)), h('span', { class: 'grow' }), end), body);

/** 選關卡：上面選年級，下面一個單元一張紙卡 */
function list(g = P.grade, focus) {
  const open = unitsOf(g).length > 0;
  if (open) P.grade = g;
  const t = nextTarget(g), units = open ? unitsOf(g) : C.more[g].map((c) => [-1, c]);
  const cards = units.map(([ci, ch], u) => h('section', { class: 'unit' },
    h('header', null, h('span', { class: 'emo' }, ch.emoji), h('h2', { class: 'fit' }, zt(ch.title)), h('span', null, `${u * 5 + 1}–${u * 5 + 5}`)),
    h('div', { class: 'cells' }, ch.levels.map((l, li) => {
      const no = u * 5 + li + 1;
      if (!open) return h('button', { class: 'cell lock', onclick: pro, 'aria-label': `第 ${no} 關，PRO 版` }, h('b', null, no), h('small', null, l), icon('lock_dark'));
      const ok = P.unlocked(ch, li), n = P.stars(l.id), now = t?.ci === ci && t.li === li;
      return h('button', { class: 'cell' + (n ? ' done' : now ? ' now' : ok ? '' : ' lock'), disabled: !ok, onclick: () => play(ci, li), 'aria-label': `第 ${no} 關 ${l.title}${ok ? (n ? `，${n} 顆星` : '') : '，還沒開放'}` },
        h('b', null, no), h('small', null, l.title), n ? h('span', { class: 'stamp' }, '★'.repeat(n)) : ok ? h('span', { class: 'stamp', style: 'visibility:hidden' }, '★') : icon('lock_dark'));
    }))));
  screen(h('div', { class: 'grades' },
    h('div', { class: 'top' }, h('button', { class: 'sq', 'aria-label': '回首頁', onclick: home }, icon('back')), h('h1', null, zt('選關卡')), h('div', { class: 'starbox' }, icon('star'), P.total())),
    h('div', { class: 'gbar', role: 'tablist' }, GN.slice(1).map((n, i) => h('button', { role: 'tab', 'aria-selected': String(i + 1 === g), class: i + 1 === g ? 'on' : '', onclick: () => list(i + 1) }, n, !unitsOf(i + 1).length && h('small', null, 'PRO')))),
    h('div', { class: 'units' }, cards)), () => list(g));
  const at = focus ?? (t && units.findIndex(([ci]) => ci === t.ci));
  if (at > 0) root.querySelectorAll('.unit')[at].scrollIntoView();
}

/** 二到六年級：網頁版沒有，說明 App 的 PRO 版 */
function pro() {
  const g = P.grade;
  screen(h('div', { class: 'grades' }, h('div', { class: 'top' }, h('button', { class: 'sq', 'aria-label': '回選關卡', onclick: () => list(g) }, icon('back')), h('h1', null, zt('PRO 版'))),
    h('div', { class: 'pro' }, pup(h('img', { alt: '柴柴' }), 'happy'), h('h2', null, zt('二到六年級在 App 裡')), h('p', null, '網頁版可以玩一年級的 50 關。二到六年級是 Android App 的 PRO 版，一次買斷，沒有月費。'),
      h('ul', null, ['二到六年級，250 個關卡', '生字、語詞、成語、閱讀測驗', '沒有廣告'].map((t) => h('li', null, icon('check'), zt(t)))),
      h('button', { class: 'nb gold', onclick: () => list(1) }, zt('先玩一年級')))), pro);
}

function badges() {
  const t = P.total(), all = (c) => c.levels.every((l) => P.stars(l.id) > 0);
  const B = [['🌱', '第一步', '完成第一個關卡', t > 0], ['⭐', '十顆星', '收集 10 顆星星', t >= 10], ['🌟', '五十顆星', '收集 50 顆星星', t >= 50], ['👑', '星星大王', '收集 150 顆星星', t >= 150],
    ['🎓', '一年級畢業', '完成一年級 50 關', unitsOf(1).every(([, c]) => all(c))], ...unitsOf(1).map(([, c]) => [c.emoji, c.title, '完成這個單元的 5 關', all(c)]),
    ['🏅', '完美三星', '任何一個單元全部拿到三顆星', C.chapters.some((c) => c.levels.every((l) => P.stars(l.id) === 3))], ['📅', '今天好認真', '一天內完成 3 關', P.today() >= 3], ['🔥', '連續三天', '連續 3 天都有過關', P.best() >= 3], ['🏆', '連續一週', '連續 7 天都有過關', P.best() >= 7]];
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
  const dlg = h('div', { class: 'overlay' }, h('div', { class: 'dialog', role: 'dialog', 'aria-label': '繼續玩' }, pup(h('img', { alt: '' }), 'happy'), h('h2', null, zt('要繼續剛剛的關卡嗎？')), h('p', null, zt(`${ch.short} 第 ${numberOf(p.ci, p.li)} 關`)),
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
