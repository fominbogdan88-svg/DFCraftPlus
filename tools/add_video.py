#!/usr/bin/env python3
"""Bundle a folder of JPEG frames into the mod's video resources.

Usage:
    python3 tools/add_video.py <frames_dir> <clip_id> --category tiktok \
        --title "TikTok #1" [--fps 15]

The frames are stored as <clip_id>.zip inside assets/dfcraft/videos/ and the clip
metadata is merged into assets/dfcraft/videos/index.json, which BundledVideos reads
at client start-up. Existing entries with the same id are replaced.
"""
from __future__ import annotations

import argparse
import json
import sys
import zipfile
from pathlib import Path

VIDEO_DIR = Path("forge-mod/src/main/resources/assets/dfcraft/videos")
INDEX = VIDEO_DIR / "index.json"


def main() -> int:
    parser = argparse.ArgumentParser(description="Add a bundled DFcraft video clip")
    parser.add_argument("frames_dir", type=Path, help="directory with numbered .jpg frames")
    parser.add_argument("clip_id", help="resource id, e.g. tiktok_video_123")
    parser.add_argument("--category", default="tiktok", help="feed category (tiktok, dota, tv, ...)")
    parser.add_argument("--title", default=None, help="human readable title")
    parser.add_argument("--fps", type=int, default=15, help="frame rate of the clip")
    args = parser.parse_args()

    frames = sorted(
        p for p in args.frames_dir.glob("*")
        if p.is_file() and p.suffix.lower() in {".jpg", ".jpeg"}
    )
    if not frames:
        print(f"no JPEG frames in {args.frames_dir}", file=sys.stderr)
        return 1

    VIDEO_DIR.mkdir(parents=True, exist_ok=True)
    archive = VIDEO_DIR / f"{args.clip_id}.zip"
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_STORED) as zf:
        for index, frame in enumerate(frames):
            zf.write(frame, arcname=f"{index:05d}.jpg")

    entry = {
        "id": args.clip_id,
        "category": args.category,
        "title": args.title or args.clip_id,
        "frames": len(frames),
        "fps": max(1, args.fps),
        "durationMs": len(frames) * 1000 // max(1, args.fps),
    }
    entries = []
    if INDEX.exists():
        try:
            entries = json.loads(INDEX.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            entries = []
    entries = [e for e in entries if e.get("id") != args.clip_id]
    entries.append(entry)
    INDEX.write_text(json.dumps(entries, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    print(f"{archive} <- {len(frames)} frames ({entry['durationMs']} ms)")
    print(f"{INDEX}: {len(entries)} clip(s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
