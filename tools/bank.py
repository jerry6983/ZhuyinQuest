# -*- coding: utf-8 -*-
"""二到六年級題庫（tools/bank/g2~g6.txt）→ 關卡。每年級 10 單元、每單元 5 關。

檔案格式（一行一筆）：
  # 單元名 emoji
  W 字 注音 語詞|例句          ×8
  X 句子（空格用 ＿）|正解 錯1 錯2  ×6   形近字、同音字
  S 主題|老師的說明            接著 Q 題目|正解 錯1 錯2
  R 文章標題                  接著 L 內文、Q 題目|正解 錯1 錯2
"""
import os, random, re
import zy
HERE = os.path.dirname(os.path.abspath(__file__))
GN = '零一二三四五六'
COLORS = ['#5E9E5A', '#C8664A', '#4F9A8E', '#B5895A', '#8E7CC3', '#C9A227', '#00897B', '#4C84B8', '#C26A8A', '#7A9A3A']


def parse(g):
    units, cur, sec = [], None, None
    for n, l in enumerate(open(os.path.join(HERE, 'bank', f'g{g}.txt'), encoding='utf8'), 1):
        l = l.strip()
        if not l: continue
        k, v = l[0], l[2:]
        if k == '#':
            t, e = v.rsplit(' ', 1); cur = dict(title=t, emoji=e, W=[], X=[], S=None, R=None); units.append(cur)
        elif k == 'W':
            a, s = v.split('|'); c, z, w = a.split(); cur['W'].append((c, z, w, s))
        elif k == 'X':
            s, o = v.split('|'); cur['X'].append((s, o.split()))
        elif k == 'S': t, e = v.split('|'); sec = cur['S'] = dict(title=t, intro=e, Q=[])
        elif k == 'R': sec = cur['R'] = dict(title=v, L=[], Q=[])
        elif k == 'L': sec['L'].append(v)
        elif k == 'Q': q, o = v.split('|'); sec['Q'].append((q, o.split()))
        else: raise ValueError((g, n, l))
    return units


# ── 注音的干擾選項：換聲調、換容易混淆的聲母韻母 ──
SWAP = [('ㄓ', 'ㄗ'), ('ㄔ', 'ㄘ'), ('ㄕ', 'ㄙ'), ('ㄋ', 'ㄌ'), ('ㄈ', 'ㄏ'), ('ㄣ', 'ㄥ'), ('ㄢ', 'ㄤ'), ('ㄐ', 'ㄑ'), ('ㄅ', 'ㄆ'), ('ㄉ', 'ㄊ'), ('ㄍ', 'ㄎ'), ('ㄛ', 'ㄡ'), ('ㄞ', 'ㄟ'), ('ㄖ', 'ㄌ'), ('ㄧ', 'ㄩ'), ('ㄠ', 'ㄡ'), ('ㄝ', 'ㄞ'), ('ㄜ', 'ㄛ')]


def near(z, ch, rnd, n):
    ok = zy.valid(); own = {zy.fix(x) for x in zy.tables()[2].get(ch, [])}
    base, tone = z.rstrip('ˊˇˋ'), z[-1] if z[-1] in 'ˊˇˋ' else ''
    a = [base + t for t in ('', 'ˊ', 'ˇ', 'ˋ') if t != tone]
    b = []
    for x, y in SWAP:
        for p, q in ((x, y), (y, x)):
            if p in base: b += [base.replace(p, q) + tone]
    a = [x for x in a if x in ok and x not in own]; b = [x for x in dict.fromkeys(b) if x in ok and x not in own and x != z]
    rnd.shuffle(a); rnd.shuffle(b)
    if len(a) + len(b) < n:  # 選項不夠：連聲母、聲調一起換
        more = [x.rstrip('ˊˇˋ').replace(p, q) + t for x in [z] for y in SWAP for p, q in (y, y[::-1]) if p in x for t in ('', 'ˊ', 'ˇ', 'ˋ')]
        more = [x for x in dict.fromkeys(more) if x in ok and x not in own and x != z and x not in a + b]
        rnd.shuffle(more); a = more + a
    out = []
    while len(out) < n and (a or b):
        if b: out.append(b.pop())
        if len(out) < n and a: out.append(a.pop())
    while len(out) < n:  # 還是不夠：找一樣長、同聲調的音
        x = rnd.choice(sorted(v for v in ok if len(v) == len(z) and '˙' not in v and v not in own and v not in out and v != z)); out.append(x)
    return out


def fits(sentence, i, c):
    """把 c 放進空格，會不會變成另一個常見的詞（會的話就不能當錯的選項）"""
    words = zy.tables()[0]
    s = sentence[:i] + c + sentence[i + 1:]
    return any(s[a:b] in words for a in range(max(0, i - 3), i + 1) for b in range(i + 1, min(len(s), i + 4) + 1) if b - a >= 2)


def build(g, H, warn):
    """H：build_content 的 say / pick / card / sound / line"""
    rnd = random.Random(1000 + g)
    n4 = 3 if g < 4 else 4
    out = []
    for ui, u in enumerate(parse(g)):
        uid = f'g{g}u{ui + 1:02d}'; W = u['W']
        if len(W) != 8 or len(u['X']) != 6 or len(u['R']['Q']) != 4 or len(u['S']['Q']) < 7 or len(u['R']['L']) != 4: warn(uid, '題數不對', len(W), len(u['X']), len(u['S']['Q']))
        chars = [w[0] for w in W]
        if len(set(chars)) != 8: warn(uid, '生字重複', chars)
        sh = lambda xs: rnd.sample(list(xs), len(xs))
        def opts(o): return sh(o)
        # 1 認識生字
        L1 = [H.say('先認識新的字。看一看、聽一聽，再回答問題。')]
        for half in (W[:4], W[4:]):
            for c, z, w, s in half:
                L1.append(H.card(c, f'「{c}」，{w}的{c}。{s}', f'{w}的{c}。{s}', word=w, zhuyin=z))
            for c, z, w, s in sh(half):
                L1.append(H.pick('這個字怎麼唸？', z, opts([z] + near(z, c, rnd, n4 - 1)), show=c))
        # 2 語詞填空
        L2 = [H.say('讀一讀句子，把少了的字找回來。')]
        for c, z, w, s in sh(W):
            i = s.find(w); 
            if i < 0: warn(uid, '例句裡沒有語詞', w, s); continue
            i += w.index(c)
            bad = [x for x in chars if x != c and not fits(s, i, x)]
            L2.append(H.pick('選出正確的字，把句子補完整。', c, opts([c] + rnd.sample(bad, n4 - 1)), show=s.replace(c, '＿')))
        for c, z, w, s in rnd.sample(W, 4):
            L2.append(H.pick('仔細聽，是哪一個語詞？', w, opts([w] + rnd.sample([x[2] for x in W if x[2] != w], 2)), sound_tts=w))
        # 3 小心錯別字
        L3 = [H.say('有些字長得很像，或是聲音一樣。看清楚再選喔！')]
        for s, o in sh(u['X']):
            i = s.index('＿')
            if len(set(o)) != 3 or s.count('＿') != 1: warn(uid, '選項重複', s, o)
            for x in o[1:]:
                if fits(s, i, x): warn(uid, '也可能對', s, x)
            if not fits(s, i, o[0]): warn(uid, '正解查不到詞', s, o[0])
            p = H.pick('選出正確的字，把句子補完整。', o[0], opts(o), show=s); p['hint'] = H.sound(s.replace('＿', o[0])); L3.append(p)
        for c, z, w, s in rnd.sample(W, 4):
            bad = [x for x in W if x[1] != z]
            L3.append(H.pick('這個注音是哪一個字？', c, opts([c] + [x[0] for x in rnd.sample(bad, n4 - 1)]), show=z))
        # 4 語文技巧
        L4 = [H.say(u['S']['intro'])]
        for q, o in u['S']['Q']:
            if len(set(o)) != 3: warn(uid, 'S 選項', q, o)
            o = [x.replace('_', ' ') for x in o]
            L4.append(H.pick('想一想，選出正確的答案。', o[0], opts(o), show=q))
        # 5 閱讀
        R = u['R']
        L5 = [{'t': 'read', **H.line('先讀一讀這篇文章，讀完按下一步。'), 'title': R['title'], 'lines': R['L'], 'passage': H.sound(R['title'] + '。' + ''.join(R['L']))}]
        for q, o in R['Q']:
            if len(set(o)) != 3: warn(uid, 'R 選項', q, o)
            L5.append({**H.pick('選出正確的答案。', o[0], opts(o), show=q), 'ref': True})
        for c, z, w, s in rnd.sample(W, 3):
            L5.append(H.pick('這個字怎麼唸？', z, opts([z] + near(z, c, rnd, n4 - 1)), show=c))
        for c, z, w, s in W:
            got = zy.read(w)[w.index(c)]
            if got != z: warn(uid, '注音不同', c, z, w, got)
        lv = [('認識生字', L1), ('語詞填空', L2), ('小心錯別字', L3), (u['S']['title'], L4), (f'閱讀 {R["title"]}', L5)]
        out.append({'id': uid, 'grade': g, 'title': u['title'], 'short': u['title'], 'emoji': u['emoji'], 'subtitle': f'{GN[g]}年級・第 {ui + 1} 單元', 'color': COLORS[ui],
                    'levels': [{'id': f'{uid}l{i + 1}', 'title': t, 'steps': s} for i, (t, s) in enumerate(lv)]})
    if len(out) != 10: warn(g, '單元數', len(out))
    return out
