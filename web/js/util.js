// 小工具：建立元素、注音文字、進度紀錄
import { ICONS } from './icons.js';

export function h(tag, attrs, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v == null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k === 'style') el.style.cssText = v;
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const kid of kids.flat(Infinity)) if (kid != null && kid !== false) el.append(kid);
  return el;
}
export const icon = (n, cls = '') => {
  const el = h('span', { class: 'ico ' + cls, 'aria-hidden': 'true' });
  el.innerHTML = `<svg viewBox="0 0 24 24">${ICONS[n]}</svg>`;
  return el;
};
export const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
export const pick = (a) => a[Math.floor(Math.random() * a.length)];
export function shuffle(a) {
  a = [...a];
  for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(Math.random() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; }
  return a;
}
export const getJson = (p) => fetch(p).then((r) => { if (!r.ok) throw new Error(p); return r.json(); });

// ── 注音 ──
const BOPO = /^[˙ㄅ-ㄩ]+[ˊˇˋ]?$/;
export const isZhuyin = (t) => BOPO.test(t);
const PUNCT = '，：。？！、；」』）';
let ZY = {}, PHRASES = {}, FIX = {};
/** map：每個字最常見的讀音；phrases：介面用的多音詞；fix：題目裡哪一句的第幾個字要讀什麼 */
export function setZy(d) { ZY = d.map; PHRASES = d.phrases; FIX = d.fix; }
const fixOf = (t) => FIX[t] && Object.fromEntries(FIX[t].split(' ').map((x) => { const n = x.match(/^\d+/)[0]; return [n, x.slice(n.length)]; }));

/** 國字旁邊的小注音，和國字上下切齊 */
function charBox(ch, zy) {
  const tone = 'ˊˇˋ'.includes(zy.at(-1)) ? zy.at(-1) : '';
  const syms = [...zy].filter((c) => !'ˊˇˋ'.includes(c));
  const top = (3.6 - 1.2 * syms.length) / 2;
  return h('span', { class: 'zc' }, ch, h('span', { class: 'zcol', 'aria-hidden': 'true' },
    syms.map((s, i) => h('i', { style: `top:${top + 1.2 * i}em` }, s)),
    tone && h('i', { class: 'tone', style: `top:${top + 1.2 * (syms.length - 1) - 0.36}em` }, tone)));
}

/** 附注音的文字；「」裡是題目要考的字，不標注音（quoted：讀文章時照標）；＿ 是空格 */
export function zt(text, cls = '', quoted = false) {
  const fix = fixOf(text);
  const box = h('span', { class: 'zt ' + cls });
  let buf = '', quote = 0;
  const flush = () => {
    let s = buf; buf = '';
    let lead = '';
    while (s && PUNCT.includes(s[0])) { lead += s[0]; s = s.slice(1); }
    if (lead) { if (box.lastChild) box.lastChild.append(lead); else s = lead + s; }
    for (const p of s.match(/[^，：。？！；、 ]*[，：。？！；、 ]+|[^，：。？！；、 ]+/g) || []) box.append(h('span', { class: 'zp' }, p));
  };
  for (let i = 0; i < text.length;) {
    const c = text[i];
    if (c === '「') quote++;
    if (c === '」') quote = Math.max(0, quote - 1);
    const on = quoted || !quote, w = text.slice(i, i + 2), p = on && !fix && PHRASES[w];
    if (c === '＿') { flush(); box.append(h('span', { class: 'zc' }, h('span', { class: 'blank' }))); i++; continue; }
    if (p) { flush(); [...w].forEach((x, k) => box.append(charBox(x, p[k]))); i += 2; continue; }
    const z = on && (fix?.[i] || ZY[c]);
    if (z) { flush(); box.append(charBox(c, z)); } else buf += c;
    i++;
  }
  flush();
  return box;
}

/** 大的直式注音（一個音節） */
export function zv(z, cls = '') {
  const tone = 'ˊˇˋ'.includes(z.at(-1)) ? z.at(-1) : '';
  const syms = [...z].filter((c) => !'ˊˇˋ'.includes(c));
  return h('span', { class: 'zv ' + cls }, h('span', { class: 'zvs' }, syms.map((s) => h('i', { class: s === '˙' ? 'dot' : '' }, s))), tone && h('b', null, tone));
}

/** 題目上的字：國字、注音、注音句子（空格和方框用紅色） */
export function glyph(text, zhuyin) {
  if (zhuyin) return h('span', { class: 'gl' }, text, zv(zhuyin, 'side'));
  if (/[\u4e00-\u9fff]/.test(text)) {
    return h('span', { class: 'gl han' }, text.split(/(＿)/).map((p) => (p === '＿' ? h('span', { class: 'blank' }) : p)));
  }
  return h('span', { class: 'gl sent' }, text.split(' ').flatMap((w) => w.match(/［[^］]+］|＿|[˙ㄅ-ㄩ]+[ˊˇˋ]?|[^˙ㄅ-ㄩ＿［]+/g) || []).reduce((out, t) => {
    if (t === '＿') out.push(h('span', { class: 'w' }, h('span', { class: 'blank' })));
    else if (t[0] === '［') out.push(h('span', { class: 'w' }, zv(t.slice(1, -1), 'mark')));
    else if (isZhuyin(t)) out.push(h('span', { class: 'w' }, zv(t)));
    else if (out.length && t !== '＋') out.at(-1).append(t);
    else out.push(h('span', { class: 'w' }, t));
    return out;
  }, []));
}

/** 一行放不下就把字縮小 */
export function fit(root = document) {
  for (const el of root.querySelectorAll('.fit')) {
    el.style.fontSize = '';
    const w = el.clientWidth, need = el.scrollWidth;
    if (need > w + 1 && w > 0) el.style.fontSize = `${parseFloat(getComputedStyle(el).fontSize) * w / need * 0.98}px`;
  }
}

// ── 進度（存在這台裝置的瀏覽器） ──
const KEY = 'zhuyinquest.v1';
const D = { stars: {}, zhuyin: true, music: true, day: '', count: 0, streak: 0, best: 0, grade: 1 };
try { Object.assign(D, JSON.parse(localStorage.getItem(KEY) || '{}')); } catch { /* 不能存就只記在這一次 */ }
const save = () => { try { localStorage.setItem(KEY, JSON.stringify(D)); } catch { /* 同上 */ } };
const day = (off = 0) => { const d = new Date(); d.setDate(d.getDate() + off); return `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`; };
export const P = {
  get zhuyin() { return D.zhuyin; }, set zhuyin(v) { D.zhuyin = v; save(); },
  get music() { return D.music; }, set music(v) { D.music = v; save(); },
  get grade() { return D.grade; }, set grade(v) { D.grade = v; save(); },
  stars: (id) => D.stars[id] || 0,
  unlocked: (ch, li) => !!ch.open || li === 0 || P.stars(ch.levels[li - 1].id) > 0,
  total: () => Object.values(D.stars).reduce((a, b) => a + b, 0),
  today: () => (D.day === day() ? D.count : 0),
  best: () => D.best,
  finish(id, n) {
    if (n > P.stars(id)) D.stars[id] = n;
    if (D.day === day()) D.count++;
    else { D.streak = D.day === day(-1) ? D.streak + 1 : 1; D.day = day(); D.count = 1; D.best = Math.max(D.best, D.streak); }
    save();
  },
  reset() { Object.assign(D, { stars: {}, day: '', count: 0, streak: 0, best: 0 }); save(); },
};

/** 3D 柴柴：先放第一格，會動的圖載好再換上（系統設定「減少動態效果」時就只放第一格） */
const moving = {};
export function pup(img, n) {
  img.dataset.n = n;
  if (moving[n]?.ok) { img.src = `img/${n}.webp`; return img; }
  img.src = `img/still_${n}.webp`;
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return img;
  moving[n] ??= { wait: new Promise((res) => { const a = new Image(); a.onload = () => { moving[n].ok = true; res(); }; a.src = `img/${n}.webp`; }) };
  moving[n].wait.then(() => { if (img.dataset.n === n) img.src = `img/${n}.webp`; });
  return img;
}
