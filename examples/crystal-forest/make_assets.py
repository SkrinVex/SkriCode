"""Спрайты (PNG) и звуки (WAV) для примера «Кристальный лес». Нужен Pillow."""
import math, random, struct, wave, os, json
from PIL import Image, ImageDraw, ImageFilter

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "build")
for d in ("sprites", "sounds"): os.makedirs(os.path.join(OUT, d), exist_ok=True)
random.seed(11)

def glow(img, radius, color):
    a = img.split()[-1].filter(ImageFilter.GaussianBlur(radius))
    g = Image.new("RGBA", img.size, color); g.putalpha(a)
    return Image.alpha_composite(g, img)

def hero():
    im = Image.new("RGBA", (90, 110), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.ellipse([18, 0, 40, 30], fill=(234, 88, 12, 255)); d.ellipse([50, 0, 72, 30], fill=(234, 88, 12, 255))   # ушки
    d.ellipse([23, 6, 35, 24], fill=(254, 215, 170, 255)); d.ellipse([55, 6, 67, 24], fill=(254, 215, 170, 255))
    d.rounded_rectangle([6, 14, 84, 100], 36, fill=(249, 115, 22, 255))                                       # тело
    d.ellipse([20, 50, 70, 100], fill=(254, 215, 170, 255))                                                   # пузико
    for x in (30, 60):
        d.ellipse([x - 9, 36, x + 9, 56], fill=(255, 255, 255, 255)); d.ellipse([x - 4, 42, x + 6, 54], fill=(30, 27, 75, 255))
    d.polygon([(40, 60), (50, 60), (45, 66)], fill=(30, 27, 75, 255))
    d.rectangle([10, 68, 80, 78], fill=(56, 189, 248, 255)); d.polygon([(64, 74), (82, 98), (70, 98)], fill=(56, 189, 248, 255))  # шарф
    d.rounded_rectangle([14, 96, 36, 110], 6, fill=(124, 45, 18, 255)); d.rounded_rectangle([54, 96, 76, 110], 6, fill=(124, 45, 18, 255))
    return im

def slime_frame(squash):
    im = Image.new("RGBA", (110, 80), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    top = 14 + squash * 12; w = squash * 8
    d.rounded_rectangle([6 - w, top, 104 + w, 78], 30, fill=(147, 51, 234, 255))
    d.ellipse([22 - w, top + 8, 50 - w, top + 22], fill=(192, 132, 252, 255))
    for x in (40, 70):
        d.ellipse([x - 9, top + 16, x + 9, top + 36], fill=(255, 255, 255, 255)); d.ellipse([x - 4, top + 24, x + 5, top + 34], fill=(20, 0, 40, 255))
    d.arc([42, top + 30, 68, top + 46], 20, 160, fill=(20, 0, 40, 255), width=3)
    return im

def slime_sheet():
    sh = Image.new("RGBA", (220, 80), (0, 0, 0, 0)); sh.paste(slime_frame(0), (0, 0)); sh.paste(slime_frame(1), (110, 0)); return sh

def gem():
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(32, 6), (54, 26), (32, 58), (10, 26)], fill=(34, 211, 238, 255))
    d.polygon([(32, 6), (54, 26), (32, 26)], fill=(165, 243, 252, 255)); d.polygon([(10, 26), (32, 26), (32, 58)], fill=(8, 145, 178, 255))
    return glow(im, 5, (34, 211, 238, 160))

def spike():
    im = Image.new("RGBA", (60, 50), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.polygon([(30, 0), (58, 50), (2, 50)], fill=(148, 163, 184, 255)); d.polygon([(30, 0), (30, 50), (2, 50)], fill=(100, 116, 139, 255))
    return im

def flag(color):
    im = Image.new("RGBA", (80, 140), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([10, 8, 18, 140], 4, fill=(120, 113, 108, 255)); d.ellipse([6, 0, 22, 16], fill=(250, 204, 21, 255))
    d.polygon([(18, 14), (76, 32), (18, 56)], fill=color)
    return im

def portal():
    im = Image.new("RGBA", (140, 180), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    for i, c in enumerate([(91, 33, 182), (126, 34, 206), (168, 85, 247), (216, 180, 254), (250, 245, 255)]):
        k = i * 12; d.ellipse([10 + k, 10 + k * 1.3, 130 - k, 170 - k * 1.3], fill=c + (255,))
    return glow(im, 10, (168, 85, 247, 180))

def background():
    """Бесшовный по горизонтали фон: плитки можно ставить подряд."""
    W, H = 960, 540; im = Image.new("RGBA", (W, H)); d = ImageDraw.Draw(im)
    for y in range(H):
        t = y / H; d.line([(0, y), (W, y)], fill=(int(56 + 140 * t), int(189 - 20 * t), int(248 - 40 * t), 255))
    d.ellipse([700, 60, 800, 160], fill=(254, 240, 138, 255))
    layers = [((134, 239, 172), 330, 90, [(2, 0.3), (5, 1.1)]), ((74, 222, 128), 400, 70, [(3, 2.0), (7, 0.4)]),
              ((22, 163, 74), 460, 45, [(4, 1.3), (9, 2.6)])]
    for col, base, amp, waves in layers:
        pts = [(0, H)]
        for x in range(0, W + 1, 8):
            h = sum(math.sin(2 * math.pi * k * x / W + ph) for k, ph in waves) / len(waves)
            pts.append((x, base - amp * (0.5 + 0.5 * h)))
        pts.append((W, H)); d.polygon(pts, fill=col + (255,))
    for cx, cy in [(170, 90), (450, 150), (620, 70)]:
        for dx, r in [(-30, 22), (0, 30), (30, 22)]: d.ellipse([cx + dx - r, cy - r, cx + dx + r, cy + r], fill=(255, 255, 255, 230))
    return im

sprites = {"hero": hero(), "slime": slime_sheet(), "gem": gem(), "spike": spike(),
           "flag": flag((148, 163, 184, 255)), "flag_on": flag((74, 222, 128, 255)), "portal": portal(), "forest_bg": background()}
for k, v in sprites.items(): v.save(os.path.join(OUT, "sprites", f"{k}.png"))

RATE = 22050
def write(name, s):
    with wave.open(os.path.join(OUT, "sounds", f"{name}.wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, x)) * 30000)) for x in s))
    return len(s) * 1000 // RATE
def tone(f, dur, wf=math.sin, vol=0.4, a=0.004, r=0.7):
    n = int(RATE * dur); out = []; ph = 0.0
    for i in range(n):
        ph += 2 * math.pi * f(i / RATE) / RATE; t = i / RATE
        e = min(1, t / a) * max(0.0, 1 - max(0, t - dur * (1 - r)) / (dur * r))
        out.append(vol * wf(ph) * e)
    return out
sq = lambda p: 1.0 if math.sin(p) >= 0 else -1.0
tri = lambda p: 2 / math.pi * math.asin(math.sin(p))
dur = {}
dur["jump"] = write("jump", tone(lambda t: 300 + 1400 * t, 0.16, sq, 0.18))
dur["gem"] = write("gem", tone(lambda t: 1319 if t < 0.05 else 1760, 0.2, sq, 0.2))
dur["stomp"] = write("stomp", tone(lambda t: 500 - 1600 * t, 0.15, sq, 0.25))
dur["hurt"] = write("hurt", tone(lambda t: 220 - 300 * t + 30 * math.sin(t * 90), 0.35, sq, 0.25))
dur["checkpoint"] = write("checkpoint", sum([tone(lambda t, f=f: f, 0.09, sq, 0.18) for f in (523, 659, 784, 1047)], []))
dur["win"] = write("win", sum([tone(lambda t, f=f: f, d, sq, 0.2) for f, d in ((523, .12), (659, .12), (784, .12), (1047, .35))], []))
dur["click"] = write("click", tone(lambda t: 700, 0.06, sq, 0.15))
bpm = 132; step = 60 / bpm / 2; midi = lambda m: 440 * 2 ** ((m - 69) / 12)
mel = [72, 76, 79, 76, 77, 81, 79, 76, 74, 77, 81, 77, 76, 79, 84, 79] * 2
bass = [48, 48, 53, 53, 50, 50, 55, 55] * 2
music = [0.0] * int(RATE * step * len(mel))
for i, m in enumerate(mel):
    st = int(RATE * step * i)
    for j, v in enumerate(tone(lambda t, f=midi(m): f, step * 0.8, sq, 0.06, 0.003, 0.6)): music[st + j] += v
for i, m in enumerate(bass):
    st = int(RATE * step * 2 * i)
    for j, v in enumerate(tone(lambda t, f=midi(m): f, step * 1.8, tri, 0.25, 0.005, 0.4)):
        if st + j < len(music): music[st + j] += v
dur["forest_music"] = write("forest_music", music)
json.dump({"sprites": {k: list(v.size) for k, v in sprites.items()},
           "sounds": {k: {"durationMs": v, "sizeBytes": os.path.getsize(os.path.join(OUT, "sounds", f"{k}.wav"))} for k, v in dur.items()}},
          open(os.path.join(OUT, "assets.json"), "w"), indent=1)
print("ok", list(sprites), list(dur))
