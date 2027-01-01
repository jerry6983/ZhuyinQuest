import sys,os
MODE=sys.argv[1]; SC=float(sys.argv[2]); SA=sys.argv[3]; ON=sys.argv[4].split(',') if len(sys.argv)>4 else None; VX=sys.argv[5] if len(sys.argv)>5 else '.03'
OUT='out_icon'; os.makedirs(OUT,exist_ok=True)
sys.argv=['x','--',OUT,str(SC),SA,'none',VX]
src=open('sprites.py').read().replace('EL=math.radians(11)','EL=math.radians(5)'); i=src.index("J=[]"); j=src.index("# ---- 量底線"); k=src.index("sel=[j for j in J")
__file__='sprites.py'
exec(src[:i]); exec(src[j:k].replace("# ---- 量底線：每群組最低點對到 y=530 ----",""))
cap=[]
def mk(n,v,f,color,rough=.5):
    m=G['mat'](n,color,rough,0,.05); me=bpy.data.meshes.new(n); me.from_pydata(v,[],f); me.materials.append(m); o=bpy.data.objects.new(n,me); G['C'].objects.link(o); return o
def head_part(o,b='head'): G['setw'](o,{b:np.ones(len(o.data.vertices))}); cap.append(o); return o
c,s_=math.cos,math.sin
def cyl(cx,cy,z0,z1,r0,r1,N=40):
    v=[(cx+r0*c(2*math.pi*a/N),cy+r0*s_(2*math.pi*a/N),z0) for a in range(N)]+[(cx+r1*c(2*math.pi*a/N),cy+r1*s_(2*math.pi*a/N),z1) for a in range(N)]
    return v,[(a,(a+1)%N,N+(a+1)%N,N+a) for a in range(N)]+[tuple(range(N))[::-1],tuple(range(N,2*N))]
def tilt(v,a=-9): M=Matrix.Translation((0,-.12,1.2))@R(a)@Matrix.Translation((0,.12,-1.2)); return [tuple(M@Vector(q)) for q in v]
v,f=cyl(0,-.12,.98,1.36,.50,.50); o=head_part(mk('帽身',tilt(v),f,'2B2F3A')); o.data.shade_smooth(); 
b=.56; zb=1.36
v=[(x*b,-.12+y*b,z) for z in (zb,zb+.07) for x,y in ((0,-1.32),(1.32,0),(0,1.32),(-1.32,0))]; f=[(3,2,1,0),(4,5,6,7)]+[(a,(a+1)%4,4+(a+1)%4,4+a) for a in range(4)]
o=head_part(mk('帽板',tilt(v),f,'343947')); md=o.modifiers.new('b','BEVEL'); md.width=.025; md.segments=3
def rod(P,r,n,color):
    P=[Vector(q) for q in P]; V=[];Fc=[];K=10
    for a,q in enumerate(P):
        t=(P[min(a+1,len(P)-1)]-P[max(a-1,0)]).normalized(); u=t.cross(Vector((.3,1,.2))).normalized(); w=t.cross(u)
        V+=[tuple(q+r*(c(2*math.pi*h/K)*u+s_(2*math.pi*h/K)*w)) for h in range(K)]
    Fc=[(a*K+h,a*K+(h+1)%K,(a+1)*K+(h+1)%K,(a+1)*K+h) for a in range(len(P)-1) for h in range(K)]+[tuple(range(K))[::-1],tuple(range(len(V)-K,len(V)))]
    o=mk(n,V,Fc,color); o.data.shade_smooth(); return o
head_part(rod(tilt([(0,-.12,1.44),(.18,-.22,1.452),(.40,-.42,1.452),(.44,-.50,1.40),(.45,-.52,1.20),(.45,-.52,1.02)]),.022,'流蘇','F2B632'))
head_part(rod(tilt([(.45,-.52,1.05),(.45,-.52,.98),(.45,-.52,.80)]),.055,'流蘇穗','F2B632'))
# 教鞭：跟著左前腳
pa=G['HD']['paw.FL']; 
o=rod([(pa.x+.02,pa.y+.75,pa.z-.16),(pa.x+.02,pa.y-1.35,pa.z-.16)],.035,'教鞭','8A5A33'); 
STICK=[o,rod([(pa.x+.02,pa.y-1.30,pa.z-.16),(pa.x+.02,pa.y-1.42,pa.z-.16)],.062,'教鞭頭','D8583F')]
for o in STICK: G['setw'](o,{'paw.FL':np.ones(len(o.data.vertices))})
sin=lambda p:math.sin(2*math.pi*p); cos=lambda p:math.cos(2*math.pi*p)
up=lambda q,l=1:dict(dy=q)
def happy(p):
    e={'E_closed','M_smile'} if .60<=p<.68 else {'E_open','M_smile'}
    return sitp(e,T((0,0,.012*sin(p*2)))@R(1.5*sin(p*2),5*sin(p),3*sin(p)),(2*sin(2*p),2*sin(2*p)),tail=22+32*sin(p*4)),22
def cheer(p):
    j=abs(sin(p)); a=.10*sin(2*p)
    P,f,e,h=sitp({'E_smile','M_laugh'},T((0,0,.02))@R(-9+4*j,5*sin(p),0),(-6+8*(1-j),-6+8*(1-j)),dict(FL=(.42,-.30+a,1.10+.10*j,-105,14,.75),FR=(-.42,-.30-a,1.10+.10*j,-105,-14,.75)),tail=22+34*sin(p*2))
    P['root']=about('root',(0,0,.20*j)); f={k:((v[0],v[1],v[2]+(.20*j),*v[3:]) if k[0]=='H' or 1 else v) for k,v in f.items()}; return (P,f,e,h),14
def think(p):
    e={'E_closed','M_closed'} if .45<=p<.52 else {'E_open','M_closed'}
    return sitp(e,T((0,0,0))@R(2,13+3*sin(p),-4),(10,-4),dict(FL=(-.10,-.98,1.02+.03*sin(p*2),-60,-10,.5)),tail=22+14*sin(p*2)),18
def teach(p):
    e={'E_closed','M_smile'} if .70<=p<.77 else {'E_open','M_laugh' if (p*6)%1<.5 and p<.6 else 'M_smile'}
    return sitp(e,R(1.5*sin(2*p),4*sin(p),3*sin(p)),(0,0),dict(FL=(.42,-.62,.82+.05*sin(p*2),-52+7*sin(p*2),30,.55)),tail=22+20*sin(p*3)),12
def five(p):
    return sitp({'E_smile','M_laugh'},R(-6,-7+2*sin(p),0),feet=dict(FL=(.34,-.78,1.02+.05*sin(p*2),-88,8,.55)),tail=22+34*sin(p*2)),30
def boss(p):
    e={'E_closed','M_smile'} if .60<=p<.65 else {'E_open','M_smile'}
    return sitp(e,T((0,0,.012*sin(p*2)))@R(1.2*sin(p*2),4*sin(p),3*sin(p)),(2*sin(2*p),2*sin(2*p)),tail=22+32*sin(p*4)),10

FT=bpy.data.fonts.load('/tmp/Huninn.ttf')
BL=[]
def block(ch,x,z,col,edge,tc,rot,y=-1.75,sz=1.0,lean=-6):
    me=bpy.data.meshes.new('b'); h=.5*sz; hh=.54*sz; dp=.26*sz
    v=[(a*h,b*dp,c_*hh) for a in(-1,1) for b in(-1,1) for c_ in(-1,1)]; me.from_pydata(v,[],[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]); me.materials.append(G['mat']('塊'+ch+col,col,.35,.05,.4))
    o=bpy.data.objects.new('b',me); S.collection.objects.link(o); m=o.modifiers.new('b','BEVEL'); m.width=.235*sz; m.segments=10; me.shade_smooth(); 
    M=T((x,y,z))@R(lean,0,0)@R(0,rot,0); o.matrix_world=M; BL.append(o)
    if True:
        cu_=bpy.data.curves.new('t','FONT'); cu_.body=ch; cu_.font=FT; cu_.size=.95*sz*(1.25 if ch=='+' else 1.05 if len(ch)==1 else .86); cu_.extrude=.045; cu_.bevel_depth=.018; cu_.bevel_resolution=3; cu_.offset=.045 if ch=='+' else .014; cu_.align_x='CENTER'; cu_.align_y='CENTER'; cu_.materials.append(G['mat']('字'+tc,tc,.4,0,.2))
        t=bpy.data.objects.new('t',cu_); S.collection.objects.link(t); bpy.context.view_layer.update(); bb=[Vector(b) for b in t.bound_box]; cx=sum(b.x for b in bb)/8; cy=sum(b.y for b in bb)/8
        t.matrix_world=M@T((0,-dp-.035,0))@R(90,0,0)@T((-cx,-cy,0)); BL.append(t)
def clear():
    for o in BL: bpy.data.objects.remove(o)
    BL.clear()
YL,CR,RD=('FFC94F','',"5A3608"),('FFF6E2','',"2F6B50"),('E8573B','',"FFF8E8")
def three(z=-1.50,y=-1.80,sz=1.16,dx=1.20,ox=.10):
    block('7',ox-dx,z+.05,YL[0],'',YL[2],-6,y,sz); block('+',ox,z-.06,CR[0],'',CR[2],0,y,sz); block('3',ox+dx,z+.05,RD[0],'',RD[2],6,y,sz)
def A(): three(); return sitp({'E_smile','M_laugh'},R(-3,0,0),(0,0),{},tail=52),8,False
def Bv(): three(); return sitp({'E_open','M_smile'},R(-2,-5,0),(0,0),{},tail=52),8,True
def Dv(): three(); return sitp({'E_smile','M_laugh'},R(-3,-3,0),(0,0),{},tail=52),8,True
def Cv():
    block('10',.05,-1.45,YL[0],'',YL[2],0,-1.9,1.45)
    P,f,e,h=sitp({'E_smile','M_laugh'},T((0,0,.05))@R(-6,0,0),(-4,-4),dict(FL=(.62,-.62,1.00,-70,14,.6),FR=(-.62,-.62,1.00,-70,-14,.6)),tail=52); return (P,f,e,h),4,False
def go(n,fn,px,sm):
    clear(); p,yaw,capon=fn()
    for o in cap: o.hide_render=not capon
    for o in STICK: o.hide_render=True
    for o in G['C'].objects:
        if o.name.startswith('趾_'): o.hide_render=(n!='C')
        if o.name.startswith('墊_'): o.hide_render=not (n=='C' and o.name.startswith('墊_前'))
    pose(p,yaw); S.render.resolution_x=S.render.resolution_y=px; S.render.resolution_percentage=100; cd.ortho_scale=5.2; cd.shift_x=0; cd.shift_y=-.02; S.cycles.samples=sm; S.render.filepath=f'{OUT}/{n}.png'; bpy.ops.render.render(write_still=True)

sys.path.insert(0,'/home/claude/zhuyinquest/tools/chars3d')
import importlib; import kid as K, teacher as Tc, kit, stage as ST, moves as MV
S.view_settings.exposure=.12
KO={}
def char(mod,P,expr,loc,scale,rotz=0,lift=0):
    m=mod.build(); O=ST.put(S,m,mod.__name__+'_'); B=kit.solve(mod.BONES,P); M0=T(loc)@R(0,0,rotz)@Matrix.Scale(scale,4)
    for n,o in O.items():
        o.hide_render=not mod.shown(n,expr); o.data.vertices.foreach_set('co',kit.skin(m.parts[n],B).astype(np.float32).ravel()); o.data.update(); o.matrix_world=M0
    KO.update(O); return O
def blocks3(a='ㄅ',b='ㄆ',c_='ㄇ',z=-1.50,y=-1.80,sz=1.16,dx=1.20,ox=.10):
    block(a,ox-dx,z+.05,YL[0],'',YL[2],-6,y,sz); block(b,ox,z-.06,CR[0],'',CR[2],0,y,sz); block(c_,ox+dx,z+.05,RD[0],'',RD[2],6,y,sz)
def one(): blocks3(); return sitp({'E_open','M_laugh'},R(-3,-3,0),(0,0),{},tail=52),8,False
def two():
    block('ㄅ',.05,-1.38,YL[0],'',YL[2],0,-1.95,1.62)
    P,f,e,h=sitp({'E_smile','M_laugh'},T((0,0,.05))@R(-6,0,0),(-4,-4),dict(FL=(.66,-.66,1.00,-70,14,.6),FR=(-.66,-.66,1.00,-70,-14,.6)),tail=52); return (P,f,e,h),4,False
def three_(): block('ㄅ',-.02,-1.62,CR[0],'',CR[2],0,-2.2,1.05); return sitp({'E_smile','M_laugh'},R(-3,8,0),(0,0),{},tail=52),14,False
which=sys.argv_ if hasattr(sys,'argv_') else ON

def shoot(n,fn,ortho,sx=0,sy=-.02):
    clear(); p,yaw,capon=fn()
    for o in cap+STICK: o.hide_render=True
    for o in G['C'].objects:
        if o.name.startswith('趾_'): o.hide_render=(n!='P2')
        if o.name.startswith('墊_'): o.hide_render=not (n=='P2' and o.name.startswith('墊_前'))
    pose(p,yaw); px=int(SC*1000); S.render.resolution_x=S.render.resolution_y=px; S.render.resolution_percentage=100; cd.ortho_scale=ortho; cd.shift_x=sx; cd.shift_y=sy; S.cycles.samples=int(SA); S.render.filepath=f'{OUT}/{n}.png'; bpy.ops.render.render(write_still=True)
if 'P1' in ON: shoot('P1',one,4.9)
if 'P2' in ON: shoot('P2',two,5.0,0,-.02)
if 'P3' in ON:
    P,z=MV.stand(.2); P={**P,'head':(kit.rot(-2,-9,10),(0,0,0))}; P|=MV.reach(K.BONES,'L',None,(1.5,-.6,2.55),(.5,.5,-1),.62)
    char(K,P,'smile',(-1.08,.9,-4.28),1.0,12)
    _pose=pose
    def pose(p,yaw): _pose(p,yaw); RIG.matrix_world=T((1.22,-.75,-.52))@Matrix.Scale(.80,4)@RIG.matrix_world
    def f3(): block('ㄅ',.02,-1.72,RD[0],'',RD[2],-4,-2.9,1.25); return sitp({'E_smile','M_laugh'},T((0,0,0))@R(-3,10,0),(0,0),{},tail=52),-10,False
    shoot('P3',f3,5.75,.01,.02)

if 'F' in ON:
    for o in KO.values(): bpy.data.objects.remove(o)
    KO.clear()
    gz=-2.30
    P,e=MV.talk(.1); char(Tc,P,'talk2',(-2.35,.9,gz),.92,10)
    P,z=MV.jump(); P['thigh.L']=(kit.rot(-20),(0,0,0)); P['thigh.R']=(kit.rot(-4),(0,0,0)); P['shin.L']=(kit.rot(38),(0,0,0)); P['shin.R']=(kit.rot(20),(0,0,0)); P['head']=(kit.rot(-3,0,0),(0,0,0))
    char(K,P,'smile',(2.45,.7,gz+.18),.80,-14)
    clear(); p,yaw,_=two(); block_objs=list(BL)
    for o in cap+STICK: o.hide_render=True
    for o in G['C'].objects:
        if o.name.startswith('墊_'): o.hide_render=not o.name.startswith('墊_前')
    pose(p,yaw); S.render.resolution_x=1400; S.render.resolution_y=1080; cd.ortho_scale=8.9; cd.shift_x=.0; cd.shift_y=.095; S.cycles.samples=int(SA); S.render.filepath=f'{OUT}/F.png'; bpy.ops.render.render(write_still=True)
