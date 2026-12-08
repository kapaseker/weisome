#!/usr/bin/env python3
"""Inject a checked release tag into the build checkout, never into Git history."""
import os
from pathlib import Path
import re
import subprocess


def prepare_version(root: Path, tag: str) -> str:
    """Validate the tag and its commit before updating the packaging version as UTF-8."""
    match = re.fullmatch(r"v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)", tag)
    if not match:
        raise ValueError("RELEASE_TAG must be vMAJOR.MINOR.PATCH, without leading zeros or suffixes")
    parts = tuple(map(int, match.groups()))
    if parts == (0, 0, 0) or any(value > limit for value, limit in zip(parts, (255, 255, 65535))):
        raise ValueError("Release version must be nonzero and fit Windows MSI limits (255.255.65535)")
    tagged_commit = subprocess.check_output(
        ["git", "rev-parse", "--verify", f"refs/tags/{tag}^{{commit}}"], cwd=root, text=True, stderr=subprocess.PIPE).strip()
    head = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip()
    if tagged_commit != head:
        raise ValueError("RELEASE_TAG does not point to the checked-out HEAD")
    module = root / "jvm-app/module.yaml"
    yaml = module.read_bytes().decode("utf-8")
    version = ".".join(match.groups())
    pattern = r"(?m)(^  publishing:\r?\n(?:    #[^\r\n]*\r?\n)*    version: )[0-9]+\.[0-9]+\.[0-9]+[ \t]*(?=\r?$)"
    updated, count = re.subn(pattern, lambda entry: entry[1] + version, yaml)
    if count != 1:
        raise ValueError("Expected exactly one numeric publishing.version in jvm-app/module.yaml")
    module.write_bytes(updated.encode("utf-8"))
    return version


if __name__ == "__main__":
    print("Release version:", prepare_version(Path(__file__).resolve().parents[1], os.environ.get("RELEASE_TAG", "")))
