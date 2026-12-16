"""Hinglish voiceover for the Pockit group-split ad (Sarvam AI Bulbul v3).

    python src/voice.py              # real TTS (needs SARVAM_API_KEY: process env or Windows user env)
    python src/voice.py --placeholder  # no audio, synthetic timings only (for animation previews)

Writes audio/voice.wav (135 s) and src/timings.js (actual line timings + 30 fps mouth envelopes
used by index.html for captions and lip-sync). Per-line WAVs are cached in audio/lines/.
The API key is never printed or written to disk.
"""
import base64, hashlib, io, json, os, pathlib, sys, urllib.request, wave
import numpy as np

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent / "audio"
SR, DUR, FPS = 44100, 135.0, 30

# speaker -> (sarvam voice, pace, temperature, pitch ratio applied locally)
VOICES = {
    "nar": ("varun", 1.0, 0.6, 1.0),
    "momo": ("dev", 1.05, 0.7, 2 ** (2 / 12)),
    "suzu": ("ishita", 1.12, 0.9, 1.0),
    "rahul": ("rahul", 1.05, 0.7, 1.0),
    "priya": ("priya", 1.08, 0.75, 1.0),
}

# (start s, latest end s, who, Devanagari text for TTS, caption)
LINES = [
    (0.8, 3.6, "momo", "यार राहुल, पता है पॉकिट पे एक फ़ीचर है?", "Yaar Rahul, pata hai Pockit pe ek feature hai?"),
    (3.9, 4.9, "rahul", "कौन सा?", "Kaunsa?"),
    (5.2, 6.6, "momo", "ग्रुप स्प्लिट!", "Group split!"),
    (7.2, 9.6, "nar", "पर पहले... गोवा ट्रिप की कहानी।", "Par pehle... Goa trip ki kahaani."),
    (10.6, 14.2, "nar", "बीच, बाइक, सेल्फ़ी... और चाय पे चाय।", "Beach, bike, selfies... aur chai pe chai."),
    (15.0, 16.8, "momo", "बिल मैं दे देता हूँ!", "Bill main de deta hoon!"),
    (17.4, 19.0, "priya", "पेट्रोल मैंने भरवाया!", "Petrol maine bharwaya!"),
    (19.6, 21.3, "suzu", "होटल मेरे कार्ड से!", "Hotel mere card se!"),
    (21.8, 24.4, "nar", "ट्रिप मस्त थी... हिसाब तक।", "Trip mast thi... hisaab tak."),
    (25.6, 28.0, "nar", "फिर आया ग्रुप चैट का तूफ़ान।", "Phir aaya group chat ka toofan."),
    (28.4, 30.4, "priya", "मेरा आठ सौ बाकी है!", "Mera ₹800 baaki hai!"),
    (30.8, 32.6, "momo", "मैंने यूपीआई किया था!", "Maine UPI kiya tha!"),
    (33.0, 35.0, "rahul", "कल दे दूँगा, पक्का!", "Kal de dunga, pakka!"),
    (35.6, 38.6, "nar", "तीन महीने बाद भी... कल।", "Teen mahine baad bhi... kal."),
    (39.4, 42.0, "momo", "ये कैलकुलेटर भी मुझसे नाराज़ है!", "Ye calculator bhi mujhse naraz hai!"),
    (42.6, 44.5, "suzu", "उफ़्फ़, मेरा सर!", "Uff, mera sar!"),
    (45.4, 47.6, "suzu", "पॉकिट खोल लो, मोमो।", "Pockit khol lo, Momo."),
    (48.6, 52.8, "nar", "ग्रुप्स टैब: किसे मिलना है, किसे देना है।", "Groups tab: kise milna hai, kise dena hai."),
    (54.4, 57.8, "momo", "अरे, एक नज़र में सब दिख रहा है!", "Arre, ek nazar mein sab dikh raha hai!"),
    (60.6, 63.8, "nar", "क्रिएट ग्रुप। नाम: गोवा ट्रिप।", "Create group. Naam: Goa Trip."),
    (64.8, 68.2, "nar", "लिंक भेजो, सब जॉइन।", "Link bhejo, sab join."),
    (70.8, 73.8, "nar", "राहुल जॉइन्ड... फ़ाइनली।", "Rahul joined... finally."),
    (75.6, 79.6, "nar", "होटल, छह हज़ार। बराबर बँटवारा, एक टैप में।", "Hotel ₹6,000. Barabar batwara, ek tap mein."),
    (80.8, 84.6, "nar", "पेट्रोल, चाय, सब कुछ... किसने दिया, सब लिखा।", "Petrol, chai, sab kuch... kisne diya, sab likha."),
    (85.6, 88.4, "momo", "मेरा बैलेंस? सिर्फ़ उनहत्तर!", "Mera balance? Sirf ₹69!"),
    (89.2, 93.8, "suzu", "अब कोई नहीं बोलेगा, मैंने तो दिया था!", "Ab koi nahi bolega, \"maine toh diya tha!\""),
    (95.4, 98.6, "nar", "सेटल अप: राहुल पे करेगा प्रिया को इक्यासी।", "Settle up: Rahul pays Priya ₹81."),
    (99.0, 100.9, "rahul", "मार्क पेड!", "Mark paid!"),
    (101.6, 103.0, "priya", "कन्फ़र्म!", "Confirm!"),
    (103.4, 106.8, "suzu", "स्मार्ट सेटलमेंट: पंद्रह में दोनों बैलेंस क्लियर!", "Smart settlement: ₹15 mein dono balance clear!"),
    (107.4, 109.9, "momo", "राहुल ने पैसे दिए?! सच में?", "Rahul ne paise diye?! Sach mein?"),
    (110.6, 113.6, "nar", "प्ले स्टोर खोलो, सर्च करो: पॉकिट।", "Play Store kholo, search karo: Pockit."),
    (115.0, 116.9, "momo", "कहाँ है, कहाँ है...", "Kahan hai, kahan hai..."),
    (117.5, 118.7, "momo", "मिल गया!", "Mil gaya!"),
    (121.6, 123.4, "suzu", "येय, इंस्टॉल्ड!", "Yay, installed!"),
    (125.4, 128.6, "momo", "दोस्ती पक्की, हिसाब भी पक्का!", "Dosti pakki, hisaab bhi pakka!"),
    (129.2, 133.8, "nar", "दोस्तों का हिसाब, पॉकिट पे। डाउनलोड करो, प्ले स्टोर से।", "Dosto ka hisaab, Pockit pe. Download karo, Play Store se."),
]


def api_key():
    k = os.environ.get("SARVAM_API_KEY")
    if not k and sys.platform == "win32":
        import winreg
        try:
            with winreg.OpenKey(winreg.HKEY_CURRENT_USER, "Environment") as h:
                k = winreg.QueryValueEx(h, "SARVAM_API_KEY")[0]
        except OSError:
            k = None
    if not k:
        sys.exit("SARVAM_API_KEY not set")
    return k


def resample(x, sr_in, sr_out):
    n = int(round(len(x) * sr_out / sr_in))
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)


def trim(x, th=0.012):
    idx = np.where(np.abs(x) > th)[0]
    if not len(idx):
        return x
    a, b = max(0, idx[0] - int(0.02 * SR)), min(len(x), idx[-1] + int(0.06 * SR))
    return x[a:b]


def tts(text, who, pace):
    voice, _, temp, _ = VOICES[who]
    body = json.dumps({"text": text, "target_language_code": "hi-IN", "model": "bulbul:v3", "speaker": voice,
                       "pace": round(pace, 2), "temperature": temp, "speech_sample_rate": SR}).encode()
    req = urllib.request.Request("https://api.sarvam.ai/text-to-speech", body,
                                 {"api-subscription-key": api_key(), "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=90) as r:
        wav_b = base64.b64decode(json.load(r)["audios"][0])
    with wave.open(io.BytesIO(wav_b)) as w:
        sr, ch = w.getframerate(), w.getnchannels()
        x = np.frombuffer(w.readframes(w.getnframes()), "<i2").astype(float) / 32767
    return x.reshape(-1, ch)[:, 0], sr


def synth(who, text, window):
    _, pace, _, pitch = VOICES[who]
    cache = OUT / "lines" / (hashlib.sha1(f"{who}|{text}|{pace}".encode()).hexdigest()[:12] + ".wav")
    if cache.exists():
        with wave.open(str(cache)) as w:
            return np.frombuffer(w.readframes(w.getnframes()), "<i2").astype(float) / 32767
    while True:
        x, sr = tts(text, who, pace)
        y = resample(trim(x), sr * pitch, SR)  # pitch up by playing faster (shorter), then keep SR
        if len(y) / SR <= window or pace >= 1.4:
            break
        pace = min(1.4, pace * max(1.05, (len(y) / SR) / window))
    y = y / (np.abs(y).max() + 1e-9) * 0.9
    with wave.open(str(cache), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((np.clip(y, -1, 1) * 32767).astype("<i2").tobytes())
    return y


def fake(text, window):
    d = min(window, 0.35 + 0.065 * len(text))
    t = np.arange(int(d * SR)) / SR
    syl = np.abs(np.sin(2 * np.pi * 3.2 * t)) * (0.6 + 0.4 * np.sin(2 * np.pi * 0.7 * t) ** 2)
    return syl * 0.001  # near-silent, only shapes the envelope


def envelope(y):
    hop = SR // FPS
    n = max(1, len(y) // hop)
    e = np.array([np.sqrt(np.mean(y[i * hop:(i + 1) * hop] ** 2)) for i in range(n)])
    e = e / (e.max() + 1e-9)
    return [round(float(v), 2) for v in e]


def build(placeholder):
    (OUT / "lines").mkdir(parents=True, exist_ok=True)
    v = np.zeros(int(SR * DUR))
    meta = []
    for start, end, who, text, cap in LINES:
        y = fake(text, end - start) if placeholder else synth(who, text, end - start)
        i = int(start * SR); j = min(len(v), i + len(y))
        v[i:j] += y[: j - i]
        meta.append({"who": who, "s": start, "e": round(start + len(y) / SR, 3), "cap": cap, "env": envelope(y)})
        print(f"{start:6.2f}-{start + len(y) / SR:6.2f} (max {end:6.2f}) {who:5s} {cap}")
    (HERE / "timings.js").write_text("window.VO = " + json.dumps(meta, ensure_ascii=False) + ";\n", encoding="utf-8")
    if not placeholder:
        pcm = (np.clip(v, -1, 1) * 32767).astype("<i2")
        with wave.open(str(OUT / "voice.wav"), "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
        print("wrote audio/voice.wav")


if __name__ == "__main__":
    build("--placeholder" in sys.argv)
