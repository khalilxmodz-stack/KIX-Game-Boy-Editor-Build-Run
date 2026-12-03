# KIX Game Boy Studio

A portrait Android C IDE for Nintendo Game Boy homebrew, with a classic Turbo C-inspired editor.

## Editor

- Portrait-only Android interface, sized like a normal phone app.
- Turbo C-inspired blue workspace, menu bar, toolbar, line gutter and a dedicated Tab key.
- C syntax highlighting, line numbers and automatic indentation copied from the previous line when Enter is pressed.
- Animated startup screen branded “GAME BOY DEV — BY KHALIL XMODZ™”.
- Open and save source files through Android's Storage Access Framework.
- Local project creation with `main.c`, Makefile and README.
- A built-in library of standalone C examples covering input, tiles, sprites, movement, scrolling, timing, arrays, functions, structures and simple game states.
- Contextual Visual Studio-style IntelliSense for C/GBDK keywords, APIs, macros, local/global variables and functions declared in the current source.
- A non-focusable completion popup that keeps the Android keyboard open while typing and selecting suggestions.
- A scrollable Game Boy development guide covering hardware, display, tiles, sprites, input, timing, memory and project structure.
- An adaptive line-number gutter with a highlighted active line, Find, Go to line, font size and word wrap.
- Local draft recovery.

## GBDK compiler

The APK build workflow downloads and packages **GBDK Emscripten 1.0.2** into the app. Its preprocessor, SDCC compiler, GBZ80 assembler and linker run as WebAssembly modules inside Android WebView; the Build command produces a `.gb` ROM locally and offers Run or Export.

Important compatibility note:
- This is a **legacy GBZ80-targeting GBDK build**, not the current GBDK-2020 4.x / SM83 toolchain.
- It is a first working compiler integration for classic Game Boy C projects. Newer GBDK-2020-only APIs, modern SM83-specific features and Game Boy Color development are not promised.
- The Emscripten compiler package is not a native Linux executable, so no Linux binary is run on Android.
- Every Build creates fresh SDCC, assembler and linker WebAssembly runtimes in isolated iframes, then destroys them after completion. This resets their virtual filesystems and WebAssembly heaps to avoid stale state on repeated builds.
- The compiler package is staged by `scripts/prepare_compiler.py` during GitHub Actions and included in the APK assets. The generated compiler assets are intentionally not checked into the repository.

Upstream compiler project: https://github.com/chrismaltby/gbdk-emscripten

## Embedded emulator

The app integrates the MIT-licensed Peanut-GB C99 emulator core through JNI.

- Original Nintendo Game Boy (DMG) emulation.
- Native ARMv7 and ARM64 builds.
- 160x144 frame output rendered in the Android activity.
- Touch controls: D-pad, A, B, Select and Start.
- Reset and pause/resume controls.
- Battery-backed cartridge RAM is stored in the app's private files directory.
- Built ROMs can be launched directly in the embedded emulator or exported as `.gb`.

Current emulator limits:
- DMG mode only; not a Game Boy Color emulator.
- Audio is disabled in this build.
- Compatibility is limited to cartridge types supported by Peanut-GB.

Upstream emulator: https://github.com/deltabeard/Peanut-GB  
License: `third_party/Peanut-GB/LICENSE`

## Android build

GitHub Actions installs Android NDK 27.2.12479018 and CMake 3.22.1, stages the GBDK WebAssembly compiler assets, and builds the debug APK with both:
- `armeabi-v7a`
- `arm64-v8a`

Download the `KIX-Game-Boy-Studio-debug` artifact from the completed Android APK workflow. Current app version: **1.5.0**.

## Target

- Portrait Android UI, minimum API 23
- Java 17
- Android NDK / CMake
- GBDK Emscripten legacy GBZ80 compiler
- Peanut-GB DMG emulator

## Credits

- App: **khalilxmodz™**
- Compiler: **GBDK Emscripten** and SDCC; see `app/src/main/assets/compiler/THIRD_PARTY_NOTICES.txt` and `SDCC-COPYING` inside the APK assets.
- Emulator: **Peanut-GB** by Mahyar Koshkouei, with additional upstream attributions in its header and license.


## Learning material

- `app/src/main/assets/guide/gameboy_guide.txt` is packaged in the app and opened by the **GUIDE** toolbar button or Help menu.
- `app/src/main/assets/examples/` contains independent C starter programs. Use **File → Examples** to load one into the editor.
- IntelliSense extracts function and variable declarations from the open source file and combines them with the classic GBDK GBZ80 API symbol set. This editor's compiler remains the legacy GBZ80 toolchain described above.


## Editor input, startup screen and Terminal

- The bottom function-key strip has been removed; its Help, Save, Open, Build and Run actions remain available from the menus and toolbar.
- The dedicated **TAB** button inserts four spaces. Pressing Enter repeats the leading spaces or tabs from the previous line, preserving indentation throughout the source file.
- The branded startup screen shows “GAME BOY DEV” and “BY KHALIL XMODZ™” with an animated loading bar.
- Syntax highlighting updates the existing editable text spans in place, avoiding full-text replacement on every keystroke so the Android keyboard can retain its active numeric/symbol page.
- Drag the small grip directly above the Terminal upward to enlarge it or downward to shrink it. The selected Terminal height is saved on the device.
