"""Render the Pockit group-split ad (1080x1920, 30 fps, 135 s).

    python src/render.py --stills 3 12.5 50     # preview PNGs into previews/
    python src/render.py --sheet                 # storyboard.jpg (contact sheet)
    python src/render.py                         # full render: audio + 4 parallel Edge workers + encode

Needs: playwright (uses installed Microsoft Edge), imageio-ffmpeg, numpy, pillow.
"""
import argparse, json, pathlib, re, subprocess, sys
from concurrent.futures import ProcessPoolExecutor
from playwright.sync_api import sync_playwright
import imageio_ffmpeg

HERE = pathlib.Path(__file__).resolve().parent
OUT = HERE.parent
FPS, DUR, W, H = 30, 135, 1080, 1920
NAME = "pockit_group_split_ad"
FF = imageio_ffmpeg.get_ffmpeg_exe()


def open_page(p):
    b = p.chromium.launch(channel="msedge")
    pg = b.new_page(viewport={"width": W, "height": H}, device_scale_factor=1)
    errs = []
    pg.on("pageerror", lambda e: errs.append(str(e)))
    pg.goto((HERE / "index.html").as_uri())
    pg.wait_for_function("window.__ready === true")
    pg.wait_for_timeout(400)
    return b, pg, errs


def stills(times):
    (OUT / "previews").mkdir(exist_ok=True)
    with sync_playwright() as p:
        b, pg, errs = open_page(p)
        for t in times:
            pg.evaluate(f"renderAt({t})")
            pg.screenshot(path=str(OUT / "previews" / f"t{t:06.2f}.png"))
        b.close()
    if errs:
        print("PAGE ERRORS:", *errs[:5], sep="\n")


def sheet():
    from PIL import Image
    times = [2, 5.6, 12.6, 15.8, 18.2, 20.6, 24.2, 29.5, 36.4, 41.8, 50, 55, 62.3, 66.9, 71.5, 78.9, 82.7, 86.5,
             100.4, 102.4, 105.2, 107.8, 116, 119.8, 122.4, 127, 131.5]
    stills(times)
    tw, th, cols = 270, 480, 9
    rows = (len(times) + cols - 1) // cols
    sh = Image.new("RGB", (cols * tw + (cols + 1) * 10, rows * th + (rows + 1) * 10), "#111")
    for i, t in enumerate(times):
        im = Image.open(OUT / "previews" / f"t{t:06.2f}.png").convert("RGB").resize((tw, th), Image.LANCZOS)
        sh.paste(im, (10 + (i % cols) * (tw + 10), 10 + (i // cols) * (th + 10)))
    sh.save(OUT / "storyboard.jpg", quality=88)
    print("wrote storyboard.jpg")


def worker(args):
    idx, f0, f1 = args
    seg = OUT / "build" / f"seg{idx}.mp4"
    cmd = [FF, "-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", str(FPS), "-c:v", "mjpeg", "-i", "-",
           "-c:v", "libx264", "-preset", "medium", "-crf", "14", "-pix_fmt", "yuv420p", str(seg)]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    with sync_playwright() as p:
        b, pg, errs = open_page(p)
        for i in range(f0, f1):
            pg.evaluate(f"renderAt({i / FPS})")
            proc.stdin.write(pg.screenshot(type="jpeg", quality=95))
            if (i - f0) % 300 == 0:
                print(f"[w{idx}] {i - f0}/{f1 - f0}", flush=True)
        b.close()
    proc.stdin.close(); proc.wait()
    return str(seg), errs[:3]


def full(workers=4):
    sys.path.insert(0, str(HERE))
    import audio
    (OUT / "build").mkdir(exist_ok=True)
    mix = audio.build(OUT / "audio")
    n = FPS * DUR
    step = (n + workers - 1) // workers
    jobs = [(k, k * step, min(n, (k + 1) * step)) for k in range(workers)]
    with ProcessPoolExecutor(workers) as ex:
        res = list(ex.map(worker, jobs))
    for s, e in res:
        if e:
            print("PAGE ERRORS", s, e)
    lst = OUT / "build" / "list.txt"
    lst.write_text("".join(f"file '{pathlib.Path(s).as_posix()}'\n" for s, _ in res))
    raw = OUT / "build" / "video.mp4"
    subprocess.run([FF, "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", str(lst), "-c", "copy", str(raw)], check=True)
    # two-pass loudness normalisation to -16 LUFS
    r = subprocess.run([FF, "-hide_banner", "-i", str(mix), "-af", "loudnorm=I=-16:TP=-1.5:LRA=11:print_format=json", "-f", "null", "-"],
                       capture_output=True, text=True)
    m = json.loads(re.search(r"\{[^{}]*\"input_i\"[^{}]*\}", r.stderr).group(0))
    ln = (f"loudnorm=I=-16:TP=-1.5:LRA=11:measured_I={m['input_i']}:measured_TP={m['input_tp']}:"
          f"measured_LRA={m['input_lra']}:measured_thresh={m['input_thresh']}:offset={m['target_offset']}:linear=true")
    final = OUT / f"{NAME}_1080x1920.mp4"
    subprocess.run([FF, "-y", "-loglevel", "error", "-i", str(raw), "-i", str(mix), "-map", "0:v", "-map", "1:a",
                    "-c:v", "libx264", "-preset", "slow", "-b:v", "8M", "-maxrate", "10M", "-bufsize", "16M",
                    "-pix_fmt", "yuv420p", "-profile:v", "high", "-af", ln + ",aresample=48000", "-c:a", "aac", "-b:a", "192k",
                    "-shortest", "-movflags", "+faststart", str(final)], check=True)
    prev = OUT / f"{NAME}_preview_720p.mp4"
    subprocess.run([FF, "-y", "-loglevel", "error", "-i", str(final), "-vf", "scale=720:1280", "-c:v", "libx264", "-preset", "medium",
                    "-crf", "24", "-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart", str(prev)], check=True)
    print("wrote", final, prev)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--stills", nargs="*", type=float)
    ap.add_argument("--sheet", action="store_true")
    a = ap.parse_args()
    if a.stills is not None:
        stills(a.stills)
    elif a.sheet:
        sheet()
    else:
        full()
