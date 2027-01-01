"""小主角（GPT 設計 B 款「繪本小學堂」）"""
from kit import *
import teacher as T
from teacher import both, shoe_side, unwrap, mouth
H = 560
SKIN, HAIR, DARK, PINK, CREAM, PINE, GOLD = T.SKIN, T.HAIR, T.DARK, T.PINK, T.CREAM, T.PINE, T.GOLD
RED = 'EB5946'
P3 = lambda x, z, y: (x / 100, -z / 100, (H - y) / 100)
BONES = {'root': (None, P3(0, 0, 380)), 'chest': ('root', P3(0, 0, 350)), 'head': ('chest', P3(0, 0, 232)), 'bag': ('chest', P3(0, -52, 262))}
A = 24
for s, n in ((1, 'L'), (-1, 'R')):
    a = np.radians(A); BONES['arm.' + n] = ('chest', P3(s * 74, 0, 267)); BONES['fore.' + n] = ('arm.' + n, P3(s * (74 + 54 * np.sin(a)), 0, 267 + 54 * np.cos(a)))
    BONES['thigh.' + n] = ('root', P3(s * 48, 0, 375)); BONES['shin.' + n] = ('thigh.' + n, P3(s * 48, 0, 452)); BONES['foot.' + n] = ('shin.' + n, P3(s * 48, 0, 528))
    BONES['tuft.' + n] = ('head', P3(s * 94, -45, 191))


def face(p):
    q = p.copy(); q[..., 0] = np.abs(q[..., 0])
    d = ell(q, (0, 2, 174), (104, (102, 60), (109, 59)), 2.2)
    d = smin(d, ell(q, (0, 97, 177), (8, 8, 6.5)), 14)
    e = ell(q, (103, -4, 171), (15, 11, 20)); e = smax(e, -ell(q, (113, 8, 171), (7, 8, 11)), 5)
    return smin(d, e, 5)


SHELL = lambda p, k=0., fr=114: ell(p, (0, -6, 139), (117 + k, (fr + k, 108 + k), (95 + k, 82 + k)), 2.3)
LINE = [(-225, 260), (-126, 256), (-118, 222), (-110, 192), (-104, 166), (-98, 150), (-90, 146), (-84, 153), (-78, 176), (-73, 170), (-67, 148), (-58, 138), (-45, 137), (-36, 131), (-29, 116), (-24, 117), (-14, 127), (0, 130), (13, 127), (23, 114), (28, 113), (35, 126), (45, 135), (58, 137), (67, 148), (73, 170), (78, 176), (84, 153), (90, 146), (98, 150), (104, 166), (110, 192), (118, 222), (126, 256), (225, 260)]
HL = T.hairline(LINE)
def hair(p):
    u = 100 * np.arctan2(p[..., 0], p[..., 1] + 6); return smax(SHELL(p), HL(u, p[..., 2]), 12)


def tuft(p):
    d = smin(cone(p, (92, -45, 196), (99, -46, 222), 19, 25), cone(p, (102, -46, 222), (133, -47, 230), 20, 7), 14)
    return smin(d, cone(p, (92, -46, 222), (86, -46, 238), 20, 9), 12)


# 帽子
CROWN = Poly(svg('M-113 90Q-108 0 0 0T113 90L112 100L-112 100Z'))
BR = Poly([(96, 64), (117, 68), (126, 77), (133, 92), (135, 102), (131, 110), (122, 111), (111, 104), (96, 98)])
sxy = lambda p, k=.98: np.sqrt(p[..., 0] ** 2 + (p[..., 1] / k) ** 2 + 1e-6)
def crown(p): return lathe(p, CROWN, .98)
def brim(p): return BR(sxy(p), p[..., 2]) - 1.5


SHIRT = Poly(svg('M-60 239Q0 213 60 239Q79 252 74 299L80 337Q85 356 66 358Q0 366 -66 358Q-85 356 -80 337L-74 299Q-79 252 -60 239'))
SHORT = Poly(svg('M-73 340Q-90 364 -88 392Q-84 405 0 403Q84 405 88 392Q90 364 73 340Z'))
def shirt(p): return lathe(p, SHIRT, .74, 0, 2.15)
def hips(p): return lathe(p, SHORT, .71, 0, 2.2)
def leg(p):
    """一邊的褲管（跟著大腿動）"""
    q = p - np.array([47, 0, 0], F32); s = np.hypot(q[..., 0] / 40, q[..., 1] / 58); d = (s - 1) * 44
    return extrude(d, q[..., 2], 368, 412, 10)
def legcuff(p):
    q = p - np.array([47, 0, 0], F32); s = np.hypot(q[..., 0] / 43.5, q[..., 1] / 64); return extrude((s - 1) * 48, q[..., 2], 395, 418, 10)


def arm(p, s, f): return f(spin(np.stack([p[..., 0] * s, p[..., 1], p[..., 2]], -1), (74, 267), -A))


def build():
    m = Model(H)
    m.solid('臉', face, SKIN, 'head', 1.9)
    m.solid('頭髮', hair, HAIR, 'head', 2, rough=.38, coat=.25)
    m.solid('髮束L', tuft, HAIR, 'tuft.L', 1.9, mirror=('髮束R', 'tuft.R'), rough=.38, coat=.25)
    m.solid('髮圈L', lambda p: torus(p, (96, -45, 193), 14, 9, (.45, 0, 1)), RED, 'tuft.L', 1.8, mirror=('髮圈R', 'tuft.R'))
    m.solid('帽冠', crown, GOLD, 'head', 2.1, rough=.5); m.solid('帽簷', brim, GOLD, 'head', 2.1, rough=.5)
    m.solid('帽帶', lambda p: smax(crown(p) - 2.6, np.abs(p[..., 2] - 56) - 17, 4), PINE, 'head', 2)
    m.solid('脖子', lambda p: cone(p, (0, 0, 222), (0, 0, 246), 22, 23), SKIN, 'chest', 2)
    m.solid('上衣', shirt, CREAM, {'chest': lambda v: 1 - step(v[:, 2], 318, 360) * .7, 'root': lambda v: step(v[:, 2], 318, 360) * .7}, 2)
    m.solid('短褲', hips, PINE, 'root', 2, rough=.5)
    for s, n in ((1, 'L'), (-1, 'R')):
        f = (lambda g: (lambda p, s=s: g(np.stack([p[..., 0] * s, p[..., 1], p[..., 2]], -1))))
        m.solid('褲管' + n, f(leg), PINE, 'thigh.' + n, 2, rough=.5); m.solid('褲口' + n, f(legcuff), PINE, 'thigh.' + n, 2, rough=.5)
        m.solid('腿' + n, f(lambda p: cone(p, (48, 0, 395), (48, 0, 500), 25, 24)), SKIN, {'thigh.' + n: lambda v: 1 - step(v[:, 2], 434, 472), 'shin.' + n: lambda v: step(v[:, 2], 434, 472)}, 2)
        m.solid('襪子' + n, f(lambda p: smin(cone(p, (48, 0, 482), (48, 0, 528), 26.5, 26), extrude(np.hypot(p[..., 0] - 48, p[..., 1]) - 29, p[..., 2], 458, 475, 8), 3)), CREAM, 'shin.' + n, 1.9)
        SOLE = Poly(svg('M-39 536L-39 548Q-39 560 -25 560L60 560Q75 560 76 542L76 536Z')); UP = Poly(svg('M-38 540L-38 520Q-39 501 -28 501Q-7 507 18 502Q28 504 38 512Q76 514 75 540L75 546L-38 546Z'))
        sh = lambda p: shoe_side(p - np.array([48, 0, 0], F32), UP, 41.5, -38, 74, 22)
        m.solid('鞋底' + n, f(lambda p: shoe_side(p - np.array([48, 0, 0], F32), SOLE, 43.5, -40, 76.5, 9)), CREAM, 'foot.' + n, 1.9); m.solid('鞋面' + n, f(sh), RED, 'foot.' + n, 1.9, rough=.32, coat=.35)
        m.solid('鞋帶' + n, f(lambda p: smax(smax(sh(p) - 3, np.hypot(np.maximum(np.abs(p[..., 0] - 48) - 16, 0), p[..., 1] - 36) - 6, 4), p[..., 2] - 540, 4)), CREAM, 'foot.' + n, 1.5)
        # 手臂
        ly = lambda v, s=s: spin(v * [s, 1, 1], (74, 267), -A)[:, 2]
        bend = {'arm.' + n: lambda v, ly=ly: 1 - step(ly(v), 42, 72), 'fore.' + n: lambda v, ly=ly: step(ly(v), 42, 72)}
        m.solid('袖子' + n, lambda p: arm(p, s, lambda q: ell(q, (0, 0, 8), (31, 31, (39, 40)), 2.5)), CREAM, 'arm.' + n, 1.9)
        m.solid('袖口' + n, lambda p: arm(p, s, lambda q: extrude(np.hypot(q[..., 0], q[..., 1]) - 27.5, q[..., 2], 32, 49, 8)), GOLD, 'arm.' + n, 1.8)
        m.solid('手臂' + n, lambda p: arm(p, s, lambda q: cone(q, (0, 0, 34), (0, 0, 88), 19, 17)), SKIN, bend, 1.7)
        def hand(q):
            d = smin(ell(q, (1, 1, 112), (22, 18, 25)), cone(q, (0, 0, 84), (0, 0, 98), 16, 17), 10); t = q - np.array([-16, 12, 105], F32); a = np.radians(20)
            t = np.stack([t[..., 0] * np.cos(a) + t[..., 2] * np.sin(a), t[..., 1], -t[..., 0] * np.sin(a) + t[..., 2] * np.cos(a)], -1); return smin(d, ell(t, (0, 0, 0), (9.5, 9.5, 15.5)), 3)
        m.solid('手' + n, lambda p: arm(p, s, hand), SKIN, 'fore.' + n, 1.6)
    fz = lambda p: -p[..., 1]
    COL = Poly(svg('M-46 232L-25 224Q-20 239 0 246L-20 269Q-37 268 -46 232')); TIE = Poly(svg('M-16 252L0 243L16 252L0 274Z'))
    m.solid('領片', both(lambda p: smax(smax(shirt(p) - 5, COL(-p[..., 0], p[..., 2]), 6), fz(p), 3)), CREAM, 'chest', 1.5)
    m.solid('領結', lambda p: smax(smax(shirt(p) - 2, TIE(p[..., 0], p[..., 2]), 2), fz(p), 3), PINE, 'chest', 1.3)
    m.solid('後領', lambda p: smax(smax(smax(shirt(p) - 4.5, p[..., 2] - 244, 6), p[..., 1] - 14, 4), 24 - np.hypot(p[..., 0], p[..., 1]), 4), CREAM, 'chest', 1.6)
    for i, y in enumerate((284, 308)): z = front(shirt, [0.], [float(y)])[0, 1]; m.solid(f'衫扣{i}', lambda p: ell(p, (0, z + 2, y), (5.4, 3.4, 5.4)), GOLD, 'chest', 1.0, rough=.25, coat=.5)
    SF = Poly(svg('M-63 222Q-39 222 -41 254L-44 325Q-45 351 -78 359L-96 350L-84 337Q-68 333 -68 311L-72 258Q-78 237 -63 222')); 
    def strap(p):
        x, z, y = np.abs(p[..., 0]), p[..., 1], p[..., 2]; fr = SF(-x, y); bk = np.minimum(np.maximum(np.abs(x - 52) - 13, y - 300), np.maximum(np.abs(y - 347) - 11, 50 - x)); r = np.where(z > 0, fr, bk)
        return smax(shirt(p) - 5.5, r, 7)
    m.solid('肩帶', strap, RED, 'chest', 1.7)
    m.solid('肩帶扣', both(lambda p: smax(smax(shirt(p) - 9, rrect(p[..., 0], p[..., 2], 41, 71, 299, 317, 6), 5), fz(p), 3)), GOLD, 'chest', 1.4, rough=.25, coat=.5)
    # 書包：d = 往背後的深度
    R = lambda p, *a: rrect(p[..., 0], p[..., 2], *a); D = lambda p: -p[..., 1]
    m.solid('書包', lambda p: extrude(R(p, -92, 92, 238, 388, 35), D(p), 50, 126, 15), RED, 'bag', 2.2)
    m.solid('前袋', lambda p: extrude(R(p, -79, 79, 270, 378, 25), D(p), 100, 133, 11), RED, 'bag', 2)
    FL = Poly(svg('M-84 273Q-84 241 -55 241H55Q84 241 84 273V296Q84 324 0 326Q-84 324 -84 296Z'))
    m.solid('翻蓋', lambda p: extrude(FL(p[..., 0], p[..., 2]), D(p), 92, 138, 12), RED, 'bag', 2)
    m.solid('提把', lambda p: extrude(np.maximum(R(p, -34, 34, 224, 262, 19), -R(p, -20, 20, 235, 262, 10)), D(p), 70, 88, 6), RED, 'bag', 1.7)
    PG = Poly(svg('M0 275Q11 265 31 266Q36 266 36 271V295Q36 299 31 299Q11 299 0 307Z')); m.solid('書頁', both(lambda p: extrude(PG(p[..., 0], p[..., 2]), D(p) - .10 * np.abs(p[..., 0] - 14), 130, 142, 2.5)), CREAM, 'bag', 1.3)
    m.solid('扣帶', lambda p: extrude(R(p, -15, 15, 314, 360, 12), D(p), 128, 141, 4), RED, 'bag', 1.5)
    m.solid('書包扣', lambda p: extrude(np.maximum(R(p, -20, 20, 325, 350, 9), -R(p, -10, 10, 333.5, 341.5, 4)), D(p), 130, 145.5, 3.5), GOLD, 'bag', 1.3, rough=.25, coat=.5)
    faces(m); return m


def faces(m):
    for s in (-1, 1):
        x = s * 46
        m.line(f'眉{s}', face, curve('M-11 2Q-3 -6 10 -1', x, 142, -s * .88, .9), 2.5, HAIR, 'head', lift=.6)
        m.decal(f'眼_看{s}', face, oval(x, 165, 12.5, 16.7), 5, DARK, 'head', rough=.24, coat=.25); m.decal(f'光_看{s}', face, oval(x + 4.6, 157.5, 3.8, 4.9, -18, 20), 1.8, 'FFFFFF', 'head', lift=4.3, rough=.2)
        m.line(f'眼_閉{s}', face, curve('M-12 -2C-7 5 7 5 12 -2', x, 167), 3.0, DARK, 'head', lift=.5)
        m.decal(f'腮紅{s}', face, oval(s * 73, 186, 16.5, 10.2, -9 * s), 1.2, PINK, 'head', rough=.6, coat=0)
    mouth(m, '嘴', 'M-22 -9C-22 -15 -12 -11 0 -11S22 -15 22 -9Q20 15 0 15T-22 -9', 'M-14 6Q-1 -5 14 6C8 15 -8 15 -14 6', .83, .83, 198, face)


def shown(name, e): return not name.startswith(('眼_', '光_')) or (name.startswith('眼_閉') if e == 'blink' else not name.startswith('眼_閉'))
