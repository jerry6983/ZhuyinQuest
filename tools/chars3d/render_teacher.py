"""鈴鈴老師動態圖：python3 render_teacher.py [動作,…] → out/；再跑 encode.py 壓成 WebP（需要 pip install bpy svgpathtools scikit-image scipy）"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
from stage import *
import teacher as T, moves as M
ON = sys.argv[1].split(',') if len(sys.argv) > 1 else list(M.TEACHER); OUT = HERE + '/out'; os.makedirs(OUT, exist_ok=True)
W, HH = 3.5, 6.95; PX = 760
m = T.build(); S = scene(12, (round(PX * W / HH), PX)); lights(S); O = put(S, m)
for n in ON:
    fn, N, _ = M.TEACHER[n]
    for i in range(N):
        f = f'{OUT}/{n}_{i:02d}.png'
        if os.path.exists(f): continue
        P, e = fn(i / N)
        for k, o in O.items(): o.hide_render = not T.shown(k, e)
        pose(m, O, T.BONES, P); camera(S, (0, 0, 3.16), W, -18); S.render.filepath = f; bpy.ops.render.render(write_still=True)
print('完成')
