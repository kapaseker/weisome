#!/usr/bin/env python3
"""Exercise release naming and checksum code with temporary payloads, without building or installing."""
import ast
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
version = "9.8.7"
payload = b"packaging checksum fixture\x00\xff\n"
with tempfile.TemporaryDirectory(prefix="weisome package naming ") as directory:
    output = Path(directory)
    for platform, extension, architecture in [("windows", "msi", "x64"), ("linux", "deb", "amd64")]:
        source = (root / f"graal-app/package-{platform}.py").read_text(encoding="utf-8")
        tree = ast.parse(source)
        package_var = "msi" if platform == "windows" else "deb"
        archive_var = "archive_path" if platform == "windows" else "archive"
        assignments = [node for node in tree.body if isinstance(node, ast.Assign)
                       and any(isinstance(target, ast.Name) and target.id in (package_var, archive_var) for target in node.targets)]
        checksum = [node for node in tree.body if isinstance(node, ast.Expr)
                    and isinstance(node.value, ast.Call) and isinstance(node.value.func, ast.Attribute)
                    and node.value.func.attr == "write_text" and ".with_suffix(" in ast.get_source_segment(source, node)]
        assert len(assignments) == 2 and len(checksum) == 1
        context = {"output": output, "version": version, "hashlib": hashlib}
        exec(compile(ast.Module(body=assignments, type_ignores=[]), source, "exec"), context)
        package = context[package_var]
        assert package.name == f"weisome-{version}-{platform}-native-{architecture}.{extension}"
        archive_extension = "zip" if platform == "windows" else "tar.xz"
        assert context[archive_var].name == f"weisome-{version}-{platform}-native-{architecture}.{archive_extension}"
        package.write_bytes(payload)
        exec(compile(ast.Module(body=checksum, type_ignores=[]), source, "exec"), context)

    # Run only the final rename/checksum statements from each JVM packager.
    if os.name == "nt":
        source = (root / "package-windows.ps1").read_text(encoding="utf-8")
        tail = source[source.index("    $artifact = Join-Path $outDir"):source.index('    Write-Output ("artifact:')]
        (output / f"WeiSome-{version}.msi").write_bytes(payload)
        script = output / "rename.ps1"
        script.write_text("$ErrorActionPreference = 'Stop'\n$outDir = $PSScriptRoot\n"
                          f"$version = '{version}'\n$AppName = 'WeiSome'\n" + tail, encoding="utf-8")
        pwsh = os.environ.get("PWSH") or shutil.which("pwsh")
        assert pwsh, "PowerShell 7 is required; set PWSH to an existing executable"
        subprocess.run([pwsh, "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File", str(script)], check=True)

    bash = shutil.which("bash") if os.name != "nt" else str(Path(os.environ.get("ProgramFiles", "C:/Program Files")) / "Git/bin/bash.exe")
    if bash and Path(bash).is_file():
        source = (root / "package-linux.sh").read_text(encoding="utf-8")
        tail = source[source.index('artifact="$outDir/weisome-'):source.index('echo "artifact: $artifact')]
        (output / "original.deb").write_bytes(payload)
        subprocess.run([bash, "-c", f"set -eu\noutDir=.\nversion={version}\ndeb=original.deb\n" + tail], cwd=output, check=True)
    else:
        print("SKIP: JVM Linux rename needs bash")

    expected_count = 2 + (os.name == "nt") + bool(bash and Path(bash).is_file())
    checksums = list(output.glob("*.sha256"))
    assert len(checksums) == expected_count
    for checksum in checksums:
        package = checksum.with_suffix("")
        assert package.read_bytes() == payload
        assert checksum.read_bytes() == f"{hashlib.sha256(payload).hexdigest()}  {package.name}\n".encode("utf-8"), (checksum.name, checksum.read_bytes())
        print(f"PASS: {package.name} and matching .sha256")
