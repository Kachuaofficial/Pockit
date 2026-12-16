"""Single source of truth for the kinetic-type ad: what is said and what appears.

Each line = one TTS call. Fields:
  id    : name (props/SFX hook onto it)
  tts   : Devanagari text sent to Sarvam (pronounces Hinglish naturally)
  rows  : on-screen rows. Row starting with "^" = giant beat word.
          Token markers: *key (plum)  !alert (red)  #highlight (yellow swipe)  ~ = non-breaking space
  new   : start a fresh screen (otherwise rows are appended to the current screen)
  prop  : visual card on the right half (see PROPS in index.html)
  gap   : pause after the line (s)
"""

LINES = [
    dict(id="hook1", new=1, tts="दोस्त टू दोस्त... एक सवाल।", rows=["Dost to dost,", "*ek~sawaal."], gap=0.25),
    dict(id="hook2", new=1, tts="महीने की एक तारीख को सैलरी आई...", rows=["Mahine ki #1~tareekh ko", "*salary~aayi..."], gap=0.1),
    dict(id="hook3", tts="और बीस तारीख को... गायब?", rows=["aur #20~tareekh ko", "^!GAYAB?"], gap=0.35, prop="coin"),
    dict(id="where", new=1, tts="कहाँ गया? चाय, स्विगी, ऊबर...", rows=["^*KAHAN~GAYA?", "Chai, Swiggy, Uber..."], gap=0.1),
    dict(id="where2", tts="पता ही नहीं चला।", rows=["Pata hi *nahi~chala."], gap=0.3),
    dict(id="mess", new=1, tts="ऊपर से दोस्तों का उधार, ई एम आई की डेट, सब्सक्रिप्शन्स का हिसाब...",
         rows=["Upar se *dosto~ka~udhaar,", "*EMI ki date,", "subscriptions ka *hisaab..."], gap=0.1, prop="mess"),
    dict(id="mess2", tts="सब दिमाग़ में?", rows=["Sab !dimaag~mein?"], gap=0.35),
    dict(id="but", new=1, tts="बट...", rows=["^BUT"], gap=0.75),
    dict(id="sol", new=1, tts="इसीलिए हमने बनाया, एक सिंपल, बट पावरफुल ऐप।", rows=["Isiliye humne banaya ek", "*SIMPLE but *POWERFUL app:"], gap=0.1),
    dict(id="pockit", tts="पॉकिट।", rows=["^*Pockit"], gap=0.4, prop="icon"),
    dict(id="add", new=1, tts="पहले: हर ख़र्चा, सिर्फ़ पाँच सेकंड में ऐड।", rows=["^*PEHLE", "har kharcha sirf #5~second mein add."], gap=0.15, prop="add"),
    dict(id="scan", tts="बिल की फ़ोटो लो, टोटल ख़ुद भर जाता है।", rows=["Bill ki *photo lo,", "total *khud~bhar~jaata~hai."], gap=0.3, prop="scan"),
    dict(id="upi", new=1, tts="यू पी आई से पे किया? पॉकिट अलर्ट पकड़ लेता है, आप बस अप्रूव करो।",
         rows=["*UPI se pay kiya?", "Pockit *alert~pakad~leta~hai,", "aap bas #Approve karo."], gap=0.3, prop="upi"),
    dict(id="budget", new=1, tts="फिर: बजट सेट करो।", rows=["^*PHIR", "budget *set~karo."], gap=0.1, prop="ring"),
    dict(id="safe", tts="पॉकिट बताएगा, आज कितना ख़र्च करना सेफ़ है।", rows=["Pockit batayega aaj", "#kitna~safe hai kharchna."], gap=0.3, prop="safe"),
    dict(id="split", new=1, tts="दोस्तों के साथ ट्रिप? बिल स्प्लिट हो जाएगा।", rows=["*Dosto~ke~saath trip?", "Bill #split ho jaayega."], gap=0.15, prop="group"),
    dict(id="udhaar", tts="किसी ने उधार लिया? पॉकिट याद दिलाएगा।", rows=["Kisi ne *udhaar liya?", "Pockit *yaad~dilaayega."], gap=0.3, prop="friend"),
    dict(id="emi", new=1, tts="ई एम आई और बिल्स? ड्यू डेट से पहले रिमाइंडर।", rows=["*EMI aur *bills?", "Due date se #pehle~reminder."], gap=0.1, prop="bills"),
    dict(id="late", tts="लेट फ़ीस का टेंशन ख़त्म।", rows=["Late fee ka *tension~khatam."], gap=0.35),
    dict(id="free", new=1, tts="और ये सब... फ़्री।", rows=["Aur yeh sab...", "^#FREE"], gap=0.35, prop="party"),
    dict(id="cta1", new=1, tts="तो देर किस बात की?", rows=["Toh der kis baat ki?"], gap=0.15),
    dict(id="cta2", tts="डाउनलोड करो पॉकिट, प्ले स्टोर से!", rows=["*Download~Pockit", "from #Play~Store"], gap=0.0, prop="end"),
]

LEAD_IN = 0.35   # silence before the first word
TAIL = 2.6       # end card hold after the last word

# Ending after the CTA: hand taps Download -> phone -> store search -> install -> Momo/Suzu dance (music only).
# `at` = seconds after the ending starts (OUT0 = CTA end + OUTRO_GAP). Visual beats live in index.html (OUTRO_T).
OUTRO_GAP = 0.5
OUTRO_LEN = 16.5
OUTRO = [
    dict(id="o_store", at=1.4, tts="प्ले स्टोर खोलो, पॉकिट सर्च करो,"),
    dict(id="o_install", at=4.9, tts="और इंस्टॉल करो!"),
    dict(id="o_link", at=6.5, tts="डाउनलोड लिंक डिस्क्रिप्शन में है, और पेज की बायो में भी।"),
]
