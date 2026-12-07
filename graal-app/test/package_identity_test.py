#!/usr/bin/env python3
"""Check that the Native DEB upgrades WeiSome and preserves its desktop identity."""
from pathlib import Path
import hashlib
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
version_text = (root / 'jvm-app/module.yaml').read_text(encoding='utf-8').split('  publishing:', 1)[1]
version = re.search(r'^    version: ([0-9]+\.[0-9]+\.[0-9]+)\s*$', version_text, re.M).group(1)
deb = root / f'build/graal-app/out/weisome-{version}-linux-native-amd64.deb'
assert subprocess.check_output(['dpkg-deb', '-f', str(deb), 'Package'], text=True).strip() == 'weisome', 'Native DEB must upgrade the original weisome package'
recipe = (root / 'package-linux.sh').read_text(encoding='utf-8')
description = re.search(r"^Description='([^']+)'$", recipe, re.M).group(1)
assert subprocess.check_output(['dpkg-deb', '-f', str(deb), 'Description'], text=True).strip() == description
for field in ['Conflicts', 'Replaces']:
    assert 'weisome-native' in subprocess.check_output(['dpkg-deb', '-f', str(deb), field], text=True).strip().split(', ')
with tempfile.TemporaryDirectory(prefix='weisome-identity-') as directory:
    prefix = Path(directory)
    subprocess.run(['dpkg-deb', '-x', str(deb), str(prefix)], check=True)
    desktop = prefix / 'usr/share/applications/weisome-WeiSome.desktop'
    text = desktop.read_text(encoding='utf-8')
    for field in ['Name=WeiSome', f'Comment={description}', 'Exec=/opt/weisome/bin/WeiSome', 'Icon=/opt/weisome/lib/WeiSome.png', 'StartupWMClass=com-rocybyte-weisome-MainKt']:
        assert field in text.splitlines(), field
    assert (prefix / 'opt/weisome/bin/WeiSome').is_file()
    assert hashlib.sha256((prefix / 'opt/weisome/lib/WeiSome.png').read_bytes()).digest() == hashlib.sha256((root / 'jvm-app/assets/ic_app.png').read_bytes()).digest()
    assert len(list((prefix / 'usr/share/applications').glob('*.desktop'))) == 1
    assert not (prefix / 'usr/share/applications/weisome-native.desktop').exists()
print('PASS: package upgrade identity, desktop entry, description, icon and legacy Native conflict')
