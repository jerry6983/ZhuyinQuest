"""商店截圖：python3 tools/store/shots.py <模擬器截圖資料夾（裡面有 phone/shots、tablet/shots）>
輸出到 store/graphics/（需要 node + playwright、/tmp/Huninn.ttf）"""
import os, subprocess, sys, tempfile
from PIL import Image
SRC = os.path.abspath(sys.argv[1]); OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', 'store/graphics')); T = tempfile.mkdtemp()
Y, G, M, B, P = ('#FFC83D', '#3E1D0C', '#FFDB73'), ('#2F5D4E', '#FFF8DC', '#3C7462'), ('#DCEBDD', '#24443A', '#F4FBF2'), ('#BFE3F5', '#1E3F52', '#DFF2FB'), ('#FFD9CF', '#5A2318', '#FFEDE7')
PHONE = [('01-home', '跟柴柴和老師', '一起闖關學國字', Y), ('04-speak', '按下麥克風', '唸給老師聽', M), ('07-pick', '看圖片', '選出正確的注音', B), ('10-write', '照著筆順', '一筆一筆寫', P),
         ('09-cheer', '答對了', '大家一起歡呼', Y), ('11-read', '讀短文', '回答問題', M), ('13-list', '一到六年級', '三百個關卡', G), ('16-world', '3D 地圖', '自由探險', B)]
html = "<!doctype html><meta charset=utf-8><style>@font-face{font-family:H;src:url(file:///tmp/Huninn.ttf)}body{margin:0;font-family:H}.p{width:1080px;height:1920px;position:relative;overflow:hidden}.p i{position:absolute;left:-60px;top:520px;width:1200px;height:1200px;border-radius:50%}.p h2{position:absolute;left:0;right:0;top:84px;margin:0;text-align:center;font-weight:400;font-size:104px;line-height:1.24}.p div{position:absolute;left:150px;top:420px;width:780px;height:1560px;border:16px solid #2A211C;border-radius:72px;overflow:hidden;box-sizing:border-box;box-shadow:0 30px 60px rgba(40,20,0,.28);background:#2A211C}.p img{display:block;width:748px;border-radius:56px}</style>"
for i, (n, a, b, (bg, ink, c)) in enumerate(PHONE):
    im = Image.open(f'{SRC}/phone/shots/{n}.jpg'); im.crop((0, 84, im.width, im.height)).save(f'{T}/{i}.png')   # 去掉系統狀態列
    html += f'<section class=p id=s{i} style="background:{bg};color:{ink}"><i style="background:{c}"></i><h2>{a}<br>{b}</h2><div><img src="{i}.png"></div></section>'
open(T + '/a.html', 'w', encoding='utf8').write(html)
open(T + '/a.js', 'w').write("const{chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:1080,height:1920}});await p.goto('file://%s/a.html');await p.waitForTimeout(800);for(let i=0;i<%d;i++)await(await p.$('#s'+i)).screenshot({path:`%s/phone-${i+1}.png`});await b.close()})()" % (T, len(PHONE), OUT))
subprocess.run(['node', T + '/a.js'], check=True, env={**os.environ, 'NODE_PATH': subprocess.run(['npm', 'root', '-g'], capture_output=True, text=True).stdout.strip()})
for i, n in enumerate(('03-card', '09-cheer', '10-write', '11-read', '14-list4', '16-world'), 1):
    im = Image.open(f'{SRC}/tablet/shots/{n}.jpg'); im.crop((0, 48, 1920, 1128)).save(f'{OUT}/tablet-{i}.png')
print('完成', OUT)
