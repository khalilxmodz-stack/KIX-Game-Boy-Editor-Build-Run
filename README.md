# KIX Game Boy Studio

**A mobile-first C development environment for original Nintendo Game Boy (DMG) homebrew.**

<div align="center">

<img src="icon_app.png" alt="KIX Game Boy Studio icon" width="150">

**GAME BOY DEV · BY KHALIL XMODZ™**

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android)](https://www.android.com/)
[![Language](https://img.shields.io/badge/Language-C-00599C?logo=c)](https://en.cppreference.com/w/c)
[![Version](https://img.shields.io/badge/Version-1.9.0-blue)](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run)
[![Build](https://img.shields.io/badge/Build-GitHub_Actions-2088FF?logo=githubactions)](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run/actions)

**Write C · Build a ROM · Play it with graphics and stereo Game Boy sound**

</div>

---

## Overview

KIX Game Boy Studio is an Android application for creating original Game Boy games in C directly on a phone. It combines a code editor, a bundled legacy GBDK compiler running through WebAssembly, multi-file project support, learning material, starter examples and an embedded DMG emulator.

Edit C source files, build a .gb ROM locally, launch it in the built-in emulator, or export it for use in another emulator.

**Target:** original monochrome Game Boy (DMG). This is not a Game Boy Color development environment.

## What's new in 1.9.0

- Enabled the Game Boy APU in the embedded Peanut-GB emulator.
- Integrated MiniGB APU for the four DMG sound channels: pulse channel 1 with sweep, pulse channel 2, programmable wave and noise.
- Streams stereo 16-bit PCM to Android AudioTrack at 44.1 kHz.
- Added a Sound On/Off control to the emulator.
- Added a C sound-register example for a classic square-wave beep.
- Expanded the in-app guide with 33 chapters covering C, Game Boy hardware, audio, graphics, memory, projects and debugging.
- Improved IntelliSense-style completion with project declarations, struct-member suggestions, fuzzy matching, Game Boy sound-register symbols and code templates.
- Reduced the completion popup footprint: seven compact rows maximum, with adaptive width for phone screens.
- Added 20 new editor palettes for a total of 26 themes, including C64, DOS, Amber, Matrix, Dracula, Monokai, Nord, Solarized, Gruvbox, Cyberpunk, Rose, Mint, Sunset, Ice, Blueprint and Forest.
- Added a dedicated C language guide covering fundamentals, functions, arrays, pointers, structures, standard-style input/output, Game Boy joypad input and screen text output.
- Redesigned the touch controller with a drawn cruciform D-pad, textured action buttons and classic Game Boy-inspired SELECT/START controls.
- Added **KIX Sky Raid**, a complete playable vertical air-combat shooter for the original Game Boy DMG.
- Added a CI compile-and-link check for the full game source and a separate downloadable `.gb` ROM artifact.

## Main features

### C code editor
- C syntax highlighting and dynamic line numbers.
- .c and .h project tabs.
- Project-wide completion candidates collected from source and header files.
- Prefix, substring and fuzzy-subsequence matching.
- Contextual struct-member suggestions after dot and arrow operators when the type can be resolved.
- Snippets for loops, a Game Boy main loop, sprite/background setup and a simple sound beep.
- Automatic bracket/quote pairing, indentation and a top-toolbar TAB button.
- Find, Go to Line, font-size and word-wrap controls.
- 26 selectable classic and modern editor themes.
- Compact contextual completion popup designed for portrait phone screens.
- Open and save source files using Android's Storage Access Framework.
- Local draft recovery.

### Build system
- Bundled GBDK Emscripten 1.0.2 legacy GBZ80 compiler.
- Compiles each .c file separately and links objects into one Game Boy ROM.
- Resolves local .h project headers.
- Runs compiler components as WebAssembly modules inside Android WebView.
- Can launch the ROM in the embedded emulator or export the .gb file.

### Built-in DMG emulator
- Peanut-GB C99 CPU/video emulator core.
- 160 × 144 display and a classic Game Boy-inspired touch controller with a cruciform D-pad and separate A/B action keys.
- Battery-backed cartridge RAM save import/export.
- MiniGB APU audio emulation with four DMG channels.
- 44.1 kHz stereo output through Android AudioTrack.
- On-screen Sound On/Off control.
- If Android rejects the requested audio format, the emulator can continue silently.

**Important sound note:** The original Game Boy does not contain a library of recorded songs or sound effects. Its APU generates sound using four hardware channels. The emulator recreates those channels; each game supplies its own notes, melodies and effects by writing sound registers.

## Compiler compatibility

This release bundles **GBDK Emscripten 1.0.2**, which targets the classic GBZ80 toolchain. It is not GBDK-2020 4.x / modern SM83. Use APIs compatible with the bundled legacy headers. Modern GBDK tutorials can contain functions or types unavailable in this release.

Upstream compiler: [chrismaltby/gbdk-emscripten](https://github.com/chrismaltby/gbdk-emscripten).

## Audio implementation

Peanut-GB intentionally leaves the APU implementation to its frontend. KIX Game Boy Studio connects MiniGB APU to Peanut-GB's audio_read() and audio_write() hooks, then forwards interleaved stereo PCM samples to Android AudioTrack.

The APU models:
1. Pulse channel 1 with frequency sweep.
2. Pulse channel 2.
3. Programmable wave channel.
4. Noise channel.

The source and license are included in app/src/main/cpp/minigb_apu.c, minigb_apu.h and third_party/MiniGB-APU-LICENSE. MiniGB APU is distributed under the MIT license. Upstream source: [deltabeard/Peanut-GB](https://github.com/deltabeard/Peanut-GB/tree/master/examples/sdl2/minigb_apu).

The emulator frame loop is paced close to the DMG's native 59.73 Hz refresh rate (70,224 CPU cycles per frame) so audio does not drift simply because the phone is rendering frames too quickly. Audio is generated once per emulated frame, so this remains a lightweight approximation rather than a cycle-perfect audio timing model.

## IntelliSense-style completion

The editor provides:
- C keywords, core types, common library names and GBDK/Game Boy symbols.
- Declarations discovered across the project's .c and .h files.
- Function, variable, macro, typedef, enum, struct-field and sound-register suggestions.
- Suggestions filtered from comments and quoted literals.
- Prefix, substring and fuzzy-subsequence matching with ranking.
- Member suggestions after a struct variable's dot or arrow operator when the type is recognised.
- Code templates that insert multi-line blocks and place the cursor where editing should continue.

**Scope:** This is a lightweight local completion engine, not the full Visual Studio C/C++ language service or a Clang-based semantic analyzer. Complex macros, nested scopes, conditional compilation, pointer aliases and advanced C declarations may not be resolved perfectly.

## Guide and examples

The in-app Game Boy guide is stored in app/src/main/assets/guide/gameboy_guide.txt. Its 33 chapters cover:
- C data types, variables, qualifiers, expressions and control flow.
- Functions, arrays, strings, pointers, structures, enumerations, unions and macros.
- Multi-file project organisation and header guards.
- DMG display, tiles, background/window maps, sprites and palettes.
- Controller input and frame timing.
- Game Boy APU channels, sound registers, wave and noise.
- Memory, performance, interrupts, debugging and API quick reference.

A separate C Language Guide is stored in app/src/main/assets/guide/c_language_guide.txt. It teaches C fundamentals and explains the difference between desktop standard input/output and real Game Boy input through joypad() and text output through the GBDK console. Bundled C examples are under app/src/main/assets/examples/, including sound_test.c and **air_combat.c** (KIX Sky Raid).

### KIX Sky Raid — Air Combat
Open **File → Examples → Air Combat** to copy the full game into the current project. Build the project, then press **RUN** to play it in the embedded DMG emulator. Controls: D-pad to fly, **A** to fire, **B** to use one of three smart bombs, and **START** to pause/resume. Shoot enemy aircraft, dodge enemy fire, collect score, survive increasingly fast waves and restart after Game Over. The Android CI workflow also publishes `KIX-Sky-Raid.gb` as a separate Game Boy ROM artifact.

## Android compatibility

| Setting | Value |
|---|---|
| Minimum Android | 6.0 / API 23 |
| Target SDK | 35 |
| Application ID | com.kix.gameboystudio |
| Version | 1.9.0 (versionCode 11) |
| Java | 17 |
| Gradle | 8.9 in CI |
| Android NDK | 27.2.12479018 |
| CMake | 3.22.1 |
| Native ABIs | ARMv7 and ARM64 |
| Orientation | Portrait |

Audio uses Android's streaming AudioTrack API. Device audio routing, available formats and performance may differ.

## Build from source

### GitHub Actions
1. Open the [Actions page](https://github.com/khalilxmodz-stack/KIX-Game-Boy-Editor-Build-Run/actions).
2. Select **Android APK**.
3. Run the workflow or push a commit to main.
4. Download the KIX-Game-Boy-Studio-debug artifact.

### Local build
Requirements: JDK 17, Android SDK platform 35, build-tools 35.0.0, Android NDK 27.2.12479018, CMake 3.22.1 and Gradle 8.9.

~~~bash
python3 scripts/prepare_compiler.py
gradle --no-daemon :app:assembleDebug
~~~

APK output: app/build/outputs/apk/debug/app-debug.apk

## Project structure

~~~
app/src/main/
├── assets/
│   ├── compiler/       # GBDK WebAssembly compiler assets
│   ├── examples/       # C starter examples
│   └── guide/          # In-app development guide
├── cpp/
│   ├── peanut/         # Peanut-GB emulator core
│   ├── minigb_apu.c    # DMG APU implementation
│   ├── minigb_apu.h
│   └── native_emulator.c
├── java/com/kix/gameboystudio/
│   ├── CodeEditorView.java
│   ├── EmulatorActivity.java
│   ├── GBDKCompiler.java
│   └── MainActivity.java
└── res/
~~~

## Known limitations

- Original DMG only; Game Boy Color graphics and modes are not supported.
- The compiler is a legacy GBDK/GBZ80 build, not modern GBDK-2020.
- Peanut-GB has limited cartridge-controller support and is not a cycle-perfect full-compatibility emulator.
- Audio is produced by MiniGB APU once per emulated frame and may differ from cycle-accurate hardware timing.
- IntelliSense-style completion is heuristic and cannot resolve every valid C construct.
- Native builds include ARMv7 and ARM64. Other CPU architectures are not packaged.

## Credits and licenses

- **Peanut-GB** — Game Boy DMG emulator core, MIT license; [upstream project](https://github.com/deltabeard/Peanut-GB).
- **MiniGB APU** — Game Boy APU implementation based on MiniGBS, MIT license; copyright Alex Baines and Mahyar Koshkouei. See third_party/MiniGB-APU-LICENSE.
- **GBDK Emscripten** — compiler toolchain; see upstream license and included third-party notices.
- **KIX Game Boy Studio** — Android editor and integration by **KHALILXMODZ™**.

---

Made with C and curiosity. **GAME BOY DEV · BY KHALIL XMODZ™**
