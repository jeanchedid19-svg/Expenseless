#!/usr/bin/env python3
"""
Automatically synchronizes docs/release-data.js with RELEASE_NOTES.md,
app/build.gradle.kts, and recent git release history.

Run manually or from CI/release workflows:
    python scripts/update_docs.py
"""

from __future__ import annotations

import datetime as dt
import json
import re
import subprocess
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parent.parent
RELEASE_NOTES_PATH = ROOT_DIR / "RELEASE_NOTES.md"
BUILD_GRADLE_PATH = ROOT_DIR / "app" / "build.gradle.kts"
DOCS_DATA_PATH = ROOT_DIR / "docs" / "release-data.js"


def parse_gradle_version() -> tuple[str, int | None]:
    if not BUILD_GRADLE_PATH.exists():
        return ("unknown", None)
    text = BUILD_GRADLE_PATH.read_text(encoding="utf-8")
    name_match = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    code_match = re.search(r"versionCode\s*=\s*(\d+)", text)
    version_name = name_match.group(1) if name_match else "unknown"
    version_code = int(code_match.group(1)) if code_match else None
    return (version_name, version_code)


def parse_release_notes(fallback_version: str) -> dict:
    if not RELEASE_NOTES_PATH.exists():
        return {
            "version": fallback_version,
            "title": f"Expenseless v{fallback_version}",
            "sections": [],
            "highlights": [],
        }

    raw = RELEASE_NOTES_PATH.read_text(encoding="utf-8").strip()
    lines = raw.splitlines()

    version = fallback_version
    title = f"Expenseless v{fallback_version}"
    sections: list[dict] = []
    current_section: dict | None = None

    for line in lines:
        stripped = line.strip()
        if not stripped:
            continue

        if stripped.startswith("# "):
            heading = stripped[2:].strip()
            title = heading
            ver_match = re.search(r"v(\d+\.\d+\.\d+(?:-[A-Za-z0-9.]+)?)", heading)
            if ver_match:
                version = ver_match.group(1)
            continue

        if stripped.startswith("## "):
            current_section = {"heading": stripped[3:].strip(), "items": []}
            sections.append(current_section)
            continue

        if stripped.startswith("- "):
            item_text = stripped[2:].strip()
            if current_section is None:
                current_section = {"heading": "Highlights", "items": []}
                sections.append(current_section)
            # Detect indented sub-bullets vs top-level bullets
            is_sub = line.startswith("  -") or line.startswith("\t-")
            if is_sub and current_section["items"]:
                current_section["items"][-1]["subitems"].append(clean_markdown(item_text))
            else:
                current_section["items"].append(
                    {"text": clean_markdown(item_text), "subitems": []}
                )

    highlights: list[str] = []
    for sec in sections:
        for item in sec["items"]:
            highlights.append(item["text"])
            if len(highlights) >= 5:
                break
        if len(highlights) >= 5:
            break

    return {
        "version": version,
        "title": title,
        "sections": sections,
        "highlights": highlights,
    }


def clean_markdown(text: str) -> str:
    # Keep readable plain text with minimal formatting markers stripped cleanly
    text = re.sub(r"\*\*([^*]+)\*\*", r"\1", text)
    text = re.sub(r"\*([^*]+)\*", r"\1", text)
    text = re.sub(r"`([^`]+)`", r"\1", text)
    return text.strip()


def load_existing_releases() -> list[dict]:
    if not DOCS_DATA_PATH.exists():
        return []
    content = DOCS_DATA_PATH.read_text(encoding="utf-8")
    match = re.search(r"window\.EXPENSELESS_DOCS_DATA\s*=\s*(\{.*\});?\s*$", content, re.S)
    if not match:
        return []
    try:
        data = json.loads(match.group(1))
        releases = data.get("releases", [])
        return releases if isinstance(releases, list) else []
    except json.JSONDecodeError:
        return []


def get_git_release_date(version: str) -> str:
    try:
        out = subprocess.check_output(
            ["git", "log", "-1", "--format=%cs", f"--grep=Release v{version}"],
            cwd=ROOT_DIR,
            stderr=subprocess.DEVNULL,
            text=True,
        ).strip()
        if out:
            return out
    except Exception:
        pass
    return dt.date.today().isoformat()


def seed_historical_releases() -> list[dict]:
    return [
        {
            "version": "2.9.1",
            "date": "2026-04-01",
            "title": "Expenseless v2.9.1 — Financial Brief Rolling 7-Day Window",
            "apk": "Expenseless-v2.9.1.apk",
            "highlights": [
                "Expanded Google Drive Expenseless_Finance_Brief.md with a full rolling 7-day confirmed transaction window.",
            ],
            "sections": [],
        },
        {
            "version": "2.9.0",
            "date": "2026-03-28",
            "title": "Expenseless v2.9.0 — Portfolio Depth, 1-Tap DCA & Privacy Mode",
            "apk": "Expenseless-v2.9.0.apk",
            "highlights": [
                "Target allocation & drift alerts with surplus DCA split recommendations and atomic 1-Tap DCA execution.",
                "Livret A / LDDS quinzaine YTD accrued interest estimator.",
                "Discreet / Privacy Blur Mode with top-bar eye toggle and auto-hide on launch.",
                "Android CI workflow and automated GitHub Releases.",
            ],
            "sections": [],
        },
        {
            "version": "2.8.2",
            "date": "2026-03-20",
            "title": "Expenseless v2.8.2 — Smooth Swipeable Navigation",
            "apk": "Expenseless-v2.8.2.apk",
            "highlights": [
                "HorizontalPager synced with the Liquid Glass floating bottom navigation bar.",
                "Gradle wrapper & project documentation updates.",
            ],
            "sections": [],
        },
    ]


def main() -> None:
    gradle_version, gradle_code = parse_gradle_version()
    latest = parse_release_notes(gradle_version)
    latest_version = latest["version"]
    release_date = get_git_release_date(latest_version)

    existing_releases = load_existing_releases()
    if not existing_releases:
        existing_releases = seed_historical_releases()

    latest_entry = {
        "version": latest_version,
        "date": release_date,
        "title": latest["title"],
        "apk": f"Expenseless-v{latest_version}.apk",
        "highlights": latest["highlights"],
        "sections": latest["sections"],
    }

    # Replace existing entry for same version or prepend new one
    merged_releases = [latest_entry] + [
        rel for rel in existing_releases if rel.get("version") != latest_version
    ]

    payload = {
        "generatedAt": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "latestVersion": latest_version,
        "gradleVersionName": gradle_version,
        "gradleVersionCode": gradle_code,
        "repoUrl": "https://github.com/jeanchedid19-svg/Expenseless",
        "releasesUrl": "https://github.com/jeanchedid19-svg/Expenseless/releases",
        "latest": latest_entry,
        "releases": merged_releases[:12],
    }

    DOCS_DATA_PATH.parent.mkdir(parents=True, exist_ok=True)
    js_output = (
        "// Auto-generated by scripts/update_docs.py — do not edit manually.\n"
        f"window.EXPENSELESS_DOCS_DATA = {json.dumps(payload, indent=2, ensure_ascii=False)};\n"
    )
    DOCS_DATA_PATH.write_text(js_output, encoding="utf-8")
    print(f"Updated {DOCS_DATA_PATH} for v{latest_version} ({len(merged_releases)} releases).")


if __name__ == "__main__":
    main()
