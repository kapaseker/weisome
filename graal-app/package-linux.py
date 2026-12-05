#!/usr/bin/env python3
"""Package the validated Linux x64 native image; never build, download, or install dependencies."""
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import zipfile

root = Path(__file__).resolve().parents[1]
os.chdir(root)
assert platform.system() == "Linux" and platform.machine() == "x86_64", "Linux x64 only"
nik = Path(os.environ.get("GRAALVM_HOME", "/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25"))
base = root / "build/graal-app"
image = base / "optimized"
manifest = json.loads((image / "build-manifest.json").read_text(encoding="utf-8"))
assert manifest["entry_point"] == "com.rocybyte.weisome.MainKt", "Release must use the original application entry"
for name, digest in manifest["inputs"].items():
    assert hashlib.sha256((root / name).read_bytes()).hexdigest() == digest, f"Rebuild image: {name} changed"
assert hashlib.sha256((image / "weisome-graal").read_bytes()).hexdigest() == manifest["binary_sha256"]
version_text = (root / "jvm-app/module.yaml").read_text(encoding="utf-8").split("  publishing:", 1)[1]
recipe = (root / "package-linux.sh").read_text(encoding="utf-8")
app_name = re.search(r"^AppName='([^']+)'$", recipe, re.M).group(1)
description = re.search(r"^Description='([^']+)'$", recipe, re.M).group(1)
version = re.search(r"^    version: ([0-9]+\.[0-9]+\.[0-9]+)\s*$", version_text, re.M).group(1)
work = base / "distribution"
if work.exists():
    shutil.rmtree(work)
prefix = work / "WeiSome-native"
app = prefix / "lib/weisome-native"
doc = prefix / "share/doc/weisome"
for p in [prefix / "bin", app / "lib", doc, prefix / "share/applications", prefix / "share/icons/hicolor/256x256/apps"]:
    p.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / "graal-app/launcher-linux.sh", prefix / "bin" / app_name)
(prefix / "bin" / app_name).chmod(0o755)
shutil.copy2(image / "weisome-graal", app / "weisome-graal")
for library in image.glob("*.so"):
    shutil.copy2(library, app / library.name)
assert (app / "libjvm.so").stat().st_size < 100_000, "Expected Native Image shim, not a full JVM library"
shutil.copy2(nik / "lib/libjawt.so", app / "lib/libjawt.so")
shutil.copy2(root / "jvm-app/assets/ic_app.png", prefix / "lib" / f"{app_name}.png")
(prefix / f"lib/weisome-{app_name}.desktop").write_text(f"""[Desktop Entry]
Name={app_name}
Comment={description}
Exec=/opt/weisome/bin/{app_name}
Icon=/opt/weisome/lib/{app_name}.png
StartupWMClass=com-rocybyte-weisome-MainKt
Terminal=false
Type=Application
Categories=Utility;TextEditor;
MimeType=
""", encoding="utf-8")
(doc / "README.txt").write_text("""WeiSome Native for Linux x64
Run bin/WeiSome from the extracted directory. No Java installation is required.
Requires an X11 desktop (or XWayland), standard Linux graphics/font libraries, and glibc.
Default data: ~/.weisome, shared with the JVM edition. Verification uses a separate test home.
This native build upgrades the same weisome package as the JVM edition.
""", encoding="utf-8")
licenses = doc / "licenses"
shutil.copytree(nik / "legal", licenses / "jdk", symlinks=False)
for name in ["LICENSE", "LICENSE.txt", "LICENSE_NATIVEIMAGE.txt"]:
    if (nik / name).is_file():
        shutil.copy2(nik / name, licenses / name)
shutil.copy2(root / "highlights/LICENSE.md", licenses / "highlights-LICENSE.md")
scan = work / "dependency-scan"
scan.mkdir()
for jar in sorted((base / "input").glob("*.jar")):
    with zipfile.ZipFile(jar) as archive:
        for entry in archive.infolist():
            name = entry.filename
            if not entry.is_dir() and name.startswith("META-INF/") and re.search(r"(?:^|/)(?:LICENSE|NOTICE|COPYING)[^/]*$", name, re.I):
                destination = licenses / "dependencies" / jar.name / name
                assert destination.resolve().is_relative_to(licenses.resolve())
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_bytes(archive.read(entry))
            if name == "libskiko-linux-x64.so":
                (scan / name).write_bytes(archive.read(entry))
assert (scan / "libskiko-linux-x64.so").exists(), "Runtime graph must contain Linux Skiko"
# Read the local package database to derive symbol-versioned dependencies, including embedded Skiko.
(work / "debian").mkdir()
(work / "debian/control").write_text("Source: weisome-native\nSection: utils\nPriority: optional\nMaintainer: rocybyte\n\nPackage: weisome-native\nArchitecture: amd64\nDescription: WeiSome Native\n", encoding="utf-8")
elfs = [app / "weisome-graal", *app.glob("*.so"), *app.glob("lib/*.so"), scan / "libskiko-linux-x64.so"]
environment = os.environ.copy()
environment["LD_LIBRARY_PATH"] = f"{app}:{app / 'lib'}"
for elf in elfs:
    result = subprocess.run(["ldd", str(elf)], env=environment, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=True)
    assert "=> not found" not in result.stdout, result.stdout
command = ["dpkg-shlibdeps", "-O", f"-l{app}", f"-l{app / 'lib'}", f"-I{prefix}", *[f"-e{p}" for p in elfs]]
result = subprocess.run(command, cwd=work, env=environment, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
(work / "dependencies.log").write_text(result.stdout + result.stderr, encoding="utf-8")
assert result.returncode == 0, f"Dependency scan failed: {work / 'dependencies.log'}"
depends = next(line.split("=", 1)[1] for line in result.stdout.splitlines() if line.startswith("shlibs:Depends="))
# Fontconfig and GL are also opened dynamically by the graphics stack.
for dependency in ["libfontconfig1", "libgl1"]:
    if not re.search(r"(?:^|, )" + re.escape(dependency) + r"(?: |,|$)", depends):
        depends += ", " + dependency
release = {"version": version, "architecture": "amd64", "depends": depends, "build": manifest}
(doc / "build-manifest.json").write_text(json.dumps(release, indent=2)+"\n", encoding="utf-8")
checksums = {str(p.relative_to(prefix)): hashlib.sha256(p.read_bytes()).hexdigest() for p in prefix.rglob("*") if p.is_file()}
(doc / "SHA256SUMS").write_text("".join(f"{digest}  {name}\n" for name, digest in sorted(checksums.items())), encoding="utf-8")
debroot = work / "deb"
shutil.copytree(prefix, debroot / "opt/weisome")
(debroot / "usr/share/applications").mkdir(parents=True)
shutil.copy2(prefix / f"lib/weisome-{app_name}.desktop", debroot / f"usr/share/applications/weisome-{app_name}.desktop")
(debroot / "DEBIAN").mkdir()
size_kib = sum(p.stat().st_size for p in (debroot / "opt/weisome").rglob("*") if p.is_file()) // 1024
(debroot / "DEBIAN/control").write_text(f"""Package: weisome
Version: {version}
Architecture: amd64
Maintainer: rocybyte
Section: utils
Priority: optional
Depends: {depends}
Conflicts: weisome-native
Replaces: weisome-native
Installed-Size: {size_kib}
Description: {description}
""", encoding="utf-8")
output = base / "out"
output.mkdir(exist_ok=True)
deb = output / f"weisome-native_{version}_amd64.deb"
archive = output / f"WeiSome-native-{version}-linux-x64.tar.xz"
subprocess.run(["dpkg-deb", "--root-owner-group", "-Zxz", "-z6", "--build", str(debroot), str(deb)], check=True)
subprocess.run(["tar", "--sort=name", "--owner=0", "--group=0", "--numeric-owner", "-cJf", str(archive), "-C", str(work), prefix.name], check=True)
(output / "SHA256SUMS").write_text("".join(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n" for p in [deb, archive]), encoding="utf-8")
print("Dependencies:", depends)
for artifact in [prefix, deb, archive]:
    print("Artifact:", artifact)
