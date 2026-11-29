#!/usr/bin/env python3
"""Check that every supported locale has exactly the same resource keys and that Kotlin references exist."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
res = root / "app/src/main/res"
folders = ["values", "values-en", "values-fr", "values-it", "values-zh-rCN", "values-ru", "values-ja", "values-ar"]
expected = None
for folder in folders:
    tree = ET.parse(res / folder / "strings.xml")
    nodes = tree.findall("string")
    names = [n.attrib["name"] for n in nodes]
    if len(set(names)) != len(names):
        sys.exit(f"Duplicate resource in {folder}")
    if any(not (n.text or "").strip() for n in nodes):
        sys.exit(f"Empty resource in {folder}")
    keys = set(names)
    if expected is None:
        expected = keys
    elif keys != expected:
        sys.exit(f"{folder}: missing={expected-keys}, extra={keys-expected}")
    print(f"{folder}: {len(keys)} strings")
for path in (root / "app/src").rglob("*.kt"):
    refs = set(re.findall(r"R\.string\.([A-Za-z0-9_]+)", path.read_text(encoding="utf-8")))
    missing = refs - expected
    if missing:
        sys.exit(f"{path}: undefined strings {missing}")
print("Localization resource checks passed")
