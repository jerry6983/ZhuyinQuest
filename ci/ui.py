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
def go(jobs):
    for f in jobs:
        if b'device' not in adb('get-state').stdout: print('EMULATOR GONE'); return
        try: f()
        except Exception as e: print('EXC',e)
def home(): start(None); shot('01home')
def pick(): start(allid[0]) ; tap('關卡清單'); shot('20list')
def trace(): start('c6l1'); tap('開始冒險',wait=3); tap('下一步',wait=4); tap('下一步',wait=14); shot('10trace')
def exam(): start(allid[23]); tap('開始冒險',wait=3); tap('下一步',wait=3); shot('14pick')
def read(): start(allid[-1]); tap('開始冒險',wait=3); tap('下一步',wait=3); shot('12read'); tap('讀完了',wait=3); shot('13readq')
def lst(): start(allid[8]); tap('關卡清單',wait=3); shot('20list')
def bad(): start(allid[8]); tap('我的獎章',wait=3); shot('21badge')
def sett(): start(allid[8]); adb('shell','input','tap',*SET); time.sleep(2); shot('23set')
def world(): start(allid[8]); tap('冒險地圖',wait=12); shot('22world')
import sys
part=sys.argv[1]
adb('logcat','-c'); adb('shell','settings','put','global','hide_error_dialogs','1'); adb('shell','input','keyevent','4')
adb('shell','settings','put','system','accelerometer_rotation','0'); adb('shell','settings','put','system','user_rotation','0')
wh,dpi,SET={'land':('1920x1200','240',('1836','110')),'phone':('720x1560','280',('660','90'))}[part]
adb('shell','wm','size',wh); adb('shell','wm','density',dpi); time.sleep(5)
go([home,trace,exam,read,lst,bad,sett,world])
open('shots/crash.txt','wb').write(adb('logcat','-d','-b','crash').stdout[-6000:])
