<div align="center">

# KIX Game Boy Studio

**A mobile-first C development environment for classic Nintendo Game Boy homebrew.**

<img src="icon_app.png" alt="KIX Game Boy Studio app icon" width="180">

### GAME BOY DEV · BY KHALIL XMODZ

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com/)
[![Language](https://img.shields.io/badge/Editor-C-00599C?logo=c)](https://en.cppreference.com/w/c)
[![Build](https://img.shields.io/badge/Build-GitHub%20Actions-2088FF?logo=githubactions&logoColor=white)](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run/actions)
[![Version](https://img.shields.io/badge/Version-1.6.0-blue)](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run)

**Write C code · Build a Game Boy ROM · Test it in the built-in emulator**

</div>

---

## Overview

**KIX Game Boy Studio** is an Android application for writing and experimenting with C programs for the original Nintendo Game Boy (DMG). It brings a code editor, a bundled legacy GBDK-based compiler, learning material, starter examples and an embedded Game Boy emulator into one portrait-oriented mobile workspace.

The project is designed to make classic handheld development approachable directly from an Android phone. You can edit source code, compile it into a `.gb` ROM, run supported ROMs in the app, or export the ROM for use elsewhere.

> **Project scope:** This release targets the original monochrome Game Boy (DMG). It is not a Game Boy Color development environment, and its bundled compiler is a legacy GBZ80 toolchain rather than modern GBDK-2020.

## Contents

- [Features](#features)
- [Screens and workflow](#screens-and-workflow)
- [Code editor](#code-editor)
- [Compiler and ROM building](#compiler-and-rom-building)
- [Built-in emulator](#built-in-emulator)
- [Learning guide and examples](#learning-guide-and-examples)
- [Android compatibility](#android-compatibility)
- [Build the project](#build-the-project)
- [Project structure](#project-structure)
- [Known limitations](#known-limitations)
- [Troubleshooting](#troubleshooting)
- [Third-party software and licenses](#third-party-software-and-licenses)
- [Credits](#credits)

## Features

### Mobile code editor
- Portrait Android interface with a classic Turbo C-inspired workspace.
- C syntax highlighting and a line-number gutter with active-line indication.
- Multi-file project workspace with `.c` and `.h` tabs.
- Compile every C source file and link one ROM with project headers.
- Expanded project-wide IntelliSense for C and supported GBDK symbols, plus declarations discovered across project files.
- Completion suggestions that do not take focus away from the editor or close the keyboard while typing.
- A top-toolbar **TAB** control that inserts four spaces.
- Automatic indentation, paired brackets and quotes, and delayed syntax highlighting to avoid interrupting keyboard composition.
- Find, Go to Line, font-size and word-wrap controls.
- Open and save source files using Android's Storage Access Framework.
- Local draft recovery.
- No permanent Terminal panel; build details are shown in a copyable dialog when requested or when a build fails.

### Project tools
- Create local projects with `main.c`, a Makefile and a README.
- Add multiple `.c` sources and `.h` headers, switch between files using tabs, and build all C translation units into one ROM.
- Load one of the bundled C examples into the editor.
- Access the built-in Game Boy development guide.
- Build a ROM, launch it in the emulator, or export the generated `.gb` file.

### Branded startup
The startup screen displays **GAME BOY DEV** and **BY KHALIL XMODZ™**, with an animated loading indicator.

## Screens and workflow

The typical development loop is:

1. **Create or open source code.** Start with a blank file, a local project or one of the examples.
2. **Write C.** Use syntax highlighting, code completion, Tab and automatic indentation.
3. **Build.** The bundled compiler toolchain processes the source in the app and generates a Game Boy `.gb` ROM.
4. **Run.** Open the built ROM in the embedded DMG emulator.
5. **Export.** Save the ROM file to use with another compatible emulator or flash cartridge.

The editor and compiler are intended for small homebrew projects and learning. ROM compatibility depends on the compiler target and the emulator's supported cartridge features.

## Code editor

The editor is designed for phone-sized screens while retaining familiar IDE features.

| Control / feature | What it does |
|---|---|
| **TAB** | Inserts four spaces at the cursor |
| **Enter** | Starts a new line and repeats the previous line's indentation |
| **IntelliSense** | Suggests supported language keywords, GBDK symbols and declarations in the current file |
| **Find** | Searches text in the open source file |
| **Go to Line** | Moves the cursor to a selected line |
| **Font size** | Changes the editor text size |
| **Word wrap** | Toggles line wrapping |
| **FILES** | Opens the current project's `.c` and `.h` files |
| **Open / Save** | Uses Android's system file picker |

The TAB control is in the top toolbar. The editor uses the available vertical space instead of reserving a permanent output panel.

## Compiler and ROM building

KIX Game Boy Studio packages **GBDK Emscripten 1.0.2**. Its compiler components run as WebAssembly modules inside Android WebView. The build pipeline includes the preprocessor, SDCC compiler, GBZ80 assembler and linker. Every `.c` file is compiled separately, then all objects are linked into a single ROM. Local `.h` files are found through the project include path.

- Compilation is performed locally within the app after the compiler assets have been packaged.
- The expected output is a Game Boy `.gb` ROM.
- The app can pass a successful build to its embedded emulator or export the ROM.
- The Android GitHub Actions workflow stages the compiler package using `scripts/prepare_compiler.py`; generated compiler assets are not committed to the repository.
- Each build uses fresh isolated WebAssembly runtimes for the compiler, assembler and linker to avoid carrying stale virtual filesystem or memory state between builds.

### Important compiler compatibility

This release uses a **legacy GBZ80-targeting GBDK Emscripten toolchain**. It is not the modern GBDK-2020 4.x / SM83 toolchain.

Consequently:
- Use source code and APIs compatible with the bundled legacy toolchain.
- Do not assume modern GBDK-2020-only APIs or SM83-specific features are available.
- Game Boy Color development is outside the supported scope of this build.

Upstream compiler project: [chrismaltby/gbdk-emscripten](https://github.com/chrismaltby/gbdk-emscripten).

## Built-in emulator

The application integrates the **Peanut-GB** C99 emulator core through JNI.

| Emulator detail | Current implementation |
|---|---|
| System | Original Nintendo Game Boy (DMG) |
| Display | 160 × 144 pixels |
| Input | On-screen D-pad, A, B, Select and Start |
| Controls | Reset and pause / resume |
| Native ABIs | ARMv7 (`armeabi-v7a`) and ARM64 (`arm64-v8a`) |
| Save data | Battery-backed cartridge RAM stored in the app's private files directory |

### Emulator limitations
- DMG emulation only; Game Boy Color mode is not implemented.
- Audio is disabled in this build.
- Supported cartridge and memory-controller types are limited to those implemented by Peanut-GB.

Upstream emulator: [deltabeard/Peanut-GB](https://github.com/deltabeard/Peanut-GB).

## Learning guide and examples

The app includes learning resources for getting started with Game Boy programming.

- **Guide:** `app/src/main/assets/guide/gameboy_guide.txt` — opened from the GUIDE toolbar button or Help menu.
- **C examples:** `app/src/main/assets/examples/` — independent starter programs covering topics such as input, tiles, sprites, movement, scrolling, timing, arrays, functions, structures and simple game states.
- **Examples menu:** use **File → Examples** to load a bundled example into the editor.

The expanded guide covers multi-file projects, headers, functions, types, input, graphics, memory and debugging. Check API compatibility with the legacy compiler in this release.

## Android compatibility

| Requirement | Configuration |
|---|---|
| Operating system | Android |
| Minimum Android version | Android 6.0 (API 23) |
| Target SDK | Android 15 / API 35 |
| Application ID | `com.kix.gameboystudio` |
| Current version | `1.6.0` (versionCode 8) |
| Java | 17 |
| Android Gradle build | Gradle 8.9 in CI |
| Android NDK | 27.2.12479018 |
| CMake | 3.22.1 |
| Native ABIs | ARMv7 and ARM64 |
| UI orientation | Portrait |

The APK includes both supported native ABI variants. Actual performance and compatibility can vary by Android device and by the ROM being tested.

## Build the project

The repository is configured to build the Android debug APK through GitHub Actions.

### Automatic build (recommended)

1. Open the [Actions page](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run/actions).
2. Select the **Android APK** workflow.
3. Run the workflow manually, or push a commit to `main`.
4. Wait for the build job to complete successfully.
5. Open the completed workflow run and download the **KIX-Game-Boy-Studio-debug** artifact.
6. Extract the downloaded ZIP to get the debug APK.

### Build locally

A local build environment needs:
- JDK 17
- Android SDK platform 35 and build-tools 35.0.0
- Android NDK 27.2.12479018
- CMake 3.22.1
- Gradle 8.9

Then run:

```bash
python3 scripts/prepare_compiler.py
gradle --no-daemon :app:assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The compiler preparation step downloads and stages the required WebAssembly compiler assets before Gradle packages the app.

## Project structure

```text
.
├── .github/
│   └── workflows/
│       └── android.yml          # Android CI build
├── app/
│   ├── build.gradle             # Android app configuration
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/
│       │   ├── examples/        # Bundled C examples
│       │   ├── guide/           # Game Boy development guide
│       │   └── compiler/        # Generated during CI build
│       ├── cpp/                 # JNI and Peanut-GB native code
│       └── java/com/kix/gameboystudio/
│           ├── MainActivity.java
│           ├── EmulatorActivity.java
│           ├── CodeEditorView.java
│           └── GBDKCompiler.java
├── scripts/
│   └── prepare_compiler.py     # Stages GBDK WebAssembly assets
├── third_party/
│   └── Peanut-GB/               # Emulator source and license
├── icon_app.png                # App artwork used for the launcher icon
├── README.md
└── settings.gradle
```

## Known limitations

This is an actively developed project. The following are intentional limitations of the current release:

- The compiler is the legacy GBDK Emscripten GBZ80 toolchain, not GBDK-2020.
- The emulator targets original DMG hardware only.
- Emulator audio is disabled.
- Emulator cartridge support follows Peanut-GB's implementation.
- Modern Game Boy Color APIs and features are not supported.
- The project currently produces a debug APK through the documented CI workflow; a signed release package is a separate release task.

## Troubleshooting

**The Build action reports a compiler error**
- Check that the source uses syntax and APIs supported by the bundled legacy GBZ80 toolchain.
- Try a small bundled example to verify the compiler setup.
- Remember that modern GBDK-2020 APIs may not be available.

**The ROM builds but does not run correctly**
- Confirm that the ROM targets original DMG hardware.
- Check whether it relies on audio, Game Boy Color features or an unsupported cartridge type.
- Try another compatible ROM to distinguish a project issue from an emulator limitation.

**The editor keyboard or completion popup behaves unexpectedly**
- Tap back into the source editor to restore text input.
- Use the dedicated TAB control if the Android keyboard does not provide a Tab key.

**The build workflow fails**
- Open the failed run on the Actions page and inspect the failing step.
- Check compiler asset preparation, Android SDK / NDK setup and Gradle output.

## Third-party software and licenses

This project includes or packages third-party components. Their original license notices must be retained when redistributing the relevant components.

- **Peanut-GB:** MIT License — see `third_party/Peanut-GB/LICENSE`.
- **GBDK Emscripten / SDCC:** consult the upstream project and the notices packaged under `app/src/main/assets/compiler/`, including `THIRD_PARTY_NOTICES.txt` and `SDCC-COPYING`.
- Other bundled dependencies retain their own license terms.

This README describes the application; it does not replace the license files distributed with third-party components.

## Credits

**Created and maintained by [KHALILXMODZ](https://github.com/khalilxmodz-stack).**

- Application concept, Android editor integration and project maintenance: **KHALILXMODZ™**
- Compiler: [GBDK Emscripten](https://github.com/chrismaltby/gbdk-emscripten) and SDCC contributors.
- Emulator: [Peanut-GB](https://github.com/deltabeard/Peanut-GB) by Mahyar Koshkouei and its contributors.

---

<div align="center">

**KIX GAME BOY STUDIO**  
*GAME BOY DEV · BY KHALIL XMODZ™*

[Repository](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run) · [Issues](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run/issues) · [Actions](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run/actions)

</div>
