# /// script
# requires-python = ">=3.10"
# dependencies = [
#   "google-api-python-client>=2.150",
#   "google-auth>=2.35",
# ]
# ///
"""Pockit Google Play Developer API helper.

Run with uv (installs deps into a throwaway env, nothing global):
    uv run tools/play/play.py <command> [options]

Credentials: a service-account JSON key, read from $PLAY_SA_KEY or
tools/play/.secrets/play-sa.json (gitignored). The key is never printed.

Read-only commands (safe):
    whoami                 show which service account is in use (email only)
    tracks                 list tracks and their releases
    subs                   list subscriptions + base plans
    products               list one-time in-app products
    reviews [--max N]      recent reviews (Play only returns the last ~7 days with text)

Write commands (DRY RUN unless --execute is passed; only run after Shivam approves):
    upload --aab PATH --track internal [--status draft|completed] [--notes "..."]
    promote --version-code N --track production [--status draft|completed|inProgress] [--fraction 0.1]
    reply --review-id ID --text "..."
"""
from __future__ import annotations

import argparse
import json
import os
import sys
from pathlib import Path

PACKAGE = "com.invatech.pockit"
SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]
DEFAULT_KEY = Path(__file__).resolve().parent / ".secrets" / "play-sa.json"


def _key_path() -> Path:
    p = Path(os.environ.get("PLAY_SA_KEY", DEFAULT_KEY))
    if not p.is_file():
        sys.exit(f"No service-account key found at {p}. Set PLAY_SA_KEY or place the key there.")
    return p


def _service():
    from google.oauth2 import service_account
    from googleapiclient.discovery import build

    creds = service_account.Credentials.from_service_account_file(str(_key_path()), scopes=SCOPES)
    return build("androidpublisher", "v3", credentials=creds, cache_discovery=False), creds


def _out(obj) -> None:
    print(json.dumps(obj, indent=2, ensure_ascii=False))


# ---------- read-only ----------

def cmd_whoami(_a) -> None:
    data = json.loads(_key_path().read_text(encoding="utf-8"))
    print(f"service account: {data.get('client_email')}\nproject: {data.get('project_id')}\npackage: {PACKAGE}")


def cmd_tracks(_a) -> None:
    svc, _ = _service()
    edit = svc.edits().insert(packageName=PACKAGE, body={}).execute()
    try:
        tracks = svc.edits().tracks().list(packageName=PACKAGE, editId=edit["id"]).execute()
        for t in tracks.get("tracks", []):
            print(f"\n[{t['track']}]")
            for r in t.get("releases", []):
                frac = f" {r['userFraction']:.0%}" if "userFraction" in r else ""
                print(f"  {r.get('status')}{frac}  versionCodes={r.get('versionCodes')}  name={r.get('name')}")
    finally:
        svc.edits().delete(packageName=PACKAGE, editId=edit["id"]).execute()


def cmd_subs(_a) -> None:
    svc, _ = _service()
    res = svc.monetization().subscriptions().list(packageName=PACKAGE).execute()
    for s in res.get("subscriptions", []):
        print(f"\n{s['productId']}")
        for bp in s.get("basePlans", []):
            print(f"  base plan {bp['basePlanId']}: {bp.get('state')}")


def cmd_products(_a) -> None:
    svc, _ = _service()
    res = svc.inappproducts().list(packageName=PACKAGE).execute()
    for p in res.get("inappproduct", []):
        print(f"{p['sku']}  {p.get('status')}  {p.get('purchaseType')}")


def cmd_reviews(a) -> None:
    svc, _ = _service()
    res = svc.reviews().list(packageName=PACKAGE, maxResults=a.max).execute()
    for r in res.get("reviews", []):
        c = r["comments"][0]["userComment"]
        replied = any("developerComment" in x for x in r["comments"])
        text = c.get("text", "").strip().replace("\n", " ")
        print(f"\n{r['reviewId']}  {c.get('starRating')}*  v{c.get('appVersionName')}  replied={replied}\n  {text}")


# ---------- write (gated) ----------

def _gate(a, plan: dict) -> bool:
    print("PLANNED WRITE ACTION:")
    _out(plan)
    if not a.execute:
        print("\nDry run only. Re-run with --execute after Shivam approves.")
        return False
    return True


def _release_body(a, codes: list[str]) -> dict:
    rel = {"versionCodes": codes, "status": a.status}
    if a.status == "inProgress":
        rel["userFraction"] = a.fraction
    if getattr(a, "notes", None):
        rel["releaseNotes"] = [{"language": "en-US", "text": a.notes}]
    return {"track": a.track, "releases": [rel]}


def cmd_upload(a) -> None:
    aab = Path(a.aab)
    if not aab.is_file():
        sys.exit(f"AAB not found: {aab}")
    plan = {"action": "upload bundle + set track", "aab": str(aab), "size_mb": round(aab.stat().st_size / 1e6, 1),
            "track": a.track, "status": a.status}
    if not _gate(a, plan):
        return
    from googleapiclient.http import MediaFileUpload

    svc, _ = _service()
    edit = svc.edits().insert(packageName=PACKAGE, body={}).execute()
    eid = edit["id"]
    try:
        media = MediaFileUpload(str(aab), mimetype="application/octet-stream", resumable=True)
        bundle = svc.edits().bundles().upload(packageName=PACKAGE, editId=eid, media_body=media).execute()
        code = str(bundle["versionCode"])
        svc.edits().tracks().update(packageName=PACKAGE, editId=eid, track=a.track,
                                    body=_release_body(a, [code])).execute()
        svc.edits().commit(packageName=PACKAGE, editId=eid).execute()
        print(f"Committed versionCode {code} to {a.track} ({a.status}).")
    except Exception:
        svc.edits().delete(packageName=PACKAGE, editId=eid).execute()
        raise


def cmd_promote(a) -> None:
    plan = {"action": "set track release", "versionCode": a.version_code, "track": a.track, "status": a.status}
    if a.status == "inProgress":
        plan["userFraction"] = a.fraction
    if not _gate(a, plan):
        return
    svc, _ = _service()
    edit = svc.edits().insert(packageName=PACKAGE, body={}).execute()
    eid = edit["id"]
    try:
        svc.edits().tracks().update(packageName=PACKAGE, editId=eid, track=a.track,
                                    body=_release_body(a, [str(a.version_code)])).execute()
        svc.edits().commit(packageName=PACKAGE, editId=eid).execute()
        print(f"Committed versionCode {a.version_code} to {a.track} ({a.status}).")
    except Exception:
        svc.edits().delete(packageName=PACKAGE, editId=eid).execute()
        raise


def cmd_reply(a) -> None:
    if not _gate(a, {"action": "reply to review", "reviewId": a.review_id, "text": a.text}):
        return
    svc, _ = _service()
    svc.reviews().reply(packageName=PACKAGE, reviewId=a.review_id, body={"replyText": a.text}).execute()
    print("Reply posted.")


def main() -> None:
    p = argparse.ArgumentParser(description="Pockit Play Developer API helper")
    sub = p.add_subparsers(dest="cmd", required=True)
    for name in ("whoami", "tracks", "subs", "products"):
        sub.add_parser(name)
    r = sub.add_parser("reviews"); r.add_argument("--max", type=int, default=20)

    def writes(sp):
        sp.add_argument("--execute", action="store_true", help="actually perform the write")
        return sp

    tracks = ("internal", "alpha", "beta", "production")
    statuses = ("draft", "completed", "inProgress", "halted")
    u = writes(sub.add_parser("upload"))
    u.add_argument("--aab", default="app/release/app-release.aab")
    u.add_argument("--track", choices=tracks, default="internal")
    u.add_argument("--status", choices=statuses, default="draft")
    u.add_argument("--fraction", type=float, default=0.1)
    u.add_argument("--notes")
    pr = writes(sub.add_parser("promote"))
    pr.add_argument("--version-code", type=int, required=True)
    pr.add_argument("--track", choices=tracks, required=True)
    pr.add_argument("--status", choices=statuses, default="draft")
    pr.add_argument("--fraction", type=float, default=0.1)
    pr.add_argument("--notes")
    rp = writes(sub.add_parser("reply"))
    rp.add_argument("--review-id", required=True)
    rp.add_argument("--text", required=True)

    a = p.parse_args()
    {"whoami": cmd_whoami, "tracks": cmd_tracks, "subs": cmd_subs, "products": cmd_products,
     "reviews": cmd_reviews, "upload": cmd_upload, "promote": cmd_promote, "reply": cmd_reply}[a.cmd](a)


if __name__ == "__main__":
    main()
