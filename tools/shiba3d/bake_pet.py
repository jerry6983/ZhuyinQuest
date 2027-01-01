"""把共用的 3D 柴柴（C:\\AndroidProjects\\ChaiChai3D\\chaichai_animated.glb）變成地圖裡跑得動的小柴柴。
減面、套骨架，把「跑步」和「站著搖尾巴」一格一格存起來 → app/src/main/assets/shiba.bin
執行：python3 tools/shiba3d/bake_pet.py <chaichai_animated.glb>（需要 numpy、fast_simplification）
格式（little endian）：i32 頂點數、三角形數、跑步格數、站著格數；f32 跑步秒數、站著秒數、縮放；
  u8 顏色 rgba×頂點；u16 索引×三角形×3；每一格：i16 位置 xyz0 ×頂點、i8 法線 xyz0 ×頂點"""
import json, os, struct, sys
import numpy as np
import fast_simplification as fs
HERE = os.path.dirname(os.path.abspath(__file__))
b = open(sys.argv[1], 'rb').read(); n = struct.unpack('<I', b[12:16])[0]; J = json.loads(b[20:20 + n]); BIN = b[28 + n:]
CT = {5120: 'i1', 5121: 'u1', 5122: 'i2', 5123: 'u2', 5125: 'u4', 5126: 'f4'}; NC = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}


def acc(i):
    a = J['accessors'][i]; v = J['bufferViews'][a['bufferView']]; t = np.dtype('<' + CT[a['componentType']]); c = NC[a['type']]
    off = v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride', 0) or t.itemsize * c
    raw = np.frombuffer(BIN, 'u1', count=st * (a['count'] - 1) + t.itemsize * c, offset=off)
    x = np.lib.stride_tricks.as_strided(raw, (a['count'], t.itemsize * c), (st, 1)).copy().view(t).reshape(a['count'], c)
    return x.astype('f4') / np.iinfo(t).max if a.get('normalized') else x


def mat(t, q, s):
    x, y, z, w = q; R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)], [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    M = np.eye(4); M[:3, :3] = R * np.array(s); M[:3, 3] = t; return M


NODES = J['nodes']; PAR = {c: i for i, x in enumerate(NODES) for c in x.get('children', [])}
ANI = {a['name']: a for a in J['animations']}; SK = J['skins'][0]; IBM = acc(SK['inverseBindMatrices']).reshape(-1, 4, 4).transpose(0, 2, 1)


def joints(name, t):
    trs = [[x.get('translation', [0, 0, 0]), x.get('rotation', [0, 0, 0, 1]), x.get('scale', [1, 1, 1])] for x in NODES]
    for c in ANI[name]['channels']:
        s = ANI[name]['samplers'][c['sampler']]; T = acc(s['input'])[:, 0]; V = acc(s['output']); k = {'translation': 0, 'rotation': 1, 'scale': 2}.get(c['target']['path'])
        if k is None: continue
        i = int(np.clip(np.searchsorted(T, t, 'right') - 1, 0, len(T) - 1)); j = min(i + 1, len(T) - 1); f = 0 if j == i else (t - T[i]) / (T[j] - T[i])
        if s.get('interpolation') == 'STEP': f = 0
        p, q = V[i].astype('f8'), V[j].astype('f8')
        if k == 1 and p @ q < 0: q = -q
        v = p + (q - p) * f; trs[c['target']['node']][k] = v / np.linalg.norm(v) if k == 1 else v
    G = {}
    def g(i):
        if i not in G: M = mat(*trs[i]); G[i] = g(PAR[i]) @ M if i in PAR else M
        return G[i]
    return np.stack([g(j) @ IBM[k] for k, j in enumerate(SK['joints'])])


def length(name): return max(float(acc(s['input']).max()) for s in ANI[name]['samplers'])


# 大笑、閉眼的零件不用；腳趾線在地圖上看不到
SKIP = ('大笑', '笑眼', '閉眼', '閉嘴線', '趾_', '人中')
BUDGET = {'身體': 1900, '頭': 2400, '鼻子': 130, '眼_': 130, '眼光': 40, '眉_': 60, '腮紅': 60, '嘴內': 70, '舌頭': 60, '嘴線': 130, '嘴緣': 100}
P, C, F, JW = [], [], [], []; base = 0
for nd in NODES:
    if 'mesh' not in nd or nd['name'].startswith(SKIP): continue
    nm = nd['name']; pr = J['meshes'][nd['mesh']]['primitives'][0]; A = pr['attributes']; v = acc(A['POSITION']).astype('f4'); f = acc(pr['indices']).reshape(-1, 3).astype('i4')
    col = acc(A['COLOR_0'])[:, :3].astype('f8') if 'COLOR_0' in A else np.tile(np.array(J['materials'][pr['material']].get('pbrMetallicRoughness', {}).get('baseColorFactor', [1, 1, 1, 1])[:3]), (len(v), 1))
    jn, wt = acc(A['JOINTS_0']), acc(A['WEIGHTS_0'])
    # glTF 在顏色接縫會拆開頂點，先合併相同位置再減面
    _, first, inv = np.unique(np.round(v, 5), axis=0, return_index=True, return_inverse=True); v0 = v[first]; f0 = inv.reshape(-1)[f]; f0 = f0[(f0[:, 0] != f0[:, 1]) & (f0[:, 1] != f0[:, 2]) & (f0[:, 2] != f0[:, 0])]
    goal = next(x for k, x in BUDGET.items() if nm.startswith(k))
    v1, f1 = fs.simplify(v0, f0, target_count=goal, agg=4) if len(f0) > goal else (v0, f0)
    near = np.concatenate([np.argmin(((v1[a:a + 400, None] - v0[None]) ** 2).sum(-1), 1) for a in range(0, len(v1), 400)]); near = first[near]
    w = np.zeros((len(v1), len(SK['joints']))); np.add.at(w, (np.arange(len(v1))[:, None], jn[near].astype(int)), wt[near]); w /= w.sum(1, keepdims=True)
    P.append(v1); C.append(col[near]); F.append(f1 + base); JW.append(w); base += len(v1)
P, C, F, JW = map(np.concatenate, (P, C, F, JW)); H = np.c_[P, np.ones(len(P))]
srgb = lambda x: np.where(x <= .0031308, x * 12.92, 1.055 * np.clip(x, 0, 1) ** (1 / 2.4) - .055)


def frame(name, t):
    M = joints(name, t); return np.einsum('vj,jab,vb->va', JW, M, H)[:, :3]


def normals(p):
    a, b_, c = p[F[:, 0]], p[F[:, 1]], p[F[:, 2]]; fn = np.cross(b_ - a, c - a); N = np.zeros_like(p)
    for k in range(3): np.add.at(N, F[:, k], fn)
    return N / np.maximum(np.linalg.norm(N, axis=1, keepdims=True), 1e-9)


RUN, IDLE = 16, 24; tr, ti = length('Run'), length('Idle')
frames = [frame('Run', tr * i / RUN) for i in range(RUN)] + [frame('Idle', ti * i / IDLE) for i in range(IDLE)]
k = 1.25 / (frames[RUN][:, 1].max() - frames[RUN][:, 1].min()); floor = frames[RUN][:, 1].min(); mid = (frames[RUN][:, 2].max() + frames[RUN][:, 2].min()) / 2
frames = [(p - [0, floor, mid]) * k for p in frames]; sc = max(np.abs(p).max() for p in frames) / 32000
OUT = os.path.join(HERE, '..', '..', 'app/src/main/assets/shiba.bin')
with open(OUT, 'wb') as o:
    o.write(struct.pack('<4i3f', len(P), len(F), RUN, IDLE, tr, ti, sc)); o.write(np.c_[np.round(srgb(C) * 255), np.full(len(C), 255)].astype('u1').tobytes()); o.write(F.astype('<u2').tobytes())
    if len(F) % 2: o.write(b'\0\0')
    for p in frames: o.write(np.c_[np.round(p / sc), np.zeros(len(p))].astype('<i2').tobytes()); o.write(np.c_[np.round(normals(p) * 127), np.zeros(len(p))].astype('i1').tobytes())
print('頂點', len(P), '三角形', len(F), '跑步', round(tr, 2), '秒 站著', round(ti, 2), '秒', os.path.getsize(OUT) // 1024, 'KB', '範圍', frames[RUN].min(0).round(2), frames[RUN].max(0).round(2))
