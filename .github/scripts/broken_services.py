#!/usr/bin/env python3
"""Lists everything marked with @Broken, and checks the patches the AI created for them.

usage:
    broken_services.py list [--only ClassName] [--exclude ClassName ...]
    broken_services.py check-patch (collector|enricher) PATCH_FILE

This only reads the sourcecode as text, so it never has to execute anything from a patch. See docs/tech/BROKEN_SERVICES.md
"""

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

SOURCE_DIRS = {
    "collector": "boudicca.events/eventcollectors/src/",
    "enricher": "boudicca.events/enricher/src/",
}
MAX_PATCH_BYTES = 500_000

STRING = r'"(?:[^"\\$\n]|\\.)*"'
ANNOTATION = re.compile(
    rf"^@(?:base\.boudicca\.)?Broken\(\s*((?:\w+\s*=\s*{STRING}\s*,?\s*)+)\)"
    r"(?:\s*@[\w.]+(?:\([^)]*\))?)*"  # only other annotations are allowed until the class
    r"\s*(?:(?!class\b)[a-z]+\s+)*class\s+(\w+)",
    re.MULTILINE,
)
ARGUMENT = re.compile(rf"(\w+)\s*=\s*({STRING})")
ESCAPES = {"t": "\t", "b": "\b", "n": "\n", "r": "\r", "'": "'", '"': '"', "\\": "\\", "$": "$"}


class BrokenServiceError(Exception):
    pass


def decode_kotlin_string(literal):
    def decode(match):
        if match.group(1):
            return chr(int(match.group(1), 16))
        if match.group(2) not in ESCAPES:
            raise BrokenServiceError(f"invalid escape sequence in {literal}")
        return ESCAPES[match.group(2)]

    return re.sub(r"\\(?:u([0-9a-fA-F]{4})|(.))", decode, literal[1:-1])


def parse_file(kind, path, text):
    services = []
    for match in ANNOTATION.finditer(text):
        arguments = {name: decode_kotlin_string(value) for name, value in ARGUMENT.findall(match.group(1))}
        if not arguments.get("reason", "").strip() or not arguments.keys() <= {"reason", "since", "issue"}:
            raise BrokenServiceError(f"{path}: invalid arguments for @Broken: {sorted(arguments)}")
        services.append(
            {
                "kind": kind,
                "class": match.group(2),
                "file": path,
                "reason": arguments["reason"],
                "since": arguments.get("since", ""),
                "issue": arguments.get("issue", ""),
            }
        )
    if len(services) != len(re.findall(r"^\s*@(?:base\.boudicca\.)?Broken\b", text, re.MULTILINE)):
        raise BrokenServiceError(f"{path}: could not parse @Broken, please only use named arguments with plain strings")
    return services


def list_services(root):
    services = []
    for kind, directory in SOURCE_DIRS.items():
        for file in sorted((root / directory / "main").rglob("*.kt")):
            services += parse_file(kind, file.relative_to(root).as_posix(), file.read_text(encoding="utf-8"))
    return services


def check_patch(kind, patch_file):
    """only allows changes to normal files inside the sourcecode of the module"""
    if patch_file.stat().st_size > MAX_PATCH_BYTES:
        raise BrokenServiceError("patch is too big")
    text = patch_file.read_text(encoding="utf-8")
    if re.search(r"^(?:GIT binary patch|rename from |copy from |(?:new|old) mode )", text, re.MULTILINE):
        raise BrokenServiceError("patch contains binary files, renames or mode changes")
    if any(mode != "100644" for mode in re.findall(r"^(?:new|deleted) file mode (\d+)", text, re.MULTILINE)):
        raise BrokenServiceError("patch contains something else than normal files")

    numstat = subprocess.run(
        ["git", "apply", "--numstat", "-z", str(patch_file)], check=True, capture_output=True, text=True
    ).stdout
    paths = [entry.split("\t", 2)[2] for entry in numstat.split("\0") if entry]
    if not paths:
        raise BrokenServiceError("patch is empty")
    for path in paths:
        if not path.startswith(SOURCE_DIRS[kind]) or ".." in path.split("/"):
            raise BrokenServiceError(f"patch changes a file which is not allowed: {path}")
    return paths


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    list_parser = commands.add_parser("list")
    list_parser.add_argument("--only", default="")
    list_parser.add_argument("--exclude", nargs="*", default=[])
    check_parser = commands.add_parser("check-patch")
    check_parser.add_argument("kind", choices=SOURCE_DIRS)
    check_parser.add_argument("patch", type=Path)
    args = parser.parse_args()

    try:
        if args.command == "check-patch":
            print("\n".join(check_patch(args.kind, args.patch)))
            return
        services = list_services(Path(__file__).resolve().parents[2])
    except (BrokenServiceError, subprocess.CalledProcessError) as error:
        sys.exit(f"error: {error}")
    if args.only and args.only not in [service["class"] for service in services]:
        sys.exit(f"error: {args.only} is not marked as broken")
    print(json.dumps([s for s in services if args.only in ("", s["class"]) and s["class"] not in args.exclude]))


if __name__ == "__main__":
    main()
