# Pockit x Momo — Reels/Stories ad (1080x1920, 30 fps, 30 s)

| File | What |
|---|---|
| `pockit_momo_ad_1080x1920.mp4` | Final ad (H.264 + AAC, faststart) |
| `pockit_momo_ad_poster.png` | Poster / end-card frame (t = 28.6 s) |
| `audio/music.wav`, `audio/sfx.wav`, `audio/pockit_ad_mix.wav` | Original synthesised music, SFX stem, final mix |
| `src/index.html` | Whole animation. Every frame is `renderAt(seconds)`; open `index.html?play` in Edge/Chrome to preview, `?t=12.5` for a still |
| `src/audio.py` | Music + SFX generator (pure numpy, no samples or copyrighted music) |
| `src/render.py` | Captures frames with headless Edge and encodes with ffmpeg |
| `src/assets/` | `mascot.svg` (Momo source), `app_icon.png` (from the app launcher icon) |

## Edit
- Captions: `CAPS` array in `src/index.html` (`[html, y, fontSize, inTime, outTime]`).
- Screen demo data: the `<!-- A/B/C/D -->` blocks inside `#strip` (all names and amounts are made up).
- Momo poses per scene: `momoAt(t)`; faces are `eyes` N/B/S/H (normal, blink, shocked, happy) and `mouth` S/O/W/B (smile, O, wavy, big).
- SFX timings: `sfx()` in `src/audio.py` (mirror any timing change made in `index.html`).

## Re-render
```
pip install playwright imageio-ffmpeg numpy pillow   # uses installed Microsoft Edge, no browser download
python src/render.py                 # full MP4 + poster (about 3-5 min)
python src/render.py --stills 2 14.6 # preview PNGs into previews/
```

## Before publishing
- **Google Play badge is a placeholder** (`#badge` in `index.html`). Swap in the official "Get it on Google Play" badge from Google's badge generator and follow its brand guidelines.
- App screens are faithful recreations of the Pockit design system with demo data, not live captures (the test phone holds real personal data).

## Script
1. 0-4 s Hook: Momo shocked with an empty wallet, money flies away. "Month end aate hi paisa GAYAB?"
2. 4-8 s Problem: Rent / Rahul / EMI notifications, Momo panics. "Kharche yaad nahi. Dosto ka hisaab gadbad. Budget? Kaunsa budget?"
3. 8-12 s Entry: Momo bounces in with golden glow and waves. "Meet Momo, your pocket-money buddy!"
4. 12-24 s Features: add expense in 5 seconds, split with friends (Rahul owes you ₹1,200), budget ring + safe-to-spend tip, daily spin wheel (+50 coins).
5. 24-30 s CTA: happy dance + confetti, "Download Pockit from Play Store", FREE, Momo says "Download Pockit!", end card with icon and Play badge.

## Voiceover (Hinglish, female)
- Generated locally with **Kokoro-82M** (Apache-2.0) via `kokoro-onnx`: narrator `hf_alpha`, Momo `hf_beta` pitched up 3 semitones. Script and timings: `LINES` in `src/voice.py`; actual timings land in `audio/voice_lines.txt`.
- `audio/voice.wav` is the voice stem; `audio.py` ducks music (~-10 dB) and SFX under it automatically.
- To use a human recording instead: drop a 30 s 44.1 kHz WAV at `audio/voice.wav` (same timings), then `python src/render.py`.
- Regenerate TTS: Python 3.10-3.12, `pip install kokoro-onnx soundfile numpy`, download `kokoro-v1.0.onnx` + `voices-v1.0.bin` from the kokoro-onnx GitHub release `model-files-v1.0`, then `KOKORO_DIR=<folder> python src/voice.py`.
- **Current voice: Sarvam AI Bulbul v3** (`src/voice_sarvam.py`): narrator `simran`, Momo `suhani` pitched up locally. Needs `SARVAM_API_KEY` in the environment (never stored in files). Change `SPEAKER` to try other voices. Previous Kokoro track kept at `audio/voice_kokoro.wav`.
