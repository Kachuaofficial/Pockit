# Pockit kinetic-type explainer ad: script (draft for approval)

Status: script only, no video made yet.

## Reference video (WhatsApp Video 2026-12-09 at 10.42.48 PM.mp4)
- 54.5 s, 720x1280 vertical, but the content is a 16:9 band letterboxed on black.
- Pure kinetic typography: one continuous warm-cream canvas, no camera footage, no hard cuts.
- Bold sans words pop in one at a time, synced to a talking-head-style Hinglish voiceover ("Founder to founder ek baat...").
- Two colours carry meaning: dark red for key words, black for the rest, faded grey for the next word about to land. Occasional giant single word ("BUT", "UNHE", "PEHLE", "PHIR") as a beat.
- Small floating screenshot cards slide in for proof (sites, "120+ companies").
- Structure: question hook, problem, "BUT" turn, "we found a simple solution", 3-step how, support promise, "So click down below".
- A small running-animal silhouette crosses the bottom edge the whole time as a progress bar.
- Continuous music bed under the voice, no silences.

## Pockit version: how we adapt it
- Full 9:16 (1080x1920) instead of a letterboxed band, so text is bigger on phones.
- Canvas: Pockit cream `#F5F2EA`. Key words: plum `#432C40`; numbers and money: charcoal `#2B2B24` on a yellow `#F2CF57` highlight swipe; red only for "kharcha / gayab" words; next-word ghost in grey.
- Progress bar: Momo waddles left to right along the bottom (replaces the running animal); Suzu joins her at the friends/groups section.
- Proof cards: floating white rounded cards recreated from the app design with demo data (same approach as the Momo ad; no real screenshots).
- Voice: one friendly Hinglish narrator, "dost to dost" tone (the reference's "founder to founder" becomes "dost to dost").
- Length: 55 s (cut-down 30 s version noted at the end).

## Scene table

| Time | Visual / motion | On-screen text (pop-in order) | Voiceover | Sound |
|---|---|---|---|---|
| 0:00-0:03 | **Hook.** Cream canvas, words slam in. "₹" coin spins and flies off screen. Momo appears bottom-left, starts walking. | Dost to dost **ek sawaal.** / Mahine ki **1 tareekh** ko salary aayi... / **20 tareekh** ko **GAYAB?** | "Dost to dost ek sawaal. Mahine ki ek tareekh ko salary aayi... aur bees tareekh ko gayab?" | Music bed starts; whoosh on "GAYAB" |
| 0:03-0:09 | Question mark grows large in plum, three words stack under it. | **KAHAN** gaya? / Chai, Swiggy, Uber... / **Pata hi nahi chala.** | "Kahan gaya? Chai, Swiggy, Uber... pata hi nahi chala." | Three soft pops per item |
| 0:09-0:15 | Small cards drift in: "Rahul owes ₹1,200", "EMI due kal", "Netflix ₹649". They jostle. | Upar se **dosto ka udhaar,** / EMI ki **date,** / subscriptions ka **hisaab...** | "Upar se dosto ka udhaar, EMI ki date, subscriptions ka hisaab... sab dimaag mein?" | Notification pings |
| 0:15-0:17 | Cards fall away. Giant single word. | **BUT** | "But..." | Bass hit, music dips |
| 0:17-0:22 | Pockit app icon lands with a bounce; Momo jumps. | Isiliye humne banaya ek **SIMPLE** but **POWERFUL** app: / **Pockit** | "Isiliye humne banaya ek simple but powerful app. Pockit." | Sparkle + music lifts |
| 0:22-0:28 | Giant "PEHLE". Card: Add expense form, amount ₹120 types in, category Food. Highlight swipe on "5 second". | **PEHLE:** har kharcha / sirf **5 second** mein add. / Bill scan karo, **total khud bhar jaata hai.** | "Pehle: har kharcha sirf paanch second mein add. Bill ki photo lo, total khud bhar jaata hai." | Keyboard ticks, camera click |
| 0:28-0:33 | Card: UPI review chip "₹349 Zomato, Approve & add". Finger tap. | **UPI** payment kiya? / Pockit **alert pakdega,** / aap bas **Approve** karo. | "UPI se pay kiya? Pockit alert pakad leta hai, aap bas approve karo." | Tap + ding |
| 0:33-0:38 | Giant "PHIR". Budget ring fills to 72%, then "Safe to spend today ₹410" card. | **PHIR:** budget set karo, / Pockit batayega / aaj **kitna safe** hai kharchna. | "Phir budget set karo. Pockit batayega aaj kitna kharchna safe hai." | Ring fill riser |
| 0:38-0:44 | Suzu joins Momo on the bottom bar. Card: Group "Goa Trip", "You'll get back ₹874". Second card: Friends, "Rahul owes you ₹1,200" with "Send reminder" button. | **Dosto** ke saath trip? / **Split** ho jaayega. / Udhaar? **Yaad dilaayega.** | "Dosto ke saath trip? Bill split ho jaayega. Kisi ne udhaar liya? Pockit yaad dilaayega." | Cash register "ka-ching" |
| 0:44-0:49 | Cards: "EMI due in 3 days", "Netflix renews kal". Bell icon rings. | **EMI** aur **bills?** / Due date se **pehle reminder.** / Late fee ka **tension khatam.** | "EMI aur bills? Due date se pehle reminder. Late fee ka tension khatam." | Bell, then a "nope" buzz on late fee line |
| 0:49-0:52 | Momo and Suzu high-five mid-screen; confetti in brand yellow. | Aur sab kuch **FREE.** | "Aur yeh sab... free." | Confetti pop |
| 0:52-0:55 | **CTA.** End card: Pockit icon, "Download Pockit from Play Store", Play badge, arrow pointing down bouncing. Momo waves. | **So** / **Download Pockit** / from **Play Store** ⬇ | "Toh der kis baat ki? Download Pockit from Play Store." | Music button ending |

Word count about 150 for 55 s (normal Hinglish speaking pace, matches the reference's density).

## Production notes
- Type: one heavy geometric sans for key words (e.g. Poppins ExtraBold) and the same family Medium for connectors; words appear one by one on the spoken syllable, with the upcoming word shown ghosted grey for about 150 ms, like the reference.
- Motion: no hard cuts; each line pushes the previous one up and out. Big single-word beats ("BUT", "PEHLE", "PHIR") scale from 120% to 100% with a short overshoot.
- All amounts and names on cards are made up (demo data), as in earlier ads.
- Build the same way as `ad_video/` (HTML `renderAt(t)` + headless render, Kokoro or Sarvam Hinglish voice, synthesised music) unless a human voiceover is preferred.
- Google Play badge must be the official one before publishing.

## Claims check (all live today)
Expense add, receipt scan (OCR), UPI alert review (opt-in, nothing auto-posted, no SMS reading), budgets and safe-to-spend, group split, friends udhaar with payment reminders, bill/subscription and EMI reminders, free to use. Not mentioned: money accounts / multi-account, Customize Layout, Pro.

## 30 s cut-down (optional)
0:00 hook (3 s), 0:03 "BUT... Pockit" (4 s), 0:07 add in 5 s + UPI (7 s), 0:14 budget (5 s), 0:19 split + udhaar (6 s), 0:25 free + CTA (5 s).

## Ending extension (requested 2026-12-09, after the "Download Pockit" end card)

All times from the moment the CTA line ends. Music keeps playing throughout.

| Time | Visual | Voice | Sound |
|---|---|---|---|
| 0.0-1.2 | A hand cursor glides in and taps the Download button; button squishes, ripple. | none | tap |
| 1.2-2.6 | End card melts away; a phone rises from the bottom with a soft liquid bounce. Home screen, finger taps the store icon, store opens with a zoom. | "Play Store kholo, Pockit search karo..." | whoosh, tap |
| 2.6-5.0 | Search bar, "pockit" types letter by letter. Results scroll: 3 other made-up apps, then Pockit (4th) glows. | (continues) | key ticks |
| 5.0-6.3 | Tap Pockit, app page slides in: icon, name, "Finance · Free", Install button. | "...aur install karo!" | tap, swoosh |
| 6.3-9.0 | Tap Install, progress ring fills 0-100%, button turns "Open", sparkle. | "Download link description mein hai, aur page ki bio mein bhi." | progress riser, ding |
| 9.0-14.5 | Phone slides aside; Momo and Suzu dance in the centre (bounce, sway, spin), confetti. Text: "Link in description & bio". | **no voice, music only** (music comes up) | beat, confetti |
| 14.5-16.5 | Final logo card: Pockit icon + "Download Pockit" + "Link in description & bio", fade out. | none | final hit |

Notes: the store is a generic, Pockit-styled store screen (no copied Google Play UI or logo); other apps in results have made-up names; no ratings or download counts are shown.
