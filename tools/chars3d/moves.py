"""兩位角色的動作。rx 正 = 身體前傾／手腳往後；ry 負 = 左手（+x）往外抬"""
from kit import *
import teacher as T, kid as K
sin = lambda p: np.sin(2 * np.pi * p); cos = lambda p: np.cos(2 * np.pi * p); I3 = np.eye(3)


def turn(a, b):
    """把方向 a 轉到 b 的最小旋轉"""
    a = a / np.linalg.norm(a); b = b / np.linalg.norm(b); v = np.cross(a, b); c = a @ b
    if c < -.9999: return rot(0, 180, 0)
    V = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]]); return I3 + V + V @ V / (1 + c)


def reach(bones, n, hand, target, pole, reach_len):
    """手伸到 target；pole = 手肘要往哪邊彎。回傳上臂、前臂的旋轉"""
    S = np.array(bones['arm.' + n][1]); E = np.array(bones['fore.' + n][1]); Hn = E + (E - S) / np.linalg.norm(E - S) * reach_len
    L1, L2 = np.linalg.norm(E - S), reach_len; t = np.array(target, float) - S; d = min(np.linalg.norm(t), (L1 + L2) * .995); t = t / np.linalg.norm(t)
    a = (L1 * L1 - L2 * L2 + d * d) / (2 * d); h = np.sqrt(max(L1 * L1 - a * a, 0)); p = np.array(pole, float); p = p - (p @ t) * t; p /= np.linalg.norm(p)
    e = t * a + p * h; R1 = turn(E - S, e); R2 = turn(Hn - E, R1.T @ (t * d - e)); return {'arm.' + n: (R1, (0, 0, 0)), 'fore.' + n: (R2, (0, 0, 0))}


def tp(x, z, y): return (x / 100, -z / 100, (620 - y) / 100)
def mix(a, b, k): return tuple(np.array(a) * (1 - k) + np.array(b) * k)


# ───────── 鈴鈴老師：回傳 (姿勢, 表情) ─────────
RESTL, RESTR = tp(112, 12, 362), tp(-112, 12, 362)
def t_base(p, head=(0, 0, 0), breathe=1.):
    b = .012 * breathe * sin(p * 2)
    return {'chest': (rot(.6 * sin(p * 2), 0, 1.5 * sin(p)), (0, 0, b)), 'head': (rot(*head), (0, 0, b * .5)), 'bun': (rot(2.5 * sin(p * 2 - .12), 2 * sin(p - .1)), (0, 0, 0))}
def idle(p):
    P = t_base(p, (1 + 1.2 * sin(p * 2), 2.5 * sin(p), 4 * sin(p))); P |= reach(T.BONES, 'L', None, tp(108 + 2 * sin(p * 2), 20, 360), (1, .6, 0), .72); P |= reach(T.BONES, 'R', None, tp(-108 - 2 * sin(p * 2), 20, 360), (-1, .6, 0), .72)
    return P, 'blink' if .58 <= p < .63 else 'smile'
MOUTH = '0121 0120 1221 0112 1012 2101 2101 0210'.replace(' ', '')
def talk(p):
    k = .5 + .5 * sin(p * 2 - .25); P = t_base(p, (1.5 * sin(p * 3), 3.5 * sin(p + .1), 6 * sin(p)), .8)
    P |= reach(T.BONES, 'L', None, mix(tp(128, 62, 262), tp(146, 40, 212), k), (.5, .5, -1), .72)
    P |= reach(T.BONES, 'R', None, tp(-100, 34 + 4 * sin(p * 2), 348), (-1, .7, 0), .72); i = int(p * len(MOUTH)) % len(MOUTH)
    return P, 'talkb' if .70 <= p < .745 else 'talk' + MOUTH[i]
def cheer(p):
    j = abs(sin(p)); P = t_base(p, (-5 + 3 * j, 4 * sin(p), 0), 0); P['root'] = (rot(0, 0, 0), (0, 0, .16 * j)); a = 8 * sin(p * 2)
    P |= reach(T.BONES, 'L', None, tp(142 + a, 34, 160 - 14 * j), (1, .3, -.4), .72); P |= reach(T.BONES, 'R', None, tp(-142 - a, 34, 160 - 14 * j), (-1, .3, -.4), .72); return P, 'laugh'
def think(p):
    P = t_base(p, (2, 7 + 1.5 * sin(p), -3 + 2 * sin(p))); P |= reach(T.BONES, 'L', None, tp(34, 98, 226 + 2 * sin(p * 2)), (.9, .1, -1), .72)
    P |= reach(T.BONES, 'R', None, tp(-52, 82, 318), (-1, .6, -.2), .72); return P, 'blink' if .45 <= p < .5 else 'think'
TEACHER = dict(idle=(idle, 84, 2800), talk=(talk, 80, 2640), cheer=(cheer, 26, 868), think=(think, 72, 2400))


# ───────── 小主角 ─────────
def run(p):
    s, c = sin(p), cos(p); P = {'root': (rot(7, 0, 5 * s), (0, 0, 0)), 'chest': (rot(3, 0, -11 * s), (0, 0, 0)), 'head': (rot(-7, 2 * s, 6 * s), (0, 0, 0)), 'bag': (rot(3 * cos(2 * p), 2 * s, 0), (0, 0, .02 * cos(2 * p)))}
    for q, n in ((1, 'L'), (-1, 'R')):
        t, u = q * s, q * c; P['thigh.' + n] = (rot(-6 - 42 * t), (0, 0, 0)); P['shin.' + n] = (rot(14 + 62 * max(0, u) ** 1.3), (0, 0, 0)); P['foot.' + n] = (rot(4 - 16 * max(0, t) + 18 * max(0, -t)), (0, 0, 0))
        P['arm.' + n] = (rot(46 * t, 8 * q, 0), (0, 0, 0)); P['fore.' + n] = (rot(-62 - 14 * t, 10 * q, 0), (0, 0, 0)); P['tuft.' + n] = (rot(14 + 12 * cos(2 * p + .1), -q * (10 + 8 * cos(2 * p + .15)), 0), (0, 0, 0))
    return P, .09 * abs(c)
def stand(p):
    b = .012 * sin(p * 2); P = {'chest': (rot(.8 * sin(p * 2), 0, 1.5 * sin(p)), (0, 0, b)), 'head': (rot(1 * sin(p * 2), 5 * sin(p), 5 * sin(p + .1)), (0, 0, b * .6)), 'bag': (rot(1.2 * sin(p * 2)), (0, 0, 0))}
    for q, n in ((1, 'L'), (-1, 'R')): P['arm.' + n] = (rot(4 * sin(p + .1), -q * (1.5 + 1.5 * sin(p * 2)), 0), (0, 0, 0)); P['fore.' + n] = (rot(-10), (0, 0, 0)); P['tuft.' + n] = (rot(3 * sin(p * 2 - .1), -q * 4 * sin(p * 1) * q, 0), (0, 0, 0))
    return P, 0.
def jump(p=0):
    P = {'root': (rot(4), (0, 0, 0)), 'head': (rot(-8), (0, 0, 0)), 'bag': (rot(-6), (0, 0, .05))}
    for q, n in ((1, 'L'), (-1, 'R')): P['arm.' + n] = (rot(-20, -q * 95, 0), (0, 0, 0)); P['fore.' + n] = (rot(-20, -q * 25, 0), (0, 0, 0)); P['tuft.' + n] = (rot(0, -q * 38, 0), (0, 0, 0)); P['thigh.' + n] = (rot(-48 if q > 0 else -12), (0, 0, 0)); P['shin.' + n] = (rot(70 if q > 0 else 55), (0, 0, 0)); P['foot.' + n] = (rot(14), (0, 0, 0))
    return P, 0.
