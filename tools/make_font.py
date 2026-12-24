"""把「粉圓體」（justfont Open 粉圓，SIL OFL 授權）縮成只含本 App 用到的字。
新增文字後執行：python3 tools/make_font.py（需要 fonttools；第一次會自動下載原字型）"""
import glob, os, urllib.request
from fontTools import subset
from fontTools.ttLib import TTFont
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SRC = '/tmp/Huninn.ttf'
if not os.path.exists(SRC):
    urllib.request.urlretrieve('https://raw.githubusercontent.com/google/fonts/main/ofl/huninn/Huninn-Regular.ttf', SRC)
chars = {chr(i) for i in range(32, 127)} | set('ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙㄧㄨㄩㄚㄛㄜㄝㄞㄟㄠㄡㄢㄣㄤㄥㄦˊˇˋ˙，。！？：；、．…「」『』（）［］＿　・−×÷→／～')
files = glob.glob(ROOT + '/app/src/main/kotlin/*.kt') + [ROOT + '/app/src/main/assets/content.json']
for p in files:
    chars |= {c for c in open(p, encoding='utf8').read() if '\u2e80' <= c <= '\u9fff' or '\u3000' <= c <= '\u303f' or '\uff00' <= c <= '\uffef'}
have = set(TTFont(SRC).getBestCmap())
print('字型裡沒有：', ''.join(sorted(c for c in chars if ord(c) not in have)))
f = TTFont(SRC)
s = subset.Subsetter(subset.Options(layout_features=['kern', 'vert'], notdef_outline=True))
s.populate(unicodes=[ord(c) for c in chars]); s.subset(f)
out = os.path.join(ROOT, 'app/src/main/res/font/huninn.ttf')
os.makedirs(os.path.dirname(out), exist_ok=True); f.save(out)
print(len(chars), '字', os.path.getsize(out) // 1024, 'KB')
