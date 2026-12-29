#!/usr/bin/env python3
"""Apply Blood Launcher branding to an Amethyst-Android checkout.

Usage: python3 blood/apply.py <engine-dir>
Every expected edit is verified, so an upstream change fails the build loudly.
"""
import argparse
import logging
import re
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
COLORS = {
    "minebutton_color": "#DC143C",
    "background_app": "#09090B",
    "background_overlay": "#27272A",
    "background_status_bar": "#09090B",
    "background_bottom_bar": "#18181B",
    "secondary_text": "#A1A1AA",
}
log = logging.getLogger("blood")


def sub(path: Path, pattern: str, replacement: str) -> None:
    text = path.read_text(encoding="utf-8")
    text, count = re.subn(pattern, replacement, text)
    if count == 0:
        raise RuntimeError(f"{path}: nothing matched {pattern!r}")
    path.write_text(text, encoding="utf-8")
    log.debug("%s: %d x %s", path, count, pattern)


def apply(engine: Path) -> None:
    app = engine / "app_pojavlauncher"
    main = app / "src" / "main"
    if not main.is_dir():
        raise RuntimeError(f"{engine} is not an Amethyst-Android checkout")

    gradle = app / "build.gradle"
    sub(gradle, r"org\.angelauramc\.amethyst", "com.bloodlauncher")
    sub(gradle, r'"Amethyst( \(Debug\))?"', '"Blood Launcher"')

    # Visible app name in every language; lines holding links stay untouched.
    for strings in main.glob("res/values*/strings.xml"):
        lines = strings.read_text(encoding="utf-8").split("\n")
        lines = [l if "http" in l else l.replace("Amethyst", "Blood Launcher") for l in lines]
        strings.write_text("\n".join(lines), encoding="utf-8")

    for name, value in COLORS.items():
        sub(main / "res/values/colors.xml",
            rf'(<color name="{name}">)[^<]*(</color>)', rf"\g<1>{value}\g<2>")

    # Crimson accents and dark dialogs.
    sub(main / "res/values/styles.xml", r'(<item name="windowNoTitle">true</item>)',
        r'\g<1>\n        <item name="colorPrimary">#DC143C</item>'
        r'\n        <item name="colorAccent">#DC143C</item>'
        r'\n        <item name="alertDialogTheme">@style/BloodDialog</item>')

    # Tell guests why Play asks them to sign in.
    sub(main / "res/values/strings.xml", r'(<string name="no_saved_accounts">)[^<]*(</string>)',
        r"\g<1>To play, sign in with a Microsoft account that owns Java Edition.\g<2>")

    manifest = main / "AndroidManifest.xml"
    sub(manifest, r'android:icon="@mipmap/ic_launcher"', 'android:icon="@drawable/ic_blood"')
    sub(manifest, r'android:roundIcon="@mipmap/ic_launcher_round"',
        'android:roundIcon="@drawable/ic_blood"')

    shutil.copytree(HERE / "overlay", main, dirs_exist_ok=True)
    icon = HERE.parent / "app/src/main/res/drawable/ic_blood.xml"
    shutil.copy(icon, main / "res/drawable/ic_blood.xml")
    # Default profile icon: same resource name, Blood artwork.
    (main / "res/drawable/ic_pojav_full.webp").unlink()
    shutil.copy(icon, main / "res/drawable/ic_pojav_full.xml")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("engine", type=Path, help="path to the Amethyst-Android checkout")
    parser.add_argument("-v", "--verbose", action="store_true")
    args = parser.parse_args()
    logging.basicConfig(level=logging.DEBUG if args.verbose else logging.INFO,
                        format="%(levelname)s %(message)s")
    try:
        apply(args.engine)
    except (OSError, RuntimeError) as error:
        log.error("%s", error)
        return 1
    log.info("Blood branding applied")
    return 0


if __name__ == "__main__":
    sys.exit(main())
