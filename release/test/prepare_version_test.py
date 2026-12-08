#!/usr/bin/env python3
"""Exercise release preparation with isolated Git tags and checkout contents."""
import importlib.util
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

sys.dont_write_bytecode = True
spec = importlib.util.spec_from_file_location("prepare_version", Path(__file__).resolve().parents[1] / "prepare_version.py")
prepare = importlib.util.module_from_spec(spec)
spec.loader.exec_module(prepare)


class PrepareVersionTest(unittest.TestCase):
    """Check the publishing boundary without changing the real repository."""

    def setUp(self):
        """Create a temporary checkout with both unrelated and publishing versions."""
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.module = self.root / "jvm-app/module.yaml"
        self.module.parent.mkdir()
        self.original = "settings:\r\n  compose:\r\n    version: 1.13.0\r\n  publishing:\r\n    # 中文注释\r\n    version: 0.0.0\r\n"
        self.module.write_bytes(self.original.encode("utf-8"))
        self.git("init", "-q")
        self.git("add", ".")
        self.git("-c", "user.name=Version Test", "-c", "user.email=version@example.invalid", "commit", "-qm", "fixture")

    def git(self, *arguments):
        """Run Git only in the test's isolated repository."""
        subprocess.run(["git", *arguments], cwd=self.root, check=True, capture_output=True)

    def test_tag_updates_only_publishing_and_preserves_utf8(self):
        """Accept an annotated tag, retain CRLF and Chinese, and allow repeat preparation."""
        self.git("-c", "user.name=Version Test", "-c", "user.email=version@example.invalid", "tag", "-a", "v2.4.6", "-m", "fixture")
        for _ in range(2):
            self.assertEqual(prepare.prepare_version(self.root, "v2.4.6"), "2.4.6")
            self.assertEqual(self.module.read_bytes().decode("utf-8"), self.original.replace("version: 0.0.0", "version: 2.4.6"))

    def test_invalid_or_unpackageable_tags_leave_checkout_untouched(self):
        """Reject missing, malformed, prerelease, reserved, and MSI-overflow versions."""
        for tag in ("", "2.4.6", "v2.4", "v02.4.6", "v2.4.6-rc1", "v2.4.6\n", "v0.0.0", "v256.0.0", "v0.256.0", "v0.1.65536"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                prepare.prepare_version(self.root, tag)
        self.assertEqual(self.module.read_bytes().decode("utf-8"), self.original)

    def test_lightweight_tags_and_maximum_msi_version_are_supported(self):
        """Accept lightweight release tags, including the maximum installer version."""
        for tag in ("v1.2.3", "v255.255.65535"):
            with self.subTest(tag=tag):
                self.git("tag", tag)
                self.assertEqual(prepare.prepare_version(self.root, tag), tag[1:])
                self.assertIn("    version: " + tag[1:], self.module.read_text(encoding="utf-8"))

    def test_tag_must_exist_at_head(self):
        """Reject nonexistent tags and tags belonging to another commit."""
        with self.assertRaises(subprocess.CalledProcessError):
            prepare.prepare_version(self.root, "v2.4.6")
        self.git("tag", "v2.4.6")
        self.git("-c", "user.name=Version Test", "-c", "user.email=version@example.invalid", "commit", "--allow-empty", "-qm", "later")
        with self.assertRaises(ValueError):
            prepare.prepare_version(self.root, "v2.4.6")
        self.assertEqual(self.module.read_bytes().decode("utf-8"), self.original)

    def test_missing_publishing_version_is_not_silently_accepted(self):
        """Fail before writing when the module no longer has the expected version field."""
        self.git("tag", "v2.4.6")
        self.module.write_text("settings:\n  compose:\n    version: 1.13.0\n", encoding="utf-8")
        with self.assertRaises(ValueError):
            prepare.prepare_version(self.root, "v2.4.6")
        self.assertNotIn("2.4.6", self.module.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
