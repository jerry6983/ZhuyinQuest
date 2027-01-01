"""產生畫面文字用的注音表（app/src/main/kotlin/ZyData.kt）。

掃描 Kotlin、網頁的字串和 content.json 的文字，用 zy.py（台灣讀音詞庫）標音。
一個字最常見的讀音放進字表；介面文字裡讀法不同的詞放進詞表；
題目裡讀法不同的地方記在 assets/zy.json（句子 → 第幾個字讀什麼），每一句都照上下文標對。
新增文字或改了 content.json 後執行：python3 tools/make_zhuyin.py
"""
import collections, glob, json, os, re
import zy

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SRC = os.path.join(ROOT, 'app/src/main/kotlin')
HAN = zy.HAN


def strings():
    """(介面文字, 題目文字)"""
    found = []
    for p in glob.glob(SRC + '/*.kt') + glob.glob(ROOT + '/app/src/paid/java/*.kt'):
        if p.endswith('ZyData.kt'):
            continue
        for m in re.finditer(r'"((?:[^"\\]|\\.)*)"', open(p, encoding='utf8').read()):
            if HAN.search(m.group(1)):
                found.append(re.sub(r'\$\{[^}]*\}|\$\w+', ' ', m.group(1)))
    for p in glob.glob(ROOT + '/web/js/*.js'):  # 網頁版的文字
        for m in re.finditer(r"'([^'\n]*)'|`([^`]*)`", open(p, encoding='utf8').read()):
            t = m.group(1) or m.group(2) or ''
            if HAN.search(t):
                found.append(re.sub(r'\$\{[^}]*\}', ' ', t))
    ui, found = found, []
    c = json.load(open(os.path.join(ROOT, 'app/src/main/assets/content.json'), encoding='utf8'))

    def walk(o, key=None):
        if isinstance(o, dict):
            show = o.get('show') or ''
            if '＿' in show and HAN.search(str(o.get('answer'))):  # 填空題：用填好的句子來判斷讀音
                rs = zy.read(show.replace('＿', o['answer'])); out = []
                for a in show:
                    if a == '＿': out.append(None); del rs[:len(o['answer'])]
                    else: out.append(rs.pop(0))
                found.append((show, out))
            for k, v in o.items():
                walk(v, k)
        elif isinstance(o, list):
            for v in o:
                walk(v, key)
        elif isinstance(o, str) and key in ('text', 'title', 'short', 'subtitle', 'lines', 'teacher', 'word', 'options', 'show', None) and not ('＿' in o and key == 'show') and HAN.search(o):
            found.append(o)
    walk(c)
    return ui, found


def main():
    ui, body = strings()
    per = {s: rs for s, rs in (x if isinstance(x, tuple) else (x, zy.read(x)) for x in body)}
    uip = {s: zy.read(s) for s in ui}
    count = collections.defaultdict(collections.Counter)
    for s, rs in [*per.items(), *uip.items()]:
        for ch, z in zip(s, rs):
            if z: count[ch][z] += 1
    default = {ch: zy.CHAR.get(ch) if zy.CHAR.get(ch) in cnt else cnt.most_common(1)[0][0] for ch, cnt in count.items()}

    phrases = {}
    for s, rs in uip.items():
        for i, z in enumerate(rs):
            if z and z != default[s[i]]:
                a = i - 1 if i > 0 and rs[i - 1] else i
                w = s[a:a + 2]
                if len(w) == 2 and None not in rs[a:a + 2]: phrases[w] = rs[a:a + 2]

    def simulate(s):
        out, i = [], 0
        while i < len(s):
            w = s[i:i + 2]
            if w in phrases: out += phrases[w]; i += 2
            else: out.append(default.get(s[i])); i += 1
        return out

    over = {}
    for s, rs in per.items():
        d = [f'{k}{z}' for k, (z, m) in enumerate(zip(rs, simulate(s))) if z and z != m]
        if d: over[s] = ' '.join(d)
    json.dump(over, open(os.path.join(ROOT, 'app/src/main/assets/zy.json'), 'w', encoding='utf8'), ensure_ascii=False, separators=(',', ':'))
    print('題目裡有多音字的句子', len(over))

    lines = []
    row = []
    for ch in sorted(default):
        row.append(f'{ch}:{default[ch]}')
        if len(row) == 16:
            lines.append(' '.join(row)); row = []
    if row:
        lines.append(' '.join(row))
    ph = ',\n'.join(f'        "{w}" to listOf({", ".join(chr(34) + z + chr(34) for z in zs)})' for w, zs in sorted(phrases.items()))
    kt = f'''package com.xiaobenzhang.zhuyin

// 由 tools/make_zhuyin.py 產生，不要手動修改
object ZyData {{
    private const val RAW = """
{chr(10).join(lines)}
"""
    val map: Map<Char, String> = RAW.trim().split(Regex("\\\\s+"))
        .filter {{ it.length >= 3 && it[1] == ':' }}
        .associate {{ it[0] to it.substring(2) }}

    /** 多音字：在這些詞裡讀不一樣的音 */
    val phrases: Map<String, List<String>> = mapOf(
{ph},
    )
}}
'''
    open(os.path.join(SRC, 'ZyData.kt'), 'w', encoding='utf8').write(kt)
    print(len(default), '字', len(phrases), '詞')


if __name__ == '__main__':
    main()
