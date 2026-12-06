"""Publishes the bundled app_update_config_v2 asset to Firebase Remote Config.

Usage: push_remote_config.py [--validate-only] [--allow-min-raise]

Reads the service account key from FIREBASE_SERVICE_ACCOUNT_JSON. Changes only the
app_update_config_v2 parameter: the template is read with its ETag and written back with If-Match,
so the other keys and a concurrent console edit are never overwritten.

A raised minVersionCode is skipped (with a warning) while app versions that block before Google
Play offers the update can still be affected; publish it with --allow-min-raise once the release is
live on Play.
"""

import argparse
import json
import os
import sys
from pathlib import Path

import requests
from google.auth.transport.requests import Request
from google.oauth2 import service_account

KEY = "app_update_config_v2"
ASSET = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "config_app_update_v2.json"
SCOPES = ["https://www.googleapis.com/auth/firebase.remoteconfig"]
API = "https://firebaseremoteconfig.googleapis.com/v1/projects/{project}/remoteConfig"
CHANNELS = ("stable", "alpha")

# The first version code whose required-update screen waits until Play offers the update (3.4.4).
# Older versions block as soon as minVersionCode rises, even while the release is in Play review.
PLAY_AWARE_VERSION_CODE = 3040400


def summary(text):
    print(text)
    path = os.environ.get("GITHUB_STEP_SUMMARY")
    if path:
        with open(path, "a", encoding="utf-8") as f:
            f.write(text + "\n\n")


def load_asset():
    config = json.loads(ASSET.read_text(encoding="utf-8"))
    if not isinstance(config.get("stable"), dict):
        sys.exit(f"{ASSET.name} has no stable channel")
    for name in CHANNELS:
        channel = config.get(name)
        if channel is None:
            continue
        for field in ("latestVersionCode", "minVersionCode"):
            if not isinstance(channel.get(field), int):
                sys.exit(f"{ASSET.name}: {name}.{field} must be an integer")
    return config


def find_parameter(template):
    if KEY in template.get("parameters", {}):
        return template["parameters"][KEY]
    for group in template.get("parameterGroups", {}).values():
        if KEY in group.get("parameters", {}):
            return group["parameters"][KEY]
    sys.exit(f"Remote Config has no {KEY} parameter; create it in the console first")


def min_codes(config):
    return {name: (config.get(name) or {}).get("minVersionCode", 0) for name in CHANNELS}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--validate-only", action="store_true", help="check the change without publishing it")
    parser.add_argument("--allow-min-raise", action="store_true", help="publish a raised minVersionCode")
    args = parser.parse_args()

    raw = os.environ.get("FIREBASE_SERVICE_ACCOUNT_JSON", "")
    if not raw:
        sys.exit("FIREBASE_SERVICE_ACCOUNT_JSON is not set")
    info = json.loads(raw)
    credentials = service_account.Credentials.from_service_account_info(info, scopes=SCOPES)
    credentials.refresh(Request())
    url = API.format(project=info["project_id"])
    headers = {"Authorization": f"Bearer {credentials.token}"}

    response = requests.get(url, headers=headers, timeout=30)
    response.raise_for_status()
    etag = response.headers["ETag"]
    template = response.json()

    parameter = find_parameter(template)
    new = load_asset()
    current_value = (parameter.get("defaultValue") or {}).get("value")
    current = json.loads(current_value) if current_value else {}

    if current == new:
        summary(f"Remote Config `{KEY}` already matches the bundled asset, nothing to publish.")
        return

    old_min, new_min = min_codes(current), min_codes(new)
    raised = [name for name in CHANNELS if new_min[name] > old_min[name]]
    exposed = any(old_min[name] < PLAY_AWARE_VERSION_CODE for name in raised)
    if raised and exposed and not args.allow_min_raise:
        print(f"::warning::{KEY} raises minVersionCode ({', '.join(raised)}); not published")
        summary(
            f"**Remote Config `{KEY}` not published:** it raises `minVersionCode` for "
            f"{', '.join(raised)}, and app versions before {PLAY_AWARE_VERSION_CODE} would be blocked "
            "before Google Play offers the update. Once the release is live on Play, run the "
            "Remote Config workflow (`gh workflow run remote-config.yml --ref master`)."
        )
        return

    if parameter.get("conditionalValues"):
        print(f"::warning::{KEY} has conditional values in the console; only the default value is updated")

    parameter["defaultValue"] = {"value": json.dumps(new, separators=(",", ":"))}
    put_url = url + ("?validateOnly=true" if args.validate_only else "")
    response = requests.put(
        put_url,
        headers={**headers, "If-Match": etag, "Content-Type": "application/json; UTF-8"},
        data=json.dumps(template),
        timeout=30,
    )
    if response.status_code == 412:
        sys.exit("Remote Config changed while publishing; run the workflow again")
    response.raise_for_status()

    if args.validate_only:
        summary(f"Remote Config `{KEY}` change validated (not published):\n\n```json\n{json.dumps(new, indent=2)}\n```")
    else:
        version = response.json().get("version", {}).get("versionNumber", "?")
        summary(
            f"Remote Config `{KEY}` published as template version {version}:\n\n"
            f"```json\n{json.dumps(new, indent=2)}\n```"
        )


if __name__ == "__main__":
    main()
