# Pockit — Group split reel (1080x1920, 30 fps, 2:15)

Fully animated Instagram reel/ad for group expense splitting, starring Momo, Suzu, Rahul and Priya.
All names and amounts on screen are mock data (Goa Trip, Rahul, Priya). App screens are recreations of the
real Pockit Groups UI (cream background, charcoal balance cards, yellow primary), not live captures.

| File | What |
|---|---|
| `pockit_group_split_ad_1080x1920.mp4` | Final (H.264 ~8 Mbps, AAC, -16 LUFS) |
| `pockit_group_split_ad_preview_720p.mp4` | Light preview |
| `storyboard.jpg` | Contact sheet of key frames |
| `src/index.html`, `src/scene.js` | Whole animation; every frame is `renderAt(seconds)`. Open `index.html?play` to preview, `?t=50` for a still |
| `src/voice.py` | Sarvam Bulbul v3 voiceover → `audio/voice.wav` + `src/timings.js` (captions + lip-sync) |
| `src/audio.py` | Original synthesised music + SFX, ducked under the voice |
| `src/render.py` | Stills, storyboard, full render (4 parallel headless Edge workers) |

## Re-render
```
$env:SARVAM_API_KEY="..."        # or setx; never commit it
python src/voice.py              # voice + timings (cached per line in audio/lines/)
python src/render.py --sheet     # storyboard
python src/render.py             # full MP4 + 720p preview
```

## Script (approved)
1. 0:00 Chai stall hook: "Pata hai Pockit pe ek feature hai?" "Kaunsa?" "Group split!"
2. 0:10 Goa trip: beach, selfies, chai, shack bill (Momo), petrol (Priya), hotel (Suzu). "Trip mast thi... hisaab tak."
3. 0:25 Chaos: group chat storm, Rahul "kal de dunga" calendar gag, Momo buried in sticky notes, Suzu "Uff, mera sar!"
4. 0:45 Groups tab: You'll get back ₹874 / You owe ₹170 count-up.
5. 1:00 Create group "Goa Trip", invite link, friends join, Rahul "joined… finally".
6. 1:15 Add expense Hotel ₹6,000, equal split ring, Petrol/Chai cards, balance ₹69.
7. 1:35 Settle up: Rahul pays Priya ₹81, pending approval, confirm, confetti, smart settlement ₹15, Rahul's ₹800 arrives.
8. 1:50 Store search "Pockit" past generic placeholder apps, Install → progress ring → Installed, high-five.
9. 2:05 Group polaroid, "Dosti pakki, hisaab bhi pakka!", CTA "Dosto ka hisaab, Pockit pe."

## Before publishing
- The **Google Play badge is a placeholder**: swap in the official "Get it on Google Play" badge from Google's badge generator.
- The store screen is a generic mock (no Google Play branding); other apps in the results are abstract placeholders.
- Play URL: https://play.google.com/store/apps/details?id=com.invatech.pockit
