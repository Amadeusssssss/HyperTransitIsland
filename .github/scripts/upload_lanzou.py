#!/usr/bin/env python3
"""Upload a built release APK to Lanzou Cloud using Cookie-first auth with password refresh & Secret sync."""

from __future__ import annotations

import logging
import os
import subprocess
import sys
import time

from lanzou.api import LanZouCloud
from requests_toolbelt import MultipartEncoder


def _save_cookie_to_github_secrets(ylogin: str, phpdisk_info: str) -> None:
    token = os.environ.get("GH_SECRETS_TOKEN", "").strip()
    repo = os.environ.get("GITHUB_REPOSITORY", "").strip()
    if not token or not repo:
        print("GH_SECRETS_TOKEN not configured; skipping GitHub Secrets cookie sync.")
        return

    env = {**os.environ, "GH_TOKEN": token}
    for name, value in (("LANZOU_YLOGIN", ylogin), ("LANZOU_PHPDISK_INFO", phpdisk_info)):
        proc = subprocess.run(
            ["gh", "secret", "set", name, "-R", repo, "--body", value],
            env=env,
            check=False,
            stdout=subprocess.DEVNULL,
            stderr=subprocess.PIPE,
            text=True,
        )
        if proc.returncode != 0:
            err = (proc.stderr or "").strip() or f"exit {proc.returncode}"
            print(f"Warning: failed to update secret {name}: {err}")
            return
    print("Synced refreshed Lanzou cookie back to GitHub Secrets.")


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
        print(f"Cookie login failed (code={code}); refreshing cookie via username/password...")

    if username and password:
        code = client.login(username, password)
        if code != LanZouCloud.SUCCESS:
            print(f"Error: Lanzou password login failed (code={code}).", file=sys.stderr)
            return False
        print("Password login succeeded; extracting refreshed cookie...")
        fresh = client.get_cookie() or {}
        new_ylogin = str(fresh.get("ylogin", "")).strip()
        new_phpdisk = str(fresh.get("phpdisk_info", "")).strip()
        if new_ylogin and new_phpdisk:
            _save_cookie_to_github_secrets(new_ylogin, new_phpdisk)
            client.login_by_cookie({"ylogin": new_ylogin, "phpdisk_info": new_phpdisk})
        return True

    print("Error: cookie login failed and no username/password fallback provided.", file=sys.stderr)
    return False


def _upload_via_html5up(client: LanZouCloud, apk_path: str, folder_id: int) -> tuple[bool, str]:
    filename = os.path.basename(apk_path)
    endpoints = ("https://up.woozooo.com/html5up.php", "https://pc.woozooo.com/html5up.php")
    last_err = ""
    for url in endpoints:
        try:
            with open(apk_path, "rb") as f:
                encoder = MultipartEncoder(
                    fields={
                        "task": "1",
                        "vie": "2",
                        "ve": "2",
                        "id": "WU_FILE_0",
                        "folder_id_bb_n": str(folder_id),
                        "name": filename,
                        "upload_file": (filename, f, "application/octet-stream"),
                    }
                )
                headers = dict(getattr(client, "_headers", {}))
                headers["Content-Type"] = encoder.content_type
                headers["Referer"] = "https://pc.woozooo.com/mydisk.php"
                headers["Origin"] = "https://pc.woozooo.com"
                resp = client._session.post(url, data=encoder, headers=headers, timeout=300, verify=False)
            if resp.status_code != 200:
                last_err = f"{url} HTTP {resp.status_code}"
                continue
            payload = resp.json()
            if payload.get("zt") == 1:
                return True, f"uploaded via {url}"
            last_err = f"{url} zt={payload.get('zt')} body={resp.text[:200]}"
        except Exception as exc:
            last_err = f"{url} {type(exc).__name__}: {exc}"
    return False, last_err


def main() -> int:
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(name)s: %(message)s")
    apk_path = os.environ.get("APK_PATH", "").strip()
    if not apk_path or not os.path.isfile(apk_path):
        print(f"Error: APK file not found at '{apk_path}'.", file=sys.stderr)
        return 1

    client = LanZouCloud()
    client._timeout = 60
    if hasattr(client, "_http") and hasattr(client._http, "timeout"):
        client._http.timeout = 60
    if not _login(client):
        return 1

    folder_id = _resolve_folder_id(client)
    filename = os.path.basename(apk_path)

    def _exists_in_folder() -> bool:
        existing = client.get_file_list(folder_id) or []
        for item in existing:
            name = getattr(item, "name", None) or (item.get("name") if isinstance(item, dict) else None)
            if name == filename:
                return True
        return False

    if _exists_in_folder():
        print(f"File '{filename}' already exists in folder_id={folder_id}; skipping upload.")
        return 0

    for attempt in range(1, 4):
        print(f"Uploading {filename} to folder_id={folder_id} via html5up.php (attempt {attempt}/3)...")
        ok, detail = _upload_via_html5up(client, apk_path, folder_id)
        if ok:
            print(f"Lanzou Cloud upload succeeded ({detail}).")
            return 0
        print(f"Attempt {attempt}/3 failed ({detail}).", file=sys.stderr)
        if attempt < 3:
            time.sleep(5 * attempt)
            if _exists_in_folder():
                print(f"File '{filename}' appeared in folder_id={folder_id} after retry wait; treating as success.")
                return 0

    print("Error: upload failed after 3 attempts.", file=sys.stderr)
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
