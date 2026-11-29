#!/usr/bin/env python3
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
ns="{http://schemas.android.com/apk/res/android}"
manifest=ET.parse(root/"app/src/main/AndroidManifest.xml").getroot()
perms={p.get(ns+"name") for p in manifest.findall("uses-permission")}
assert not perms.intersection({"android.permission.ACCESS_BACKGROUND_LOCATION","android.permission.MANAGE_EXTERNAL_STORAGE"}), perms
assert "android.permission.INTERNET" in perms # Explicit opt-in LAN health probe only
app=manifest.find("application")
assert app.get(ns+"allowBackup")=="false"
assert app.get(ns+"usesCleartextTraffic")=="false"
assert app.get(ns+"dataExtractionRules")=="@xml/data_extraction_rules"
for component in list(app):
    if component.tag in {"activity","activity-alias","service","receiver","provider"} and component.get(ns+"exported")=="true":
        assert component.tag=="activity" and component.get(ns+"name")==".MainActivity"
assert all(f.get(ns+"required")=="false" for f in manifest.findall("uses-feature"))
print("Source manifest security policy passed; merged manifest and physical behavior still require Android tests.")
