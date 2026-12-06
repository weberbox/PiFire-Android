"""Prints release notes for a version from the bundled app assets.

Usage: release_notes.py <version> [--play]

GitHub release notes by default; with --play, Google Play's "What's new" text (plain text, at most
500 characters, trimmed to whole lines). Fails if the changelog's current entry isn't <version>, so
a release can't go out with the previous release's notes.
"""

import json
import sys
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets"
PIFIRE_DEV_BRANCH = "https://github.com/nebhead/PiFire/tree/development"
PLAY_NOTES_LIMIT = 500


def load(name):
    return json.loads((ASSETS / name).read_text(encoding="utf-8"))


def version_key(version, build):
    parts = [int(p) if p.isdigit() else 0 for p in (version or "0").split(".")]
    return parts + [0] * (3 - len(parts)), int(build) if str(build).isdigit() else 0


def play_notes(logs):
    lines = [f"• {log['text']}" for log in logs]
    kept = []
    for line in lines:
        if len("\n".join(kept + [line])) > PLAY_NOTES_LIMIT:
            break
        kept.append(line)
    if len(kept) < len(lines):
        print(f"::warning::Play release notes trimmed to {len(kept)} of {len(lines)} lines", file=sys.stderr)
    if not kept:
        sys.exit(f"The first changelog line is over Play's {PLAY_NOTES_LIMIT} character limit")
    return "\n".join(kept)


def main():
    version = sys.argv[1]

    current = next((e for e in load("changelog.json")["changelog"] if e.get("current")), None)
    if current is None or current.get("version") != version:
        found = current.get("version") if current else "none"
        sys.exit(f"changelog.json current entry is {found}, expected {version}")

    if "--play" in sys.argv[2:]:
        print(play_notes(current["logs"]))
        return

    # The newest PiFire build any feature is gated on: what this release targets.
    features = load("config_feature_support.json")[0].values()
    target = max(features, key=lambda f: version_key(f["minVersion"], f["minBuild"]))

    rule = min(load("config_server_support_v2.json")["rules"], key=lambda r: r["minAppVersionCode"])
    minimum = rule["minServerInfo"]

    lines = [
        f"This release is targeted at v{target['minVersion']} Build {target['minBuild']}+ of PiFire, "
        f"minimum PiFire version required is v{minimum['version']} Build {minimum['build']}  ",
        "",
    ]
    lines += [f"- {log['text']}" for log in current["logs"]]
    lines += ["", "", f"PiFire Development branch: [here]({PIFIRE_DEV_BRANCH})"]
    print("\n".join(lines))


if __name__ == "__main__":
    main()
