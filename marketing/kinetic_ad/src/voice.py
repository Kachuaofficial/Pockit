"""Deep male Hinglish voiceover via Sarvam AI Bulbul v3, laid out back to back.

The API key is read from the SARVAM_API_KEY environment variable only; never put it in a file.
    $env:SARVAM_API_KEY="..."; python src/voice.py
Writes audio/voice.wav (processed: slightly lower pitch, bass lift, compression),
audio/lines/*.wav (raw TTS cache, reused unless --fresh) and src/timings.js (used by index.html,
audio.py and render.py). Edit script.py, then rerun this.
"""
import base64, io, json, os, pathlib, subprocess, sys, urllib.request, wave
import numpy as np
import imageio_ffmpeg

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent / "audio"
sys.path.insert(0, str(HERE))
from script import LINES, LEAD_IN, OUTRO, OUTRO_GAP, OUTRO_LEN  # noqa: E402

SR = 44100
SPEAKER = "shubh"   # chosen by Shivam (natural deep male)
PACE = 1.0
URL = "https://api.sarvam.ai/text-to-speech"


def tts(text):
    body = json.dumps({"text": text, "target_language_code": "hi-IN", "model": "bulbul:v3",
                       "speaker": SPEAKER, "pace": PACE, "temperature": 0.7, "speech_sample_rate": SR}).encode()
    req = urllib.request.Request(URL, body, {"api-subscription-key": os.environ["SARVAM_API_KEY"],
                                             "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=90) as r:
        return base64.b64decode(json.load(r)["audios"][0])


def read(path):
    with wave.open(str(path)) as w:
        assert w.getframerate() == SR
        x = np.frombuffer(w.readframes(w.getnframes()), "<i2").astype(float) / 32767
        return x.reshape(-1, w.getnchannels())[:, 0]


def trim(x, thr=0.02, pad=0.03):
    idx = np.where(np.abs(x) > thr)[0]
    if not len(idx):
        return x
    a, b = max(0, idx[0] - int(pad * SR)), min(len(x), idx[-1] + int(pad * SR))
    return x[a:b]


def write(path, x):
    pcm = (np.clip(np.stack([x, x], 1), -1, 1) * 32767).astype("<i2")
    with wave.open(str(path), "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())


def tighten(y, keep=0.3, longest=0.45):
    """Shorten pauses inside a take to `keep` s so the read never stalls."""
    hop = int(0.01 * SR)
    rms = np.sqrt(np.convolve(y ** 2, np.ones(hop * 2) / (hop * 2), "same")[::hop])
    quiet = rms < 0.08 * np.percentile(rms, 90)
    parts, last, i = [], 0, 0
    while i < len(quiet):
        if quiet[i]:
            j = i
            while j < len(quiet) and quiet[j]:
                j += 1
            if (j - i) / 100 > longest:
                a = (i + int(keep * 50)) * hop; b = (j - int(keep * 50)) * hop
                fade = np.linspace(1, 0, 220)
                seg = y[last:a].copy(); seg[-220:] *= fade
                parts.append(seg); last = b
            i = j
        else:
            i += 1
    parts.append(y[last:])
    return np.concatenate(parts)


def split_points(y, lens):
    """[(start, end)] per line inside one clip: expected by text length, snapped to the nearest pause."""
    hop = int(0.01 * SR)
    rms = np.sqrt(np.convolve(y ** 2, np.ones(hop * 2) / (hop * 2), "same")[::hop])
    quiet = rms < 0.12 * np.percentile(rms, 90)
    gaps, i = [], 0
    while i < len(quiet):  # pauses of 70 ms or more
        if quiet[i]:
            j = i
            while j < len(quiet) and quiet[j]:
                j += 1
            if j - i >= 7:
                gaps.append((i / 100, j / 100))
            i = j
        else:
            i += 1
    d, tot, c, out, prev = len(y) / SR, sum(lens), 0, [], 0.0
    for k, n in enumerate(lens[:-1]):
        c += n
        e = d * c / tot
        near = [g for g in gaps if abs((g[0] + g[1]) / 2 - e) < 0.7 and g[0] > prev]
        g = min(near, key=lambda g: abs((g[0] + g[1]) / 2 - e)) if near else (e, e)
        out.append((prev, g[0]))
        prev = g[1]
    out.append((prev, d))
    return out


def build(fresh=False):
    (OUT / "lines").mkdir(parents=True, exist_ok=True)
    # One TTS call per screen (lines that belong together), so the voice flows without
    # stitched stops; line boundaries inside a screen are snapped to the speaker's own pauses.
    screens = []
    for L in LINES:
        if L.get("new") or not screens:
            screens.append([])
        screens[-1].append(L)
    clips, t, timings = [], LEAD_IN, []
    for n, S in enumerate(screens):
        texts = [L["tts"].replace("...", ",").replace("…", ",") for L in S]
        p = OUT / "lines" / f"{n:02d}_{S[0]['id']}.wav"
        if fresh or not p.exists():
            p.write_bytes(tts(" ".join(texts)))
        y = tighten(trim(read(p)))
        y = y / (np.abs(y).max() + 1e-9) * 0.9
        clips.append((t, y))
        d = len(y) / SR
        bounds = split_points(y, [len(x) for x in texts])
        for k, L in enumerate(S):
            a, b = bounds[k]
            timings.append(dict(L, start=round(t + a, 3), end=round(t + b, 3)))
        g = S[-1].get("gap", 0.2)
        t += d + (0.5 if S[-1]["id"] == "but" else min(g, 0.35))
    out0 = round(timings[-1]["end"] + OUTRO_GAP, 3)
    outro = []
    for n, L in enumerate(OUTRO):
        p = OUT / "lines" / f"o{n}_{L['id']}.wav"
        if fresh or not p.exists():
            p.write_bytes(tts(L["tts"]))
        y = trim(read(p)); y = y / (np.abs(y).max() + 1e-9) * 0.9
        clips.append((out0 + L["at"], y))
        outro.append(dict(id=L["id"], start=round(out0 + L["at"], 3), end=round(out0 + L["at"] + len(y) / SR, 3)))
    dur = round(out0 + OUTRO_LEN, 2)
    v = np.zeros(int(SR * dur) + SR)
    for s, y in clips:
        i = int(s * SR); v[i:i + len(y)] += y
    v = v[: int(SR * dur)]
    raw = OUT / "voice_raw.wav"
    write(raw, v)
    # Light warmth only (heavier EQ/compression sounded robotic). No pitch/tempo shifting:
    # atempo caused small stutters.
    af = ("bass=g=3:f=110:w=0.8,acompressor=threshold=0.3:ratio=2:attack=15:release=200:makeup=1.2,"
          "alimiter=limit=0.95")  # light touch keeps the voice natural
    subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), "-y", "-loglevel", "error", "-i", str(raw),
                    "-af", af, "-ar", str(SR), "-ac", "2", str(OUT / "voice.wav")], check=True)
    (HERE / "timings.js").write_text(
        "// generated by voice.py, do not edit\nwindow.DUR = %s;\nwindow.OUT0 = %s;\nwindow.OUTRO = %s;\nwindow.LINES = %s;\n"
        % (dur, out0, json.dumps(outro), json.dumps([{k: L[k] for k in ("id", "rows", "start", "end") if k in L} |
                            {"new": L.get("new", 0), "prop": L.get("prop", "")} for L in timings],
                           ensure_ascii=False, indent=1)), encoding="utf-8")
    for L in timings:
        print(f"{L['start']:6.2f}-{L['end']:6.2f}  {L['id']}")
    print("duration", dur)


if __name__ == "__main__":
    build("--fresh" in sys.argv)
