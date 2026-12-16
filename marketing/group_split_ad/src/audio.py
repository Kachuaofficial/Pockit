"""Original music + SFX for the Pockit group-split ad (135 s), synthesised with numpy (no samples).

Instruments come from synth_lib.py (copied from the first Momo ad). SFX timings mirror scene.js.
build(out_dir) writes music.wav, sfx.wav and mix.wav (voice ducks music/SFX) and returns the mix path.
"""
import pathlib, wave
import numpy as np
import synth_lib as L
from synth_lib import (SR, t_, env, lowpass, hz, sweep, kick, clap, hat, bass, pluck, pad, bell, whoosh, scratch,
                       pop, coin, ping, tap, tick, boing, thud, sparkle, ding, win, stamp, confetti)

DUR = 135.0
N = int(SR * DUR)
BEAT = .5
rng = np.random.default_rng(11)


def add(buf, sig, at, g=1.0):
    i = int(at * SR)
    if i < 0 or i >= len(buf):
        return
    j = min(len(buf), i + len(sig))
    buf[i:j] += sig[: j - i] * g


def noise(d):
    return rng.standard_normal(int(SR * d))


# ---------------- extra SFX ----------------
def shutter():
    a = (noise(.03) * env(.03, .0005, .006))
    out = np.zeros(int(SR * .14)); add(out, a, 0, .6); add(out, a, .07, .45)
    return out


def engine(d=2.6):
    t = t_(d)
    f = 70 + 25 * np.sin(2 * np.pi * .8 * t) + 40 * np.clip((t - .2) / 1.0, 0, 1)
    ph = 2 * np.pi * np.cumsum(f) / SR
    s = np.sign(np.sin(ph)) * .5 + np.sin(2 * ph) * .3 + lowpass(noise(d), 600) * .3
    a = np.minimum(1, t / .2) * np.minimum(1, (d - t) / .6)
    return lowpass(s, 1400) * a * .45


def horn():
    out = np.zeros(int(SR * .5))
    for at in (0, .2):
        d = .15; tt = t_(d)
        add(out, (np.sign(np.sin(2 * np.pi * 440 * tt)) + np.sign(np.sin(2 * np.pi * 554 * tt))) * env(d, .005, .2) * .12, at)
    return out


def beep2():
    out = np.zeros(int(SR * .4))
    for at in (0, .14):
        add(out, np.sin(2 * np.pi * 2400 * t_(.08)) * env(.08, .002, .05) * .2, at)
    return out


def thunder(g=1.0, d=2.2):
    n = lowpass(noise(d), 260)
    tt = t_(d)
    e = np.exp(-tt / .7) * (1 + .6 * np.sin(2 * np.pi * 3 * tt) ** 2)
    crack = np.zeros(len(tt)); add(crack, noise(.08) * env(.08, .001, .02), 0, .8)
    return (n * 3 * e + crack) * g * .6


def blip(f=1320):
    d = .09
    return (np.sin(2 * np.pi * np.cumsum(np.linspace(f, f * 1.5, int(SR * d))) / SR)) * env(d, .002, .03) * .2


def tear():
    d = .32
    n = noise(d) * (rng.random(int(SR * d)) > .55)
    return (n - lowpass(n, 1200)) * env(d, .01, .12) * .5


def buzz():
    d = .35; tt = t_(d)
    return np.sign(np.sin(2 * np.pi * 110 * tt)) * env(d, .005, .5) * np.minimum(1, (d - tt) / .03) * .14


def wind(d=2.5):
    tt = t_(d)
    cut = 500 + 900 * np.sin(np.pi * tt / d) ** 2
    return lowpass(noise(d), cut) * np.sin(np.pi * tt / d) ** 2 * .9


def clink():
    return bell([2637, 3520, 4186], .6, .1)


def highfive():
    s = noise(.12) * env(.12, .0005, .02)
    out = thud(.45).copy()
    out[:len(s)] += (s - lowpass(s, 800) * .5) * .9
    return out


def rustle(d=1.2):
    n = noise(d)
    return (n - lowpass(n, 2500)) * (rng.random(int(SR * d)) > .7) * np.sin(np.pi * t_(d) / d) * .35


def riser(d=2.0, f0=200, f1=1600):
    return (sweep(f0, f1, d, 1.6) * .3 + lowpass(noise(d), np.linspace(400, 6000, int(SR * d))) * .4) * np.linspace(0, 1, int(SR * d)) ** 2 * .5


# ---------------- music ----------------
C, G, Am, F, E, Dm, Em = (48, [60, 64, 67]), (43, [59, 62, 67]), (45, [60, 64, 69]), (41, [60, 65, 69]), (40, [56, 59, 64]), (50, [57, 62, 65]), (52, [59, 64, 67])
HAPPY = [C, G, Am, F]
TENSE = [Am, F, Am, E]
LOFI = [(41, [57, 60, 64]), (40, [55, 59, 62]), (38, [53, 57, 60]), (36, [55, 59, 64])]


def section(M, a, b, chords, drums=2, bassmode=8, arp=True, lead_lift=0, gain=1.0, swing=0.0, hats16=False):
    """drums: 0 none, 1 light (kick 1&3, soft hats), 2 full."""
    bar = 4 * BEAT
    nb = int(np.ceil((b - a) / bar))
    seg = np.zeros(N)
    for k in range(nb):
        root, tri = chords[k % len(chords)]
        t0 = a + k * bar
        add(seg, pad(tri, bar), t0, 1.2)
        for beat in range(4):
            tb = t0 + beat * BEAT
            if drums >= 1 and (beat in (0, 2) or drums == 2):
                add(seg, kick(), tb, .8 if drums == 2 else .55)
            if drums == 2 and beat in (1, 3):
                add(seg, clap(), tb, .9)
            if drums == 1 and beat in (1, 3):
                add(seg, clap(), tb, .35)
            if drums:
                sub = 4 if hats16 else 2
                for e in range(sub):
                    sw = swing * BEAT / 2 if (e % 2 and not hats16) else 0
                    add(seg, hat(open_=(e == 1 and beat == 3 and not hats16)), tb + e * BEAT / sub + sw, .8 if drums == 2 else .5)
            if bassmode == 8:
                for e in range(2):
                    add(seg, bass(root + (12 if e else 0), BEAT / 2), tb + e * BEAT / 2, .9)
            elif bassmode == 16:
                for e in range(4):
                    add(seg, bass(root + (7 if e == 2 else 0), BEAT / 4), tb + e * BEAT / 4, .75)
            elif bassmode == 4:
                add(seg, bass(root, BEAT), tb, .8)
        if arp:
            seq = [tri[0], tri[1], tri[2], tri[1] + 12, tri[2], tri[1], tri[0] + 12, tri[2]]
            for s in range(16):
                add(seg, pluck(seq[s % 8] + 12 + lead_lift), t0 + s * BEAT / 4, .8 if s % 4 == 0 else .5)
    i, j = int(a * SR), int(b * SR)
    fade = int(.05 * SR)
    seg[:i] = 0; seg[j:] = 0
    seg[j - fade:j] *= np.linspace(1, 0, fade)
    M += seg * gain


def music():
    M = np.zeros(N)
    # A chai lo-fi
    section(M, 0.0, 9.75, LOFI, drums=1, bassmode=4, arp=False, swing=.35, gain=.9)
    for k, n in enumerate([72, 76, 79, 76, 74, 72, 69, 72, 74, 76]):  # gentle melody
        add(M, pluck(n, .5), .5 + k * .45, 1.4)
    add(M, pad([53, 60, 64, 69, 72], 1.6) * 3, 5.15)          # "Group split!" stab
    add(M, kick(), 5.15, 1.2)
    add(M, riser(.9, 300, 2000), 4.25, .8)
    add(M, riser(.7, 400, 3000), 9.05, 1.0)
    # B Goa groove
    section(M, 9.75, 24.0, HAPPY, drums=2, bassmode=8, arp=True)
    # C chaos
    section(M, 25.0, 35.5, TENSE, drums=2, bassmode=16, arp=True, hats16=True, gain=.95)
    for k in range(int((38.6 - 35.5) / BEAT)):                 # calendar: tick-tock
        add(M, tick(), 35.5 + k * BEAT, 1.4); add(M, kick(), 35.5 + k * BEAT, .35 if k % 2 == 0 else 0)
        add(M, bass(45 if k % 2 == 0 else 40, BEAT), 35.5 + k * BEAT, .7)
    section(M, 38.6, 44.6, TENSE, drums=2, bassmode=16, arp=True, hats16=True, lead_lift=12, gain=1.05)
    add(M, riser(1.2, 300, 2500), 43.4, .9)
    # D resolve
    section(M, 45.0, 68.2, HAPPY, drums=2, bassmode=4, arp=True, gain=.85)
    section(M, 68.2, 70.9, [(43, [55, 59, 62])], drums=0, bassmode=4, arp=False, gain=.8)  # waiting
    section(M, 71.0, 102.0, HAPPY, drums=2, bassmode=8, arp=True, gain=.85)
    section(M, 102.0, 110.0, HAPPY, drums=2, bassmode=8, arp=True, lead_lift=12, gain=.9)
    # E search
    section(M, 110.0, 117.4, [Am, F], drums=1, bassmode=16, arp=False, hats16=True, gain=.8)
    add(M, pad([57, 60, 64, 69, 72], 1.2) * 3, 117.4); add(M, kick(), 117.4, 1.2)
    section(M, 117.9, 121.3, [F, G], drums=1, bassmode=8, arp=True, gain=.75)
    add(M, riser(2.4, 200, 2400), 118.9, 1.0)
    # F finale
    section(M, 121.3, 133.0, HAPPY, drums=2, bassmode=8, arp=True, lead_lift=12, gain=1.0)
    add(M, pad([48, 60, 64, 67, 72], 2.0) * 3.2, 133.0)
    add(M, bell([hz(72), hz(76), hz(79), hz(84)], 2.0, .12), 133.0)
    add(M, kick(), 133.0)
    fade = int(1.2 * SR); M[-fade:] *= np.linspace(1, 0, fade) ** 1.5
    return M


# ---------------- SFX timeline (mirrors scene.js) ----------------
MSG_T = [25.8, 26.5, 27.1, 27.7, 28.4, 29.2, 29.8, 30.8, 31.6, 32.2, 33.0, 33.7]


def sfx():
    S = np.zeros(N)
    A = lambda sig, at, g=1.0: add(S, sig, at, g)
    # S1
    A(clink(), 1.2, .6)
    A(boing(300, 520, .2, .15), 3.85)
    A(whoosh(.4), 4.8, .7); A(boing(), 5.15); A(stamp(), 5.2, .9); A(sparkle(), 5.3)
    A(thud(.4), 5.75)
    A(whoosh(.35), 6.9, .6)
    A(whoosh(.8), 9.0, 1.0); A(sparkle(), 9.72); A(ding(), 9.75, .7)
    # S2
    A(pop(), 9.95, .5)
    for k, at in enumerate([10.4, 10.65, 10.9, 11.15]):
        A(boing(250 + 60 * k, 700, .25, .14), at); A(thud(.35), at + .45)
    A(shutter(), 12.4); A(shutter(), 13.5)
    for k in range(4): A(pop(900 + 80 * k, 400), 13.85 + k * .06, .35)
    A(clink(), 14.15); A(clink(), 14.2, .7)
    A(thud(.5), 14.75); A(pop(), 15.1); A(stamp(), 15.9); A(whoosh(.35), 16.8, .7)
    A(engine(2.5), 17.1); A(horn(), 17.95); A(pop(), 17.7); A(stamp(), 18.4); A(whoosh(.35), 18.9, .7)
    A(thud(.5), 19.55); A(whoosh(.25), 19.9, .6); A(pop(), 20.2); A(beep2(), 20.45); A(stamp(), 20.8); A(whoosh(.35), 21.3, .7)
    A(rustle(1.0), 23.3); A(scratch(), 24.0); A(stamp(), 24.05, .8)
    A(thunder(1.0), 25.0)
    # S3
    for k, at in enumerate(MSG_T): A(blip(1100 + (k % 4) * 120), at)
    A(thunder(.5, 1.4), 31.4); A(boing(220, 480, .3, .2), 32.6)
    A(whoosh(.4), 35.2); A(thud(.4), 35.6)
    for at in (36.05, 36.75, 37.45): A(tear(), at)
    A(whoosh(.4), 38.5); A(thud(.6), 38.8)
    for at in (39.0, 39.15, 39.4, 39.55, 39.9, 40.05, 40.3, 40.7, 40.85, 41.1, 41.25):
        A(beep2()[: int(SR * .09)], at, .7)
    A(buzz(), 41.5); A(buzz(), 42.0); A(buzz(), 42.5)
    for i in range(10): A(pop(500, 160, .1, .4), 39.0 + i * .42)
    A(thunder(.45, 1.2), 40.2)
    A(whoosh(.35), 42.1); A(boing(200, 420, .25, .15), 42.2)
    A(sparkle(), 44.7); A(whoosh(.6), 44.6, .8); A(ding(), 45.0, .6)
    # APP
    A(whoosh(.45), 45.0); A(pop(), 45.5); A(ding(), 45.6, .6)
    for i in range(5): A(pop(1000, 600, .06, .2), 47.1 + i * .12)
    for k in range(34): A(tick(), 48.8 + k * .06, .7)
    A(coin(), 50.85)
    A(boing(), 54.4); A(thud(.3), 54.9)
    A(tap(), 59.7); A(whoosh(.3), 60.0, .5); A(tap(), 60.9); A(whoosh(.35), 61.0, .5)
    for k in range(8): A(tap(.15), 61.7 + k * .15)
    A(tap(), 63.3); A(whoosh(.3), 63.4, .4); A(pop(), 63.8); A(confetti(), 63.9, .6)
    A(pop(), 64.6, .5); A(whoosh(.5), 65.15, .7)
    A(ping(), 65.9); A(ping(), 66.6); A(boing(300, 650, .2, .12), 66.6)
    A(wind(2.6), 68.2, .7)
    A(ping(), 71.0); A(whoosh(.4), 71.0, .6); A(boing(180, 360, .3, .15), 71.4)
    A(tap(), 74.5); A(whoosh(.3), 74.8, .5); A(tap(), 75.5); A(whoosh(.35), 75.7, .5)
    for at in (76.3, 76.6, 76.9, 77.2): A(tap(.3), at)
    for k in range(6): A(tap(.12), 77.4 + k * .09)
    for k, n in enumerate([72, 76, 79, 84]): A(pluck(n, .4), 78.0 + k * .3, 2.2)
    A(ding(), 79.0, .7); A(tap(), 79.9); A(whoosh(.35), 80.1, .5)
    for at in (80.6, 81.3, 81.9): A(whoosh(.25), at, .5); A(pop(), at + .2, .4)
    for k in range(30): A(tick(), 80.6 + k * .06, .6)
    A(coin(), 85.5); A(boing(), 85.6)
    for at in (89.6, 90.4, 91.2): A(bell([1760, 2637], .4, .12), at)
    A(boing(), 92.0); A(confetti(), 92.0, .6)
    A(whoosh(.3), 94.6, .5); A(pop(), 96.2, .4); A(tap(), 99.3); A(pop(), 99.4); A(whoosh(.25), 99.5, .4)
    for at in (100.5, 101.5): A(tick(), at, 1.2)
    A(tap(), 101.8); A(win(), 102.0); A(confetti(), 102.0); A(confetti(), 102.05)
    A(sparkle(), 103.4, .8); A(whoosh(.3), 104.2, .4); A(pop(), 104.9); A(sparkle(), 104.95); A(coin(1175), 104.95)
    A(ping(), 106.9); A(whoosh(.4), 106.85, .6); A(boing(200, 700, .3, .2), 106.95)
    for k in range(18): A(coin(900 + (k % 5) * 70, .1), 107.0 + k * .14)
    A(whoosh(.35), 110.0, .5); A(tap(), 110.55); A(whoosh(.3), 110.75, .5); A(whoosh(.25), 110.9, .4)
    for k in range(6): A(tap(.22), 111.4 + k / 6)
    A(tap(), 112.7); A(pop(), 113.1, .4)
    for at in (113.8, 115.0, 116.0): A(whoosh(.5), at, .5)
    A(ding(), 117.4); A(sparkle(), 117.45); A(boing(), 117.45, .8)
    A(tap(), 118.8)
    for k in range(22): A(tick(), 119.0 + k * .1, .5 + k * .02)
    A(win(), 121.3); A(confetti(), 121.3); A(confetti(), 121.35)
    A(whoosh(.4), 121.6, .5); A(highfive(), 122.45, 1.0); A(sparkle(), 122.45)
    # S9
    A(shutter(), 125.0); A(confetti(), 125.1, .8)
    for k in range(4): A(boing(280 + 40 * k, 560, .2, .1), 125.15 + k * .05)
    A(whoosh(.5), 128.8, .6); A(pop(), 129.0); A(confetti(), 129.2, .7); A(whoosh(.3), 129.4, .4)
    A(pop(), 130.0, .5); A(ding(), 130.4); A(sparkle(), 131.5, .7)
    return S


def write(path, l, r=None):
    r = l if r is None else r
    pcm = (np.clip(np.stack([l, r], 1), -1, 1) * 32767).astype("<i2")
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())


def build(out_dir):
    out = pathlib.Path(out_dir); out.mkdir(parents=True, exist_ok=True)
    m, s = music(), sfx()
    m = m / (np.abs(m).max() + 1e-9) * .5
    s = s / (np.abs(s).max() + 1e-9) * .75
    d = int(.009 * SR)
    mr = np.concatenate([np.zeros(d), m[:-d]])
    write(out / "music.wav", m, mr); write(out / "sfx.wav", s)
    v = np.zeros(N)
    vp = out / "voice.wav"
    if vp.exists():
        with wave.open(str(vp)) as w:
            raw = np.frombuffer(w.readframes(w.getnframes()), "<i2").reshape(-1, w.getnchannels())[:, 0] / 32767
        v[: min(N, len(raw))] = raw[:N]
        e = np.abs(v); k = int(.04 * SR)
        e = np.convolve(e, np.ones(k) / k, "same"); e = np.minimum(1, e / .05)
        r = int(.15 * SR); e = np.convolve(e, np.ones(r) / r, "same")
        e = np.maximum(e, np.roll(e, -int(.04 * SR)))
        duck = 1 - .7 * np.clip(e, 0, 1)
        m, mr, s = m * duck, mr * duck, s * (1 - .3 * np.clip(e, 0, 1))
    else:
        print("WARNING: audio/voice.wav missing, mixing without voice")
    L_, R_ = np.tanh((m + s + v) * 1.1), np.tanh((mr + s + v) * 1.1)
    pk = max(np.abs(L_).max(), np.abs(R_).max())
    mix = out / "mix.wav"
    write(mix, L_ / pk * .89, R_ / pk * .89)
    return mix


if __name__ == "__main__":
    print(build(pathlib.Path(__file__).resolve().parent.parent / "audio"))
