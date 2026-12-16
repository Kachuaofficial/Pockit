"""Render the Pockit kinetic-type ad (1920x1080, 60 fps, 4 parallel Edge workers).

Usage (from marketing/kinetic_ad):
    python src/render.py                  # audio mix + full MP4 + poster
    python src/render.py --stills 2 9 27  # preview PNGs at given seconds into previews/
Needs playwright (uses installed Microsoft Edge), imageio-ffmpeg, numpy.
Run src/voice.py first (it writes src/timings.js and audio/voice.wav).
"""
import argparse, json, pathlib, re, subprocess, sys
from playwright.sync_api import sync_playwright
import imageio_ffmpeg

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent
FPS, W, H = 60, 1920, 1080
WORKERS = 4
DUR = float(re.search(r"window\.DUR = ([\d.]+)", (HERE / "timings.js").read_text(encoding="utf-8")).group(1))


def open_page(p):
    b = p.chromium.launch(channel="msedge")
    page = b.new_page(viewport={"width": W, "height": H}, device_scale_factor=1)
    page.goto((HERE / "index.html").as_uri())
    page.evaluate("window.__ready")
    return b, page


def stills(times):
    with sync_playwright() as p:
        b, page = open_page(p)
        for t in times:
            page.evaluate(f"renderAt({t})")
            page.screenshot(path=str(OUT / "previews" / f"t{t:05.2f}.png"))
        b.close()


def chunk(args):
    """Render frames [i0, i1) to a video-only segment (one Edge per worker)."""
    i0, i1, seg = args
    ff = imageio_ffmpeg.get_ffmpeg_exe()
    proc = subprocess.Popen([ff, "-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", str(FPS), "-c:v", "png",
                             "-i", "-", "-c:v", "libx264", "-preset", "slow", "-crf", "17", "-pix_fmt", "yuv420p",
                             "-profile:v", "high", "-g", str(FPS * 2), str(seg)], stdin=subprocess.PIPE)
    with sync_playwright() as p:
        b, page = open_page(p)
        for i in range(i0, i1):
            page.evaluate(f"renderAt({i / FPS})")
            proc.stdin.write(page.screenshot(type="png"))
        b.close()
    proc.stdin.close(); proc.wait()
    return seg


def full():
    from concurrent.futures import ProcessPoolExecutor
    sys.path.insert(0, str(HERE))
    import audio
    wav = audio.build(OUT / "audio", DUR)
    n = int(FPS * DUR)
    tmp = OUT / "build"; tmp.mkdir(exist_ok=True)
    cuts = [n * k // WORKERS for k in range(WORKERS + 1)]
    jobs = [(cuts[k], cuts[k + 1], tmp / f"seg{k}.mp4") for k in range(WORKERS)]
    with ProcessPoolExecutor(WORKERS) as ex:
        segs = list(ex.map(chunk, jobs))
    lst = tmp / "list.txt"
    lst.write_text("".join(f"file '{s.as_posix()}'\n" for s in segs))
    mp4 = OUT / "pockit_kinetic_ad_v3_1920x1080_60fps.mp4"
    subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", str(lst),
                    "-i", str(wav), "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k",
                    "-shortest", "-movflags", "+faststart", str(mp4)], check=True)
    with sync_playwright() as p:
        b, page = open_page(p)
        page.evaluate(f"renderAt({DUR - 0.5})")
        page.screenshot(path=str(OUT / "pockit_kinetic_ad_poster.png"))
        b.close()
    print("wrote", mp4)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--stills", nargs="*", type=float)
    a = ap.parse_args()
    if a.stills is not None:
        (OUT / "previews").mkdir(exist_ok=True)
        stills(a.stills)
    else:
        full()
