# Python Tools Hub

Native Android app (Java, XML layouts, no WebView, no AndroidX) that lets you
write Python scripts and turn them into persistent tools.
Package: `com.striker4k.pythonhub` · minSdk 24 (Android 7.0) · targetSdk 34.

## Important: build status
This project was written without access to an Android SDK or the internet, so
it has **not been compiled or run on a device**. The Python runner
(`app/src/main/python/hub_runner.py`) was tested on desktop Python; the Java
and XML were only checked for well-formedness and resource references.
Expect to fix small first-build errors. Chaquopy/AGP/Gradle versions in
`build.gradle` must be a compatible set; check the Chaquopy docs for the
combination you use.

## Build (Android Studio — recommended)
1. Install Android Studio and a desktop Python 3.8+ (Chaquopy build-time need).
2. Open this folder, let Gradle sync (internet needed once to download
   Gradle, AGP and Chaquopy). Android Studio creates `gradlew` for you;
   otherwise run `gradle wrapper --gradle-version 8.2`.
3. Run on a device/emulator (arm64-v8a, armeabi-v7a or x86_64).
Command line: `./gradlew assembleDebug` → `app/build/outputs/apk/debug/`.

## CodeAssist / AIDE
The Java sources compile in CodeAssist: Chaquopy is reached through reflection
(`RunnerService.callPython`), so no Chaquopy import is needed. UI, editor,
database and tool management all work there.
**Running scripts needs the Chaquopy Gradle plugin, which CodeAssist cannot run.**
A CodeAssist-built APK shows "embedded Python runtime is not part of this
build" when you tap Run (nothing is simulated).
To get a APK that really runs Python, build with Android Studio, or push the
project to GitHub and run the included workflow (`.github/workflows/build.yml`,
Actions tab -> Build APK) and download the APK. Unverified: I could not run it.
For AIDE add `package="com.striker4k.pythonhub"` to the manifest.

## How it works
* Screens: Home, Tools, Settings, Menu (bottom nav), New Feature, Code
  Execution ("Tool Added"), Custom Tool details.
* No example tools are bundled. Tools appear only after you create them.
* New Feature: name, description, code editor (line numbers, syntax
  highlighting, auto-indent, Tab, copy/paste/select all/clear), Validate,
  Run Code, output area, Add as Tool.
* Tools are stored in SQLite (`tools.db`: id, name, description, code,
  created_at, icon, inputs + a `history` table) and survive restarts.
* Scripts NEVER run automatically; only when you tap Run.

## Writing a tool
```python
INPUTS = [("a", "First number", "1"), ("b", "Second number", "2")]  # optional

def run(a, b):
    return {"sum": int(a) + int(b)}
```
`print()` output and the return value are both shown (dict/list are
pretty-printed JSON). `run()` may take no args, named args matching INPUTS,
one dict arg, or `**kwargs`. INPUTS is read with `ast.literal_eval`, so
validation never executes your code.

## Security model (read this)
* Python runs only in a separate Android process (`:sandbox`) that the app
  kills if a script hangs (10 s soft limit, +10 s hard kill).
* The app declares **no permissions** (no internet, no storage).
* Blocked imports: os, sys, subprocess, socket, ctypes, io, pathlib, threading,
  importlib, … `open()` is confined to `files/sandbox/`; 10 MB quota.
* Limits: 10 s run time, 64 KB output, ~400 MB memory (checked while Python
  lines execute).
* **Python sandboxing has limitations.** These guards are best-effort and a
  determined script can escape them (e.g. via object introspection). A single
  C-level call (huge allocation, long `time.sleep`) is only stopped by the
  hard process kill. Only run code you trust.

## Source layout
```
app/src/main/python/hub_runner.py     validator + limited runner
java/.../python/                      PythonBridge, RunnerService (:sandbox)
java/.../data/                        SQLite + models
java/.../ui/                          activities, tab screens, CodeEditorView
res/drawable/                         all icons are vector (SVG-style) paths,
                                      incl. ic_python_logo (= launcher icon)
```
## Icons / logo
Every icon is a vector drawable. The Python logo (`ic_python_logo.xml`,
adaptive launcher icon) is a hand-drawn two-snake mark, not the official
PSF artwork; replace the two paths with the official SVG if you want it exact.
