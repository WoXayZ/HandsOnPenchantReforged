#!/usr/bin/env python3
"""Download the jars this addon compiles against when they are not already in libs/."""

from __future__ import annotations

import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LIBS = ROOT / "libs"


def read_properties(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip()
    return values


def cdn_url(file_id: int, filename: str) -> str:
    return f"https://edge.forgecdn.net/files/{file_id // 1000}/{file_id % 1000}/{filename}"


def download(file_id: str, remote_name: str, local_name: str) -> None:
    destination = LIBS / local_name
    if destination.is_file() and destination.stat().st_size > 0:
        print(f"Already present: {destination.name}")
        return
    LIBS.mkdir(parents=True, exist_ok=True)
    url = cdn_url(int(file_id), remote_name)
    print(f"Downloading {remote_name}")
    request = urllib.request.Request(url, headers={"User-Agent": "PenchantAddonRelease/1.0"})
    with urllib.request.urlopen(request) as response:
        destination.write_bytes(response.read())
    if destination.stat().st_size == 0:
        raise SystemExit(f"Downloaded file is empty: {destination}")


def main() -> None:
    props = read_properties(ROOT / "gradle.properties")
    minecraft = props["minecraft_version"]
    penchant_version = props["penchant_version"]
    loader = "forge" if minecraft == "1.20.1" else "neoforge"
    penchant_name = f"penchant-{loader}-{penchant_version}.jar"
    download(props["penchant_file"], penchant_name, penchant_name)

    mod_id = props["mod_id"]
    if mod_id == "cinematicpenchant":
        cinematic_version = props["cinematic_version"]
        remote_loader = "Forge" if minecraft == "1.20.1" else "NeoForge"
        remote = f"Cinematic Interaction-{remote_loader}-{minecraft}-{cinematic_version}.jar"
        local = f"CinematicInteraction-{cinematic_version}-{remote_loader}-{minecraft}.jar"
        download(props["cinematic_file"], remote, local)
    elif mod_id == "handsonpenchant":
        diegesis_name = f"diegesis-{loader}-{minecraft}-1.0.0-beta.21.jar"
        download(props["diegesis_file"], diegesis_name, diegesis_name)
    else:
        raise SystemExit(f"Unknown mod_id {mod_id}")


if __name__ == "__main__":
    main()
