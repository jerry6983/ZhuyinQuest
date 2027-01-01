"""鈴鈴老師（GPT 設計 B 款「繪本小學堂」）"""
from kit import *
H = 620
SKIN, HAIR, DARK, PINK, CREAM, PINE, GOLD, MINT = 'FFC9A6', '74402F', '201817', 'F28A82', 'FFF1DC', '205E58', 'FFBE2F', '3BB098'
P3 = lambda x, z, y: (x / 100, -z / 100, (H - y) / 100)
BONES = {'root': (None, (0, 0, 0)), 'body': ('root', P3(0, 0, 400)), 'chest': ('body', P3(0, 0, 340)), 'head': ('chest', P3(0, 0, 205)), 'bun': ('head', P3(0, -62, 62))}
for s, n in ((1, 'L'), (-1, 'R')):
    a = np.radians(23); ex, ey = 65 + 56 * np.sin(a), 245 + 56 * np.cos(a); hx, hy = 65 + 108 * np.sin(a), 245 + 108 * np.cos(a)
    BONES['arm.' + n] = ('chest', P3(s * 65, 0, 245)); BONES['fore.' + n] = ('arm.' + n, P3(s * ex, 0, ey)); BONES['hand.' + n] = ('fore.' + n, P3(s * hx, 0, hy))


def face(p):
    q = p.copy(); q[..., 0] = np.abs(q[..., 0])
    d = ell(q, (0, 3, 139), (94, (99, 60), (91, 68)), 2.15)
    d = smin(d, ell(q, (0, 95, 150), (8, 8, 7)), 14)                        # 一點點鼻子
    e = ell(q, (93, -6, 146), (15, 11, 20)); e = smax(e, -ell(q, (103, 6, 146), (7, 8, 11)), 5)
    return smin(d, e, 5)


def SHELL(p, k=0., fr=116):
    q = p.copy(); t = np.maximum((q[..., 2] - 135) / 66, 0); q[..., 2] = np.where(t > 0, 135 + 66 * t ** 1.4, q[..., 2])   # 下半部方一點，像鮑伯頭
    return ell(q, (0, -9, 135), (112 + k, (fr + k, 104 + k), (111 + k, 66 + k)), 2.25) * .9
# 髮際線：把頭攤平（角度 × 100、y），線以上是頭髮
def hairline(pts):
    th = np.radians([a for a, _ in pts]) * 100; y = [b for _, b in pts]
    from scipy.interpolate import PchipInterpolator
    t = np.linspace(th[0], th[-1], 260); return Poly([(a, b) for a, b in zip(t, PchipInterpolator(th, y)(t))] + [(th[-1], -60), (th[0], -60)], pad=60)
LINE = [(-225, 245), (-122, 242), (-114, 205), (-108, 178), (-103, 148), (-99, 124), (-90, 119), (-83, 128), (-77, 149), (-72, 142), (-66, 122), (-60, 111), (-46, 102), (-30, 98), (-15, 93), (0, 82), (10, 71), (18, 59), (25, 66), (34, 83), (43, 98), (52, 111), (61, 121), (68, 135), (73, 147), (77, 150), (83, 128), (90, 119), (99, 124), (103, 148), (108, 178), (114, 205), (122, 242), (225, 245)]
HL = hairline(LINE)
unwrap = lambda p: (100 * np.arctan2(p[..., 0], p[..., 1] + 9), p[..., 2])
def thin(u, y): return 9 * step(y, 112, 148) * step(np.abs(u), 95, 115) * (1 - step(np.abs(u), 150, 166))    # 鬢角越往下越薄
def bob(p):
    u, y = unwrap(p); return smax(SHELL(p) + thin(u, y), HL(u, y), 13)
# 左邊大瀏海：比底層厚一點，從分線蓋過去
PART = Poly([(9, -40), (8, 20), (17, 30), (30, 40), (36, 52), (35, 62), (20, 110), (-200, 200), (-200, -40)], pad=60)
def lock(p):
    x, z, y = p[..., 0], p[..., 1], p[..., 2]; u, _ = unwrap(p)
    k = 7.0 * step(z, -45, 30); d = SHELL(p, 0) - k + 1.6 * thin(u, y)
    d = smax(d, PART(x, y), 9); d = smax(d, HL(u, y) - 1.5, 13); return smax(d, -(z + 50), 10)


TORSO = Poly(svg('M-23 214Q-77 214 -77 253L-70 300L-79 351Q-84 371 -65 373Q0 381 65 373Q84 371 79 351L70 300L77 253Q77 214 23 214Z'))
SKIRT = Poly(svg('M-69 343Q-100 419 -107 490Q-109 504 -94 507Q0 519 94 507Q109 504 107 490Q100 419 69 343Z'))
def torso(p): return lathe(p, TORSO, .73)
def skirt(p):
    a = np.arctan2(p[..., 0], p[..., 1] / .79); w = 3.0 * step(p[..., 2], 385, 470) * (1 - step(p[..., 2], 484, 510)) * np.cos(9 * a)
    return lathe(p, SKIRT, .79) + w * .9
def both(f): return lambda p: f(np.stack([np.abs(p[..., 0]), p[..., 1], p[..., 2]], -1))


def shoe_side(q, side, w, z0, z1, k=26):
    """鞋：側面輪廓 ∩ 俯視輪廓"""
    plan = ell(np.stack([q[..., 0], q[..., 1], np.zeros(q.shape[:-1], F32)], -1), (0, (z0 + z1) / 2, 0), (w, (z1 - z0) / 2, 50), 2.7)
    return smax(side(q[..., 1], q[..., 2]), plan, k)


def arm(p, s, f): return f(spin(np.stack([p[..., 0] * s, p[..., 1], p[..., 2]], -1), (65, 245), -23))


def build():
    m = Model(H)
    m.solid('臉', face, SKIN, 'head', 1.9)
    m.solid('髮殼', bob, HAIR, 'head', 1.9, rough=.38, coat=.25)
    m.solid('瀏海', lock, HAIR, 'head', 1.9, rough=.38, coat=.25)
    m.solid('髮髻', lambda p: ell(p, (0, -84, 37), (47, 43, 37), 2.3), HAIR, 'bun', 2, rough=.38, coat=.25)
    ax = np.array([0, -.62, -.78])
    m.solid('髮圈', lambda p: torus(p, (0, -60, 60), 33, 9.5, ax), MINT, 'bun', 1.8)
    m.solid('脖子', lambda p: cone(p, (0, 0, 196), (0, 0, 232), 22.5, 23.5), SKIN, 'chest', 2)
    m.solid('外套', torso, MINT, {'chest': lambda v: 1 - step(v[:, 2], 320, 372) * .8, 'body': lambda v: step(v[:, 2], 320, 372) * .8}, 2)
    hemw = {'body': 1.}
    m.solid('長裙', skirt, PINE, hemw, 2.1, rough=.5)
    V = Poly(svg('M-40 212Q0 205 40 212L38 219L0 297L-38 219Z')); m.solid('內衫', lambda p: smax(smax(torso(p) - 1.6, V(p[..., 0], p[..., 2]), 2.5), -p[..., 1], 3), CREAM, 'chest', 1.5)
    CL = Poly(svg('M-37 213Q-24 230 0 234Q-1 267 -30 250Q-47 238 -55 217L-60 200L-37 200Z')); CB = Poly(svg('M-58 205Q-56 224 -50 222Q0 251 50 222Q56 224 58 205Z'))
    def collar(p):
        x, z, y = np.abs(p[..., 0]), p[..., 1], p[..., 2]; r = np.where(z > 0, np.minimum(CL(-x, y), 1e9), CB(x, y)); hole = 31 - np.hypot(x, z)
        return smax(smax(torso(p) - 6.5, r, 7), hole, 5)
    m.solid('領子', collar, CREAM, 'chest', 1.5)
    m.solid('門襟', lambda p: smax(smax(torso(p) - 2.8, rrect(p[..., 0], p[..., 2], -10, 10, 286, 376, 9), 4), -p[..., 1], 3), MINT, 'chest', 1.5)
    for i, y in enumerate((306, 332, 358)): z = front(torso, [0.], [float(y)])[0, 1]; m.solid(f'扣{i}', lambda p: ell(p, (0, z + 3, y), (6.2, 3.6, 6.2)), CREAM, 'chest', 1.0)
    def pk(p): q = spin(p, (47, 317), 9); return q
    PK = Poly(svg('M-19 0H19V17Q18 34 0 34T-19 17Z'))
    m.solid('口袋', both(lambda p: smax(smax(torso(p) - 4, PK(pk(p)[..., 0], pk(p)[..., 2]), 6), -p[..., 1], 3)), MINT, 'chest', 1.5)
    m.solid('袋口', both(lambda p: smax(smax(torso(p) - 7.5, rrect(pk(p)[..., 0], pk(p)[..., 2], -21, 21, -5, 6, 5), 6), -p[..., 1], 3)), MINT, 'chest', 1.4)
    # 鈴鐺
    zb = 69
    def bell(p):
        d = ell(p, (0, zb, 256), (16.5, 15.5, 15.5)); d = smax(d, -ell(p, (0, zb + 17, 266), (3.4, 9, 3.4)), 1.2); return smax(d, -ell(p, (0, zb + 12, 272), (1.7, 12, 7)), 1)
    m.solid('鈴鐺', bell, GOLD, 'chest', .9, rough=.22, coat=.6)
    m.solid('鈴鐺圈', lambda p: np.minimum(torus(p, (0, zb, 255.5), 16.2, 2.6), torus(p, (0, zb - 2, 239), 5, 2.1, (0, 1, 0))), GOLD, 'chest', .9, rough=.22, coat=.6)
    m.solid('鈴孔', lambda p: ell(p, (0, zb + 3, 266), (6, 9, 6)), HAIR, 'chest', 1)
    # 手
    for s, n in ((1, 'L'), (-1, 'R')):
        ly = lambda v, s=s: spin(v * [s, 1, 1], (65, 245), -23)[:, 2]
        bend = {'arm.' + n: lambda v, ly=ly: 1 - step(ly(v), 30, 84), 'fore.' + n: lambda v, ly=ly: step(ly(v), 30, 84)}
        m.solid('袖子' + n, lambda p: arm(p, s, lambda q: cone(q, (0, 0, -1), (0, 0, 88), 28.5, 23)), MINT, bend, 1.9)
        m.solid('袖口' + n, lambda p: arm(p, s, lambda q: extrude(np.hypot(q[..., 0], q[..., 1]) - 25, q[..., 2], 91, 114, 10)), MINT, 'fore.' + n, 1.8)
        def hand(q):
            d = smin(ell(q, (1, 1, 131), (19.5, 16, 22)), cone(q, (0, 0, 104), (0, 0, 118), 14, 15), 10)
            t = q - np.array([-15, 11, 124], F32); a = np.radians(20); t = np.stack([t[..., 0] * np.cos(a) + t[..., 2] * np.sin(a), t[..., 1], -t[..., 0] * np.sin(a) + t[..., 2] * np.cos(a)], -1)
            return smin(d, ell(t, (0, 0, 0), (8.5, 8.5, 14)), 3)
        m.solid('手' + n, lambda p: arm(p, s, hand), SKIN, 'hand.' + n, 1.5)
    # 腳
    SIDE = Poly(svg('M-34 601L-33 584Q-32 568 -20 570Q2 578 20 581Q66 578 66 603C66 622 50 620 40 620L-20 620C-36 620 -34 612 -34 601Z'))
    sh = lambda p: shoe_side(p - np.array([42, 0, 0], F32), SIDE, 36.5, -34, 66, 22)
    m.solid('腿', both(lambda p: cone(p, (42, 0, 480), (42, 0, 578), 21.5, 20.5)), SKIN, 'root', 2)
    m.solid('鞋', both(sh), PINE, 'root', 1.8, rough=.3, coat=.4)
    m.solid('鞋帶', both(lambda p: smax(smax(sh(p) - 4, np.hypot(np.maximum(np.abs(p[..., 0] - 42) - 16, 0), p[..., 1] - 35) - 6.5, 5), p[..., 2] - 604, 4)), CREAM, 'root', 1.4)
    yy = top(sh, 42, 36); m.solid('鞋扣', both(lambda p: ell(p, (42, 38, yy - 3), (6.5, 6.5, 5))), GOLD, 'root', 1.0, rough=.22, coat=.6)
    # 臉
    faces(m)
    return m


SURF = face
def faces(m):
    def brows(tag, L, R):
        for s, (x, y, r, sy) in ((-1, L), (1, R)): m.line(f'眉_{tag}{s}', face, curve('M-11 2Q-3 -6 10 -1', x, y, -s, sy, r), 2.6, HAIR, 'head', lift=.6)
    brows('平', (-41, 108, 0, 1), (41, 108, 0, 1)); brows('高', (-41, 106, 0, 1), (41, 106, 0, 1)); brows('想', (-41, 109, 6, 1), (41, 103, -6, 1.1))
    for s in (-1, 1):
        for tag, dx, dy, k in (('看', 0, 0, 1), ('想', 6, -5, 1), ('大', 0, 0, 1.08)):
            x, y = s * 41 + dx, 136 + dy
            m.decal(f'眼_{tag}{s}', face, oval(x, y, 10.8 * k, 14.4 * k), 4.6, DARK, 'head', rough=.24, coat=.25)
            m.decal(f'光_{tag}{s}', face, oval(x + 4 * k, y - 6.6 * k, 3.3 * k, 4.2 * k, -18, 20), 1.6, 'FFFFFF', 'head', lift=4.0, rough=.2)
        m.line(f'眼_笑{s}', face, curve('M-12 4C-9 -10 8 -10 12 4', s * 41, 137), 3.0, DARK, 'head', lift=.5)
        m.line(f'眼_閉{s}', face, curve('M-12 -2C-7 5 7 5 12 -2', s * 41, 138), 2.7, DARK, 'head', lift=.5)
        m.decal(f'腮紅{s}', face, oval(s * 65, 157, 14.5, 9, -9 * s), 1.1, PINK, 'head', rough=.6, coat=0)
    m.line('嘴_微笑', face, curve('M-14 -4C-9 6 8 7 14 -4', 0, 167), 2.4, DARK, 'head', lift=.6)
    m.line('嘴_想', face, curve('M-8 -2C-4 3.5 5 3.5 9 -3', 2, 168), 2.4, DARK, 'head', lift=.6)
    mouth(m, '嘴_大笑', 'M-22 -9C-22 -15 -12 -11 0 -11S22 -15 22 -9Q20 15 0 15T-22 -9', 'M-14 6Q-1 -5 14 6C8 15 -8 15 -14 6', 1, 1)
    for i, (sx, sy) in enumerate(((.78, .42), (.9, .72), (1, 1))):       # 說話：小、中、大
        mouth(m, f'嘴_說{i}', 'M-13 -6C-13 -15 13 -15 13 -6C13 18 -13 18 -13 -6', 'M-9 4Q0 -3 9 4Q0 14 -9 4', sx, sy)


def mouth(m, name, a, b, sx, sy, y=168, surf=None, bone='head'):
    s = surf or face
    m.decal(name, s, place(a, 0, y, sx, sy), .9, DARK, bone, rough=.45, coat=.05)
    m.decal(name + '舌', s, place(b, 0, y - 1.5 * sy, sx * .86, sy * .86), 1.0, PINK, bone, lift=.55, rough=.4)


EXPR = dict(smile=('眉_平', '眼_看', '光_看', '嘴_微笑'), blink=('眉_平', '眼_閉', '嘴_微笑'), think=('眉_想', '眼_想', '光_想', '嘴_想'), laugh=('眉_高', '眼_笑', '嘴_大笑'),
            talk0=('眉_高', '眼_看', '光_看', '嘴_說0'), talk1=('眉_高', '眼_看', '光_看', '嘴_說1'), talk2=('眉_高', '眼_看', '光_看', '嘴_說2'), talkb=('眉_高', '眼_閉', '嘴_說1'))
FACEPARTS = ('眉_', '眼_', '光_', '嘴_')
def shown(name, e): return not name.startswith(FACEPARTS) or any(name.startswith(x) for x in EXPR[e])
