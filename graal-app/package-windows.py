#!/usr/bin/env python3
"""Package an existing Windows native image using installed MSVC, SDK and WiX tools."""
import hashlib
import json
import os
from pathlib import Path
import platform
import re
import shutil
import subprocess
import uuid
import xml.etree.ElementTree as ET
import zipfile

root = Path(__file__).resolve().parents[1]
os.chdir(root)
assert platform.system() == "Windows", "Windows only"
base = root / "build/graal-app-windows"
image = base / "optimized"
manifest = json.loads((image / "build-manifest.json").read_text(encoding="utf-8"))
assert manifest["entry_point"] == "com.rocybyte.weisome.MainKt"
for name, digest in manifest["inputs"].items():
    assert hashlib.sha256((root / name).read_bytes()).hexdigest() == digest, f"Rebuild image: {name} changed"
assert hashlib.sha256((image / "WeiSome-native.exe").read_bytes()).hexdigest() == manifest["binary_sha256"], "Native image changed"
tools = {name: Path(path) for name, path in manifest["tools"].items()}
version_text = (root / "jvm-app/module.yaml").read_text(encoding="utf-8").split("  publishing:", 1)[1]
version = re.search(r"^    version: ([0-9]+\.[0-9]+\.[0-9]+)\s*$", version_text, re.M).group(1)
work = base / "package"
if work.exists():
    assert work.resolve().is_relative_to(root.resolve()) and work.resolve().is_relative_to(base.resolve()) and work.name == "package"
    shutil.rmtree(work)
prefix = work / "WeiSome-native"
app = prefix / "app"
(app / "bin").mkdir(parents=True)
shutil.copy2(image / "WeiSome-native.exe", app)
for library in image.glob("*.dll"):
    shutil.copy2(library, app)
assert (app / "jvm.dll").stat().st_size < 100_000, "Expected Native Image shim, not a full JVM"
shutil.copy2(app / "jawt.dll", app / "bin/jawt.dll")
for library in tools["crt"].glob("*.dll"):
    shutil.copy2(library, app)
for name in ("msvcp140.dll", "vcruntime140.dll", "vcruntime140_1.dll"):
    assert (app / name).is_file(), f"Existing redistributable required: {name}"
subprocess.run([str(tools["sdk"] / "mt.exe"), "-nologo", "-manifest", str(root / "graal-app/windows.manifest"), "-outputresource:" + str(app / "WeiSome-native.exe") + ";#1"], check=True)
icon = root / "jvm-app/assets/ic_app.ico"
resource = work / "launcher.rc"
numbers = version.replace(".", ",") + ",0"
resource.write_text(f'''#include <windows.h>
1 ICON "{icon.as_posix()}"
VS_VERSION_INFO VERSIONINFO
 FILEVERSION {numbers}
 PRODUCTVERSION {numbers}
 FILEOS VOS_NT_WINDOWS32
 FILETYPE VFT_APP
BEGIN
 BLOCK "StringFileInfo"
 BEGIN
  BLOCK "040904b0"
  BEGIN
   VALUE "CompanyName", "rocybyte\\0"
   VALUE "FileDescription", "WeiSome\\0"
   VALUE "FileVersion", "{version}\\0"
   VALUE "ProductName", "WeiSome\\0"
   VALUE "ProductVersion", "{version}\\0"
  END
 END
 BLOCK "VarFileInfo"
 BEGIN
  VALUE "Translation", 0x0409, 1200
 END
END
''', encoding="utf-8")
compiler = work / "compile-launcher.cmd"
compiler.write_text(f'''@echo off
chcp 65001 >nul
call "{tools['vcvars']}" >nul
if errorlevel 1 exit /b %errorlevel%
"{tools['sdk'] / 'rc.exe'}" /nologo /fo "{work / 'launcher.res'}" "{resource}"
if errorlevel 1 exit /b %errorlevel%
cl /nologo /std:c++17 /utf-8 /O2 /MT /DUNICODE /D_UNICODE "{root / 'graal-app/launcher-windows.cpp'}" "{work / 'launcher.res'}" /Fo"{work / 'launcher.obj'}" /Fe"{prefix / 'WeiSome.exe'}" /link user32.lib /SUBSYSTEM:WINDOWS /MANIFEST:EMBED /MANIFESTINPUT:"{root / 'graal-app/windows.manifest'}"
exit /b %errorlevel%
''', encoding="utf-8", newline="\r\n")
subprocess.run([os.environ.get("COMSPEC", "cmd.exe"), "/d", "/c", str(compiler)], check=True)
licenses = prefix / "licenses"
shutil.copytree(tools["nik"] / "legal", licenses / "jdk")
for name in ("LICENSE", "LICENSE.txt", "LICENSE_NATIVEIMAGE.txt"):
    if (tools["nik"] / name).is_file():
        shutil.copy2(tools["nik"] / name, licenses / name)
shutil.copy2(root / "highlights/LICENSE.md", licenses / "highlights-LICENSE.md")
(licenses / "VC-REDIST.txt").write_text("Microsoft Visual C++ Runtime redistributable files from Visual Studio 2022.\nRedistributed under the Microsoft Visual Studio license terms.\nhttps://visualstudio.microsoft.com/license-terms/\nhttps://learn.microsoft.com/cpp/windows/redistributing-visual-cpp-files\n", encoding="utf-8")
for jar in sorted((base / "input").glob("*.jar")):
    with zipfile.ZipFile(jar) as archive:
        assert not any(n.startswith("com/rocybyte/weisome/nativecheck/") for n in archive.namelist()), "Test classes in production classpath"
        for entry in archive.infolist():
            name = entry.filename
            if not entry.is_dir() and name.startswith("META-INF/") and re.search(r"(?:^|/)(?:LICENSE|NOTICE|COPYING)[^/]*$", name, re.I):
                destination = licenses / "dependencies" / jar.stem / (hashlib.sha256(name.encode("utf-8")).hexdigest()[:8] + "-" + Path(name).name)
                assert destination.resolve().is_relative_to(licenses.resolve())
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_bytes(archive.read(entry))
(prefix / "README.txt").write_text("WeiSome Native for Windows x64\nRun WeiSome.exe. No Java installation is required.\nRequires Windows 10 version 1903 or newer.\nUser data: %USERPROFILE%/.weisome (shared with the JVM edition).\nThe MSI upgrades the same per-user WeiSome application.\nUninstalling does not delete user data.\n", encoding="utf-8")
release = {"version": version, "entry_point": manifest["entry_point"], "native_image": manifest["native_image"], "inputs": manifest["inputs"]}
(prefix / "build-manifest.json").write_text(json.dumps(release, indent=2) + "\n", encoding="utf-8")
checksums = {p.relative_to(prefix).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest() for p in prefix.rglob("*") if p.is_file()}
(prefix / "SHA256SUMS").write_text("".join(f"{digest}  {name}\n" for name, digest in sorted(checksums.items())), encoding="utf-8")

# One stable component per file, with HKCU keypaths for per-user installation.
namespace = "http://schemas.microsoft.com/wix/2006/wi"
ET.register_namespace("", namespace)
wixdoc = ET.Element("{" + namespace + "}Wix")
fragment = ET.SubElement(wixdoc, "Fragment")
directory_ref = ET.SubElement(fragment, "DirectoryRef", Id="INSTALLDIR")
group = ET.SubElement(fragment, "ComponentGroup", Id="RuntimeFiles")
directories = {Path("."): directory_ref}
directory_ids = {Path("."): "INSTALLDIR"}
upgrade = uuid.UUID("D860F89D-8542-3A2C-801F-A637D80A838F")
for path in sorted(prefix.rglob("*")):
    relative = path.relative_to(prefix)
    identity = hashlib.sha256(relative.as_posix().lower().encode("utf-8")).hexdigest()[:24]
    if path.is_dir():
        directory_ids[relative] = "d" + identity
        directories[relative] = ET.SubElement(directories[relative.parent], "Directory", Id=directory_ids[relative], Name=path.name)
        component = ET.SubElement(directories[relative], "Component", Id="c" + identity, Guid=str(uuid.uuid5(upgrade, relative.as_posix().lower() + "/")), Win64="yes")
        ET.SubElement(component, "RegistryValue", Root="HKCU", Key="Software\\rocybyte\\WeiSome\\Native\\Files", Name="directory-" + identity, Type="integer", Value="1", KeyPath="yes")
        ET.SubElement(component, "RemoveFolder", Id="r" + identity, Directory=directory_ids[relative], On="uninstall")
        ET.SubElement(group, "ComponentRef", Id="c" + identity)
    elif path.is_file():
        component = ET.SubElement(directories[relative.parent], "Component", Id="c" + identity, Guid=str(uuid.uuid5(upgrade, relative.as_posix().lower())), Win64="yes")
        ET.SubElement(component, "File", Id="f" + identity, Source=str(path), Name=path.name)
        ET.SubElement(component, "RegistryValue", Root="HKCU", Key="Software\\rocybyte\\WeiSome\\Native\\Files", Name=identity, Type="integer", Value="1", KeyPath="yes")
        ET.SubElement(group, "ComponentRef", Id="c" + identity)
files_wxs = work / "files.wxs"
ET.ElementTree(wixdoc).write(files_wxs, encoding="utf-8", xml_declaration=True)
objects = []
for source in (root / "graal-app/windows.wxs", files_wxs):
    obj = work / (source.stem + ".wixobj")
    subprocess.run([str(tools["wix"] / "candle.exe"), "-nologo", "-arch", "x64", f"-dAppVersion={version}", f"-dAppIcon={icon}", "-out", str(obj), str(source)], check=True)
    objects.append(str(obj))
output = base / "out"
output.mkdir(exist_ok=True)
msi = output / f"WeiSome-native-{version}-windows-x64.msi"
# ICE61/91 describe the intentional same-version replacement and per-user-only scope.
subprocess.run([str(tools["wix"] / "light.exe"), "-nologo", "-sice:ICE61", "-sice:ICE91", "-ext", str(tools["wix"] / "WixUIExtension.dll"), "-out", str(msi), *objects], check=True)
archive_path = output / f"WeiSome-native-{version}-windows-x64.zip"
with zipfile.ZipFile(archive_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
    for path in sorted(prefix.rglob("*")):
        if path.is_file():
            archive.write(path, Path(prefix.name) / path.relative_to(prefix))
(output / "SHA256SUMS").write_text("".join(f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}\n" for p in (msi, archive_path)), encoding="utf-8")
for path in (prefix, msi, archive_path):
    print("Artifact:", path)
