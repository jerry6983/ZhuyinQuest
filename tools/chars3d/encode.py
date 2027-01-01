"""把 out/*.png 壓成動態 WebP，放進 App 和網頁版：python3 encode.py"""
import glob, os, sys
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, '..', '..'); sys.path.insert(0, HERE)
import moves as M
RES = os.path.join(ROOT, 'app/src/main/res'); WEB = os.path.join(ROOT, 'web/img')
for n, (_, N, ms) in M.TEACHER.items():
    files = [f'{HERE}/out/{n}_{i:02d}.png' for i in range(N)]
    if not all(map(os.path.exists, files)): print('還沒算完', n); continue
    fr = [Image.open(f).convert('RGBA') for f in files]; t = [round(ms * (i + 1) / N) - round(ms * i / N) for i in range(N)]
    a, s = f'{RES}/raw/teacher_{n}_anim.webp', f'{RES}/drawable-nodpi/teacher_{n}.webp'
    fr[0].save(a, save_all=True, append_images=fr[1:], duration=t, loop=0, quality=80, alpha_quality=88, method=6, minimize_size=True); fr[0].save(s, quality=90, method=6)
    for x, y in ((a, f't_{n}.webp'), (s, f'still_t_{n}.webp')): open(f'{WEB}/{y}', 'wb').write(open(x, 'rb').read())
    print(n, fr[0].size, N, '張', os.path.getsize(a) // 1024, 'KB')
