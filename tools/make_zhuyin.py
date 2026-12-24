"""產生畫面文字用的注音表（app/src/main/kotlin/ZyData.kt）。

掃描 Kotlin 原始碼的字串和 content.json 的文字，用 pypinyin 依上下文標音，
一個字最常見的讀音放進字表，在某些詞裡讀法不同的，另外放進詞表（多音字）。
新增文字或改了 content.json 後執行：python3 tools/make_zhuyin.py
（需要：pip install pypinyin opencc-python-reimplemented）
"""
import collections, glob, json, os, re
from opencc import OpenCC
from pypinyin import Style, pinyin

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SRC = os.path.join(ROOT, 'app/src/main/kotlin')
t2s = OpenCC('t2s')
HAN = re.compile(r'[\u4e00-\u9fff]')

# 台灣課本的讀法（不變調；一些和大陸不同的讀音）
FIXED = {
    '一': 'ㄧ', '不': 'ㄅㄨˋ', '期': 'ㄑㄧˊ', '誰': 'ㄕㄟˊ', '和': 'ㄏㄜˊ', '垃': 'ㄌㄜˋ', '圾': 'ㄙㄜˋ',
    '企': 'ㄑㄧˋ', '星': 'ㄒㄧㄥ', '暫': 'ㄓㄢˋ', '危': 'ㄨㄟˊ', '微': 'ㄨㄟˊ', '質': 'ㄓˊ', '綜': 'ㄗㄨㄥ',
    '液': 'ㄧˋ', '研': 'ㄧㄢˊ', '血': 'ㄒㄧㄝˇ', '寂': 'ㄐㄧˊ', '頸': 'ㄐㄧㄥˇ', '髮': 'ㄈㄚˇ',
    '妳': 'ㄋㄧˇ', '祂': 'ㄊㄚ', '牠': 'ㄊㄚ', '著': '˙ㄓㄜ', '台': 'ㄊㄞˊ', '臺': 'ㄊㄞˊ', '都': 'ㄉㄡ', '個': '˙ㄍㄜ',
}

# 自動判斷不出來的詞
MANUAL = {'喔喔叫': ['ㄨㄛ', 'ㄨㄛ', 'ㄐㄧㄠˋ']}


def fix(z):
    z = z.strip()
    if z.endswith('˙'):
        z = '˙' + z[:-1]
    return z


def readings(s):
    """一段文字每個字的注音（依上下文）"""
    simp = t2s.convert(s)
    out = []
    for ch, py in zip(s, pinyin(simp, style=Style.BOPOMOFO, errors=lambda x: [[c] for c in x])):
        out.append(fix(py[0]) if HAN.match(ch) else None)
    return out


def strings():
    found = []
    for p in glob.glob(SRC + '/*.kt'):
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
    c = json.load(open(os.path.join(ROOT, 'app/src/main/assets/content.json'), encoding='utf8'))

    def walk(o, key=None):
        if isinstance(o, dict):
            for k, v in o.items():
                walk(v, k)
        elif isinstance(o, list):
            for v in o:
                walk(v, key)
        elif isinstance(o, str) and key in ('text', 'title', 'short', 'subtitle', 'lines', 'teacher', None) and HAN.search(o):
            found.append(o)
    walk(c)
    return found


def main():
    texts = strings()
    count = collections.defaultdict(collections.Counter)
    per = []
    for s in texts:
        rs = readings(s)
        per.append((s, rs))
        for ch, z in zip(s, rs):
            if z:
                count[ch][FIXED.get(ch, z)] += 1
    default = {ch: FIXED.get(ch) or cnt.most_common(1)[0][0] for ch, cnt in count.items()}

    phrases = {}
    for s, rs in per:
        manual = set()
        for k in MANUAL:
            for m in re.finditer(re.escape(k), s):
                manual |= set(range(m.start(), m.end()))
        for i, (ch, z) in enumerate(zip(s, rs)):
            if not z or ch in FIXED or z == default[ch] or i in manual:
                continue
            # 和前一個字（沒有的話就後一個字）組成兩字詞
            if i > 0 and rs[i - 1]:
                w, zs = s[i - 1:i + 1], [default.get(s[i - 1], rs[i - 1]), z]
            elif i + 1 < len(s) and rs[i + 1]:
                w, zs = s[i:i + 2], [z, default.get(s[i + 1], rs[i + 1])]
            else:
                continue
            if any(j in manual for j in range(s.find(w, max(0, i - 1)), s.find(w, max(0, i - 1)) + len(w))):
                continue
            phrases.setdefault(w, zs)

    phrases.update(MANUAL)
    lines = []
    row = []
    for ch in sorted(default):
        row.append(f'{ch}:{default[ch]}')
        if len(row) == 16:
            lines.append(' '.join(row)); row = []
    if row:
        lines.append(' '.join(row))
    ph = ',\n'.join(f'        "{w}" to listOf({", ".join(chr(34) + z + chr(34) for z in zs)})' for w, zs in sorted(phrases.items()))
    kt = f'''package com.jerry.zhuyinquest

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
