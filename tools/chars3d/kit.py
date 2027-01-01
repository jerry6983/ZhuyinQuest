"""軟膠公仔建模工具：用距離場（SDF）做出圓滑的部位，再轉成網格。
座標跟 GPT 設定稿一樣用像素：p = (x 向右, z 往鼻尖, y 向下)；輸出換成 Blender 座標（x 右、-y 前、z 上，100 px = 1）"""
import numpy as np
from scipy.ndimage import map_coordinates
from skimage.measure import marching_cubes
from svgpathtools import parse_path

F32 = np.float32
LOD = None          # 地圖用的低面數版：{部位開頭: 格子大小 px}，見 bake_hero.py


def ell(p, c, r, n=2.0):
    """橢球；半徑可以給 (前,後)、(上,下) 不一樣的值；n>2 比較方"""
    q = p - np.array(c, F32)
    (rx, rz, ry) = r
    zf, zb = rz if isinstance(rz, tuple) else (rz, rz)
    yu, yd = ry if isinstance(ry, tuple) else (ry, ry)
    R = np.stack([np.full(q.shape[:-1], rx, F32), np.where(q[..., 1] > 0, zf, zb), np.where(q[..., 2] < 0, yu, yd)], -1).astype(F32)
    a = np.abs(q) / R
    f = np.maximum((a ** n).sum(-1), 1e-9) ** (1 / n)
    g = np.linalg.norm((a / f[..., None]) ** (n - 1) / R, axis=-1)
    return (f - 1) / np.maximum(g, 1e-6)


def smin(a, b, k):
    h = np.maximum(k - np.abs(a - b), 0) / k
    return np.minimum(a, b) - h * h * k * .25


def smax(a, b, k): return -smin(-a, -b, k)


def cone(p, a, b, ra, rb):
    a = np.array(a, F32); ab = np.array(b, F32) - a
    t = np.clip(((p - a) @ ab) / (ab @ ab), 0, 1)
    return np.linalg.norm(p - a - t[..., None] * ab, axis=-1) - (ra + (rb - ra) * t)


def rrect(x, y, x0, x1, y0, y1, r):
    dx = np.abs(x - (x0 + x1) / 2) - (x1 - x0) / 2 + r; dy = np.abs(y - (y0 + y1) / 2) - (y1 - y0) / 2 + r
    return np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) + np.minimum(np.maximum(dx, dy), 0) - r


def extrude(d2, t, t0, t1, e):
    """2D 形狀拉出厚度，邊緣倒圓 e"""
    a = d2 + e; b = np.abs(t - (t0 + t1) / 2) - (t1 - t0) / 2 + e
    return np.minimum(np.maximum(a, b), 0) + np.hypot(np.maximum(a, 0), np.maximum(b, 0)) - e


def torus(p, c, R, r, axis=(0, 0, 1)):
    q = p - np.array(c, F32); n = np.array(axis, F32); n /= np.linalg.norm(n)
    h = q @ n; s = np.linalg.norm(q - h[..., None] * n, axis=-1)
    return np.hypot(s - R, h) - r


class Poly:
    """封閉 2D 曲線的距離場（先算成一張表，查表比較快）"""
    def __init__(self, pts, pad=90, h=.75):
        P = np.array(pts, float); self.h = h; self.lo = P.min(0) - pad; n = np.ceil((P.max(0) + pad - self.lo) / h).astype(int) + 1
        X, Y = np.meshgrid(self.lo[0] + h * np.arange(n[0]), self.lo[1] + h * np.arange(n[1]), indexing='ij')
        d = np.full(X.shape, 1e9); ins = np.zeros(X.shape, bool)
        for a, b in zip(P, np.roll(P, -1, 0)):
            e = b - a; L = e @ e
            if L < 1e-9: continue
            wx, wy = X - a[0], Y - a[1]; t = np.clip((wx * e[0] + wy * e[1]) / L, 0, 1)
            d = np.minimum(d, np.hypot(wx - e[0] * t, wy - e[1] * t))
            if a[1] != b[1]:
                c = (a[1] > Y) != (b[1] > Y); ins ^= c & (X < a[0] + (Y - a[1]) * e[0] / e[1])
        self.g = np.where(ins, -d, d).astype(F32); self.n = n

    def __call__(self, x, y):
        u = (np.asarray(x) - self.lo[0]) / self.h; v = (np.asarray(y) - self.lo[1]) / self.h
        o = np.hypot(np.maximum(np.maximum(-u, u - self.n[0] + 1), 0), np.maximum(np.maximum(-v, v - self.n[1] + 1), 0)) * self.h
        return map_coordinates(self.g, [u.ravel(), v.ravel()], order=1, mode='nearest').reshape(u.shape) + o


def svg(d, n=14):
    """SVG 路徑 → 點"""
    out = []
    for s in parse_path(d):
        k = 1 if s.__class__.__name__ == 'Line' else n
        for i in range(k): c = s.point(i / k); out.append((c.real, c.imag))
    return out


def turned(pts):
    """左右對稱的正面輪廓 → 給旋轉體用的（兩邊都留著，中間才不會凹）"""
    return Poly([(x, y) for x, y in pts] )


def lathe(p, poly, k, zc=0., n=2.0):
    """把正面輪廓轉一圈；k = 深度/寬度"""
    x, z, y = p[..., 0], p[..., 1] - zc, p[..., 2]
    s = (np.abs(x) ** n + np.abs(z / k) ** n + 1e-6) ** (1 / n)
    # 距離在前後方向被壓扁，乘回大概的比例
    g = np.hypot(x, z / k / k) / np.maximum(np.hypot(x, z / k), 1e-3)
    return poly(s, y) / np.maximum(g, 1.0)


def lin(h):
    c = np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)])
    return np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4)


def grad(f, v, e=.6):
    I = np.eye(3, dtype=F32) * e
    return np.stack([f(v + I[i]) - f(v - I[i]) for i in range(3)], -1) / (2 * e)


def mesh(f, vox=1.8, lo=(-170, -170, -12), hi=(170, 150, 635)):
    lo, hi = np.array(lo, float), np.array(hi, float)
    def grid(lo, hi, h):
        ax = [(lo[i] + h * np.arange(int(np.ceil((hi[i] - lo[i]) / h)) + 1)).astype(F32) for i in range(3)]
        return ax
    def ev(ax):
        out = np.empty([len(a) for a in ax], F32)
        for i in range(0, len(ax[0]), 12): out[i:i + 12] = f(np.stack(np.meshgrid(ax[0][i:i + 12], ax[1], ax[2], indexing='ij'), -1))
        return out
    c = 6.; ax = grid(lo, hi, c); D = ev(ax); I = np.argwhere(D < c * 1.2)
    m = max(c * 1.5, vox * 1.2); a = lo + I.min(0) * c - m; b = lo + I.max(0) * c + m
    ax = grid(a, b, vox); D = ev(ax)
    v, t, _, _ = marching_cubes(D, 0.); v = (v * vox + a).astype(F32)
    for _ in range(3):
        G = grad(f, v); s = f(v) / np.maximum((G * G).sum(-1), .15); v = v - G * np.clip(s, -vox, vox)[:, None] * .8
    i = len(t) // 2; A, B, C = v[t[:, 0]], v[t[:, 1]], v[t[:, 2]]; N = np.cross(B - A, C - A); m = grad(f, (A + B + C) / 3)
    if (N * m).sum() < 0: t = t[:, ::-1]
    return v.astype(float), t.astype(int)


def out(v, H):
    """像素座標 → Blender 座標"""
    return np.stack([v[:, 0], -v[:, 1], H - v[:, 2]], 1) / 100.


class Model:
    """parts: name → dict(v, f, col(線性 rgb), w={骨頭: 權重}, kind, rough)"""
    def __init__(self, H): self.H = H; self.parts = {}

    def add(self, name, v, f, color, w, rough=.45, colors=None, coat=.12):
        n = len(v); W = {b: (np.full(n, x, float) if np.isscalar(x) else x(v) if callable(x) else x) for b, x in (w if isinstance(w, dict) else {w: 1.}).items()}
        t = sum(W.values()); W = {b: x / t for b, x in W.items()}
        self.parts[name] = dict(v=out(v, self.H), f=f, col=np.tile(lin(color), (n, 1)) if colors is None else colors, w=W, rough=rough, coat=coat, hex=color)

    def solid(self, name, f, color, w, vox=1.8, flip=False, mirror=None, **k):
        if LOD: vox = next((x for a, x in LOD.items() if name.startswith(a)), vox * 5)
        v, t = mesh(f, vox)
        self.add(name, v, t, color, w, **k)
        if LOD: G = grad(f, v, 1.2); G /= np.maximum(np.linalg.norm(G, axis=1, keepdims=True), 1e-6); self.parts[name]['n'] = np.stack([G[:, 0], -G[:, 1], -G[:, 2]], 1)
        if mirror:  # 左右對稱的零件：鏡射一份
            n2, w2 = mirror; u = v * [-1, 1, 1]
            self.add(n2, u, t[:, ::-1], color, w2, **k)
            if LOD: self.parts[n2]['n'] = self.parts[name]['n'] * [-1, 1, 1]

    def decal(self, name, surf, pts, h, color, w, lift=0., rough=.3, N=40, R=9, coat=.3, flat=False):
        """從正前方貼在表面上的鼓片；pts = 外框 (x,y)"""
        B = np.array(pts, float); c = B.mean(0)
        if LOD: B = B[::max(1, len(B) // 14)]; R = 3
        n = len(B)
        rs = np.sin(np.linspace(0, np.pi / 2, R + 1))[1:]
        P = np.concatenate([c[None]] + [c + (B - c) * r for r in rs]); rr = np.concatenate([[0.]] + [np.full(n, r) for r in rs])
        S = front(surf, P[:, 0], P[:, 1]); G = grad(surf, S.astype(F32), 2.5); G /= np.linalg.norm(G, axis=1, keepdims=True)
        S = S + G * (lift - 1.2 + (h + 1.2) * np.sqrt(np.maximum(1 - rr ** 2, 0)))[:, None]
        f = [(0, 1 + j, 1 + (j + 1) % n) for j in range(n)]
        for i in range(R - 1):
            for j in range(n):
                a = 1 + i * n + j; b = 1 + i * n + (j + 1) % n; f += [(a, a + n, b + n), (a, b + n, b)]
        f = np.array(f); A, Bq, C = S[f[:, 0]], S[f[:, 1]], S[f[:, 2]]
        if (np.cross(Bq - A, C - A)[:, 1]).sum() < 0: f = f[:, ::-1]
        self.add(name, S, f, color, w, rough=rough, coat=coat)

    def line(self, name, surf, pts, r, color, w, lift=.0, K=10, rough=.45):
        """貼著表面的圓線（眉毛、嘴巴、閉眼）"""
        P = np.array(pts, float)
        if LOD: P = P[::4]; K = 5
        S = front(surf, P[:, 0], P[:, 1]); G = grad(surf, S.astype(F32), 2.5); G /= np.linalg.norm(G, axis=1, keepdims=True); S = S + G * lift
        T = np.gradient(S, axis=0); T /= np.linalg.norm(T, axis=1, keepdims=True); rows = []
        for i in range(5): a = np.pi / 2 * i / 5; rows.append((S[0] - T[0] * r * np.cos(a), T[0], r * np.sin(a) + 1e-3, G[0]))
        rows += [(S[i], T[i], r, G[i]) for i in range(len(S))]
        for i in range(4, -1, -1): a = np.pi / 2 * i / 5; rows.append((S[-1] + T[-1] * r * np.cos(a), T[-1], r * np.sin(a) + 1e-3, G[-1]))
        v = []; f = []
        for c, t, rad, g in rows:
            u = np.cross(t, g); u /= np.linalg.norm(u); q = np.cross(u, t)
            for k in range(K): a = 2 * np.pi * k / K; v.append(c + rad * (np.cos(a) * u + np.sin(a) * q))
        for i in range(len(rows) - 1):
            for k in range(K): a, b = i * K + k, i * K + (k + 1) % K; f += [(a, b, b + K), (a, b + K, a + K)]
        self.add(name, np.array(v), np.array(f), color, w, rough=rough, coat=.15)


def front(f, x, y, z0=175.):
    x = np.asarray(x, F32); y = np.asarray(y, F32); z = np.full(x.shape, z0, F32)
    for _ in range(160): z = z - f(np.stack([x, z, y], -1)) * .7
    return np.stack([x, z, y], -1).astype(float)


def top(f, x, z, y0=480.):
    y = y0
    for _ in range(160): y += float(f(np.array([[x, z, y]], F32))[0]) * .7
    return y


def oval(cx, cy, rx, ry, rot=0, n=40):
    t = np.linspace(0, 2 * np.pi, n, endpoint=False); a, b = rx * np.cos(t), ry * np.sin(t); r = np.radians(rot)
    return np.stack([cx + a * np.cos(r) - b * np.sin(r), cy + a * np.sin(r) + b * np.cos(r)], 1)


def place(d, x=0, y=0, sx=1, sy=1, rot=0, n=14):
    """SVG 路徑 → 縮放、旋轉、移動後的點"""
    P = np.array(svg(d, n)) * [sx, sy]; r = np.radians(rot)
    return np.stack([x + P[:, 0] * np.cos(r) - P[:, 1] * np.sin(r), y + P[:, 0] * np.sin(r) + P[:, 1] * np.cos(r)], 1)


def curve(d, x=0, y=0, sx=1, sy=1, rot=0, n=14):
    P = [s.point(i / n) for s in parse_path(d) for i in range(n)] + [parse_path(d)[-1].end]; P = np.array([(c.real, c.imag) for c in P]) * [sx, sy]; r = np.radians(rot)
    return np.stack([x + P[:, 0] * np.cos(r) - P[:, 1] * np.sin(r), y + P[:, 0] * np.sin(r) + P[:, 1] * np.cos(r)], 1)


def spin(p, c, deg):
    """把點轉回零件自己的直立座標（正面平面旋轉）：c = (x, y) 樞紐"""
    a = np.radians(deg); x, y = p[..., 0] - c[0], p[..., 2] - c[1]
    return np.stack([x * np.cos(a) + y * np.sin(a), p[..., 1], -x * np.sin(a) + y * np.cos(a)], -1).astype(F32)


def step(x, a, b): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)


# ───────── 骨架：每根骨頭 = (父, 樞紐 Blender 座標) ─────────
def rot(rx=0, ry=0, rz=0):
    """度；rx 正 = 往前低頭／往後甩腿的反向（右手，x 向右）"""
    a, b, c = np.radians([rx, ry, rz]); X = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]]); Y = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]]); Z = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X


def solve(bones, pose):
    """pose: 骨頭 → (3x3 旋轉, 位移)；回傳每根骨頭的 4x4"""
    M = {}
    def g(b):
        if b in M: return M[b]
        par, piv = bones[b]; R, t = pose.get(b, (np.eye(3), (0, 0, 0))); L = np.eye(4); piv = np.array(piv, float); L[:3, :3] = R; L[:3, 3] = piv - R @ piv + np.array(t, float)
        M[b] = g(par) @ L if par else L; return M[b]
    for b in bones: g(b)
    return M


def skin(part, M):
    v = part['v']; h = np.c_[v, np.ones(len(v))]; o = np.zeros((len(v), 3))
    for b, w in part['w'].items(): o += w[:, None] * (h @ M[b].T)[:, :3]
    return o
