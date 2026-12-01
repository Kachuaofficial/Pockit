from pathlib import Path
import json
import cv2
import numpy as np

VIDEO = Path(r"C:\Users\shiva\Downloads\From Klickpin.com- Natural nature ideas with simple charm and useful ideas for creative people that bring outdoor joy-pin-id-1008454541576181955.mp4")
OUT = Path(r"C:\Users\shiva\Documents\pockit\reference_analysis")
OUT.mkdir(exist_ok=True)

cap = cv2.VideoCapture(str(VIDEO))
fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
count = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
width = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
height = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
duration = count / fps

times = np.linspace(0, max(0, duration - 1 / fps), 20)
thumbs = []
for t in times:
    cap.set(cv2.CAP_PROP_POS_MSEC, float(t * 1000))
    ok, frame = cap.read()
    if not ok:
        continue
    scale = 280 / frame.shape[1]
    thumb = cv2.resize(frame, (280, int(frame.shape[0] * scale)))
    cv2.putText(thumb, f"{t:05.2f}s", (10, 28), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (255, 255, 255), 3, cv2.LINE_AA)
    cv2.putText(thumb, f"{t:05.2f}s", (10, 28), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (20, 20, 20), 1, cv2.LINE_AA)
    thumbs.append(thumb)

cols = 5
rows = (len(thumbs) + cols - 1) // cols
cell_h = max(x.shape[0] for x in thumbs)
sheet = np.full((rows * cell_h, cols * 280, 3), 24, np.uint8)
for i, thumb in enumerate(thumbs):
    y, x = divmod(i, cols)
    sheet[y * cell_h:y * cell_h + thumb.shape[0], x * 280:(x + 1) * 280] = thumb
cv2.imwrite(str(OUT / "contact_sheet.jpg"), sheet)

cap.set(cv2.CAP_PROP_POS_FRAMES, 0)
previous = None
changes = []
index = 0
step = max(1, round(fps / 6))
while True:
    ok, frame = cap.read()
    if not ok:
        break
    if index % step == 0:
        small = cv2.resize(frame, (96, 160))
        gray = cv2.cvtColor(small, cv2.COLOR_BGR2GRAY)
        if previous is not None:
            score = float(np.mean(cv2.absdiff(gray, previous)))
            changes.append((score, index / fps))
        previous = gray
    index += 1
cap.release()

peaks = []
for score, t in sorted(changes, reverse=True):
    if score < 18:
        break
    if all(abs(t - prior_t) > 0.45 for _, prior_t in peaks):
        peaks.append((score, t))
    if len(peaks) == 15:
        break
peaks.sort(key=lambda item: item[1])

report = {
    "file": str(VIDEO),
    "width": width,
    "height": height,
    "fps": fps,
    "frames": count,
    "duration_seconds": duration,
    "probable_visual_changes": [{"time": round(t, 3), "score": round(score, 2)} for score, t in peaks],
    "contact_sheet": str(OUT / "contact_sheet.jpg"),
}
print(json.dumps(report, indent=2))
