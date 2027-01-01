// 老師的聲音（預錄曉臻）、背景音樂、音效、語音辨識
import { P, getJson } from './util.js';

let index = {};
const packs = {};
export const loadVoice = async () => { index = await getJson('voice.json'); };
/** 有些工具存檔時會在 mp3 開頭加一段 ID3 標籤，切掉才不會唸錯位置 */
async function untag(b) {
  const t = new Uint8Array(await b.slice(0, 10).arrayBuffer());
  return t[0] === 73 && t[1] === 68 && t[2] === 51 ? b.slice(10 + (t[6] << 21 | t[7] << 14 | t[8] << 7 | t[9])) : b;
}
export const preload = (name) => (packs[name] ??= !Object.values(index).some((v) => v[0] === name) ? Promise.resolve(null) : fetch(`voice/${name}.mp3`).then((r) => { if (!r.ok) throw 0; return r.blob(); }).then(untag).catch(() => { delete packs[name]; return null; }));

const el = new Audio();
let turn = 0, finish = null, url = '';
const talking = (on) => { document.body.classList.toggle('talking', on); duck(on); };
export function stop() {
  turn++;
  el.pause();
  if (window.speechSynthesis) speechSynthesis.cancel();
  finish?.(); finish = null;
  talking(false);
}

/** 唸一句話，唸完（或被打斷）才回來 */
export async function speak(tts) {
  stop();
  const me = turn;
  const at = index[tts];
  const blob = at && await preload(at[0]);
  if (me !== turn) return;
  talking(true);
  await new Promise((done) => {
    finish = done;
    if (blob) {
      URL.revokeObjectURL(url);
      url = URL.createObjectURL(blob.slice(at[1], at[1] + at[2], 'audio/mpeg'));
      el.src = url; el.onended = done; el.onerror = done;
      el.play().catch(done);
    } else synth(tts, done);
  });
  if (me === turn) { finish = null; talking(false); }
}

/** 還沒錄音的句子：用瀏覽器的台灣中文女聲 */
function synth(text, done) {
  const S = window.speechSynthesis;
  const all = S ? S.getVoices().filter((v) => /^(zh|cmn)[-_]TW/i.test(v.lang)) : [];
  if (!all.length) { setTimeout(done, Math.min(6000, 900 + text.length * 90)); return; }
  const u = new SpeechSynthesisUtterance(text);
  u.lang = 'zh-TW'; u.rate = 0.9; u.pitch = 1.1;
  u.voice = all.find((v) => /hsiaochen|hsiaoyu|yating|hanhan|mei-?jia|google|女|female/i.test(v.name)) || all[0];
  u.onend = done; u.onerror = done;
  setTimeout(done, 3000 + text.length * 350);
  S.speak(u);
}
if (window.speechSynthesis) speechSynthesis.getVoices();

// ── 音樂和音效：瀏覽器規定要點過畫面才能出聲 ──
let ctx, gain, src;
const buf = {};
const SILENT = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAIA+AAACABAAZGF0YQAAAAA=';
export function unlock() {
  if (ctx) { ctx.resume(); return; }
  const AC = window.AudioContext || window.webkitAudioContext;
  if (!AC) return;
  ctx = new AC(); gain = ctx.createGain(); gain.connect(ctx.destination); gain.gain.value = 0.16;
  if (el.paused) { el.src = SILENT; el.play().catch(() => {}); }
  for (const n of ['ok', 'bad', 'bgm', 'lesson']) {
    fetch(`audio/${n}.mp3`).then((r) => r.arrayBuffer()).then((b) => ctx.decodeAudioData(b)).then((b) => { buf[n] = b; if (n === want) music(); }).catch(() => {});
  }
}
let want = 'bgm', now = '';
/** 換歌：首頁是 bgm，關卡裡是比較安靜的 lesson */
export function song(n) { want = n; music(); }
export function music() {
  if (!ctx || !buf[want]) return;
  if (src && now !== want) { src.stop(); src = null; }
  if (P.music && !src) { now = want; src = ctx.createBufferSource(); src.buffer = buf[want]; src.loop = true; src.connect(gain); src.start(); }
  if (!P.music && src) { src.stop(); src = null; }
}
function duck(on) { if (ctx) gain.gain.setTargetAtTime(on ? 0.05 : 0.16, ctx.currentTime, 0.15); }
export function sfx(n) {
  if (!ctx || !buf[n]) return;
  const s = ctx.createBufferSource(), g = ctx.createGain();
  g.gain.value = 0.6; s.buffer = buf[n]; s.connect(g).connect(ctx.destination); s.start();
}
document.addEventListener('visibilitychange', () => { if (document.hidden) { stop(); ear.cancel(); ctx?.suspend(); } else ctx?.resume(); });

// ── 語音辨識 ──
const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
export const ear = {
  ok: !!SR,
  rec: null,
  cancel() { const r = this.rec; this.rec = null; duck(false); try { r?.abort(); } catch { /* 已經停了 */ } },
  /** 回傳 { heard: [...] }、{ silent: true } 或 { off: true }（這裡不能用麥克風） */
  listen() {
    this.cancel();
    return new Promise((done) => {
      let r;
      const end = (v) => { if (this.rec === r) this.rec = null; clearTimeout(t); duck(false); done(v); };
      const t = setTimeout(() => { try { r.stop(); } catch { /* 沒開始 */ } setTimeout(() => end({ silent: true }), 1500); }, 8000);
      try {
        r = new SR(); this.rec = r;
        r.lang = 'zh-TW'; r.maxAlternatives = 5; r.interimResults = false;
        r.onresult = (e) => end({ heard: [...e.results[0]].map((a) => a.transcript.trim()).filter(Boolean) });
        r.onerror = (e) => {
          if (e.error === 'aborted') return end({ cancelled: true });
          if (e.error === 'no-speech') return end({ silent: true });
          this.ok = false; end({ off: true });
        };
        r.onend = () => end({ silent: true });
        duck(true); r.start();
      } catch { this.ok = false; end({ off: true }); }
    });
  },
};
export const matches = (heard, accept, lenient) => heard.length > 0 && (lenient || heard.some((t) => [...t].slice(0, 4).some((c) => accept.includes(c))));
