"""Each game version's Parley jar as a version of the Modrinth project: modrinth.py <version> <notes.md> <jars dir>.

A version already there is left alone, so a release that failed halfway can be run again.
"""
import json
import os
import pathlib
import sys
import urllib.request
import uuid

API = "https://api.modrinth.com/v2"

# The game versions each jar runs on, as stonecutter.properties.toml's mc_compat says
GAMES = {
    "1.19.2": ["1.19.2"],
    "1.20.1": ["1.20.1"],
    "1.21.1": ["1.21", "1.21.1"],
    "1.21.11": ["1.21.11"],
    "26.4.1": ["26.4", "26.4.1"],
}

# Played, not only built and tested: released, the others as beta
PLAYED = {"1.20.1"}

# Fabric API, Fabric Language Kotlin and, optional, Mod Menu
DEPENDENCIES = [
    {"project_id": "P7dR8mSH", "dependency_type": "required"},
    {"project_id": "Ha28R6CL", "dependency_type": "required"},
    {"project_id": "mOgUt4GM", "dependency_type": "optional"},
]


def version_data(version, game, notes, project):
    return {
        "project_id": project,
        "name": f"Parley {version} for {GAMES[game][-1]}",
        "version_number": f"{version}+{game}",
        "changelog": notes,
        "dependencies": DEPENDENCIES,
        "game_versions": GAMES[game],
        "version_type": "release" if game in PLAYED else "beta",
        "loaders": ["fabric"],
        "featured": False,
        "file_parts": ["jar"],
        "primary_file": "jar",
    }


def call(path, token, body=None, content_type=None):
    headers = {"Authorization": token, "User-Agent": "parley-release"}
    if content_type:
        headers["Content-Type"] = content_type
    with urllib.request.urlopen(urllib.request.Request(API + path, body, headers), timeout=60) as response:
        return json.load(response)


def multipart(data, jar):
    boundary = uuid.uuid4().hex
    head = f"--{boundary}\r\nContent-Disposition: form-data; name="
    body = (
        f'{head}"data"\r\nContent-Type: application/json\r\n\r\n{json.dumps(data)}\r\n'
        f'{head}"jar"; filename="{jar.name}"\r\nContent-Type: application/java-archive\r\n\r\n'
    ).encode() + jar.read_bytes() + f"\r\n--{boundary}--\r\n".encode()
    return body, f"multipart/form-data; boundary={boundary}"


def main(version, notes, jars):
    token, project = os.environ["MODRINTH_TOKEN"], os.environ["MODRINTH_PROJECT"]
    notes = pathlib.Path(notes).read_text()
    # every jar found before any is sent
    found = {game: next(pathlib.Path(jars).rglob(f"parley-{version}+{game}.jar")) for game in GAMES}
    there = {v["version_number"] for v in call(f"/project/{project}/version", token)}
    for game, jar in found.items():
        data = version_data(version, game, notes, project)
        if data["version_number"] in there:
            print(data["version_number"], "already there")
            continue
        body, content_type = multipart(data, jar)
        call("/version", token, body, content_type)
        print(data["version_number"], "sent as", data["version_type"])


if __name__ == "__main__":
    main(*sys.argv[1:])
