#!/usr/bin/env python3
"""Собирает apply_dfcraft_ui.py: вшивает kit/*.java в installer_template.py."""
from pathlib import Path

root = Path(__file__).parent
names = ["UiKit.java", "NutritionHud.java", "YouthHud.java", "LipstickAlert.java", "TrialScreen.java"]
parts = []
for n in names:
    text = (root / n).read_text(encoding="utf-8")
    assert "'''" not in text, n
    parts.append(f"    {n!r}: r'''{text}''',")
files = "{\n" + "\n".join(parts) + "\n}"
tpl = (root / "installer_template.py").read_text(encoding="utf-8")
out = tpl.replace("__FILES__", files)
dst = root.parent / "src" / "kit" / "apply_dfcraft_ui.py"
dst.parent.mkdir(parents=True, exist_ok=True)
dst.write_text(out, encoding="utf-8", newline="\n")
print("written", dst, len(out), "bytes")
