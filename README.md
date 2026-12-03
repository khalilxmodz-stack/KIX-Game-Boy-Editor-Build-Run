# KIX Game Boy Studio

A portrait Android C editor for Nintendo Game Boy development, with a classic Turbo C-inspired interface.

## Editor

- Portrait-only Android interface (not a handheld-console-shaped app).
- Turbo C-inspired blue workspace, menu bar, toolbar, line gutter and function-key strip.
- C syntax highlighting for common C and GBDK tokens.
- Open and save C/header/text files through Android's Storage Access Framework.
- Local project creation with main.c, Makefile and README.
- Starter examples for Hello World, button input and background tiles.
- Find, go-to-line, GBDK quick insert, font size, line numbers and word wrap.
- Local draft recovery.

## Embedded emulator

The app integrates the MIT-licensed Peanut-GB C99 emulator core through JNI.

- Original Nintendo Game Boy (DMG) emulation.
- Native ARMv7 and ARM64 builds.
- 160x144 frame output rendered in the Android activity.
- Touch controls: D-pad, A, B, Select, Start.
- Reset and pause/resume controls.
- Battery-backed cartridge RAM is stored in the app's private files directory.
- ROM header and supported cartridge validation are handled by the core.

Limitations:
- This core targets original DMG Game Boy. It is not a Game Boy Color (CGB) emulator.
- The current integration disables audio. Video and controls are implemented.
- Emulator compatibility depends on Peanut-GB's supported mapper list and emulation accuracy.

Upstream: https://github.com/deltabeard/Peanut-GB
License: see third_party/Peanut-GB/LICENSE and the notice at the top of the vendored header.

## GBDK compiler status

The GBDK/SDCC compiler is not yet packaged in this Android APK. The Build command remains explicit about that and does not create a fake ROM. The compiler toolchain is being handled as a separate native Android port, because GBDK's desktop Linux executables are not Android/Bionic executables.

## Android build

The GitHub Actions workflow installs Android NDK 27.2.12479018 and CMake 3.22.1, then builds the debug APK with both:
- armeabi-v7a
- arm64-v8a

Download the `KIX-Game-Boy-Studio-debug` artifact from the completed Android APK workflow.

## Target

- Android portrait UI
- Minimum Android API 23
- Java 17
- Android NDK / CMake
- GBDK-2020 C projects

## Credits

- App: **khalilxmodz™**
- Emulator core: **Peanut-GB** by Mahyar Koshkouei, with SameBoy-derived portions credited in the upstream header.
