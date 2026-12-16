"""Original synthesised music + SFX for the kinetic-type ad, mixed under the voiceover.

No samples or copyrighted music: instruments come from synth_lib.py (numpy only).
Event times come from timings.js (written by voice.py), so SFX stay on the words.
"""
import json, pathlib, re, wave
import numpy as np
import synth_lib as S
from synth_lib import SR, add, hz, kick, clap, hat, bass, pluck, pad, bell, whoosh, pop, coin, ping, tap, thud, sparkle, ding, win, confetti, write

HERE = pathlib.Path(__file__).resolve().parent
BPM = 104
BEAT = 60 / BPM
PROG = [(57, [57, 60, 64]), (53, [53, 57, 60]), (48, [48, 52, 55]), (55, [55, 59, 62])]  # Am F C G


def lines():
    js = (HERE / "timings.js").read_text(encoding="utf-8")
    return {L["id"]: L for L in json.loads(js.split("window.LINES = ", 1)[1].rstrip().rstrip(";"))}


def reveal(L, word):
    """Time a token is revealed (same rule as index.html)."""
    toks = [w for r in L["rows"] for w in (r[1:] if r[0] == "^" else r).split(" ")]
    total, c = sum(len(w) + 1 for w in toks), 0
    for w in toks:
        if word in w:
            return L["start"] + (L["end"] - L["start"]) * 0.9 * c / total
        c += len(w) + 1
    return L["start"]


def music(dur, T):
    n = int(SR * dur)
    M = np.zeros(n)
    drums_in, drop, drop_end = T["sol"]["start"], T["but"]["start"] - 0.1, T["sol"]["start"]
    bar = 4 * BEAT
    b = 0
    while b * bar < dur:
        t0 = b * bar
        root, chord = PROG[b % 4]
        if not (drop <= t0 < drop_end):
            add(M, pad([c + 12 for c in chord], bar + 0.2) * (2.2 if t0 < drums_in else 1.6), t0)
            for k in range(8):  # eighth-note pluck arpeggio
                add(M, pluck(chord[k % 3] + 24, 0.2), t0 + k * BEAT / 2, 0.8 if t0 >= drums_in else 0.45)
        if t0 >= drums_in:
            for k in range(4):
                add(M, kick(), t0 + k * BEAT, 0.8)
                add(M, bass(root - 12, BEAT * 0.9), t0 + k * BEAT, 0.9)
                add(M, hat(), t0 + k * BEAT + BEAT / 2)
            add(M, clap(), t0 + BEAT); add(M, clap(), t0 + 3 * BEAT)
        elif t0 >= T["mess"]["start"] - bar and not (drop <= t0 < drop_end):  # tension: soft pulse before the turn
            for k in range(4):
                add(M, kick(), t0 + k * BEAT, 0.35)
        b += 1
    # hard cut for the "BUT" beat, then lift back in
    i0, i1 = int(drop * SR), int(drop_end * SR)
    M[i0:i1] = 0
    fade = int(1.2 * SR)
    M[-fade:] *= np.linspace(1, 0, fade)
    return M


def sfx(dur, T):
    X = np.zeros(int(SR * dur))
    A = lambda s, at, g=1.0: add(X, s, at, g)
    A(whoosh(0.4), reveal(T["hook3"], "GAYAB") - 0.15, 0.9)
    A(thud(0.5), reveal(T["hook3"], "GAYAB"))
    A(pop(), reveal(T["where"], "KAHAN"), 0.7)
    for i in range(3):
        A(ping(), T["mess"]["start"] + i * 0.9 + 0.1, 0.8)
    A(thud(0.9), T["but"]["start"]); A(kick(), T["but"]["start"], 1.0)
    A(sparkle(), T["pockit"]["start"]); A(whoosh(0.35), T["pockit"]["start"] - 0.2, 0.6)
    A(pop(), reveal(T["add"], "PEHLE"), 0.7)
    for i in range(1, 4):
        A(tap(0.18), T["add"]["start"] + i * 0.35)
    A(ding(), T["add"]["start"] + 2.3, 0.7)
    A(tap(0.3), T["scan"]["start"] + 0.2); A(ding(), T["scan"]["start"] + 1.9, 0.6)
    A(ping(), T["upi"]["start"] + 0.1, 0.7)
    A(tap(0.3), T["upi"]["end"] - 0.7); A(coin(), T["upi"]["end"] - 0.45)
    A(pop(), reveal(T["budget"], "PHIR"), 0.7)
    A(whoosh(0.6), T["budget"]["start"] + 0.2, 0.5)
    A(coin(), T["safe"]["start"] + 0.9)
    A(boing := S.boing(), T["split"]["start"] + 0.3, 0.8)
    A(coin(), T["split"]["start"] + 1.6); A(coin(1175), T["split"]["start"] + 1.75)
    A(tap(0.3), T["udhaar"]["start"] + 1.4); A(ding(), T["udhaar"]["start"] + 1.6, 0.6)
    for i in range(6):
        A(ping(), T["emi"]["start"] + 0.1 + i * 0.12, 0.35)
    A(confetti(), T["free"]["start"] + 0.6); A(win(), reveal(T["free"], "FREE"), 0.8)
    A(whoosh(0.4), T["cta2"]["start"] - 0.2, 0.7); A(S.stamp(), T["cta2"]["start"] + 0.1)
    # ending: hand tap -> phone -> store -> install -> dance (beats mirror OT in index.html)
    js = (HERE / "timings.js").read_text(encoding="utf-8")
    o = float(re.search(r"window\.OUT0 = ([\d.]+)", js).group(1))
    A(tap(0.4), o + 0.85); A(pop(), o + 0.9, 0.5)
    A(whoosh(0.6), o + 1.15, 0.7); A(tap(0.3), o + 2.15); A(whoosh(0.3), o + 2.3, 0.4)
    for i in range(6):
        A(S.tick(), o + 2.8 + i * 0.14, 0.8)
    A(tap(0.3), o + 5.0); A(whoosh(0.35), o + 5.1, 0.5); A(tap(0.35), o + 6.3)
    A(S.sweep(300, 900, 2.1) * S.env(2.1, 0.3) * 0.08, o + 6.45)
    A(ding(), o + 8.7); A(sparkle(), o + 8.75, 0.7)
    A(kick(), o + 9.7, 1.0); A(confetti(), o + 9.75); A(confetti(), o + 13.15, 0.7)
    A(win(), o + 14.5, 0.8)
    return X


def build(out_dir, dur):
    out = pathlib.Path(out_dir)
    T = lines()
    m, s = music(dur, T), sfx(dur, T)
    m = m / (np.abs(m).max() + 1e-9) * 0.5
    s = s / (np.abs(s).max() + 1e-9) * 0.7
    with wave.open(str(out / "voice.wav")) as w:
        raw = np.frombuffer(w.readframes(w.getnframes()), "<i2").reshape(-1, w.getnchannels())[:, 0] / 32767
    v = np.zeros(len(m)); v[: min(len(v), len(raw))] = raw[: len(v)]
    e = np.convolve(np.abs(v), np.ones(int(0.04 * SR)) / int(0.04 * SR), "same")
    e = np.minimum(1, e / 0.05)
    e = np.convolve(e, np.ones(int(0.15 * SR)) / int(0.15 * SR), "same")
    e = np.clip(np.maximum(e, np.roll(e, -int(0.03 * SR))), 0, 1)
    m, s = m * (1 - 0.62 * e), s * (1 - 0.3 * e)
    d = int(0.009 * SR)
    mr = np.concatenate([np.zeros(d), m[:-d]])
    L, R = np.tanh((m + s + v) * 1.1), np.tanh((mr + s + v) * 1.1)
    peak = max(np.abs(L).max(), np.abs(R).max())
    write(out / "music.wav", m, mr)
    write(out / "sfx.wav", s)
    path = out / "pockit_kinetic_mix.wav"
    write(path, L / peak * 0.89, R / peak * 0.89)
    return path


if __name__ == "__main__":
    dur = float(re.search(r"window\.DUR = ([\d.]+)", (HERE / "timings.js").read_text(encoding="utf-8")).group(1))
    print(build(HERE.parent / "audio", dur))
