"""模擬器自動操作和截圖：python3 ci/shots.py phone|tablet"""
import json, os, re, subprocess, sys, time, xml.etree.ElementTree as ET
PKG = 'com.xiaobenzhang.zhuyin'; part = sys.argv[1]
def adb(*a): return subprocess.run(['adb', *a], capture_output=True, timeout=60)
os.makedirs('shots', exist_ok=True); LOG = open('shots/log.txt', 'w')
def log(*a): print(*a, flush=True); print(*a, file=LOG, flush=True)
def shot(n): open(f'shots/{n}.png', 'wb').write(adb('exec-out', 'screencap', '-p').stdout); log('截圖', n)
def nodes():
    """畫面上可以按的東西：(文字, 位置)"""
    root = None
    for _ in range(5):
        adb('shell', 'rm', '-f', '/sdcard/u.xml'); r = adb('shell', 'uiautomator', 'dump', '/sdcard/u.xml'); x = adb('exec-out', 'cat', '/sdcard/u.xml').stdout.decode('utf8', 'ignore')
        try: root = ET.fromstring(x)
        except ET.ParseError: log('讀不到畫面', r.stderr[:80]); time.sleep(1); continue
        if "isn't responding" not in x: break
        b = [list(map(int, re.findall(r'\d+', n.get('bounds')))) for n in root.iter('node') if n.get('clickable') == 'true'][-1]   # 模擬器桌面當掉：按 Wait
        log('關掉當機視窗'); xy((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(2)
    if root is None: return []
    out = []
    for n in root.iter('node'):
        if n.get('clickable') == 'true':
            t = ''.join((m.get('text') or '') + (m.get('content-desc') or '') for m in n.iter('node')); out.append((re.sub(r'[^\u4e00-\u9fffA-Z\d]', '', t), list(map(int, re.findall(r'\d+', n.get('bounds'))))))
    return out
def xy(x, y): adb('shell', 'input', 'tap', str(int(x)), str(int(y)))
def tap(txt, wait=2.0):
    hit = [b for t, b in nodes() if txt in t]
    if not hit: log('找不到', txt, [t[:12] for t, _ in nodes()][:20]); return False
    b = min(hit, key=lambda b: (b[2] - b[0]) * (b[3] - b[1])); xy((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(wait); return True
C = json.load(open('app/src/main/assets/content.json'))['chapters']
def put(name, xml):
    open('p.xml', 'w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>" + xml + '</map>'); adb('push', 'p.xml', '/data/local/tmp/p.xml'); adb('shell', f'run-as {PKG} mkdir -p shared_prefs; run-as {PKG} cp /data/local/tmp/p.xml shared_prefs/{name}.xml')
def start(upto, wait=9):
    """玩到 upto 之前：前面的關卡都三顆星，年級切到它那一年級"""
    adb('shell', 'am', 'force-stop', PKG); ids = []; grade = 1
    for c in C:
        if any(l['id'] == upto for l in c['levels']): grade = c['grade']
    for c in C:
        if c['grade'] == grade: ids += [l['id'] for l in c['levels']]
    put('progress', ''.join(f'<int name="stars_{i}" value="{2 if k % 4 == 3 else 3}" />' for k, i in enumerate(ids[:ids.index(upto)]))); put('ui', f'<int name="grade" value="{grade}" />'); adb('shell', 'run-as', PKG, 'rm', '-f', 'shared_prefs/world.xml')
    adb('shell', 'monkey', '-p', PKG, '-c', 'android.intent.category.LAUNCHER', '1'); time.sleep(wait); nodes()
def level(i): return next(l for c in C for l in c['levels'] if l['id'] == i)
def answer(i, k): return re.sub(r'[^\u4e00-\u9fff]', '', level(i)['steps'][k]['answer'])
def home(): start('g1u03l5'); shot('01-home')
def card(): start('c1l1'); tap('開始冒險'); shot('02-say'); tap('下一步'); shot('03-card')
def mic(): tap('下一步', 3); shot('04-speak'); b = W / 2; n = [x for x in nodes() if not x[0]]; log('沒有字的按鈕', n); n = [x for x in n if x[1][1] > H * .25]; xy((n[0][1][0] + n[0][1][2]) / 2, (n[0][1][1] + n[0][1][3]) / 2) if n else None; time.sleep(2); shot('05-parent'); tap('先不要', 2); shot('06-declined')
def pick(): start('g1xs2'); tap('開始冒險'); tap('下一步'); shot('07-pick')
def cheer(): start('g2u01l2'); tap('開始冒險'); tap('下一步', 4); shot('08-word'); tap(answer('g2u01l2', 1), .9); shot('09-cheer')
def write(): start('c6l4'); tap('開始冒險'); tap('下一步', 3); tap('下一步', 11); shot('10-write')
def read(): start('g4u03l5'); tap('開始冒險', 3); shot('11-read'); tap('讀完了', 3); shot('12-question')
def lists(): start('g1u04l3'); tap('選關卡', 3); shot('13-list'); tap('四年級', 2); shot('14-list4')
def badges(): start('c5l1'); tap('我的獎章', 3); shot('15-badges')
def world():
    start('c2l1'); tap('冒險地圖', 14); shot('16-world')
    jx, jy = W * .14, H * .80
    p = subprocess.Popen(['adb', 'shell', 'input', 'swipe', str(int(jx)), str(int(jy)), str(int(jx)), str(int(jy - H * .09)), '4500']); time.sleep(3.2); shot('17-run'); p.wait(); time.sleep(2); shot('18-stand')
def settings():
    start('c2l1'); top = [b for t, b in nodes() if b[1] < H * .15]; b = max(top, key=lambda b: b[2]) if top else None; log('設定鈕', b)
    if b: xy((b[0] + b[2]) / 2, (b[1] + b[3]) / 2); time.sleep(2); shot('19-settings')
    tap('老師的聲音', 3)
    for _ in range(6): adb('shell', 'input', 'swipe', str(W // 2), str(int(H * .8)), str(W // 2), str(int(H * .2)), '300')
    time.sleep(1); shot('20-settings2'); tap('隱私權政策', 2); shot('21-privacy')
def release():
    """正式簽章的那一種（不能除錯）也要打得開"""
    adb('uninstall', PKG); r = adb('install', 'release.apk'); log(r.stdout[-80:], r.stderr[-200:]); adb('shell', 'monkey', '-p', PKG, '-c', 'android.intent.category.LAUNCHER', '1'); time.sleep(8); shot('30-release'); tap('開始冒險', 3); shot('31-release')
W, H, dpi = {'phone': (1080, 2160, 420), 'tablet': (1920, 1200, 240)}[part]
adb('logcat', '-c'); adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
for a in (('system', 'accelerometer_rotation', '0'), ('system', 'user_rotation', '0'), ('global', 'sysui_demo_allowed', '1')): adb('shell', 'settings', 'put', *a)
adb('shell', 'wm', 'size', f'{W}x{H}'); adb('shell', 'wm', 'density', str(dpi)); time.sleep(5)
adb('shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', 'clock', '-e', 'hhmm', '0900'); adb('shell', 'am', 'broadcast', '-a', 'com.android.systemui.demo', '-e', 'command', 'notifications', '-e', 'visible', 'false')
log('size', adb('shell', 'wm', 'size').stdout)
def cards(): card(); mic()
for f in (home, cards, pick, cheer, write, read, lists, badges, world, settings, release):
    if b'device' not in adb('get-state').stdout: log('模擬器斷了'); break
    try: f()
    except Exception as e: log('錯誤', f.__name__, repr(e))
open('shots/crash.txt', 'wb').write(adb('logcat', '-d', '-b', 'crash').stdout[-9000:])
