"""Hinglish female voiceover + Momo character voice for the Pockit ad.

Engine: Kokoro-82M (Apache-2.0) via kokoro-onnx, running locally.
  pip install kokoro-onnx soundfile numpy   (Python 3.10-3.12)
  model files: kokoro-v1.0.onnx + voices-v1.0.bin from
  https://github.com/thewh1teagle/kokoro-onnx/releases/tag/model-files-v1.0
  set KOKORO_DIR to their folder.
Narrator = hf_alpha (Hindi female). Momo = hf_beta pitched up ~3 semitones.
Lines are written in Devanagari so the Hindi voice pronounces the Hinglish naturally.
Writes audio/voice.wav (44.1 kHz stereo, 30 s) and audio/voice_lines.txt (actual timings).
To use your own recording instead, replace audio/voice.wav and run audio.py.
"""
import os, pathlib, wave
import numpy as np


SR, DUR = 44100, 30.0
OUT = pathlib.Path(__file__).resolve().parent.parent / "audio"
KD = pathlib.Path(os.environ.get("KOKORO_DIR", "."))

# (start s, latest end s, who, text, caption meaning)
LINES = [
    (0.45, 0.95, "momo", "अरे!", "Arre!"),
    (1.0, 3.75, "nar", "मंथ एंड आते ही... पैसा गायब?", "Month end aate hi paisa gayab?"),
    (4.05, 5.2, "nar", "खर्चे याद नहीं।", "Kharche yaad nahi."),
    (5.22, 6.62, "nar", "दोस्तों का हिसाब गड़बड़।", "Dosto ka hisaab gadbad."),
    (6.64, 7.98, "nar", "बजट? कौन सा बजट?", "Budget? Kaunsa budget?"),
    (9.0, 11.8, "momo", "हाय! मैं हूँ मोमो, आपका पॉकेट मनी बडी!", "Hi! Main hoon Momo, aapka pocket-money buddy!"),
    (12.3, 14.9, "nar", "सिर्फ़ पाँच सेकंड में खर्चा ऐड करो।", "Sirf 5 second mein kharcha add karo."),
    (15.1, 17.9, "nar", "दोस्तों के साथ स्प्लिट करो, राहुल पे बारह सौ!", "Doston ke saath split karo, Rahul pe 1,200!"),
    (18.1, 19.15, "nar", "स्मार्ट बजट!", "Smart budget!"),
    (19.2, 20.9, "momo", "आज चार सौ बीस रुपये तक सेफ़ है!", "Aaj ₹420 tak safe hai!"),
    (21.1, 23.0, "nar", "रोज़ स्पिन करो, कॉइन्स जीतो!", "Roz spin karo, coins jeeto!"),
    (23.1, 23.9, "momo", "येय!", "Yay!"),
    (24.5, 26.4, "nar", "पॉकिट डाउनलोड करो, प्ले स्टोर से!", "Pockit download karo, Play Store se!"),
    (26.5, 27.4, "momo", "डाउनलोड पॉकिट!", "Download Pockit!"),
    (27.6, 29.4, "nar", "बिल्कुल फ्री!", "Bilkul free!"),
]
VOICE = {"nar": "hf_alpha", "momo": "hf_beta"}
MOMO_PITCH = 2 ** (3 / 12)


def resample(x, sr_in, sr_out):
    n = int(len(x) * sr_out / sr_in)
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)


def trim(x, thr=0.01):
    idx = np.where(np.abs(x) > thr)[0]
    return x[max(0, idx[0] - 200): idx[-1] + 2000] if len(idx) else x


def synth(k, who, text, window):
    speed = 1.0 if who == "nar" else 0.95
    while True:
        s, sr = k.create(text, voice=VOICE[who], speed=speed, lang="hi")
        s = trim(np.asarray(s, float))
        rate = sr * (MOMO_PITCH if who == "momo" else 1.0)  # play faster = higher pitch
        y = resample(s, rate, SR)
        if len(y) / SR <= window or speed >= 1.3:
            return y, speed
        speed += 0.05


def build():
    from kokoro_onnx import Kokoro
    k = Kokoro(str(KD / "kokoro-v1.0.onnx"), str(KD / "voices-v1.0.bin"))
    v = np.zeros(int(SR * DUR))
    log = []
    prev = 0.0
    for start, end, who, text, roman in LINES:
        start = max(start, prev - 0.08)  # never overlap the previous line (0.08 s is trailing silence)
        y, sp = synth(k, who, text, end - start)
        y = y / (np.abs(y).max() + 1e-9) * (0.9 if who == "nar" else 0.85)
        i = int(start * SR)
        j = min(len(v), i + len(y))
        v[i:j] += y[: j - i]
        prev = start + len(y) / SR
        log.append(f"{start:5.2f}-{start + len(y) / SR:5.2f}s  {who:4s} speed {sp:.2f}  {roman}")
    OUT.mkdir(exist_ok=True)
    pcm = (np.clip(np.stack([v, v], 1), -1, 1) * 32767).astype("<i2")
    with wave.open(str(OUT / "voice.wav"), "wb") as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    (OUT / "voice_lines.txt").write_text("\n".join(log), encoding="utf-8")
    print("\n".join(log))


if __name__ == "__main__":
    build()
