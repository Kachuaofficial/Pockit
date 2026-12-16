# Pockit kinetic-type ad (1920x1080, 60 fps, ~66 s)

Style based on the reference WhatsApp video in `marketing/`: cream canvas, bold Hinglish words popping in on the voice, big beat words (GAYAB, BUT, PEHLE, PHIR, FREE), proof cards on the right, Momo (later with Suzu) walking along a progress bar. Ending (`outro()` in index.html, `OUTRO` in script.py): hand taps Download, phone opens a generic store, searches Pockit, installs, then Momo + Suzu dance with music only. Script: `../kinetic_type_ad_script.md`.

| File | What |
|---|---|
| `pockit_kinetic_ad_v3_1920x1080_60fps.mp4` | Final video (H.264 + AAC, 60 fps) |
| `pockit_kinetic_ad_poster.png` | End card still |
| `audio/voice.wav` | Processed voiceover (Sarvam Bulbul v3 `shubh`, pace 1.0, one take per scene, light bass lift only) |
| `audio/lines/` | Raw TTS per line (cache; reused unless `--fresh`) |
| `audio/music.wav`, `audio/sfx.wav`, `audio/pockit_kinetic_mix.wav` | Synthesised music (original, numpy), SFX, final mix |
| `src/script.py` | Lines: spoken text (Devanagari), on-screen rows, card per line, pauses |
| `src/index.html` | Animation, `renderAt(t)`; open `index.html?play` or `?t=20` in Edge |

## Edit and rebuild
```
$env:SARVAM_API_KEY="..."        # only needed when a line's text changes; never save it in a file
python src/voice.py              # add --fresh to re-synthesise every line
python src/render.py --stills 5 20 40   # previews/
python src/render.py             # full MP4 (~10 min)
```
Voice: change `SPEAKER` / `PACE` in `src/voice.py` (other deep male voices: `kabir`, `varun`). Avoid pitch shifting and heavy compression: they made the voice sound robotic.

## Before publishing
- The "GET IT ON Google Play" box (`#badge` in the `end` card) is a placeholder: swap in Google's official badge.
- All names and amounts on cards are demo data.
