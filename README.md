# PyRun

A full Python runner for Android. Free, no locked modules, no paywall.

- **Real CPython 3.13** on the device (via Chaquopy), with the full standard library
- **pip that actually works**: install any pure-Python package from PyPI, including packages that only ship source (sdists are built right on the phone with setuptools, flit, hatchling, poetry-core or pdm-backend)
- **Native packages** such as numpy, pandas, matplotlib and pillow install from Android wheels (PyPI and the Chaquopy wheel repository)
- **Code editor** built on sora-editor: TextMate Python highlighting, autocomplete, bracket matching, indent guides, sticky scroll, pinch zoom, find and replace, undo/redo, tabs
- **Extra key row**: tab, arrows (hold to repeat), home/end and every symbol you need for Python
- **Console** with `input()` support, ANSI colors (works with `rich`, `colorama`), `\r` progress bars, and `matplotlib` plots rendered inline
- **Stop button** that interrupts loops, `time.sleep` and `input()`, plus a hard "Restart Python" for code stuck in native calls
- Workspace with multiple files, import from device, export, share, examples

## Install

Grab the newest APK from [Releases](../../releases) and open it on your phone (allow installs from unknown sources). Every build is signed with the same key, so new versions install over old ones.

## Using pip

Open ☰ → **Packages · pip**:

- type names in the install box (`requests rich numpy==2.2`) and tap **install**
- or run any pip command in the **pip command** box (`pip show rich`, `pip list --outdated`, `pip download …`)
- tap a package to see `pip show`, tap the bin icon to uninstall

Packages go into the app's own `site-packages`, so they are importable from every script.

### What can't be installed

Android has no C compiler, so a package that only ships C/C++/Rust **source** (no wheel for Android) can't be built on the phone. Most popular native packages already have Android wheels; pure-Python packages always work.

## Build it yourself

GitHub Actions builds the APK on every push to `main` (see `.github/workflows/build.yml`).

Locally you need JDK 17, the Android SDK and Python 3.13 on your PATH:

```
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`.

## Signing

`app/pyrun-dev.keystore` is a public sideload key (password `pyrundev`) so CI builds can update each other. If you ever publish to a store, generate your own key and keep it out of the repo.

## Project layout

```
app/src/main/python/pyrun_core.py   runtime: runner, stdin/stdout bridge, stop, in-process pip
app/src/main/java/com/imshad/pyrun/ Android UI (editor, console, packages)
app/src/main/assets/wheels/         pip + build backends bundled into the app
app/src/main/assets/textmate/       Python grammar + PyRun Neon theme
```
