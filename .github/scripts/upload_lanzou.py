#!/usr/bin/env python3
"""Upload a built release APK to Lanzou Cloud using Cookie-first auth with password fallback."""

from __future__ import annotations

import os
import sys

from lanzou.api import LanZouCloud


def _resolve_folder_id(client: LanZouCloud) -> int:
    raw_id = os.environ.get("LANZOU_FOLDER_ID", "").strip()
    if raw_id:
        try:
            return int(raw_id)
        except ValueError:
            print(f"Warning: invalid LANZOU_FOLDER_ID '{raw_id}'; falling back to root (-1).")

    folder_name = os.environ.get("LANZOU_FOLDER_NAME", "").strip()
    if folder_name:
        dirs = client.get_dir_list(-1)
        for item in dirs or []:
            name = getattr(item, "name", None) or (item.get("name") if isinstance(item, dict) else None)
            fid = getattr(item, "id", None) or (item.get("id") if isinstance(item, dict) else None)
            if name == folder_name and fid is not None:
                return int(fid)
        print(f"Warning: folder '{folder_name}' not found in root; uploading to root (-1).")

    return -1


def _login(client: LanZouCloud) -> bool:
    ylogin = os.environ.get("LANZOU_YLOGIN", "").strip()
    phpdisk_info = os.environ.get("LANZOU_PHPDISK_INFO", "").strip()
    username = os.environ.get("LANZOU_USERNAME", "").strip()
    password = os.environ.get("LANZOU_PASSWORD", "").strip()

    if not ((ylogin and phpdisk_info) or (username and password)):
        print("Lanzou credentials not configured; skipping upload.")
        sys.exit(0)

    if ylogin and phpdisk_info:
        code = client.login_by_cookie({"ylogin": ylogin, "phpdisk_info": phpdisk_info})
        if code == LanZouCloud.SUCCESS:
            print("Logged in to Lanzou Cloud via cookie.")
            return True
        print(f"Cookie login failed (code={code}); trying username/password if available...")

    if username and password:
        code = client.login(username, password)
        if code == LanZouCloud.SUCCESS:
            print("Logged in to Lanzou Cloud via username/password.")
            return True
        print(f"Error: Lanzou password login failed (code={code}).", file=sys.stderr)
        return False

    print("Error: cookie login failed and no username/password fallback provided.", file=sys.stderr)
    return False


def main() -> int:
    apk_path = os.environ.get("APK_PATH", "").strip()
    if not apk_path or not os.path.isfile(apk_path):
        print(f"Error: APK file not found at '{apk_path}'.", file=sys.stderr)
        return 1

    client = LanZouCloud()
    if not _login(client):
        return 1

    folder_id = _resolve_folder_id(client)
    print(f"Uploading {os.path.basename(apk_path)} to folder_id={folder_id}...")
    result = client.upload_file(apk_path, folder_id=folder_id)
    code = result[0] if isinstance(result, tuple) else result
    if code != LanZouCloud.SUCCESS:
        print(f"Error: upload failed (result={result}).", file=sys.stderr)
        return 1

    print("Lanzou Cloud upload succeeded.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
