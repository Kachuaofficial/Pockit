"""
Generates app/src/main/java/com/invatech/pockit/ui/common/mascot/SuzuArtData.kt from the Suzu mood
SVGs in design/mascot/suzu (Shivam's art, 1248 x 1248 viewBox).

Every shape is flattened to absolute path data with its transforms baked in, so the app draws Suzu
as vectors (no bitmaps) and recolours each colour slot from the active theme at draw time.

Line format (one shape per line):  part|fill|stroke|strokeWidth|alpha|pathData
  part  B = body, W = bow (sways), S = sparkle (twinkles)
  fill  "-" none, "#RRGGBB" flat colour, "@name x1 y1 x2 y2" linear gradient in viewBox coords
  stroke "-" none or "#RRGGBB"
Colours are kept as hex; SuzuTone (ui/theme/MascotSkins.kt) maps each hex to a theme slot.

Run from the repo root:  python tools/mascot/gen_suzu.py
"""
import math
import pathlib
import re
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "design" / "mascot" / "suzu"
OUT = ROOT / "app/src/main/java/com/invatech/pockit/ui/common/mascot/SuzuArtData.kt"
NS = "{http://www.w3.org/2000/svg}"
BOW_STROKES = {"#F46F78", "#FFE0D9"}
MOODS = [
    ("01_welcome", "WELCOME"), ("02_happy", "HAPPY"), ("03_shy", "SHY"), ("04_sad", "SAD"),
    ("05_angry", "ANGRY"), ("06_thinking", "THINKING"), ("07_studying", "STUDYING"),
    ("08_celebrating", "CELEBRATING"), ("09_sleepy", "SLEEPY"), ("10_surprised", "SURPRISED"),
]
K = 0.5522847498


def mul(a, b):
    a1, b1, c1, d1, e1, f1 = a
    a2, b2, c2, d2, e2, f2 = b
    return (a1 * a2 + c1 * b2, b1 * a2 + d1 * b2, a1 * c2 + c1 * d2, b1 * c2 + d1 * d2,
            a1 * e2 + c1 * f2 + e1, b1 * e2 + d1 * f2 + f1)


IDENT = (1, 0, 0, 1, 0, 0)


def parse_transform(s):
    m = IDENT
    for name, args in re.findall(r"(\w+)\s*\(([^)]*)\)", s or ""):
        v = [float(x) for x in re.split(r"[\s,]+", args.strip()) if x]
        if name == "translate":
            t = (1, 0, 0, 1, v[0], v[1] if len(v) > 1 else 0)
        elif name == "scale":
            sx = v[0]; sy = v[1] if len(v) > 1 else sx
            t = (sx, 0, 0, sy, 0, 0)
        elif name == "rotate":
            r = math.radians(v[0]); c, s_ = math.cos(r), math.sin(r)
            t = (c, s_, -s_, c, 0, 0)
            if len(v) == 3:
                t = mul(mul((1, 0, 0, 1, v[1], v[2]), t), (1, 0, 0, 1, -v[1], -v[2]))
        else:
            raise ValueError("transform " + name)
        m = mul(m, t)
    return m


def apply(m, x, y):
    return m[0] * x + m[2] * y + m[4], m[1] * x + m[3] * y + m[5]


def path_segments(d):
    """Absolute segments: list of (cmd, [points]) with cmd in M L C Q Z."""
    tokens = re.findall(r"[A-Za-z]|-?\d*\.?\d+(?:e-?\d+)?", d)
    segs, i, cmd = [], 0, None
    cx = cy = sx = sy = 0.0

    def num():
        nonlocal i
        v = float(tokens[i]); i += 1
        return v

    while i < len(tokens):
        if re.match(r"[A-Za-z]", tokens[i]):
            cmd = tokens[i]; i += 1
        rel = cmd.islower(); C = cmd.upper()
        ox, oy = (cx, cy) if rel else (0.0, 0.0)
        if C == "Z":
            segs.append(("Z", [])); cx, cy = sx, sy; continue
        if C == "M":
            cx, cy = num() + ox, num() + oy; sx, sy = cx, cy
            segs.append(("M", [(cx, cy)])); cmd = "l" if rel else "L"
        elif C == "L":
            cx, cy = num() + ox, num() + oy; segs.append(("L", [(cx, cy)]))
        elif C == "H":
            cx = num() + ox; segs.append(("L", [(cx, cy)]))
        elif C == "V":
            cy = num() + oy; segs.append(("L", [(cx, cy)]))
        elif C == "C":
            p = [(num() + ox, num() + oy) for _ in range(3)]; cx, cy = p[-1]; segs.append(("C", p))
        elif C == "Q":
            p = [(num() + ox, num() + oy) for _ in range(2)]; cx, cy = p[-1]; segs.append(("Q", p))
        else:
            raise ValueError("path command " + cmd)
    return segs


def ellipse_segments(cx, cy, rx, ry):
    kx, ky = rx * K, ry * K
    return [
        ("M", [(cx + rx, cy)]),
        ("C", [(cx + rx, cy + ky), (cx + kx, cy + ry), (cx, cy + ry)]),
        ("C", [(cx - kx, cy + ry), (cx - rx, cy + ky), (cx - rx, cy)]),
        ("C", [(cx - rx, cy - ky), (cx - kx, cy - ry), (cx, cy - ry)]),
        ("C", [(cx + kx, cy - ry), (cx + rx, cy - ky), (cx + rx, cy)]),
        ("Z", []),
    ]


def fmt(v):
    s = f"{v:.1f}"
    return s[:-2] if s.endswith(".0") else s


def emit_path(segs, m):
    out = []
    for c, pts in segs:
        out.append(c + " ".join(f"{fmt(x)} {fmt(y)}" for x, y in (apply(m, *p) for p in pts)))
    return "".join(out)


def bbox(segs):
    pts = [p for _, ps in segs for p in ps]
    xs = [p[0] for p in pts]; ys = [p[1] for p in pts]
    return min(xs), min(ys), max(xs), max(ys)


def color(v):
    if v is None or v == "none":
        return None
    return v.upper()


def convert(svg_path):
    tree = ET.parse(svg_path)
    root = tree.getroot()
    grads = {}
    for g in root.iter(NS + "linearGradient"):
        stops = [(float(s.get("offset", "0")), s.get("stop-color").upper()) for s in g.findall(NS + "stop")]
        grads[g.get("id")] = (tuple(float(g.get(k, d)) for k, d in (("x1", "0"), ("y1", "0"), ("x2", "1"), ("y2", "0"))), stops)
    lines = []

    def walk(el, style, m, top):
        tag = el.tag.replace(NS, "")
        if tag in ("defs", "linearGradient", "stop", "title", "desc"):
            return
        st = dict(style)
        for k in ("fill", "stroke", "stroke-width"):
            if el.get(k) is not None:
                st[k] = el.get(k)
        st["opacity"] = style["opacity"] * float(el.get("opacity", "1"))
        mm = mul(m, parse_transform(el.get("transform")))
        if tag in ("svg", "g"):
            for child in el:
                walk(child, st, mm, top and tag == "svg")
            return
        if tag == "path":
            segs = path_segments(el.get("d"))
        elif tag == "circle":
            r = float(el.get("r")); segs = ellipse_segments(float(el.get("cx")), float(el.get("cy")), r, r)
        elif tag == "ellipse":
            segs = ellipse_segments(float(el.get("cx")), float(el.get("cy")), float(el.get("rx")), float(el.get("ry")))
        else:
            raise ValueError("element " + tag)
        fill = st["fill"]; stroke = color(st["stroke"])
        if fill.startswith("url(#"):
            gid = fill[5:-1]
            (x1, y1, x2, y2), _ = grads[gid]
            bx0, by0, bx1, by1 = bbox(segs)
            p1 = apply(mm, bx0 + x1 * (bx1 - bx0), by0 + y1 * (by1 - by0))
            p2 = apply(mm, bx0 + x2 * (bx1 - bx0), by0 + y2 * (by1 - by0))
            fill_s = f"@{gid} {fmt(p1[0])} {fmt(p1[1])} {fmt(p2[0])} {fmt(p2[1])}"
        else:
            fill_s = color(fill) or "-"
        scale = math.sqrt(abs(mm[0] * mm[3] - mm[1] * mm[2]))
        width = float(st["stroke-width"]) * scale if stroke else 0
        part = "S" if top else ("W" if fill == "url(#bow)" or stroke in BOW_STROKES else "B")
        lines.append("|".join([part, fill_s, stroke or "-", fmt(width), f"{st['opacity']:.2f}".rstrip("0").rstrip("."), emit_path(segs, mm)]))

    walk(root, {"fill": "#000000", "stroke": "none", "stroke-width": "1", "opacity": 1.0}, IDENT, True)
    return lines, grads


def main():
    blocks, all_grads = [], None
    for file, name in MOODS:
        lines, grads = convert(SRC / f"{file}.svg")
        stops = {k: v[1] for k, v in grads.items()}
        if all_grads is None:
            all_grads = stops
        assert stops == all_grads, f"{file}: gradient stops differ"
        body = "\n".join(lines)
        assert '"' not in body and "$" not in body
        blocks.append(f'    const val {name} = """\n{body}\n"""')
    grad_doc = "; ".join(f"{k}: " + ", ".join(f"{o:g} {c}" for o, c in v) for k, v in all_grads.items())
    OUT.write_text(
        "package com.invatech.pockit.ui.common.mascot\n\n"
        "// GENERATED by tools/mascot/gen_suzu.py from design/mascot/suzu/*.svg. Do not edit by hand.\n"
        f"// Gradients: {grad_doc}\n"
        "// Format: part|fill|stroke|strokeWidth|alpha|pathData (see the generator). Viewport 1248 x 1248.\n\n"
        "internal object SuzuArtData {\n" + "\n\n".join(blocks) + "\n}\n",
        encoding="utf-8", newline="\n")
    print(OUT, OUT.stat().st_size, "bytes")


if __name__ == "__main__":
    main()
