#!/usr/bin/env python3
"""Guard the JNI contract used by Windows AWT for unconsumed wheel events."""
import json
from pathlib import Path
import unittest


class WindowsMouseWheelMetadataTest(unittest.TestCase):
    """Keep native wheel redispatch available at scroll boundaries."""

    def test_awt_can_call_wheel_rotation_through_jni(self):
        """Require the exact JNI method that AWT calls by name on wheel events."""
        root = Path(__file__).resolve().parents[2]
        metadata = json.loads((root / "graal-app/native-image/windows/reachability-metadata.json")
                              .read_text(encoding="utf-8"))
        wheel_types = [entry for entry in metadata["reflection"]
                       if entry["type"] == "java.awt.event.MouseWheelEvent"]
        self.assertEqual(len(wheel_types), 1, "Windows AWT needs MouseWheelEvent JNI metadata")
        wheel_type = wheel_types[0]
        self.assertIs(wheel_type.get("jniAccessible"), True)
        self.assertIn({"name": "getWheelRotation", "parameterTypes": []}, wheel_type.get("methods", []),
                      "AWT's nativeHandleEvent calls getWheelRotation()I through JNI")


if __name__ == "__main__":
    unittest.main()
