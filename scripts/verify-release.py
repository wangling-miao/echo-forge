"""Validate tracked resources and the Forge metadata in a built release JAR."""
import argparse
import json
from pathlib import Path
import subprocess
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
OLD = b"sur" + b"prise"
OLD_KEY = b"s" + b"12."


def verify_source():
    paths = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT).decode("utf-8").split("\0")
    for name in filter(None, paths):
        if OLD in name.lower().encode():
            raise SystemExit(f"Legacy name in path: {name}")
        path = ROOT / name
        data = path.read_bytes()
        if b"\0" not in data and (OLD in data.lower() or OLD_KEY in data.lower()):
            raise SystemExit(f"Legacy identifier in {name}")
        if path.suffix in {".json", ".mcmeta"}:
            json.loads(data)
    subprocess.run(["python3", "scripts/bump-version.py", "--check"], cwd=ROOT, check=True)
    print("Tracked source, namespaces and JSON resources verified")


def verify_jar(path, version):
    with zipfile.ZipFile(path) as jar:
        names = jar.namelist()
        if not any(n.startswith("assets/echo/") and n.endswith((".json", ".lang")) for n in names):
            raise SystemExit(f"{path}: Echo resources are missing")
        for name in names:
            if OLD in name.lower().encode():
                raise SystemExit(f"{path}: legacy name in {name}")
            if name.endswith((".class", ".json", ".lang", ".toml", ".info", ".mcmeta", ".MF")):
                data = jar.read(name).lower()
                if OLD in data or OLD_KEY in data:
                    raise SystemExit(f"{path}: legacy identifier in {name}")
        if "mcmod.info" in names:
            metadata = json.loads(jar.read("mcmod.info"))[0]
            actual = (metadata["modid"], metadata["name"], metadata["version"])
        else:
            metadata = tomllib.loads(jar.read("META-INF/mods.toml").decode("utf-8"))["mods"][0]
            actual = (metadata["modId"], metadata["displayName"], metadata["version"])
        if actual != ("echo", "Echo", version):
            raise SystemExit(f"{path}: unexpected mod metadata {actual}")
    print(f"{path}: mod ID, display name, version and assets verified")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path)
    parser.add_argument("--version")
    args = parser.parse_args()
    if args.jar:
        if not args.version:
            parser.error("--jar requires --version")
        verify_jar(args.jar, args.version)
    else:
        verify_source()
