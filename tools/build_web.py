"""產生網頁版（web/）需要的資料：題目、注音表、圖示、配音包、圖片、音效、字型。
配音預設讀 app/src/main/assets/voice；可用 VOICE_DIR 指定別的資料夾。改了題目或新增配音後重新執行。
執行：python3 tools/build_web.py（需要 fonttools、brotli、ffmpeg）"""
import glob, hashlib, json, os, re, shutil, subprocess, urllib.request
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
R = lambda *p: os.path.join(ROOT, *p)
VOICE = os.environ.get('VOICE_DIR', R('app/src/main/assets/voice'))
RES = R('app/src/main/res')
c = json.load(open(R('app/src/main/assets/content.json'), encoding='utf8'))
dump = lambda o, p: json.dump(o, open(R('web', p), 'w', encoding='utf8'), ensure_ascii=False, separators=(',', ':'))
dump(c, 'content.json')

kt = open(R('app/src/main/kotlin/ZyData.kt'), encoding='utf8').read()
m = {t[0]: t[2:] for t in kt.split('RAW = """')[1].split('"""')[0].split()}
ph = {w: re.findall(r'"([^"]+)"', z) for w, z in re.findall(r'"([^"]+)" to listOf\(([^)]*)\)', kt)}
dump({'map': m, 'phrases': ph}, 'zy.json')

# 圖示：Android vector → SVG
icons = {}
for p in sorted(glob.glob(RES + '/drawable/ic_*.xml')):
    n = os.path.basename(p)[3:-4]
    if n.startswith('launcher'): continue
    out = ''
    for tag in re.findall(r'<path (.*?)/>', open(p).read(), re.S):
        a = dict(re.findall(r'android:(\w+)="([^"]*)"', tag))
        out += f'<path d="{a["pathData"]}" fill="{a.get("fillColor", "none")}"'
        if 'strokeColor' in a:
            out += f' stroke="{a["strokeColor"]}" stroke-width="{a["strokeWidth"]}" stroke-linecap="round" stroke-linejoin="round"'
        out += '/>'
    icons[n] = out
open(R('web/js/icons.js'), 'w', encoding='utf8').write('// 由 tools/build_web.py 產生\nexport const ICONS = ' + json.dumps(icons, indent=1) + ';\n')

# 配音：每一站一包（mp3 直接接起來），voice.json 記位置 [包, 起點, 長度]
def lines(o):
    if isinstance(o, dict):
        for k, v in o.items():
            if k in ('tts', 'sound', 'hint', 'model', 'passage') and isinstance(v, str): yield v
            else: yield from lines(v)
    elif isinstance(o, list):
        for v in o: yield from lines(v)
index, missing = {}, []
for f in glob.glob(R('web/voice/*.mp3')): os.remove(f)
for name, part in [('common', c['common'])] + [(ch['id'], ch) for ch in c['chapters']]:
    buf = b''
    for t in lines(part):
        if t in index or t in missing: continue
        p = os.path.join(VOICE, hashlib.md5(t.encode()).hexdigest()[:16] + '.mp3')
        if not os.path.exists(p): missing.append(t); continue
        d = open(p, 'rb').read(); index[t] = [name, len(buf), len(d)]; buf += d
    open(R('web/voice', name + '.mp3'), 'wb').write(buf)
dump(index, 'voice.json')
print('配音', len(index), '句，沒有錄音', len(missing), '句')

for f in glob.glob(RES + '/drawable-nodpi/pic_shiba_*.webp'):
    shutil.copy(f, R('web/img', os.path.basename(f)[10:]))
for a, b in (('bgm_main', 'bgm'), ('sfx_correct', 'ok'), ('sfx_wrong', 'bad')):
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', f'{RES}/raw/{a}.ogg', '-b:a', '64k', R('web/audio', b + '.mp3')], check=True)

# 字型：粉圓體只留用到的字
from fontTools import subset
from fontTools.ttLib import TTFont
SRC = '/tmp/Huninn.ttf'
if not os.path.exists(SRC):
    urllib.request.urlretrieve('https://raw.githubusercontent.com/google/fonts/main/ofl/huninn/Huninn-Regular.ttf', SRC)
chars = {chr(i) for i in range(32, 127)} | set('ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙㄧㄨㄩㄚㄛㄜㄝㄞㄟㄠㄡㄢㄣㄤㄥㄦˊˇˋ˙＋＿・')
for p in glob.glob(R('web/js/*.js')) + [R('web/index.html'), R('web/content.json')]:
    if os.path.exists(p):
        chars |= {x for x in open(p, encoding='utf8').read() if '\u2e80' <= x <= '\u9fff' or '\u3000' <= x <= '\u303f' or '\uff00' <= x <= '\uffef'}
f = TTFont(SRC); s = subset.Subsetter(subset.Options(layout_features=['kern', 'vert'], notdef_outline=True))
s.populate(unicodes=[ord(x) for x in chars]); s.subset(f); f.flavor = 'woff2'; f.save(R('web/huninn.woff2'))
print('字型', os.path.getsize(R('web/huninn.woff2')) // 1024, 'KB')
