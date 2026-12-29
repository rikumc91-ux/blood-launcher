# Blood Launcher 0.1.0

Java Edition. Reimagined for Mobile.

## Build the APK
On GitHub (no PC needed): upload these files to a new repository (keep the hidden
`.github` folder), open **Actions**, run **Build debug APK**, then download the artifact.

On a PC with JDK 17, Android SDK 35 and Gradle 8.9: `gradle :app:assembleDebug`

## Status
| Part | State |
|---|---|
| Manifest parsing, library rules, verified downloads, path safety | Tested (6 checks) |
| Android home screen, icon, APK build | Builds in GitHub Actions, not yet tested on a device |
| Game assets, Microsoft login, Java runtime, renderer, game launch | Not built |
| Controls, mods, wardrobe, 3D character, Discord presence, crash tools, settings | Not built |

The home screen is a plain first version, not yet the premium design (no glass blur,
animations or floating effects).

## Licensing
No code was copied from PojavLauncher, Amethyst or CS Launcher. Gson (Apache-2.0) is a
dependency. Reusing GPL-3.0 code later (CS Launcher is GPL-3.0) means releasing
Blood Launcher under GPL-3.0.

Not affiliated with Mojang or Microsoft. Game files are not included.
