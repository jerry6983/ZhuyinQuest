"""台灣讀音：用小麥注音（McBopomofo，MIT 授權）的詞庫，最長詞優先替一段文字標注音。
詞庫檔放在 tools/data/，標的是本調（一、不 不變調），和課本一樣。"""
import functools, os, re
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data')
HAN = re.compile(r'[\u4e00-\u9fff]')

# 台灣課本的讀法（單字）；詞庫沒有收到的詞也在這裡補
CHAR = {
    '一': 'ㄧ', '不': 'ㄅㄨˋ', '和': 'ㄏㄜˊ', '誰': 'ㄕㄟˊ', '著': '˙ㄓㄜ', '個': '˙ㄍㄜ', '了': '˙ㄌㄜ', '的': '˙ㄉㄜ', '得': '˙ㄉㄜ', '地': 'ㄉㄧˋ',
    '嗎': '˙ㄇㄚ', '吧': '˙ㄅㄚ', '呢': '˙ㄋㄜ', '啊': '˙ㄚ', '們': '˙ㄇㄣ', '長': 'ㄔㄤˊ', '大': 'ㄉㄚˋ', '好': 'ㄏㄠˇ', '還': 'ㄏㄞˊ', '會': 'ㄏㄨㄟˋ',
    '為': 'ㄨㄟˋ', '只': 'ㄓˇ', '都': 'ㄉㄡ', '看': 'ㄎㄢˋ', '中': 'ㄓㄨㄥ', '上': 'ㄕㄤˋ', '下': 'ㄒㄧㄚˋ', '這': 'ㄓㄜˋ', '那': 'ㄋㄚˋ', '把': 'ㄅㄚˇ',
    '種': 'ㄓㄨㄥˇ', '重': 'ㄓㄨㄥˋ', '樂': 'ㄌㄜˋ', '行': 'ㄒㄧㄥˊ', '分': 'ㄈㄣ', '數': 'ㄕㄨˋ', '相': 'ㄒㄧㄤ', '教': 'ㄐㄧㄠ', '背': 'ㄅㄟˋ', '子': '˙ㄗ',
    '想': 'ㄒㄧㄤˇ', '沒': 'ㄇㄟˊ', '有': 'ㄧㄡˇ', '來': 'ㄌㄞˊ', '覺': 'ㄐㄩㄝˊ', '要': 'ㄧㄠˋ', '喔': 'ㄛ', '啦': '˙ㄌㄚ', '嘛': '˙ㄇㄚ',
    '期': 'ㄑㄧˊ', '髮': 'ㄈㄚˇ', '血': 'ㄒㄧㄝˇ', '牠': 'ㄊㄚ', '過': 'ㄍㄨㄛˋ', '倒': 'ㄉㄠˋ', '轉': 'ㄓㄨㄢˇ', '處': 'ㄔㄨˋ', '更': 'ㄍㄥˋ', '少': 'ㄕㄠˇ',
}
# 不管在哪個詞裡都這樣讀（多音字的例外寫在 zy_fix.txt）
ALWAYS = {
    '家': 'ㄐㄧㄚ', '子': '˙ㄗ', '個': '˙ㄍㄜ', '得': '˙ㄉㄜ', '仔': 'ㄗˇ',
    '們': '˙ㄇㄣ', '較': 'ㄐㄧㄠˋ', '那': 'ㄋㄚˋ', '兒': 'ㄦˊ', '刻': 'ㄎㄜˋ', '探': 'ㄊㄢˋ', '波': 'ㄅㄛ', '潛': 'ㄑㄧㄢˊ', '撒': 'ㄙㄚˇ', '呱': 'ㄍㄨㄚ',
    '鋪': 'ㄆㄨ', '麼': '˙ㄇㄜ', '嗨': 'ㄏㄞ', '囉': '˙ㄌㄨㄛ', '臂': 'ㄅㄧˋ', '熟': 'ㄕㄨˊ', '肚': 'ㄉㄨˋ', '膀': 'ㄅㄤˇ', '沸': 'ㄈㄟˋ', '耶': 'ㄧㄝ', '和': 'ㄏㄜˊ',
    '期': 'ㄑㄧˊ', '髮': 'ㄈㄚˇ', '誰': 'ㄕㄟˊ', '垃': 'ㄌㄜˋ', '圾': 'ㄙㄜˋ', '微': 'ㄨㄟˊ', '危': 'ㄨㄟˊ', '究': 'ㄐㄧㄡˋ', '質': 'ㄓˊ', '研': 'ㄧㄢˊ', '蹟': 'ㄐㄧ', '績': 'ㄐㄧ',
}


def _file(n):
    return os.path.join(D, n)


FIX = {}


@functools.lru_cache(None)
def tables():
    words, single, first = {}, {}, {}
    for l in open(_file('heterophony1.list'), encoding='utf8'):
        p = l.split()
        if len(p) == 2: single.setdefault(p[0], p[1])
    allr = {}
    for l in open(_file('BPMFBase.txt'), encoding='utf8'):
        p = l.split()
        if len(p) >= 2 and HAN.match(p[0]) and not p[0].startswith('#'):
            allr.setdefault(p[0], []).append(p[1]); first.setdefault(p[0], p[1])
    cnt = {}
    for l in open(_file('BPMFMappings.txt'), encoding='utf8'):
        p = l.split()
        if len(p) == len(p[0]) + 1 if p else False:
            w, z = p[0], [fix(x) for x in p[1:]]
            # 有變調寫法的詞，選「一 ㄧ、不 ㄅㄨˋ」的本調
            if any((c == '一' and x != 'ㄧ') or (c == '不' and x != 'ㄅㄨˋ') for c, x in zip(w, z)): continue
            words.setdefault(w, z)
            for c, x in zip(w, z): cnt.setdefault(c, {}); cnt[c][x] = cnt[c].get(x, 0) + 1
    for l in open(_file('zy_fix.txt'), encoding='utf8'):
        p = l.split()
        if p and not p[0].startswith('#'): FIX[p[0]] = p[1:]; assert len(p) == len(p[0]) + 1, l
    for c in first: single.setdefault(c, max(cnt[c], key=cnt[c].get) if c in cnt else first[c])  # 沒有指定的，用最常見的讀音
    for c, z in {**CHAR, **ALWAYS}.items(): single[c] = z
    return words, {c: fix(z) for c, z in single.items()}, allr


def fix(z):
    return '˙' + z.replace('˙', '') if '˙' in z else z


def valid():
    s = set()
    for zs in tables()[2].values(): s |= {fix(z) for z in zs}
    return s


def read(s):
    """每個字的注音（非國字是 None）"""
    words, single, _ = tables()
    out, i = [], 0
    while i < len(s):
        if not HAN.match(s[i]): out.append(None); i += 1; continue
        f = next((s[i:i + n] for n in range(8, 0, -1) if s[i:i + n] in FIX), None)
        if f: out += FIX[f]; i += len(f); continue
        for n in range(min(6, len(s) - i), 0, -1):
            w = s[i:i + n]
            if n == 1: out.append(single.get(w)); i += 1; break
            if w in words: out += [ALWAYS.get(c, z) for c, z in zip(w, words[w])]; i += n; break
    return out
