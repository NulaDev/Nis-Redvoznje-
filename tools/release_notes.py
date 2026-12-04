#!/usr/bin/env python3
"""Release text for a version, from the app's own changelog (the app reads it back in its language)."""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

version = sys.argv[1]
res = Path(__file__).resolve().parent.parent / "app/src/main/res"
for folder, title in (("values", "What's new"), ("values-sr", "Šta je novo")):
    print(f"## {title}")
    for arr in ET.parse(res / folder / "changelog.xml").getroot().iter("string-array"):
        if arr.get("name") == "changelog_" + version.replace(".", "_"):
            for item in arr:
                text = (item.text or "").replace("\\'", "'")
                tag, _, rest = text.partition("] ")
                if text.startswith("[") and rest:
                    if tag == "[master":
                        continue  # Master-only changes stay out of the public release text
                    text = rest
                print("- " + text)
    print()
