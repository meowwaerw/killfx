#!/usr/bin/env python3
"""Генерирует все ассеты мода: .obj-модели, .ogg-музыку и эффекты, шейдер-эффекты, иконку.
Запуск из корня проекта: python3 tools/generate_assets.py  (нужны numpy, Pillow, ffmpeg)."""
import json, math, os, subprocess, tempfile, wave
import numpy as np
from PIL import Image, ImageDraw

A = 'src/main/resources/assets/killfx'
for d in ('models/obj', 'sounds', 'post_effect', 'shaders/post'):
    os.makedirs(f'{A}/{d}', exist_ok=True)
rng = np.random.default_rng(7)

# ---------------------------------------------------------------- 3D-модели
PALETTE = {  # имя: (цвет, светится)
    'rock': ('3B3038', 0), 'dark': ('1C1620', 0), 'skin': ('5A2A24', 0), 'lava': ('FF5A12', 1),
    'eye': ('FFF27A', 1), 'bone': ('D8CFB8', 0), 'robe': ('17121F', 0), 'soul': ('6CFFD0', 1),
    'steel': ('A9B4C6', 0), 'wood': ('4A2E1E', 0), 'red': ('8E1420', 0), 'gold': ('E8B02E', 0),
    'gem': ('FF2850', 1), 'face': ('D8A582', 0), 'white': ('E9ECF5', 0), 'halo': ('FFF0A0', 1),
    'stone': ('6C6A74', 0), 'rune': ('9B5CFF', 1)}

class Model:
    def __init__(self):
        self.v, self.f = [], []

    def face(self, mat, pts):
        n = len(self.v)
        self.v += [tuple(p) for p in pts]
        self.f.append((mat, list(range(n + 1, n + len(pts) + 1))))

    def box(self, mat, x, y, z, sx, sy, sz):
        p = [(x + dx * sx / 2, y + dy * sy / 2, z + dz * sz / 2) for dx in (-1, 1) for dy in (-1, 1) for dz in (-1, 1)]
        for q in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)):
            self.face(mat, [p[i] for i in q])

    def limb(self, mat, a, b, r0, r1, n=7):
        """Усечённый конус от точки a к точке b."""
        a, b = np.array(a, float), np.array(b, float)
        d = (b - a) / np.linalg.norm(b - a)
        u = np.cross(d, (0, 0, 1) if abs(d[2]) < 0.9 else (1, 0, 0)); u /= np.linalg.norm(u)
        w = np.cross(d, u)
        ring = lambda c, r: [c + r * (math.cos(t) * u + math.sin(t) * w) for t in np.arange(n) * 2 * math.pi / n]
        lo, hi = ring(a, r0), ring(b, r1)
        for i in range(n):
            j = (i + 1) % n
            self.face(mat, [lo[i], lo[j], hi[j], hi[i]])
        if r0 > 0.01: self.face(mat, lo[::-1])
        if r1 > 0.01: self.face(mat, hi)

    def ball(self, mat, c, rx, ry=None, rz=None, n=9, m=6, jitter=0.0):
        ry, rz = ry or rx, rz or rx
        g = []
        for j in range(m + 1):
            lat = -math.pi / 2 + math.pi * j / m
            row = []
            for i in range(n):
                k = 1 + (rng.uniform(-jitter, jitter) if 0 < j < m else 0)
                lon = 2 * math.pi * i / n
                row.append((c[0] + rx * k * math.cos(lat) * math.cos(lon), c[1] + ry * k * math.sin(lat),
                            c[2] + rz * k * math.cos(lat) * math.sin(lon)))
            g.append(row)
        for j in range(m):
            for i in range(n):
                k = (i + 1) % n
                self.face(mat, [g[j][i], g[j][k], g[j + 1][k], g[j + 1][i]])

    def torus(self, mat, c, R, r, vertical=False, n=28):
        pts = []
        for i in range(n + 1):
            t = 2 * math.pi * i / n
            x, y = R * math.cos(t), R * math.sin(t)
            pts.append((c[0] + x, c[1] + y, c[2]) if vertical else (c[0] + x, c[1], c[2] + y))
        for i in range(n):
            self.limb(mat, pts[i], pts[i + 1], r, r, 6)

    def save(self, name):
        with open(f'{A}/models/obj/{name}.obj', 'w') as f:
            f.write('mtllib palette.mtl\n')
            f.writelines('v %.3f %.3f %.3f\n' % p for p in self.v)
            last = None
            for mat, idx in self.f:
                if mat != last:
                    f.write(f'usemtl {mat}\n'); last = mat
                f.write('f ' + ' '.join(map(str, idx)) + '\n')

with open(f'{A}/models/obj/palette.mtl', 'w') as f:
    for name, (hexc, glow) in PALETTE.items():
        rgb = ' '.join('%.4f' % (int(hexc[i:i + 2], 16) / 255) for i in (0, 2, 4))
        f.write(f'newmtl {name}\n{"Ke" if glow else "Kd"} {rgb}\n')

# Титан (~24 блока): рога, ядро в груди, лавовые трещины
m = Model()
for s in (-1, 1):
    m.limb('rock', (s * 3, 0, 0), (s * 2.5, 6, .8), 1.5, 1.1); m.limb('dark', (s * 2.5, 6, .8), (s * 1.6, 11, 0), 1.1, 1.8)
    m.box('rock', s * 3, .6, .8, 3, 1.2, 4)
    m.ball('rock', (s * 5.2, 18, 0), 2.6, 2.2, 2.4, jitter=.18)
    m.limb('dark', (s * 5.5, 17.5, 0), (s * 8, 12, 1), 1.4, 1.1); m.limb('rock', (s * 8, 12, 1), (s * 7.5, 7, 4), 1.2, 1.8)
    m.ball('rock', (s * 7.4, 6, 4.6), 1.9, jitter=.15); m.limb('lava', (s * 8, 12, 2.15), (s * 7.6, 8, 4.5), .2, .2)
    m.limb('bone', (s * 1.3, 22.5, 0), (s * 4, 24.5, .5), .8, .45); m.limb('bone', (s * 4, 24.5, .5), (s * 4.3, 28, 2), .45, 0)
    m.box('eye', s * .75, 21.5, 2.02, .8, .35, .2)
    for k in range(3):
        m.limb('bone', (s * (1.5 + k), 17 + k * .8, -2), (s * (2.5 + k * 1.6), 20 + k * 1.5, -5.5), .6, 0)
m.limb('rock', (0, 10, 0), (0, 14, 0), 2.6, 2.3); m.limb('dark', (0, 14, 0), (0, 19.5, 0), 2.3, 4.6, 9)
m.ball('lava', (0, 16.5, 2.9), 1.3)
for a, b in (((0, 15.5, 3.3), (0, 11, 2.6)), ((1, 17, 3.3), (3, 18.6, 3.6)), ((-1, 17, 3.3), (-3, 18.6, 3.6))):
    m.limb('lava', a, b, .25, .1)
m.ball('rock', (0, 21, 0), 2, 1.9, 2); m.box('lava', 0, 20.1, 1.9, 1.6, .3, .4)
m.save('titan')

# Жнец с косой
m = Model()
m.limb('robe', (0, 0, -.6), (0, 6, 0), 2.8, 1.1, 11)
for i in range(11):
    t = i * 2 * math.pi / 11
    m.limb('robe', (2.6 * math.cos(t), .2, 2.6 * math.sin(t) - .6), (3.1 * math.cos(t), -1.5 - (i % 3) * .6, 3.1 * math.sin(t) - .9), .55, 0, 4)
m.limb('robe', (0, 6, 0), (0, 7.2, 0), 1.6, 1.0); m.ball('robe', (0, 8.3, -.25), 1.35, 1.5, 1.3)
m.ball('bone', (0, 8.2, .65), .78, .85, .65); m.box('bone', 0, 7.45, .9, .75, .4, .6)
for s in (-1, 1):
    m.box('soul', s * .3, 8.3, 1.3, .25, .25, .15)
    m.limb('robe', (s * 1.3, 6.5, 0), (s * 2.3, 4.8, 1.2), .6, .75)
    hand = (s * 2.4, 4.6, 1.8)
    m.ball('bone', hand, .32)
    for k in (-1, 0, 1):
        m.limb('bone', hand, (s * 2.4 + k * .28, 4.0, 2.25), .09, .04, 4)
m.limb('wood', (2.9, -.5, 2.0), (1.9, 11.5, 1.7), .18, .18)
blade = [(1.9, 11.3), (.3, 12.1), (-1.8, 11.8), (-3.6, 10.5), (-4.7, 8.4)]
width = [1.0, 1.1, .95, .6, .02]
for i in range(4):
    (x0, y0), (x1, y1) = blade[i], blade[i + 1]
    m.face('steel', [(x0, y0, 1.75), (x1, y1, 1.75), (x1, y1 - width[i + 1], 1.75), (x0, y0 - width[i], 1.75)])
    m.limb('soul', (x0, y0 - width[i], 1.75), (x1, y1 - width[i + 1], 1.75), .06, .06, 4)
m.save('reaper')

def crown(m, y, R, mat='gold'):
    m.limb(mat, (0, y, 0), (0, y + R * .55, 0), R, R * 1.08, 14)
    for i in range(8):
        t = i * math.pi / 4
        x, z = math.cos(t) * R * 1.05, math.sin(t) * R * 1.05
        m.limb(mat, (x, y + R * .5, z), (x * 1.12, y + R * (1.35 if i % 2 == 0 else 1.0), z * 1.12), R * .2, 0, 4)
        m.ball('gem', (x, y + R * .28, z), R * .13, n=6, m=4)

m = Model(); crown(m, 0, 2.0); m.save('crown')

# Король на троне
m = Model()
m.box('stone', 0, .5, 0, 9, 1, 7); m.box('gold', 0, 1.25, 0, 7.5, .5, 5.8)
m.box('dark', 0, 7.5, -2.4, 6, 12, .8)
for s in (-1, 1):
    m.box('gold', s * 3.2, 7.5, -2.4, .6, 13, 1); m.ball('gem', (s * 3.2, 14.5, -2.4), .5)
    m.box('gold', s * 2.7, 4.2, -.4, .8, .5, 3.6)
    m.limb('red', (s * .9, 3.4, -.8), (s * 1, 3.6, 1.4), .75, .65); m.limb('dark', (s * 1, 3.6, 1.4), (s * 1, 1.5, 1.8), .6, .55)
    m.limb('red', (s * 1.6, 7.2, -1.1), (s * 2.7, 4.8, .4), .65, .55); m.ball('face', (s * 2.7, 4.6, .8), .42)
m.box('gold', 0, 2.9, -1, 4.6, .6, 3)
m.limb('red', (0, 3.2, -1.2), (0, 7.8, -1.3), 1.5, 1.9, 10); m.limb('gold', (0, 7.5, -1.3), (0, 8.1, -1.3), 2.0, 1.2, 10)
m.ball('face', (0, 9.1, -1.1), .95, 1.05, .9); m.limb('white', (0, 8.8, -.4), (0, 6.6, .2), .8, 0, 6)
for s in (-1, 1): m.box('eye', s * .35, 9.3, -.2, .25, .15, .1)
crown(m, 9.8, .95)
m.limb('gold', (2.7, 1.5, 1), (2.7, 9, .8), .18, .18); m.ball('gem', (2.7, 9.4, .8), .55)
m.save('king')

# Серафим: три пары крыльев, нимб, меч
m = Model()
m.limb('white', (0, 0, 0), (0, 5.5, 0), 1.8, .8, 10); m.limb('gold', (0, 5.3, 0), (0, 7.4, 0), .9, 1.25, 8)
m.ball('face', (0, 8.4, 0), .75, .9, .75); m.torus('halo', (0, 9.9, -.2), 1.5, .13)
for s in (-1, 1):
    for base, ang, length in ((6.9, 52, 8.5), (6.2, 12, 9.5), (5.2, -38, 7)):
        for k in range(8):
            u = k / 7
            a = math.radians(ang)
            root = (s * (.6 + u * length * .72 * math.cos(a)), base + u * length * .72 * math.sin(a) + math.sin(u * 3.14) * .9, -.8 - u * .5)
            tip = (root[0] + s * (.5 + u * 2.2), root[1] - 3.4 + u * 2.2, root[2] - .2)
            m.limb('halo' if k == 7 else 'white', root, tip, .42, 0, 4)
    m.limb('white', (s * 1, 6.8, 0), (s * .25, 5.4, 1.5), .35, .28)
m.limb('halo', (0, 5.6, 1.6), (0, .4, 1.6), .28, 0, 4); m.box('gold', 0, 5.7, 1.6, 1.8, .28, .35)
m.save('seraph')

m = Model()  # портал (стоит вертикально)
m.torus('stone', (0, 0, 0), 9, .9, True, 32); m.torus('rune', (0, 0, .2), 7.9, .22, True, 32); m.torus('halo', (0, 0, -.2), 10.2, .15, True, 32)
for i in range(12):
    t = i * math.pi / 6
    m.box('rune', 9 * math.cos(t), 9 * math.sin(t), 1.0, .55, .55, .2)
m.save('portal')

m = Model()  # надгробие
m.box('stone', 0, 1.1, 0, 1.5, 2.2, .45); m.limb('stone', (0, 2.2, -.22), (0, 2.2, .22), .75, .75, 12)
m.box('rune', 0, 1.9, .26, .18, 1.0, .06); m.box('rune', 0, 2.1, .26, .7, .18, .06); m.box('dark', 0, .12, .5, 1.9, .25, 1.4)
m.save('tombstone')

m = Model()  # колонна тронного зала
m.box('stone', 0, .5, 0, 2.6, 1, 2.6); m.limb('gold', (0, 1, 0), (0, 11, 0), .85, .7, 10); m.box('stone', 0, 11.4, 0, 2.4, .8, 2.4)
m.ball('halo', (0, 12.7, 0), .7); m.torus('gold', (0, 6, 0), 1.0, .14, n=14)
m.save('pillar')

m = Model(); m.ball('rock', (0, 0, 0), 1.3, 1.0, 1.1, n=7, m=5, jitter=.35); m.save('rock')

# ---------------------------------------------------------------- Звук
SR = 44100

def t_(dur): return np.arange(int(dur * SR)) / SR

def tone(f, dur, kind='sine', detune=0.0):
    t = t_(dur)
    out = 0
    for d in ([0] if not detune else [-detune, 0, detune]):
        ph = 2 * np.pi * f * (1 + d) * t
        if kind == 'sine': out = out + np.sin(ph)
        elif kind == 'saw': out = out + sum(np.sin(ph * k) / k for k in range(1, 12)) * .6
        elif kind == 'bell': out = out + sum(np.sin(ph * r) * a * np.exp(-t * (1 + r * .5)) for r, a in ((1, 1), (2.76, .6), (5.4, .3), (8.9, .15)))
        elif kind == 'choir': out = out + sum(np.sin(ph * k + .6 * np.sin(2 * np.pi * 5 * t)) * a for k, a in ((1, 1), (2, .45), (3, .3), (4, .12)))
    return out / (3 if detune else 1)

def env(x, a=.02, r=.3):
    e = np.ones(len(x))
    na, nr = min(len(x), int(a * SR)), min(len(x), int(r * SR))
    e[:na] *= np.linspace(0, 1, na); e[-nr:] *= np.linspace(1, 0, nr)
    return x * e

def noise(dur, lo, hi):
    n = int(dur * SR)
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    spec[(f < lo) | (f > hi)] = 0
    x = np.fft.irfft(spec, n)
    return x / (np.abs(x).max() + 1e-9)

def add(mix, at, x, gain=1.0):
    i = int(at * SR)
    n = min(len(x), len(mix) - i)
    if n > 0: mix[i:i + n] += x[:n] * gain

def drum(dur=.7, f0=110, f1=38):
    t = t_(dur)
    f = f1 + (f0 - f1) * np.exp(-t * 18)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t * 6) + noise(dur, 40, 900) * np.exp(-t * 30) * .35

def boom(dur=2.5):
    t = t_(dur)
    return drum(dur, 90, 28) * np.exp(t * 3.5) + noise(dur, 20, 400) * np.exp(-t * 2.2) * .7

def riser(dur, lo=200, hi=6000):
    k = t_(dur) / dur
    return env(noise(dur, lo, hi) * k ** 3 + np.sin(2 * np.pi * np.cumsum(100 + 700 * k ** 2) / SR) * k ** 2 * .4, .01, .05)

def note(semi): return 220 * 2 ** (semi / 12)

def reverb(x, wet, seed):
    g = np.random.default_rng(seed)
    n = int(1.8 * SR)
    ir = g.standard_normal(n) * np.exp(-np.arange(n) / SR * 3.2)
    size = len(x) + n
    y = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)[:len(x)]
    return x * (1 - wet) + y / (np.abs(y).max() + 1e-9) * np.abs(x).max() * wet

def save(name, mono, wet=.3):
    st = np.stack([reverb(mono, wet, 1), reverb(mono, wet, 2)], axis=1)
    st = st / (np.abs(st).max() + 1e-9) * .89
    fade = int(.6 * SR)
    if len(st) > 3 * SR: st[-fade:] *= np.linspace(1, 0, fade)[:, None]
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as tmp:
        with wave.open(tmp.name, 'wb') as w:
            w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR)
            w.writeframes((st * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', tmp.name, '-c:a', 'libvorbis', '-q:a', '3', f'{A}/sounds/{name}.ogg'], check=True)
    os.unlink(tmp.name)

L = 10.5
def track(): return np.zeros(int(L * SR))

# Король: фанфары ре-мажор
x = track()
for at in np.arange(0, 9.5, .75): add(x, at, drum(.7, 130, 55), .8)
for at, notes, d in ((0, (5, 9, 12), 1.4), (1.5, (5, 9, 17), 1.4), (3, (10, 14, 17), 1.4), (4.5, (12, 16, 19), .5), (5, (17, 21, 24), 3.2), (8.2, (5, 12, 17), 2.2)):
    for s in notes: add(x, at, env(tone(note(s), d, 'saw', .004), .06, .25), .22)
    add(x, at, env(tone(note(notes[0] - 24), d, 'saw'), .02, .2), .3)
save('music_king', x)
# Жнец: дрон, колокола, хор
x = track()
add(x, 0, env(tone(55, L, 'saw', .006), 1.5, 1.5), .25)
for at, s in ((0, -12), (2.5, -12), (5, -11), (7.5, -12)): add(x, at, env(tone(note(s), 3, 'bell'), .005, .5), .5)
for at, s in ((1.2, 3), (3.7, 2), (5, 7), (6.2, -1), (7.8, 0)): add(x, at, env(tone(note(s), 2.4, 'choir', .008), .8, .9), .17)
save('music_reaper', x, .5)
# Титан: тяжёлая перкуссия и остинато
x = track()
for i, at in enumerate(np.arange(0, 9.6, .3)):
    add(x, at, env(tone(note(-29 + (0, 0, 1, 0, 0, 3, 1, 0)[i % 8]), .28, 'saw', .01), .005, .08), .5)
    if i % 4 == 0: add(x, at, drum(1.0, 140, 32), 1.0)
    if i % 4 == 2: add(x, at, drum(.3, 260, 90), .5)
for at in (1.5, 5, 7.4): add(x, at, env(np.tanh(3 * tone(note(-17), 2.2, 'saw', .012)), .25, .8), .3)
add(x, 3.5, riser(1.5), .5)
save('music_titan', x, .25)
# Сингулярность: саб и арпеджио
x = track()
add(x, 0, env(tone(41, L, 'sine', .01), .5, 1), .7)
for i, at in enumerate(np.arange(.4, 9.4, .16)):
    add(x, at, env(tone(note((-5, 2, 7, 10, 14, 10, 7, 2)[i % 8] + (12 if at > 5 else 0)), .22), .004, .18), .13 + .12 * at / 10)
for at in (1.0, 3.6): add(x, at, riser(1.4), .45)
add(x, 6, env(tone(note(-17), 3.5, 'choir', .015), 1.5, 1.5), .3)
save('music_singularity', x, .45)
# Серафим: хор и арфа (до лидийский)
x = track()
for at, notes, d in ((0, (3, 7, 10), 3), (2.5, (5, 9, 12), 3), (5, (3, 10, 17), 3), (7.5, (7, 10, 15), 3)):
    for s in notes: add(x, at, env(tone(note(s), d, 'choir', .007), .6, .9), .15)
for i, at in enumerate(np.arange(0, 9.2, .22)):
    add(x, at, env(tone(note((15, 19, 22, 26, 21, 27)[i % 6]), .9, 'bell'), .003, .3), .12)
save('music_seraph', x, .5)

# Звуковые эффекты
x = np.zeros(int(3 * SR)); add(x, 0, boom(), 1); add(x, 0, noise(.25, 2000, 12000) * np.exp(-t_(.25) * 16), .6); save('impact', x, .25)
x = np.zeros(int(3 * SR))
for i in range(5): add(x, i * .12, env(tone(note(17 + (0, 4, 7, 12, 16)[i]), 1.8, 'bell'), .003, .5), .4)
save('sfx_king', x)
x = np.zeros(int(3 * SR)); k = t_(1.2) / 1.2
add(x, 0, noise(1.2, 1500, 9000) * np.sin(np.pi * k) ** 4, .9); add(x, .65, env(tone(1900, 1.5, 'bell'), .002, .4), .35); save('sfx_reaper', x, .45)
x = np.zeros(int(3 * SR)); t = t_(2.6)
roar = np.tanh(4 * (np.sin(2 * np.pi * np.cumsum(75 - 30 * t / 2.6 + 6 * np.sin(2 * np.pi * 23 * t)) / SR) + noise(2.6, 60, 700)))
add(x, 0, env(roar, .15, .9), 1); save('sfx_titan', x, .3)
x = np.zeros(int(3 * SR)); add(x, 0, riser(1.8, 100, 3000)[::-1], .8); add(x, 1.2, boom(1.8), .8); save('sfx_singularity', x, .4)
x = np.zeros(int(3 * SR))
for i, s in enumerate((3, 7, 10, 15, 19, 22, 27)): add(x, i * .1, env(tone(note(s), 1.8, 'choir', .006), .2, .7), .25)
add(x, 0, noise(2.5, 6000, 14000) * np.sin(np.pi * t_(2.5) / 2.5) ** 2, .12); save('sfx_seraph', x, .5)

SCENES = ('king', 'reaper', 'titan', 'singularity', 'seraph')
sounds = {'impact': {'sounds': ['killfx:impact']}}
for s in SCENES:
    sounds[f'music.{s}'] = {'sounds': [{'name': f'killfx:music_{s}', 'stream': True}]}
    sounds[f'sfx.{s}'] = {'sounds': [f'killfx:sfx_{s}']}
json.dump(sounds, open(f'{A}/sounds.json', 'w'), indent=1)

# ---------------------------------------------------------------- Post-processing
open(f'{A}/shaders/post/killfx.fsh', 'w').write('''#version 330

#moj_import <minecraft:globals.glsl>

uniform sampler2D InSampler;

in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform KillFxConfig {
    vec4 Tint;   // rgb, сила окраски
    vec4 Params; // режим, сила, аберрация, виньетка
};

out vec4 fragColor;

void main() {
    int mode = int(Params.x + 0.5);
    float k = Params.y;
    float time = GameTime * 1200.0; // секунды
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord;
    vec2 d = (uv - 0.5) * vec2(aspect, 1.0);
    float r = length(d);

    if (mode == 1) {        // волны (Жнец)
        uv += vec2(sin(uv.y * 24.0 + time * 4.0), cos(uv.x * 18.0 + time * 3.0)) * 0.006 * k;
    } else if (mode == 2) { // марево (Титан)
        uv.x += sin(uv.y * 70.0 - time * 14.0) * 0.005 * k * (1.0 - uv.y);
    } else if (mode == 3) { // чёрная дыра: линзирование и закручивание
        float pull = 0.035 * k / (r * r + 0.06);
        float a = pull * 2.5;
        vec2 q = mat2(cos(a), sin(a), -sin(a), cos(a)) * d * max(0.0, 1.0 - pull * 0.6);
        uv = q / vec2(aspect, 1.0) + 0.5;
    }

    vec2 shift = (uv - 0.5) * Params.z;
    vec3 c = vec3(texture(InSampler, uv + shift).r, texture(InSampler, uv).g, texture(InSampler, uv - shift).b);

    if (mode == 4) {        // лучи света (Король, Серафим)
        vec3 acc = vec3(0.0);
        for (int i = 1; i <= 16; i++) {
            vec3 s = texture(InSampler, mix(uv, vec2(0.5, 0.62), float(i) / 22.0)).rgb;
            acc += max(s - 0.6, 0.0) * (1.0 - float(i) / 17.0);
        }
        c += acc * 0.35 * k;
    }

    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    if (mode == 1) c = mix(c, vec3(luma), 0.7 * min(k, 1.0));
    c = mix(c, Tint.rgb * (luma * 1.5 + 0.15), Tint.a);
    c *= 1.0 - Params.w * smoothstep(0.35, 1.05, r);
    if (mode == 2) c += vec3(0.8, 0.2, 0.0) * k * pow(1.0 - texCoord.y, 3.0) * (0.35 + 0.15 * sin(time * 9.0 + texCoord.x * 30.0));
    if (mode == 3) {
        float hole = 0.07 * k;
        c *= smoothstep(hole, hole + 0.02, r);
        float rim = (r - hole - 0.035) * 45.0;
        c += vec3(1.0, 0.75, 0.45) * k * exp(-rim * rim);
    }
    fragColor = vec4(c, 1.0);
}
''')

def effect(tint, mode, k, aberration, vignette):
    quad = 'minecraft:core/screenquad'
    vec4 = lambda n, v: {'name': n, 'type': 'vec4', 'value': v}
    return {'targets': {'swap': {}}, 'passes': [
        {'vertex_shader': quad, 'fragment_shader': 'killfx:post/killfx',
         'inputs': [{'sampler_name': 'In', 'target': 'minecraft:main'}], 'output': 'swap',
         'uniforms': {'KillFxConfig': [vec4('Tint', tint), vec4('Params', [mode, k, aberration, vignette])]}},
        {'vertex_shader': quad, 'fragment_shader': 'minecraft:post/blit',
         'inputs': [{'sampler_name': 'In', 'target': 'swap'}], 'output': 'minecraft:main',
         'uniforms': {'BlitConfig': [vec4('ColorModulate', [1.0, 1.0, 1.0, 1.0])]}}]}

LOOK = {'king': ((1.0, .75, .25), 4, 4), 'reaper': ((.45, .25, .75), 1, 1), 'titan': ((1.0, .35, .1), 2, 2),
        'singularity': ((.3, .55, 1.0), 3, 0), 'seraph': ((.75, .88, 1.0), 4, 4)}
for name, (rgb, flash_mode, main_mode) in LOOK.items():
    for phase, mode, k, mix, ab, vig in (('flash', flash_mode, 1.3, .45, .02, .7), ('main', main_mode, .9, .18, .004, .55),
                                         ('soft', main_mode, .35, .08, .001, .3)):
        json.dump(effect([*rgb, mix], float(mode), k, ab, vig), open(f'{A}/post_effect/{name}_{phase}.json', 'w'), indent=1)

# ---------------------------------------------------------------- Иконка
img = Image.new('RGBA', (128, 128), (20, 8, 30, 255))
d = ImageDraw.Draw(img)
d.polygon([(20, 92), (14, 38), (42, 60), (64, 22), (86, 60), (114, 38), (108, 92)], fill=(232, 176, 46))
d.rectangle([20, 96, 108, 108], fill=(232, 176, 46))
for cx in (42, 64, 86): d.ellipse([cx - 6, 74, cx + 6, 86], fill=(255, 40, 80))
img.save(f'{A}/icon.png')
print('ok')
