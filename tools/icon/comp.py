import sys
from PIL import Image, ImageDraw, ImageFilter
def bg(n,S):
    k=S/512; d=lambda *a:[x*k for x in a]
    top,bot,hill,line={'P1':('#FFE08A','#FFC83D','#2F5D4E','#8A5A33'),'P2':('#BFE3F5','#DDF1FA','#7DBE72','#F4FBEF'),'P3':('#CDEBDD','#E6F5EA','#F2B632','#FFF6DC')}[n]
    im=Image.new('RGB',(S,S)); t=Image.new('RGB',(1,2)); 
    from PIL import ImageColor as C
    a,b=C.getrgb(top),C.getrgb(bot)
    for y in range(S): im.paste(tuple(round(a[i]+(b[i]-a[i])*y/S) for i in range(3)),(0,y,S,y+1))
    g=ImageDraw.Draw(im); y0=330 if n!='P1' else 372
    if n=='P1': g.rectangle(d(0,y0,512,512),fill=hill); g.rectangle(d(0,y0-12,512,y0),fill=line)
    else: g.ellipse(d(-240,y0-14,752,y0+700),fill=line); g.ellipse(d(-240,y0,752,y0+714),fill=hill)
    return im
def comp(n,S,src,scale=1.0,dy=0):
    im=bg(n,S*2).convert('RGBA'); a=Image.open(src).convert('RGBA'); w=int(S*2*scale); a=a.resize((w,w),Image.LANCZOS); x=(S*2-w)//2; y=(S*2-w)//2+int(dy*S*2)
    sh=Image.new('RGBA',im.size,(60,30,10,0)); m=Image.new('L',im.size,0); m.paste(a.split()[3].point(lambda v:int(v*.34)),(x,y+int(S*.02))); m=m.filter(ImageFilter.GaussianBlur(S*.022)); sh.putalpha(m); im=Image.alpha_composite(im,sh); im.alpha_composite(a,(x,y)); return im.resize((S,S),Image.LANCZOS).convert('RGB')
if __name__=='__main__':
    W=Image.new('RGB',(1560,700),'#F4F4F2')
    for i,n in enumerate(('P1','P2','P3')):
        im=comp(n,480,f'out_icon/{n}.png'); m=Image.new('L',(960,960),0); ImageDraw.Draw(m).rounded_rectangle((0,0,959,959),200,fill=255); W.paste(im,(20+i*520,20),m.resize((480,480)))
        for j,s in enumerate((120,72,48)):
            t=im.resize((s,s),Image.LANCZOS); m2=Image.new('L',(s*4,s*4),0); ImageDraw.Draw(m2).ellipse((0,0,s*4-1,s*4-1),fill=255); W.paste(t,(40+i*520+[0,150,250][j],540),m2.resize((s,s)))
    W.save('opts.png')
