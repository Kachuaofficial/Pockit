"""Hinglish voiceover via Sarvam AI Bulbul v3 (narrator + Momo).

Same script/timings as voice.py (LINES). The API key is read from the SARVAM_API_KEY
environment variable only; never put it in this file.
    set SARVAM_API_KEY=...   (PowerShell: $env:SARVAM_API_KEY="...")
    python src/voice_sarvam.py
Writes audio/voice.wav (+ voice_lines.txt); keeps per-line WAVs in audio/lines/.
Bulbul v3 has no pitch control, so Momo is pitched up locally (MOMO_PITCH).
"""
import base64, io, json, os, pathlib, sys, urllib.request, wave
import numpy as np

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from voice import LINES, SR, DUR, OUT, MOMO_PITCH, resample, trim  # noqa: E402

SPEAKER = {"nar": "simran", "momo": "suhani"}
URL = "https://api.sarvam.ai/text-to-speech"


def tts(text, speaker, pace):
    body = json.dumps({"text": text, "target_language_code": "hi-IN", "model": "bulbul:v3",
                       "speaker": speaker, "pace": round(pace, 2), "speech_sample_rate": 44100}).encode()
    req = urllib.request.Request(URL, body, {"api-subscription-key": os.environ["SARVAM_API_KEY"],
                                             "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        wav_b = base64.b64decode(json.load(r)["audios"][0])
    with wave.open(io.BytesIO(wav_b)) as w:
        sr, ch = w.getframerate(), w.getnchannels()
        x = np.frombuffer(w.readframes(w.getnframes()), "<i2").astype(float) / 32767
    return x.reshape(-1, ch)[:, 0], sr


def synth(who, text, window):
    pace = 1.0
    while True:
        x, sr = tts(text, SPEAKER[who], pace)
        x = trim(x)
        y = resample(x, sr * (MOMO_PITCH if who == "momo" else 1.0), SR)
        if len(y) / SR <= window or pace >= 1.35:
            return y, pace
        pace = min(1.35, pace * max(1.05, (len(y) / SR) / window))


def build():
    v = np.zeros(int(SR * DUR))
    (OUT / "lines").mkdir(parents=True, exist_ok=True)
    log, prev = [], 0.0
    for n, (start, end, who, text, roman) in enumerate(LINES):
        start = max(start, prev - 0.08)
        y, pace = synth(who, text, end - start)
        y = y / (np.abs(y).max() + 1e-9) * (0.9 if who == "nar" else 0.85)
        i = int(start * SR); j = min(len(v), i + len(y))
        v[i:j] += y[: j - i]
        prev = start + len(y) / SR
        with wave.open(str(OUT / "lines" / f"{n:02d}_{who}.wav"), "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
            w.writeframes((np.clip(y, -1, 1) * 32767).astype("<i2").tobytes())
        log.append(f"{start:5.2f}-{prev:5.2f}s  {who:4s} {SPEAKER[who]:7s} pace {pace:.2f}  {roman}")
    pcm = (np.clip(np.stack([v, v], 1), -1, 1) * 32767).astype("<i2")
    with wave.open(str(OUT / "voice.wav"), "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    (OUT / "voice_lines.txt").write_text("Sarvam Bulbul v3\n" + "\n".join(log), encoding="utf-8")
    print("\n".join(log))


if __name__ == "__main__":
    build()
