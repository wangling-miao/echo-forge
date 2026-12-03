"""Keep the version of every Forge target in sync."""
import argparse
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]
SEMVER = r"\d+\.\d+\.\d+"
GRADLE = r"""(?m)^(\s*version\s*=\s*["'])(\d+\.\d+\.\d+)(["'])"""
PROPERTY = r"(?m)^(mod_version=)(\d+\.\d+\.\d+)()$"
JSON = r'("version"\s*:\s*")(\d+\.\d+\.\d+)(")'
JAVA = r'(\bversion\s*=\s*")(\d+\.\d+\.\d+)(")'
GENERATOR = r"('version'\s*:\s*')(\d+\.\d+\.\d+)(')"
TOML = r'(?m)^(version\s*=\s*")(\d+\.\d+\.\d+)(")'
FILES = {
    "echo-legacy/build.gradle": GRADLE,
    "echo-classic/build.gradle": GRADLE,
    "echo-modern/build.gradle": GRADLE,
    "echo-bridge16/gradle.properties": PROPERTY,
    "echo-bridge20/gradle.properties": PROPERTY,
    "echo-legacy/src/main/resources/mcmod.info": JSON,
    "echo-classic/src/main/resources/mcmod.info": JSON,
    "echo-legacy/src/main/java/dev/echo/legacy/Echo.java": JAVA,
    "echo-classic/src/main/java/dev/echo/Echo.java": JAVA,
    "echo-legacy/port_resources.py": GENERATOR,
    "echo-classic/generate_resources.py": GENERATOR,
    "echo-modern/src/main/resources/META-INF/mods.toml": TOML,
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", nargs="?")
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    if args.check and args.version:
        parser.error("--check uses VERSION; do not supply a version")
    version = args.version if not args.check else (ROOT / "VERSION").read_text().strip()
    if not version or not re.fullmatch(SEMVER, version):
        parser.error("provide a stable version in MAJOR.MINOR.PATCH format")
    changes = {}
    for name, pattern in FILES.items():
        path = ROOT / name
        source = path.read_bytes().decode("utf-8")
        result, count = re.subn(pattern, lambda m: m.group(1) + version + m.group(3), source)
        if count != 1:
            raise SystemExit(f"{name}: expected one version field, found {count}")
        if args.check and result != source:
            raise SystemExit(f"{name}: version does not match VERSION ({version})")
        changes[path] = result
    if not args.check:
        for path, result in changes.items():
            path.write_bytes(result.encode("utf-8"))
        (ROOT / "VERSION").write_text(version + "\n", encoding="utf-8")
    print(f"Version {version} verified across all Forge targets")


if __name__ == "__main__":
    main()
