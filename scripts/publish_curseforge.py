#!/usr/bin/env python3
"""Upload the built addon jar to its CurseForge project."""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

UPLOAD_URLS = (
    "https://minecraft.curseforge.com/api/projects/{project_id}/upload-file",
    "https://legacy.curseforge.com/api/projects/{project_id}/upload-file",
)
PLACEHOLDER = "Replace this file with the CurseForge changelog"


def read_properties(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip()
    return values


def changelog_text(path: Path) -> str:
    if not path.is_file():
        raise SystemExit("changelog.md is missing.")
    text = path.read_text(encoding="utf-8")
    if PLACEHOLDER in text:
        raise SystemExit("changelog.md is still the placeholder. Write the CurseForge notes for this release first.")
    cleaned = re.sub(r"<!--.*?-->", "", text, flags=re.S).strip()
    if not cleaned:
        raise SystemExit("changelog.md is empty.")
    return cleaned


def jar_path(root: Path, props: dict[str, str]) -> Path:
    name = f"{props['mod_id']}-{props['mod_loader']}-{props['minecraft_version']}-{props['mod_version']}.jar"
    path = root / "build" / "libs" / name
    if not path.is_file():
        raise SystemExit(f"Release jar is missing: {path}")
    return path


def metadata(props: dict[str, str], changelog: str) -> dict:
    minecraft = props["minecraft_version"]
    loader = "Forge" if minecraft == "1.20.1" else "NeoForge"
    environments = ["Client", "Server"]
    relations = [{"slug": "penchant-reforged", "type": "requiredDependency"}]
    if props["mod_id"] == "cinematicpenchant":
        relations.append({"slug": "cinematic-interactions", "type": "requiredDependency"})
    elif props["mod_id"] == "handsonpenchant":
        relations.append({"slug": "diegesis", "type": "requiredDependency"})
    return {
        "changelog": changelog,
        "changelogType": "markdown",
        "releaseType": "release",
        "gameVersionNames": [minecraft, loader, *environments],
        "relations": {"projects": relations},
    }


def encode_multipart(fields: dict[str, str], file_field: str, file_path: Path) -> tuple[bytes, str]:
    boundary = "----PenchantAddonCurseForgeBoundary"
    chunks: list[bytes] = []
    for name, value in fields.items():
        chunks.append(f"--{boundary}\r\n".encode())
        chunks.append(f'Content-Disposition: form-data; name="{name}"\r\n'.encode())
        chunks.append(b"Content-Type: application/json\r\n\r\n")
        chunks.append(value.encode("utf-8"))
        chunks.append(b"\r\n")
    chunks.append(f"--{boundary}\r\n".encode())
    chunks.append(
        f'Content-Disposition: form-data; name="{file_field}"; filename="{file_path.name}"\r\n'.encode()
    )
    chunks.append(b"Content-Type: application/java-archive\r\n\r\n")
    chunks.append(file_path.read_bytes())
    chunks.append(b"\r\n")
    chunks.append(f"--{boundary}--\r\n".encode())
    return b"".join(chunks), boundary


def upload(token: str, project_id: str, jar: Path, payload: dict) -> int:
    body, boundary = encode_multipart({"metadata": json.dumps(payload)}, "file", jar)
    last_error = "CurseForge upload failed."
    for template in UPLOAD_URLS:
        url = template.format(project_id=project_id)
        request = urllib.request.Request(
            url,
            data=body,
            method="POST",
            headers={
                "X-Api-Token": token,
                "Content-Type": f"multipart/form-data; boundary={boundary}",
                "User-Agent": "PenchantAddonRelease/1.0",
            },
        )
        try:
            with urllib.request.urlopen(request) as response:
                raw = response.read().decode("utf-8")
        except urllib.error.HTTPError as error:
            raw = error.read().decode("utf-8", errors="replace")
            last_error = f"{url} returned HTTP {error.code}: {raw}"
            continue
        except urllib.error.URLError as error:
            last_error = f"{url} could not be reached: {error}"
            continue
        try:
            parsed = json.loads(raw)
        except json.JSONDecodeError:
            last_error = f"{url} returned a non-JSON response: {raw}"
            continue
        file_id = parsed.get("id")
        if isinstance(file_id, int):
            print(f"Uploaded {jar.name} to CurseForge as file {file_id}.")
            return file_id
        last_error = f"{url} returned an unexpected response: {raw}"
    raise SystemExit(last_error)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    root = Path(__file__).resolve().parent.parent
    props = read_properties(root / "gradle.properties")
    changelog = changelog_text(root / "changelog.md")
    payload = metadata(props, changelog)

    if args.dry_run:
        print(json.dumps({"project": props["curseforge_project"], "metadata": payload}, indent=2))
        return

    token = os.environ.get("CURSEFORGE_TOKEN", "").strip()
    if not token:
        raise SystemExit("CURSEFORGE_TOKEN is missing.")

    upload(token, props["curseforge_project"], jar_path(root, props), payload)


if __name__ == "__main__":
    try:
        main()
    except KeyError as error:
        raise SystemExit(f"gradle.properties is missing {error}.") from error
