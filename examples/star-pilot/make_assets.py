"""Генерирует спрайты (PNG) и звуки (WAV) для примера «Звёздный пилот». Только stdlib + Pillow."""
import math, random, struct, wave, os
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(__file__), "build")
os.makedirs(os.path.join(OUT, "sprites"), exist_ok=True)
os.makedirs(os.path.join(OUT, "sounds"), exist_ok=True)
random.seed(7)

def glow(img, radius, color):
    a = img.split()[-1].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", img.size, color); g.putalpha(a)
    return Image.alpha_composite(g, img)

def ship():
    W, H = 120, 140
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(60, 8), (104, 118), (60, 96), (16, 118)], fill=(56, 189, 248, 255))      # корпус
    d.polygon([(60, 8), (60, 96), (16, 118)], fill=(14, 116, 144, 255))                  # тень
    d.polygon([(22, 100), (6, 132), (40, 112)], fill=(244, 114, 182, 255))               # крылья
    d.polygon([(98, 100), (114, 132), (80, 112)], fill=(244, 114, 182, 255))
    d.ellipse([48, 44, 72, 76], fill=(224, 242, 254, 255))                               # кабина
    d.ellipse([53, 50, 63, 62], fill=(255, 255, 255, 255))
    return glow(im, 5, (56, 189, 248, 90))

def rock():
    S = 128; c = S / 2
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    pts = []
    for i in range(14):
        a = 2 * math.pi * i / 14
        r = 52 + random.uniform(-9, 6)
        pts.append((c + r * math.cos(a), c + r * math.sin(a)))
    d.polygon(pts, fill=(120, 113, 108, 255))
    d.polygon([(x - 6, y - 6) for x, y in pts[7:]] + [(c, c)], fill=(87, 83, 78, 255))
    for _ in range(6):
        x, y, r = random.uniform(30, 98), random.uniform(30, 98), random.uniform(6, 13)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(68, 64, 60, 255))
        d.ellipse([x - r + 3, y - r + 3, x + r - 2, y + r - 2], fill=(87, 83, 78, 255))
    return im

def star():
    S = 84; c = S / 2
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    pts = []
    for i in range(10):
        a = -math.pi / 2 + math.pi * i / 5
        r = 34 if i % 2 == 0 else 15
        pts.append((c + r * math.cos(a), c + r * math.sin(a)))
    d.polygon(pts, fill=(250, 204, 21, 255))
    d.polygon([(c + (x - c) * 0.55, c + (y - c) * 0.55 - 2) for x, y in pts], fill=(254, 240, 138, 255))
    return glow(im, 6, (250, 204, 21, 150))

sprites = {"ship": ship(), "rock": rock(), "star": star()}
for name, im in sprites.items():
    im.save(os.path.join(OUT, "sprites", f"{name}.png"))

# ---------- звук ----------
RATE = 22050
def write(name, samples):
    path = os.path.join(OUT, "sounds", f"{name}.wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 30000)) for s in samples))
    return len(samples) * 1000 // RATE

def env(i, n, a=0.01, r=0.6):
    t = i / RATE; dur = n / RATE
    return min(1, t / a) * max(0.0, 1 - max(0, t - (dur - r * dur)) / (r * dur))

def tone(freq_fn, dur, wave_fn=math.sin, vol=0.5, a=0.005, r=0.7):
    n = int(RATE * dur); out = []; ph = 0.0
    for i in range(n):
        ph += 2 * math.pi * freq_fn(i / RATE) / RATE
        out.append(vol * wave_fn(ph) * env(i, n, a, r))
    return out

sq = lambda p: 1.0 if math.sin(p) >= 0 else -1.0
durations = {}
durations["coin"] = write("coin", tone(lambda t: 988 if t < 0.06 else 1319, 0.22, sq, 0.25))
durations["click"] = write("click", tone(lambda t: 660 - 900 * t, 0.08, sq, 0.2))
n = int(RATE * 0.55); boom = []
lp = 0.0
for i in range(n):
    lp += (random.uniform(-1, 1) - lp) * (0.25 * (1 - i / n) + 0.02)
    boom.append(lp * 2.2 * env(i, n, 0.002, 0.95) + 0.35 * math.sin(2 * math.pi * (90 - 60 * i / n) * i / RATE) * (1 - i / n))
durations["boom"] = write("boom", boom)

# Музыка: 8 тактов арпеджио + бас, ~9.6 с, бесшовная петля
bpm = 100; beat = 60 / bpm; step = beat / 4
chords = [(57, 60, 64), (53, 57, 60), (48, 52, 55), (55, 59, 62)] * 2   # Am F C G
midi = lambda m: 440 * 2 ** ((m - 69) / 12)
music = [0.0] * int(RATE * step * 16 * len(chords))
for ci, ch in enumerate(chords):
    for s in range(16):
        start = int(RATE * step * (ci * 16 + s))
        note = ch[[0, 1, 2, 1][s % 4]] + 12 * (1 if s % 8 >= 4 else 0)
        for i, v in enumerate(tone(lambda t, f=midi(note): f, step * 0.95, sq, 0.07, 0.003, 0.8)):
            if start + i < len(music): music[start + i] += v
        if s % 4 == 0:
            for i, v in enumerate(tone(lambda t, f=midi(ch[0] - 24): f, beat * 0.9, math.sin, 0.28, 0.005, 0.5)):
                if start + i < len(music): music[start + i] += v
durations["music"] = write("music", music)

import json
meta = {
    "sprites": {k: list(v.size) for k, v in sprites.items()},
    "sounds": {k: {"durationMs": d, "sizeBytes": os.path.getsize(os.path.join(OUT, "sounds", f"{k}.wav"))} for k, d in durations.items()},
}
json.dump(meta, open(os.path.join(OUT, "assets.json"), "w"), indent=1)
print(json.dumps(meta))
