"""背景音樂：每個音都是寫出來的（MIDI），再用 SoundFont 演奏。
  home   《柴柴上學去》C 大調 112 BPM，首頁和地圖：木琴主旋律、撥弦、長笛
  lesson 《安靜想一想》G 大調 84 BPM，關卡裡：音樂盒、電鋼琴，留空間給老師說話
執行：python3 compose.py  →  out/*.mid、*.wav（頭尾可以無縫循環）
需要：pip install mido；pip install --no-deps tinysoundfont；SoundFont /usr/share/sounds/sf2/TimGM6mb.sf2"""
import os, random, struct, wave
import mido
HERE = os.path.dirname(os.path.abspath(__file__)); OUT = os.path.join(HERE, 'out'); os.makedirs(OUT, exist_ok=True)
TPB = 480
N = {c: i for c, i in zip(['C', 'C#', 'D', 'Eb', 'E', 'F', 'F#', 'G', 'G#', 'A', 'Bb', 'B'], range(12))}
p = lambda s: 12 * (int(s[-1]) + 1) + N[s[:-1]]
CH = {'C': 'C E G', 'Am': 'A C E', 'F': 'F A C', 'G': 'G B D', 'G7': 'G B D F', 'Dm': 'D F A', 'Em': 'E G B', 'D': 'D F# A', 'D7': 'D F# A C', 'Bm': 'B D F#', 'E7': 'E G# B D', 'Am7': 'A C E G', 'Gmaj7': 'G B D F#', 'Cmaj7': 'C E G B', 'Em7': 'E G B D'}


class Song:
    def __init__(s, name, bpm, bars, seed): s.name, s.bpm, s.bars, s.ev, s.r = name, bpm, bars, [], random.Random(seed)
    def inst(s, ch, prog, vol, pan, rev=50):
        s.ev += [(-1, ch, 'pc', prog, 0), (-1, ch, 'cc', 7, vol), (-1, ch, 'cc', 10, pan), (-1, ch, 'cc', 91, rev)]
    def note(s, ch, beat, dur, pitch, vel, jit=.012):
        """力度和時間都有一點點不整齊，聽起來才像人彈的"""
        t = max(0, beat + s.r.uniform(-jit, jit)); v = max(20, min(112, int(vel + s.r.uniform(-6, 6))))
        s.ev += [(t, ch, 'on', pitch, v), (t + dur, ch, 'off', pitch, 0)]
    def tune(s, ch, bar, text, vel, up=0, stretch=1.0):
        """text：音名:拍數，R 是休止；每個 | 是一小節"""
        b = bar * 4
        for m in text.split('|'):
            t = b
            for tok in m.split():
                n, d = tok.split(':'); d = float(d)
                if n != 'R':
                    acc = 7 if t == b else 3 if (t - b) % 2 == 0 else 0
                    s.note(ch, t, d * .92 * stretch, p(n) + up, vel + acc)
                t += d
            assert abs(t - b - 4) < 1e-6, (s.name, m, t - b)
            b += 4
    def save(s):
        mid = mido.MidiFile(ticks_per_beat=TPB); tr = mido.MidiTrack(); mid.tracks.append(tr)
        tr.append(mido.MetaMessage('track_name', name=s.name, time=0)); tr.append(mido.MetaMessage('set_tempo', tempo=mido.bpm2tempo(s.bpm), time=0))
        L = s.bars * 4; ev = []
        for t, *e in s.ev:
            if t < 0: ev.append((0, 0, e)); continue
            for k in (0, 1): ev.append(((t + L * k), 1 if e[1] == 'off' else 2, e))  # 演奏兩遍，取第二遍 → 尾音接得回開頭
        ev.sort(key=lambda x: (x[0], x[1])); now = 0
        for t, _, (ch, k, a, b) in ev:
            tk = round(t * TPB); dt = tk - now; now = tk
            tr.append(mido.Message('program_change', channel=ch, program=a, time=dt) if k == 'pc' else mido.Message('control_change', channel=ch, control=a, value=b, time=dt) if k == 'cc'
                      else mido.Message('note_on' if k == 'on' else 'note_off', channel=ch, note=a, velocity=b, time=dt))
        mid.save(os.path.join(OUT, s.name + '.mid')); return mid


def voicing(c, low): return sorted(next(x for x in range(low, low + 12) if x % 12 == N[n]) for n in CH[c].split())


def home():
    s = Song('home', 112, 32, 5); M, G, PZ, BS, FL, D = 0, 1, 2, 3, 4, 9
    s.inst(M, 12, 104, 58); s.inst(G, 9, 58, 84, 70); s.inst(PZ, 45, 80, 40); s.inst(BS, 32, 88, 64, 20); s.inst(FL, 73, 78, 74, 70); s.inst(D, 0, 62, 64, 20)
    A = 'E5:.5 G5:.5 A5:.5 G5:.5 E5:1 C5:1 | D5:.5 E5:.5 G5:.5 E5:.5 D5:1.5 R:.5 | C5:.5 E5:.5 F5:.5 A5:.5 G5:1 E5:1 | D5:.5 E5:.5 D5:.5 B4:.5 C5:1.5 R:.5'
    A1 = 'E5:.5 G5:.5 A5:.5 G5:.5 E5:1 C5:1 | D5:.5 E5:.5 G5:.5 A5:.5 G5:1.5 R:.5 | A5:.5 A5:.5 G5:.5 E5:.5 F5:1 D5:1 | G5:.5 E5:.5 D5:.5 B4:.5 C5:1 R:1'
    B = 'F5:1.5 G5:.5 A5:1 C6:1 | G5:1.5 E5:.5 C5:2 | F5:1.5 G5:.5 A5:1 F5:1 | E5:1 G5:1 R:2 | A5:1.5 B5:.5 C6:1 A5:1 | G5:1.5 E5:.5 G5:2 | F5:1 E5:1 D5:1 A5:1 | G5:2 R:2'
    prog = 'C G Am G | F C F-G C'.replace('| ', '').split()
    ca = ['C', 'G', 'F', 'G7-C', 'C', 'G', 'F-Dm', 'G7-C']; cb = ['F', 'C', 'F', 'C', 'F', 'C', 'Dm', 'G7']
    form = ca + ca + cb + ca
    s.tune(M, 0, A, 84); s.tune(M, 4, A1, 86)
    s.tune(M, 8, A, 88); s.tune(M, 12, A1, 90); s.tune(G, 8, A, 62, 12); s.tune(G, 12, A1, 62, 12)   # 第二次加鐵琴
    s.tune(FL, 16, B, 76)                                                                          # B 段換長笛
    for b in range(16, 24):                                                                       # 木琴改彈分解和弦
        v = voicing(cb[b - 16], 72)
        for i, k in enumerate([0, 1, 2, 1, 0, 1, 2, 1]):
            if (b, i) != (23, 7): s.note(M, b * 4 + i * .5, .4, v[k], 58)
    s.tune(M, 24, A, 90); s.tune(M, 28, A1, 88); s.tune(FL, 24, 'R:4 | R:2 G5:.5 A5:.5 B5:1 | C6:2 A5:2 | B5:1 G5:1 E5:2 | R:4 | R:2 B5:.5 A5:.5 G5:1 | A5:2 F5:2 | D5:1 F5:1 E5:1 R:1', 60)
    for b, c in enumerate(form):
        half = c.split('-'); half = half * 2 if len(half) == 1 else half
        for h, cc in enumerate(half):
            v = voicing(cc, 60); root = voicing(cc, 36)[0] if False else next(x for x in range(33, 45) if x % 12 == N[CH[cc].split()[0]])
            t = b * 4 + h * 2
            s.note(BS, t, .8, root, 82); s.note(BS, t + 1, .5, root + (7 if root + 7 < 50 else -5), 64) if h or b % 2 else None
            for off in (.5, 1.5):
                for i, n in enumerate(v[:3]): s.note(PZ, t + off + i * .012, .3, n, 60 if off == .5 else 54)
        if b >= 4:
            for i in range(8): s.note(D, b * 4 + i * .5, .1, 70, 40 if i % 2 else 26, .006)   # 沙鈴
            s.note(D, b * 4, .1, 36, 50); s.note(D, b * 4 + 2, .1, 36, 40)
            if b >= 8: s.note(D, b * 4 + 1, .1, 37, 34); s.note(D, b * 4 + 3, .1, 37, 38)
        if b % 8 == 7:
            for i, n in enumerate((77, 77, 76)): s.note(D, b * 4 + 3 + i * .25, .1, n, 44)       # 木魚小過門
    return s


def lesson():
    s = Song('lesson', 84, 24, 9); B, E, PD, BS, H = 0, 1, 2, 3, 4
    s.inst(B, 10, 86, 74, 80); s.inst(E, 4, 80, 54, 60); s.inst(PD, 89, 46, 64, 80); s.inst(BS, 32, 74, 64, 20); s.inst(H, 46, 62, 84, 80)
    ca = ['G', 'Em7', 'Cmaj7', 'D7', 'G', 'Em7', 'Am7', 'D7']; cb = ['Cmaj7', 'Bm', 'Am7', 'G', 'C', 'Bm', 'Am7', 'D7']
    form = ca + cb + ca[:6] + ['Am7', 'D7']
    s.tune(B, 0, 'B5:1.5 A5:.5 G5:2 | R:2 E5:1 G5:1 | E5:3 R:1 | R:4 | B5:1.5 A5:.5 G5:1 D6:1 | B5:3 R:1 | C6:1 B5:1 A5:2 | R:4', 62, 0, 1.5)
    s.tune(H, 8, 'E5:1 G5:1 B5:2 | A5:1 F#5:1 D5:2 | C5:1 E5:1 G5:2 | G5:1 D5:1 B4:2 | E5:1 G5:1 C6:2 | B5:1 F#5:1 D5:2 | C5:1 E5:1 A5:2 | F#5:2 R:2', 56, 0, 1.6)
    s.tune(B, 16, 'B5:1.5 A5:.5 G5:2 | R:2 E5:1 G5:1 | E5:2 G5:1 E5:1 | A5:3 R:1 | D6:1.5 B5:.5 G5:2 | R:2 B5:1 A5:1 | G5:1 E5:1 A5:2 | R:4', 64, 0, 1.5)
    for b, c in enumerate(form):
        v = voicing(c, 55); root = next(x for x in range(31, 43) if x % 12 == N[CH[c].split()[0]])
        for i, k in enumerate((0, 1, 2, len(v) - 1, 2, 1)):   # 電鋼琴慢慢分解和弦
            s.note(E, b * 4 + i * .5 + (.5 if i > 2 else 0), 1.2, v[k], 50 - i * 2)
        s.note(BS, b * 4, 1.8, root, 60); s.note(BS, b * 4 + 2.5, 1.2, root + 7, 46)
        for n in v[:3]: s.note(PD, b * 4, 3.9, n + 12, 40, .02)
    return s


def render(s):
    import tinysoundfont, numpy as np
    SR = 44100
    mid = s.save(); syn = tinysoundfont.Synth(samplerate=SR, gain=-6); sf = syn.sfload('/usr/share/sounds/sf2/TimGM6mb.sf2')
    for ch in range(16): syn.program_select(ch, sf, 128 if ch == 9 else 0, 0)
    L = s.bars * 4 * 60 / s.bpm; total = int(L * 2 * SR) + SR; buf = []
    pos, t = 0, 0.0
    def upto(x):
        nonlocal pos
        n = x - pos
        if n > 0: buf.append(np.frombuffer(bytes(syn.generate(n)), dtype=np.float32).copy()); pos = x
    for m in mid:   # 依時間播放
        t += m.time; upto(int(t * SR))
        if m.type == 'note_on': syn.noteon(m.channel, m.note, m.velocity)
        elif m.type == 'note_off': syn.noteoff(m.channel, m.note)
        elif m.type == 'program_change': syn.program_select(m.channel, sf, 128 if m.channel == 9 else 0, m.program)
        elif m.type == 'control_change': syn.control_change(m.channel, m.control, m.value)
    upto(total)
    a = np.concatenate(buf).reshape(-1, 2)
    # 簡單的房間殘響（在整段兩遍上做，循環時才接得起來）
    wet = np.zeros_like(a)
    for ms, g in ((31, .20), (47, .17), (73, .13), (101, .10), (139, .07), (187, .045)):
        d = int(SR * ms / 1000); wet[d:] += a[:-d][:, ::-1] * g
    a = a + wet * .8
    i0 = int(round(L * SR)); a = a[i0:i0 * 2]; a /= np.abs(a).max() * 1.12
    with wave.open(os.path.join(OUT, s.name + '.wav'), 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((a * 32767).astype('<i2').tobytes())
    print(s.name, round(L, 2), '秒', '接縫差', np.abs(a[0] - a[-1]).max())


if __name__ == '__main__':
    for f in (home, lesson): render(f())
