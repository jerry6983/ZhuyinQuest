"""把 3D 小主角變成地圖裡跑得動的模型 → app/src/main/assets/hero.bin（需要 pip install svgpathtools scikit-image scipy fast_simplification）
格式跟 shiba.bin 一樣（見 tools/shiba3d/bake_pet.py），跑步、站著之後多一格「跳起來」"""
import os, struct, sys
HERE = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, HERE)
import numpy as np, fast_simplification as fs
from scipy.spatial import cKDTree
import kid as K, moves as M
from kit import *
import kit
# 每個部位的格子大小（像素，越大面數越少）
kit.LOD = {'臉': 13, '頭髮': 14, '髮束': 10, '髮圈': 6.5, '帽冠': 16, '帽簷': 11, '帽帶': 9, '脖子': 12, '上衣': 15, '短褲': 15, '褲管': 15, '褲口': 10, '腿': 13, '襪子': 10, '鞋底': 11, '鞋面': 11, '鞋帶': 6.5, '袖子': 13, '袖口': 8, '手臂': 10, '手': 9.5, '領片': 8, '領結': 7, '後領': 10, '衫扣': 4, '肩帶扣': 7, '肩帶': 10, '書包扣': 5.5, '書包': 17, '前袋': 15, '翻蓋': 13, '提把': 8, '書頁': 7, '扣帶': 8}
PUSH = {'帽冠': -2.5, '帽帶': 3, '鞋帶': 1, '領片': 1, '領結': 2, '衫扣': 1, '肩帶扣': 1.5, '書包扣': 1, '翻蓋': .5, '書頁': 2, '扣帶': 1, '眉': .8, '眼_看': .6, '光_看': 1.2, '腮紅': 1, '嘴舌': 2, '嘴': 1}


def vnormals(v, f):
    a, b, c = v[f[:, 0]], v[f[:, 1]], v[f[:, 2]]; fn = np.cross(b - a, c - a); N = np.zeros_like(v)
    for k in range(3): np.add.at(N, f[:, k], fn)
    return N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)


m = K.build(); V, F, C, WT, NR, COUNT = [], [], [], [], [], {}; base = 0; names = list(K.BONES); lift = lambda c, k: 1 - (1 - c) * (1 - k)
for n, p in m.parts.items():
    if not K.shown(n, 'smile'): continue
    push = next((b for k, b in PUSH.items() if n.startswith(k)), 0); v, f = p['v'], p['f']; nr = p.get('n'); nr = vnormals(v, f) if nr is None else nr
    v0, near = v, np.arange(len(v))
    if len(f) > 120:
        v, f = fs.simplify(v0.astype('f4'), f.astype('i4'), target_count=int(len(f) * .48), agg=2); near = cKDTree(v0).query(v)[1]; nr = nr[near]
    w = np.zeros((len(v), len(names)))
    for b, x in p['w'].items(): w[:, names.index(b)] = x[near]
    V.append(v + nr * push / 100); F.append(f + base); C.append(p['col'][near]); WT.append(w); NR.append(nr); base += len(v); COUNT[n] = len(f)
V, F, C, WT, NR = map(np.concatenate, (V, F, C, WT, NR)); H4 = np.c_[V, np.ones(len(V))]
def frame(P, up):
    B = solve(K.BONES, P); o = sum(WT[:, i, None] * (H4 @ B[b].T)[:, :3] for i, b in enumerate(names)); q = sum(WT[:, i, None] * (NR @ B[b][:3, :3].T) for i, b in enumerate(names)); q /= np.linalg.norm(q, axis=1, keepdims=True)
    o[:, 2] += up - o[:, 2].min(); g = lambda a: np.stack([a[:, 0], a[:, 2], -a[:, 1]], 1); return g(o), g(q)   # Blender → OpenGL：y 往上、+z 是正面
RUN, IDLE = 16, 20; frames = [frame(*M.run(i / RUN)) for i in range(RUN)] + [frame(*M.stand(i / IDLE)) for i in range(IDLE)] + [frame(*M.jump())]
k = 2.05 / 5.6; frames = [(p * k, q) for p, q in frames]; sc = max(np.abs(p).max() for p, _ in frames) / 32000
srgb = lambda x: np.where(x <= .0031308, x * 12.92, 1.055 * np.clip(x, 0, 1) ** (1 / 2.4) - .055); rgb = np.clip(srgb(C) * 1.06 + .03, 0, 1)
OUT = os.path.join(HERE, '..', '..', 'app/src/main/assets/hero.bin')
with open(OUT, 'wb') as o:
    o.write(struct.pack('<4i3f', len(V), len(F), RUN, IDLE, .42, 2.8, sc)); o.write(np.c_[np.round(rgb * 255), np.full(len(C), 255)].astype('u1').tobytes()); o.write(F.astype('<u2').tobytes())
    if len(F) % 2: o.write(b'\0\0')
    for p, q in frames: o.write(np.c_[np.round(p / sc), np.zeros(len(p))].astype('<i2').tobytes()); o.write(np.c_[np.round(q * 127), np.zeros(len(p))].astype('i1').tobytes())
p = frames[RUN][0]; print('頂點', len(V), '三角形', len(F), os.path.getsize(OUT) // 1024, 'KB', '範圍', p.min(0).round(2), p.max(0).round(2))
print(sorted(COUNT.items(), key=lambda x: -x[1])[:14])
