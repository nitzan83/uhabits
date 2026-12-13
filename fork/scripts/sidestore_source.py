#!/usr/bin/env python3
"""Build an AltStore/SideStore source.json. Versions are newest first."""

import argparse
import json
from pathlib import Path


def version_entry(
    version: str,
    date: str,
    download_url: str,
    size: int,
    min_os: str,
    description: str,
) -> dict:
    return {
        "version": version,
        "date": date,
        "localizedDescription": description,
        "downloadURL": download_url,
        "size": size,
        "minOSVersion": min_os,
    }


def build_source(
    versions: list,
    icon_url: str,
    website: str,
) -> dict:
    ordered = sorted(versions, key=lambda item: item["version"], reverse=True)
    return {
        "name": "Loop Habits (iOS port)",
        "subtitle": "Unofficial iOS port of Loop Habit Tracker",
        "description": (
            "A native iOS port of Loop Habit Tracker. "
            "GPL-3.0. Not affiliated with the upstream Android app."
        ),
        "iconURL": icon_url,
        "website": website,
        "tintColor": "3D7EFF",
        "apps": [
            {
                "name": "Loop Habits (iOS port)",
                "bundleIdentifier": "io.github.nitzan83.loophabits",
                "developerName": "Nitzan Shulman",
                "subtitle": "Habit tracker",
                "localizedDescription": (
                    "Unofficial iOS port of Loop Habit Tracker (GPL-3.0). "
                    "Source for this build is linked from the website."
                ),
                "iconURL": icon_url,
                "tintColor": "3D7EFF",
                "versions": ordered,
            }
        ],
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", required=True)
    parser.add_argument("--date", required=True)
    parser.add_argument("--download-url", required=True)
    parser.add_argument("--size", type=int, required=True)
    parser.add_argument("--min-os", default="17.0")
    parser.add_argument("--icon-url", required=True)
    parser.add_argument("--website", required=True)
    parser.add_argument("--description", default="Phase 0 shell build.")
    parser.add_argument("--previous", help="Existing source.json to prepend to")
    parser.add_argument("--output", required=True)
    args = parser.parse_args()

    versions = [
        version_entry(
            args.version,
            args.date,
            args.download_url,
            args.size,
            args.min_os,
            args.description,
        )
    ]
    if args.previous and Path(args.previous).is_file():
        previous = json.loads(Path(args.previous).read_text())
        for app in previous.get("apps", []):
            if app.get("bundleIdentifier") == "io.github.nitzan83.loophabits":
                for old in app.get("versions", []):
                    if old.get("version") != args.version:
                        versions.append(old)
    source = build_source(versions, args.icon_url, args.website)
    Path(args.output).write_text(json.dumps(source, indent=2) + "\n")
    print(f"wrote {args.output} versions={len(source['apps'][0]['versions'])}")


if __name__ == "__main__":
    main()
