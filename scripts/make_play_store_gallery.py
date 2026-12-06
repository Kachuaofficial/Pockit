"""Build Pockit's Play Store gallery from captured, privacy-scrubbed app screens."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import resvg_py

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "artifacts" / "play-store"
SOURCE = OUT / "captures"
OUT.mkdir(parents=True, exist_ok=True)
W, H = 1080, 1920
INK = "#27251f"
CREAM = "#f8f6f0"
YELLOW = "#f6d453"
PINK = "#ffd9df"
LILAC = "#e9ddff"
MINT = "#d8f3dc"
FONT = "C:/Windows/Fonts/arialbd.ttf"
REG = "C:/Windows/Fonts/arial.ttf"


def font(size, bold=False):
    return ImageFont.truetype(FONT if bold else REG, size)


MOMO_SVG = '''<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">
<defs><linearGradient id="body" x1=".18" y1=".1" x2=".85" y2=".9" objectBoundingBox="true"><stop stop-color="#fff4bc"/><stop offset=".57" stop-color="#ffe58d"/><stop offset="1" stop-color="#ffc95b"/></linearGradient><linearGradient id="feet" x2="0" y2="1"><stop stop-color="#ffd16b"/><stop offset="1" stop-color="#ffe9a4"/></linearGradient></defs>
<g stroke="#512c23" stroke-width="9" stroke-linejoin="round" stroke-linecap="round">
<path fill="url(#feet)" d="M162 375 C148 395 145 428 157 442 C172 461 199 447 213 419 L227 388 Z"/>
<path fill="url(#feet)" d="M320 387 C315 410 321 445 341 449 C363 453 378 426 376 389 Z"/>
<path fill="url(#body)" d="M158 149 C145 154 127 156 123 144 C115 119 151 80 190 62 C249 34 322 41 366 76 C413 113 428 173 416 231 C421 252 424 274 425 295 C417 340 391 378 355 397 C313 420 260 426 208 415 C156 405 120 378 108 341 C102 324 100 305 102 285 C104 266 108 247 115 231 C122 197 137 166 158 149 Z"/>
<path fill="url(#body)" d="M416 231 C434 212 452 204 465 216 C483 232 464 270 425 295 C408 282 404 250 416 231 Z"/>
<path fill="url(#body)" d="M102 285 C77 272 53 248 58 228 C64 206 91 211 115 231 C128 248 120 272 102 285 Z"/>
</g>
<path d="M407 160 C418 198 411 228 401 253 C417 234 446 215 458 222 C469 230 456 258 420 281 C412 329 387 366 351 388 C313 410 260 416 211 405 C167 396 137 376 122 347 C167 376 219 384 276 369 C351 349 389 276 407 160 Z" fill="#f7ae3c" opacity=".19"/>
<g fill="none" stroke="#512c23" stroke-width="8" stroke-linecap="round"><path d="M115 231 C123 237 130 244 136 251 M416 231 C408 240 402 248 398 256"/></g>
<path d="M273 65 C300 61 334 70 352 87 C363 97 356 108 345 105 C325 99 306 86 280 82 C265 80 262 68 273 65 Z" fill="#fffdf2" opacity=".9"/>
<path d="M82 226 C92 224 105 232 112 240 C116 247 110 251 104 247 C94 239 85 236 79 236 C73 235 75 228 82 226 Z" fill="#fffdf2" opacity=".7"/>
<ellipse cx="208" cy="224" rx="10" ry="12" fill="#512c23"/><ellipse cx="319" cy="210" rx="10" ry="12" fill="#512c23"/>
<circle cx="205" cy="220" r="2.5" fill="#fff3c5"/><circle cx="316" cy="206" r="2.5" fill="#fff3c5"/>
<path d="M246 241 C258 242 278 239 287 232 C291 250 289 266 278 273 C264 282 251 269 246 241 Z" fill="#512c23"/>
<path d="M258 259 C266 250 279 250 285 255 C283 264 278 270 272 270 C266 270 261 266 258 259 Z" fill="#ff967f"/>
<g stroke="#f48f76" stroke-width="8.5" stroke-linecap="round" opacity=".9"><path d="M171 247 l-4 9 M184 246 l-4 9 M342 230 l-4 9 M355 228 l-4 9"/></g>
</svg>'''


def mascot(size):
    png = resvg_py.svg_to_bytes(MOMO_SVG, width=size, height=size)
    from io import BytesIO
    return Image.open(BytesIO(png)).convert("RGBA")


def scrub(name):
    return Image.open(SOURCE / f"{name}.png").convert("RGB")


def backdrop(top, bottom):
    im = Image.new("RGB", (W, H))
    pix = im.load()
    a = tuple(bytes.fromhex(top[1:]))
    b = tuple(bytes.fromhex(bottom[1:]))
    for y in range(H):
        t = y / (H - 1)
        color = tuple(round(a[i] * (1-t) + b[i] * t) for i in range(3))
        ImageDraw.Draw(im).line((0, y, W, y), fill=color)
    return im


def lines(draw, text, y, highlight, subtitle):
    x = 78
    for part in text:
        color = highlight if part.endswith("*") else INK
        part = part.rstrip("*")
        draw.text((x, y), part, font=font(89, True), fill=color, stroke_width=0)
        y += 91
    draw.text((x, y + 10), subtitle, font=font(31), fill="#5b574f")


def phone(im, screen, x=215, y=465, width=650):
    d = ImageDraw.Draw(im)
    ratio = screen.height / screen.width
    ht = round(width * ratio)
    shadow = Image.new("RGBA", im.size)
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle((x-15, y+15, x+width+15, y+ht+53), radius=88, fill=(42, 32, 38, 82))
    shadow = shadow.filter(ImageFilter.GaussianBlur(30))
    im.paste(shadow, (0, 0), shadow)
    d.rounded_rectangle((x-15, y-16, x+width+15, y+ht+16), radius=86, fill="#21201e")
    shot = screen.resize((width, ht), Image.Resampling.LANCZOS)
    mask = Image.new("L", (width, ht))
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, width, ht), radius=70, fill=255)
    im.paste(shot, (x, y), mask)
    d.rounded_rectangle((x-15, y-16, x+width+15, y+ht+16), radius=86, outline="#33302c", width=8)


SPECS = [
    ("01-home", "current_capture", ["Money, in", "full flow*"], "Track. Spend. Grow.", PINK, "#fff9f4"),
    ("02-transactions", "transactions", ["Every rupee,", "clear as day*"], "Know where your money goes.", LILAC, "#fffaf7"),
    ("03-groups", "groups", ["Split the fun,", "skip the fuss*"], "Friends, shared spaces, settled.", MINT, "#fffaf5"),
    ("04-money-tools", "money", ["Make a plan.", "Make it yours*"], "Money tools for your next move.", PINK, "#fffaf5"),
    ("05-goals", "goals", ["Little steps.", "Big dreams*"], "Save for what matters to you.", LILAC, "#fffaf5"),
]


def build():
    momo = mascot(330)
    momo.save(OUT / "momo-from-app-vector.png")
    cards = []
    for i, (stem, source, title, subtitle, accent, base) in enumerate(SPECS):
        im = backdrop(base, accent)
        d = ImageDraw.Draw(im)
        d.ellipse((-310, 1370, 720, 2400), fill=accent)
        d.ellipse((810, 95, 1150, 435), fill=accent)
        d.arc((755, 80, 1090, 410), 195, 342, fill=YELLOW, width=13)
        d.text((79, 49), "Pockit", font=font(39, True), fill=INK)
        d.ellipse((45, 56, 68, 79), fill=YELLOW)
        lines(d, title, 145, "#e95373" if i == 0 else "#bd5b77", subtitle)
        for j, (cx, cy, r) in enumerate([(79, 1150, 8), (985, 600, 10), (930, 820, 6), (125, 1570, 5)]):
            d.ellipse((cx-r, cy-r, cx+r, cy+r), fill=YELLOW if j % 2 else "#d48aa8")
        phone(im, scrub(source))
        if i in (0, 4):
            pos = (8, 1340) if i == 0 else (735, 1410)
            im.paste(momo, pos, momo)
        path = OUT / f"{stem}.png"
        im.save(path, optimize=True)
        cards.append(im)
    thumb = Image.new("RGB", (5*330+4*20, 600), "#242322")
    for i, card in enumerate(cards):
        thumb.paste(card.resize((330, 587), Image.Resampling.LANCZOS), (i*350, 0))
    thumb.save(OUT / "gallery-preview.png", optimize=True)


if __name__ == "__main__":
    build()
