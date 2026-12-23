"""Original alarm tunes, synthesised. Run: python tools/make_music.py"""
import numpy as np, wave, pathlib
SR = 22050
OUT = pathlib.Path(__file__).parent.parent / "app/src/main/res/raw"
rng = np.random.default_rng(7)
f = lambda m: 440 * 2 ** ((m - 69) / 12)

def pluck(freq, dur, bright=.996):          # Karplus-Strong string
    n = int(SR * dur); p = int(SR / freq)
    buf = rng.uniform(-1, 1, p); buf = (buf + np.roll(buf, 1)) / 2
    out = np.empty(n)
    for i in range(0, n, p):
        k = min(p, n - i); out[i:i + k] = buf[:k]
        buf = bright * .5 * (buf + np.roll(buf, 1))
    return out * np.minimum(1, np.arange(n)[::-1] / 800)

def tone(freq, dur, partials, decay):
    t = np.arange(int(SR * dur)) / SR
    s = sum(a * np.sin(2 * np.pi * freq * r * t) * np.exp(-t * decay * (1 + .5 * r)) for r, a in partials)
    return s * np.minimum(1, t * 300) * np.minimum(1, (dur - t) * 40)

def render(name, notes, length):            # tails wrap around so the loop is seamless
    n = int(SR * length); mix = np.zeros(n)
    for start, s, vol in notes:
        idx = (int(start * SR) + np.arange(len(s))) % n
        np.add.at(mix, idx, s * vol)
    for d, g in ((.11, .28), (.23, .18), (.37, .1)): mix = mix + g * np.roll(mix, int(d * SR))
    mix = np.tanh(mix / np.abs(mix).max() * 1.4); mix = mix / np.abs(mix).max() * .9
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((mix * 32767).astype("<i2").tobytes())

b = .32
mel = [72, 74, 76, 79, 76, 74, 72, 69, 67, 69, 72, 74, 76, 74, 72, None,
       76, 79, 81, 84, 81, 79, 76, 74, 72, 74, 76, 72, 69, 67, 72, None]     # Bhupali scale
n = [(i * b, pluck(f(m), 1.6), .8) for i, m in enumerate(mel) if m]
n += [(i * b, pluck(f(m), 2.4, .998), .45) for i in range(0, 32, 4) for m in (48, 55)]
render("tune_sitar", n, 32 * b)

box = [(1, 1), (3.0, .25), (5.4, .1)]; b = .26
mel = [79, 84, 88, 84, 91, 88, 84, 79, 77, 81, 84, 81, 88, 84, 81, 77, 76, 79, 84, 79, 88, 84, 79, 76, 74, 79, 83, 79, 86, 83, 79, 74]
n = [(i * b, tone(f(m), 1.5, box, 2.2), .7) for i, m in enumerate(mel)]
n += [(i * 8 * b, tone(f(m), 2.2, [(1, 1), (2, .3)], 1.2), .5) for i, m in enumerate((60, 65, 60, 55))]
render("tune_musicbox", n, 32 * b)

bell = [(1, 1), (2.0, .6), (2.76, .5), (5.4, .25), (8.9, .1)]
n = [(t, tone(f(m), 2.6, bell, .9), .7) for t, m in ((0, 76), (.45, 79), (.9, 84), (2.2, 76), (2.65, 79), (3.1, 84), (4.4, 81), (4.85, 79), (5.3, 76), (5.75, 72))]
render("tune_bells", n, 7.2)
