"""Original, programmatically generated music + SFX for the Pockit x Momo ad.

Everything here is synthesised from sine/noise with numpy (no samples, no copyrighted music).
Writes music.wav, sfx.wav and pockit_ad_mix.wav (44.1 kHz stereo, 30 s).
SFX timings mirror the animation timeline in index.html.
"""
import pathlib, wave
import numpy as np

SR, DUR = 44100, 30.0
N = int(SR * DUR)
BPM = 120
BEAT = 60 / BPM
rng = np.random.default_rng(7)


def t_(d):
    return np.arange(int(SR * d)) / SR


def add(buf, sig, at, gain=1.0):
    i = int(at * SR)
    if i >= len(buf):
        return
    j = min(len(buf), i + len(sig))
    buf[i:j] += sig[: j - i] * gain


def env(d, a=0.005, decay=None):
    t = t_(d)
    e = np.minimum(1, t / max(a, 1e-4))
    if decay:
        e *= np.exp(-t / decay)
    return e


def lowpass(x, cut):
    """One-pole low-pass; cut may be an array (Hz) for sweeps."""
    cut = np.broadcast_to(np.asarray(cut, float), x.shape)
    a = np.exp(-2 * np.pi * cut / SR)
    y = np.zeros_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc = (1 - a[i]) * x[i] + a[i] * acc
        y[i] = acc
    return y


def hz(note):  # MIDI -> Hz
    return 440 * 2 ** ((note - 69) / 12)


def sweep(f0, f1, d, curve=1.0):
    t = t_(d)
    f = f0 + (f1 - f0) * (t / d) ** curve
    return np.sin(2 * np.pi * np.cumsum(f) / SR)


# ---------------- instruments ----------------
def kick():
    d = 0.32
    return sweep(150, 42, d, 0.35) * env(d, 0.001, 0.12) * 1.0


def clap():
    d = 0.22
    n = rng.standard_normal(int(SR * d))
    n = n - lowpass(n, 900)
    e = np.zeros_like(n)
    for k in (0, 0.012, 0.024):
        i = int(k * SR)
        e[i:] += np.exp(-np.arange(len(e) - i) / SR / (0.06 if k == 0.024 else 0.008))
    return n * e * 0.35


def hat(open_=False):
    d = 0.18 if open_ else 0.05
    n = rng.standard_normal(int(SR * d))
    n = np.diff(n, prepend=0)
    return n * env(d, 0.001, 0.06 if open_ else 0.015) * 0.12


def bass(note, d):
    t = t_(d)
    f = hz(note)
    s = sum(np.sin(2 * np.pi * f * k * t) / k for k in range(1, 6))
    return s * env(d, 0.004, 0.18) * 0.32


def pluck(note, d=0.22):
    t = t_(d)
    f = hz(note)
    s = 0.6 * np.sin(2 * np.pi * f * t) + 0.25 * np.sin(2 * np.pi * 2 * f * t) + 0.1 * np.sin(2 * np.pi * 3 * f * t)
    return s * env(d, 0.002, 0.09) * 0.16


def pad(notes, d):
    t = t_(d)
    s = sum(np.sin(2 * np.pi * hz(n) * t) + 0.3 * np.sin(2 * np.pi * hz(n) * 2.005 * t) for n in notes)
    a = np.minimum(1, t / 0.25) * np.minimum(1, (d - t) / 0.3)
    return s * a * 0.035


def bell(freqs, d=0.9, g=0.25):
    t = t_(d)
    return sum(np.sin(2 * np.pi * f * t) * np.exp(-t / (d / 3)) for f in freqs) * g


# ---------------- music ----------------
def music():
    L = np.zeros(N)
    # chords as MIDI notes (root, triad)
    tense = [(45, [57, 60, 64]), (41, [57, 60, 65]), (45, [57, 60, 64]), (40, [56, 59, 64])]   # Am F Am E
    happy = [(48, [60, 64, 67]), (43, [59, 62, 67]), (45, [60, 64, 69]), (41, [60, 65, 69])]  # C G Am F
    bars = [tense[i % 4] for i in range(4)] + [happy[i % 4] for i in range(10)]  # 14 bars = 28 s
    for b, (root, tri) in enumerate(bars):
        t0 = b * 4 * BEAT
        full = b >= 4
        add(L, pad(tri, 4 * BEAT), t0, 1.0 if full else 1.4)
        for beat in range(4):
            tb = t0 + beat * BEAT
            if full or beat in (0, 2):
                add(L, kick(), tb, 0.9 if full else 0.7)
            if full and beat in (1, 3):
                add(L, clap(), tb)
            for e in range(2):
                add(L, hat(open_=(e == 1 and full and beat % 2)), tb + e * BEAT / 2, 1.0 if full else 0.6)
            # bass: 8ths when full, quarters otherwise
            if full:
                for e in range(2):
                    add(L, bass(root + (12 if e else 0), BEAT / 2), tb + e * BEAT / 2)
            else:
                add(L, bass(root, BEAT), tb, 0.9)
        if full:  # 16th arpeggio lead, brighter in the CTA (bars 12-13)
            arp = [tri[0], tri[1], tri[2], tri[1] + 12, tri[2], tri[1], tri[0] + 12, tri[2]]
            lift = 12 if b >= 12 else 0
            for k in range(16):
                add(L, pluck(arp[k % 8] + 12 + lift), t0 + k * BEAT / 4, 0.9 if k % 4 == 0 else 0.6)
    # final chord: C major, 28 s -> end
    add(L, pad([48, 60, 64, 67, 72], 2.0) * 3, 28.0)
    add(L, bell([hz(72), hz(76), hz(79)], 2.0, 0.12), 28.0)
    add(L, kick(), 28.0)
    # record-scratch stop: music cuts out 0.45 -> 1.0 s
    g = np.ones(N)
    i0, i1 = int(0.45 * SR), int(1.0 * SR)
    g[i0:i1] = 0
    g[i1:i1 + int(0.05 * SR)] = np.linspace(0, 1, int(0.05 * SR))
    fade = int(0.6 * SR)
    g[-fade:] *= np.linspace(1, 0, fade)
    return L * g


# ---------------- sfx ----------------
def whoosh(d=0.4):
    n = rng.standard_normal(int(SR * d))
    t = t_(d)
    cut = 300 + 5000 * np.sin(np.pi * t / d) ** 2
    return lowpass(n, cut) * np.sin(np.pi * t / d) ** 2 * 0.9


def scratch():
    d = 0.42
    t = t_(d)
    n = rng.standard_normal(len(t))
    wob = np.abs(np.sin(2 * np.pi * (14 - 18 * t) * t))
    tone = sweep(1400, 120, d, 0.6)
    return (lowpass(n, 2500) * 0.9 + tone * 0.35) * wob * np.exp(-t / 0.25)


def pop(f0=900, f1=280, d=0.09, g=0.5):
    return sweep(f0, f1, d) * env(d, 0.001, 0.035) * g


def coin(f=988, g=0.22):
    a, b = int(0.06 * SR), int(0.32 * SR)
    t = np.arange(a + b) / SR
    f_arr = np.where(np.arange(a + b) < a, f, f * 4 / 3)
    s = np.sign(np.sin(2 * np.pi * np.cumsum(f_arr) / SR)) * 0.4 + np.sin(2 * np.pi * np.cumsum(f_arr) / SR) * 0.6
    e = np.where(np.arange(a + b) < a, 1, np.exp(-(t - a / SR) / 0.09))
    return s * e * g


def ping():
    return bell([1568, 2349], 0.5, 0.18)


def tap(g=0.25):
    d = 0.03
    return (rng.standard_normal(int(SR * d)) * 0.3 + np.sin(2 * np.pi * 2200 * t_(d))) * env(d, 0.0005, 0.006) * g


def tick():
    d = 0.012
    return np.sin(2 * np.pi * 3000 * t_(d)) * env(d, 0.0003, 0.003) * 0.35


def boing(f0=220, f1=760, d=0.28, g=0.3):
    t = t_(d)
    f = f0 + (f1 - f0) * (t / d) + 25 * np.sin(2 * np.pi * 18 * t)
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * env(d, 0.005, 0.12) * g


def thud(g=0.6):
    d = 0.2
    return (sweep(110, 50, d) + lowpass(rng.standard_normal(int(SR * d)), 400) * 0.6) * env(d, 0.001, 0.05) * g


def sparkle():
    out = np.zeros(int(SR * 0.9))
    for k, f in enumerate([2093, 2637, 3136, 3951, 3136]):
        add(out, bell([f], 0.35, 0.07), k * 0.07)
    return out


def ding():
    return bell([1046.5, 1568, 2093], 0.9, 0.16)


def win():
    out = np.zeros(int(SR * 1.2))
    for k, n in enumerate([72, 76, 79, 84]):
        add(out, bell([hz(n), hz(n) * 2], 0.5, 0.13), k * 0.08)
    return out


def stamp():
    return thud(0.7) + np.pad(pop(700, 200, 0.12, 0.4), (0, int(0.2 * SR) - int(0.12 * SR)))


def confetti():
    d = 0.5
    t = t_(d)
    n = rng.standard_normal(len(t))
    crackle = (rng.random(len(t)) > 0.985) * rng.standard_normal(len(t)) * 2
    return (n - lowpass(n, 1500)) * np.exp(-t / 0.05) * 0.5 + crackle * np.exp(-t / 0.25) * 0.15


def sfx():
    S = np.zeros(N)
    A = lambda sig, at, g=1.0: add(S, sig, at, g)
    # S1 hook
    A(pop(), 0.02, 0.6)
    A(scratch(), 0.45, 0.9)
    A(pop(600, 180, 0.1), 0.47, 0.6)
    A(stamp(), 0.85)
    A(thud(), 0.86, 0.5)
    for k, at in enumerate([0.64, 0.92, 1.2, 1.48, 1.9, 2.3]):
        A(coin(988 * 0.94 ** k, 0.13), at)  # money slipping away, falling pitch
    A(boing(500, 900, 0.3, 0.12), 1.7)        # moth flutter
    A(whoosh(), 3.72)
    # S2 problem
    for at in (4.05, 5.2, 6.62):
        A(pop(1100, 500, 0.07, 0.35), at)
    for at in (4.3, 5.1, 5.9):
        A(ping(), at)
    A(whoosh(), 7.75)
    # S3 entry
    A(boing(), 8.3)
    A(thud(), 8.8)
    A(pop(), 8.95)
    A(boing(300, 650, 0.22, 0.2), 9.0)
    A(thud(0.35), 9.3)
    A(pop(), 9.35)
    A(sparkle(), 9.4, 0.9)
    A(sparkle(), 10.6, 0.5)
    # S4 features
    A(whoosh(), 11.9)
    A(pop(), 12.3)
    for at in (12.65, 12.9, 13.15, 13.35):
        A(tap(), at)
    for k in range(6):
        A(tap(0.12), 13.5 + k * 0.075)
    A(tap(0.35), 14.1)
    A(ding(), 14.3)
    for at in (14.95, 17.95, 20.95):
        A(whoosh(0.35), at, 0.8)
    for at in (15.1, 18.1, 21.1):
        A(pop(), at)
    A(coin(), 16.0)
    A(coin(1175), 16.12)
    A(pop(800, 300, 0.1, 0.4), 16.0)
    A(pop(), 19.2)
    A(tap(0.35), 21.2)
    # wheel ticks follow the spin curve in index.html
    s0, s1, R = 21.35, 23.0, 5 * 360 + 270 - 9
    last = None
    for i in range(int((s1 - s0) * 1000)):
        tt = s0 + i / 1000
        p = (tt - s0) / (s1 - s0)
        seg = int((R * (1 - (1 - p) ** 4) + 22.5) // 45)
        if last is not None and seg != last:
            A(tick(), tt)
        last = seg
    A(win(), 23.05)
    for k in range(4):
        A(coin(988 + 90 * k, 0.12), 23.1 + k * 0.09)
    # S5 CTA
    A(whoosh(), 23.95)
    A(confetti(), 24.45)
    A(confetti(), 24.5)
    A(pop(), 24.6)
    A(pop(), 24.9)
    A(stamp(), 25.25)
    A(pop(), 26.45)
    A(whoosh(0.35), 27.0, 0.8)
    for at in (27.25, 27.35, 27.45):
        A(pop(), at, 0.5)
    A(ding(), 27.7)
    return S


def write(path, mono_l, mono_r=None):
    r = mono_l if mono_r is None else mono_r
    st = np.stack([mono_l, r], 1)
    pcm = (np.clip(st, -1, 1) * 32767).astype("<i2")
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def build(out_dir):
    out = pathlib.Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)
    m, s = music(), sfx()
    m = m / (np.abs(m).max() + 1e-9) * 0.55
    s = s / (np.abs(s).max() + 1e-9) * 0.8
    # light stereo width: delay music right channel by 9 ms
    d = int(0.009 * SR)
    mr = np.concatenate([np.zeros(d), m[:-d]])
    write(out / "music.wav", m, mr)
    write(out / "sfx.wav", s)
    # voiceover (from voice.py or your own recording) with music/SFX ducked underneath
    vpath = out / "voice.wav"
    v = np.zeros(N)
    if vpath.exists():
        with wave.open(str(vpath)) as w:
            raw = np.frombuffer(w.readframes(w.getnframes()), "<i2").reshape(-1, w.getnchannels())[:, 0] / 32767
        v[: min(N, len(raw))] = raw[:N]
        e = np.abs(v)
        k = int(0.04 * SR)
        e = np.convolve(e, np.ones(k) / k, "same")
        e = np.minimum(1, e / 0.05)
        # 120 ms release so the duck doesn't pump between words
        r = int(0.12 * SR)
        e = np.convolve(e, np.ones(r) / r, "same")
        e = np.maximum(e, np.roll(e, -int(0.03 * SR)))  # open slightly before the word
        duck = 1 - 0.68 * np.clip(e, 0, 1)
        m, mr, s = m * duck, mr * duck, s * (1 - 0.35 * np.clip(e, 0, 1))
        v = v * 0.95
    mixL, mixR = np.tanh((m + s + v) * 1.1), np.tanh((mr + s + v) * 1.1)
    peak = max(np.abs(mixL).max(), np.abs(mixR).max())
    write(out / "pockit_ad_mix.wav", mixL / peak * 0.89, mixR / peak * 0.89)


if __name__ == "__main__":
    build(pathlib.Path(__file__).resolve().parent.parent / "audio")
    print("audio written")
