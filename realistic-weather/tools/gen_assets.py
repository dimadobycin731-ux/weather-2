"""Generates textures, sounds, lang files, models and the recipe of the Realistic Weather mod (run once; outputs are committed)."""
import json, os, subprocess, wave
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
A = os.path.join(ROOT, "assets", "realweather")
D = os.path.join(ROOT, "data", "realweather")
rng = np.random.default_rng(21)
np.random.seed(21)

def wj(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)

# ----------------------------------------------------------------- textures
N = 128
def periodic_noise(beta, row_scale=1.0):
    f = np.fft.fft2(rng.standard_normal((N, N)))
    fy = np.fft.fftfreq(N)[:, None] * row_scale      # axis 0 = v (vertical in the texture)
    fx = np.fft.fftfreq(N)[None, :]
    r = np.sqrt(fx ** 2 + fy ** 2)
    r[0, 0] = 1.0
    f = f / (r ** beta)
    f[0, 0] = 0
    n = np.real(np.fft.ifft2(f))
    return (n - n.mean()) / (n.std() + 1e-9)

def billow(row_scale=1.0):
    n = 0.55 * periodic_noise(1.6, row_scale) + 0.30 * periodic_noise(1.1, row_scale) + 0.15 * periodic_noise(0.7, row_scale)
    b = 1.0 - np.abs(np.tanh(n))
    return (b - b.min()) / (b.max() - b.min())

def save_tex(name, rgb, alpha):
    a = np.stack([rgb, rgb, rgb, alpha], axis=-1)
    Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8), "RGBA").save(os.path.join(A, "textures", "effect", name))

b = billow(1.0)
save_tex("cloud.png", 0.45 + 0.55 * b, 0.60 + 0.40 * b)
s = billow(0.18)                                   # streaks running along the funnel
save_tex("funnel.png", 0.55 + 0.45 * s, 0.35 + 0.65 * s ** 1.2)

def radar():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rectangle([2, 2, 13, 13], fill=(34, 40, 44, 255), outline=(150, 156, 162, 255))
    d.rectangle([3, 3, 12, 12], fill=(10, 36, 22, 255))
    d.ellipse([4, 4, 11, 11], outline=(60, 200, 90, 255))
    d.point((7, 7), fill=(120, 255, 150, 255)); d.line([7, 7, 11, 5], fill=(120, 255, 150, 255))
    d.point((9, 9), fill=(255, 90, 60, 255)); d.point((5, 9), fill=(255, 200, 60, 255))
    d.line([8, 2, 8, 0], fill=(190, 190, 195, 255))
    return im
def spawner():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    pts = [(3, 3, 12, 3), (11, 4, 11, 4), (4, 5, 10, 5), (5, 7, 9, 7), (6, 9, 8, 9), (7, 11, 7, 12)]
    d.polygon([(2, 2), (13, 2), (10, 6), (9, 9), (8, 14), (7, 14), (6, 9), (5, 6)], fill=(150, 156, 164, 255), outline=(70, 74, 82, 255))
    for x0, y0, x1, y1 in pts: d.line([x0, y0, x1, y1], fill=(206, 212, 220, 255))
    d.point((8, 15), fill=(120, 124, 130, 255))
    return im
radar().save(os.path.join(A, "textures", "item", "storm_radar.png"))
spawner().save(os.path.join(A, "textures", "item", "tornado_spawner.png"))

# ----------------------------------------------------------------- json
for it in ("storm_radar", "tornado_spawner"):
    wj(f"{A}/models/item/{it}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realweather:item/{it}"}})
wj(f"{D}/recipes/storm_radar.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["ILI", "RCR", "III"],
    "key": {"I": {"item": "minecraft:iron_ingot"}, "L": {"item": "minecraft:lightning_rod"}, "R": {"item": "minecraft:redstone"}, "C": {"item": "minecraft:compass"}},
    "result": {"item": "realweather:storm_radar"}})
wj(f"{A}/sounds.json", {
    "tornado_loop": {"subtitle": "subtitles.realweather.tornado", "sounds": [{"name": "realweather:tornado_loop", "attenuation_distance": 40}]},
    "siren": {"subtitle": "subtitles.realweather.siren", "sounds": [{"name": "realweather:siren", "attenuation_distance": 150}]}})

dirs_en = ["north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"]
dirs_ru = ["на севере", "на северо-востоке", "на востоке", "на юго-востоке", "на юге", "на юго-западе", "на западе", "на северо-западе"]
en = {
  "itemGroup.realweather": "Realistic Weather",
  "entity.realweather.tornado": "Tornado",
  "entity.realweather.storm_cell": "Supercell",
  "item.realweather.storm_radar": "Storm Radar",
  "item.realweather.tornado_spawner": "Tornado Spawner",
  "tooltip.realweather.spawner": "Sneak + use: change preset. Use on a block: spawn the tornado",
  "message.realweather.multi": "multi-vortex",
  "message.realweather.preset": "Tornado: %1$s %2$s",
  "message.realweather.radar_clear": "Radar: no tornadoes nearby. Storm cells: %1$s",
  "message.realweather.radar_tornado": "Radar: tornado %1$s %4$s - %2$s blocks %3$s. Storm cells: %5$s",
  "message.realweather.warning": "TORNADO WARNING: %1$s %4$s - %2$s blocks %3$s. Take shelter underground!",
  "message.realweather.warning_chat": "TORNADO WARNING! A tornado is nearby. Get into a cellar or deep underground (sneak to hold on).",
  "subtitles.realweather.tornado": "Tornado roars",
  "subtitles.realweather.siren": "Tornado siren wails",
}
ru = {
  "itemGroup.realweather": "Реалистичная погода",
  "entity.realweather.tornado": "Торнадо",
  "entity.realweather.storm_cell": "Суперячейка",
  "item.realweather.storm_radar": "Штормовой радар",
  "item.realweather.tornado_spawner": "Создатель торнадо",
  "tooltip.realweather.spawner": "Shift + ПКМ: сменить режим. ПКМ по блоку: создать торнадо",
  "message.realweather.multi": "мультивортекс",
  "message.realweather.preset": "Торнадо: %1$s %2$s",
  "message.realweather.radar_clear": "Радар: торнадо рядом нет. Штормовых ячеек: %1$s",
  "message.realweather.radar_tornado": "Радар: торнадо %1$s %4$s — %2$s блоков %3$s. Штормовых ячеек: %5$s",
  "message.realweather.warning": "ПРЕДУПРЕЖДЕНИЕ О ТОРНАДО: %1$s %4$s — %2$s блоков %3$s. Укройтесь под землёй!",
  "message.realweather.warning_chat": "ПРЕДУПРЕЖДЕНИЕ О ТОРНАДО! Рядом торнадо. Спрячьтесь в погреб или глубоко под землю (Shift — держаться).",
  "subtitles.realweather.tornado": "Ревёт торнадо",
  "subtitles.realweather.siren": "Воет сирена торнадо",
}
for i in range(8):
    en[f"dir.realweather.{i}"] = dirs_en[i]
    ru[f"dir.realweather.{i}"] = dirs_ru[i]
wj(f"{A}/lang/en_us.json", en)
wj(f"{A}/lang/ru_ru.json", ru)

# ----------------------------------------------------------------- sounds
SR = 44100
SND = f"{A}/sounds"
def lowpass(x, fc, order=4):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(X / (1.0 + (f / fc) ** order), len(x))
def bandpass(x, lo, hi):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    m = 1.0 / (1.0 + (f / hi) ** 4) * (1.0 - 1.0 / (1.0 + (f / lo) ** 4))
    return np.fft.irfft(X * m, len(x))
def to_ogg(sig, name, peak=0.9):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * peak
    wav = f"{SND}/{name}.wav"
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype("<i2").tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", "-ac", "1", f"{SND}/{name}.ogg"], check=True)
    os.remove(wav)

# tornado roar: seamless 4 s loop = deep rumble + 'freight train' band + low hum + flying debris
T = 4.0; n = int(SR * T); t = np.arange(n) / SR
low = lowpass(np.random.randn(n), 220) * 1.3
mid = bandpass(np.random.randn(n), 450, 1300) * 0.55 * (0.75 + 0.25 * np.sin(2 * np.pi * 0.5 * t))
hum = (0.5 * np.sin(2 * np.pi * 48 * t) + 0.25 * np.sin(2 * np.pi * 96 * t) + 0.12 * np.sin(2 * np.pi * 144 * t)) * (0.8 + 0.2 * np.sin(2 * np.pi * 0.75 * t))
deb = np.zeros(n)
for _ in range(60):
    s0 = int(rng.integers(0, n)); L = int(SR * 0.02)
    burst = (np.random.randn(L) - lowpass(np.random.randn(L), 800, 2)) * np.exp(-np.arange(L) / (0.004 * SR)) * rng.uniform(0.1, 0.3)
    deb[(s0 + np.arange(L)) % n] += burst
to_ogg(low + mid + hum * 0.9 + deb, "tornado_loop")

# siren: rising/falling wail with harmonics and an echo, 9 s
T = 9.0; n = int(SR * T); t = np.arange(n) / SR
f = 420 + 200 * (0.5 - 0.5 * np.cos(2 * np.pi * t / 8.0))
ph = 2 * np.pi * np.cumsum(f) / SR
wav_ = np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.18 * np.sin(3 * ph)
wav_ *= np.minimum(1, t / 0.25) * np.minimum(1, (T - t) / 1.0)
d = int(SR * 0.4); echo = np.zeros(n); echo[d:] = wav_[:-d] * 0.35
to_ogg(wav_ + echo, "siren", 0.8)
print("assets ok")
