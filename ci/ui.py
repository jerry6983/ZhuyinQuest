import subprocess, time, re, json, os, xml.etree.ElementTree as ET
PKG='com.jerry.zhuyinquest'
def adb(*a, **k): return subprocess.run(['adb',*a],capture_output=True,**k)
os.makedirs('shots',exist_ok=True)
def shot(n):
    open(f'shots/{n}.png','wb').write(adb('exec-out','screencap','-p').stdout); print('shot',n,flush=True)
def nodes():
    adb('shell','rm','-f','/sdcard/u.xml'); r=adb('shell','uiautomator','dump','/sdcard/u.xml'); x=adb('exec-out','cat','/sdcard/u.xml').stdout.decode('utf8','ignore')
    try: root=ET.fromstring(x)
    except Exception as e: print('dump fail',r.stdout[:100],r.stderr[:100]); return []
    out=[]
    for n in root.iter('node'):
        if n.get('clickable')=='true':
            t=''.join((m.get('text') or '')+(m.get('content-desc') or '') for m in n.iter('node'))
            b=list(map(int,re.findall(r'\d+',n.get('bounds')))); out.append((re.sub(r'[^\u4e00-\u9fff\dㄅ-ㄩ]','',t),b,n.get('enabled')))
    return out
def tap(txt=None,xy=None,wait=2.5):
    if txt:
        for t,b,e in nodes():
            h=''.join(c for c in t if '\u4e00'<=c<='\u9fff')
            if txt in h: xy=((b[0]+b[2])//2,(b[1]+b[3])//2); break
        else: print('not found',txt,[n[0][:20] for n in nodes()]); return False
    adb('shell','input','tap',*map(str,xy)); time.sleep(wait); return True
IDS=json.load(open('app/src/main/assets/content.json'))['chapters']
allid=[l['id'] for c in IDS for l in c['levels']]
def start(upto):
    adb('shell','am','force-stop',PKG)
    x="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>"+''.join(f'<int name="stars_{i}" value="3"/>' for i in allid[:allid.index(upto)] if upto)+'</map>' if upto else "<map></map>"
    open('p.xml','w').write(x); adb('push','p.xml','/data/local/tmp/p.xml')
    adb('shell',f'run-as {PKG} mkdir -p shared_prefs; run-as {PKG} cp /data/local/tmp/p.xml shared_prefs/progress.xml')
    adb('shell','monkey','-p',PKG,'-c','android.intent.category.LAUNCHER','1'); time.sleep(9)
def run(tag):
    start(None); shot(tag+'_01home')
    tap('開始冒險',wait=4); shot(tag+'_02say')
    for i in range(3,7):
        tap('下一步',wait=3); shot(f'{tag}_0{i}step')
    start('c6l1'); tap('開始冒險',wait=3); tap('下一步',wait=4)
    tap('下一步',wait=14); shot(tag+'_10trace')
    start(allid[-1]); shot(tag+'_11home2'); tap('開始冒險',wait=3); tap('下一步',wait=3); shot(tag+'_12read'); tap('讀完了',wait=3); shot(tag+'_13readq')
    start(allid[8]); tap('關卡清單',wait=3); shot(tag+'_20list')
    start(allid[8]); tap('我的獎章',wait=3); shot(tag+'_21badge')
    start(allid[8]); tap('冒險地圖',wait=10); shot(tag+'_22world')
adb('logcat','-c')
SZ=[('land','2560x1600',320),('phone','1080x2340',420)]
for tag,wh,dpi in SZ:
    adb('shell','settings','put','system','accelerometer_rotation','0'); adb('shell','settings','put','system','user_rotation','0')
    adb('shell','wm','size',wh); adb('shell','wm','density',str(dpi)); time.sleep(4)
    try: run(tag)
    except Exception as e: print('EXC',e)
open('shots/crash.txt','wb').write(adb('logcat','-d','-b','crash').stdout[-6000:])
