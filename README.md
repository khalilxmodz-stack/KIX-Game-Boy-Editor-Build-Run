# KIX Game Boy Studio

A portrait Android C editor for Nintendo Game Boy development, designed around the classic Turbo C IDE appearance.

## Current prototype

- Portrait Android interface, not a handheld-console-shaped UI.
- Turbo C-inspired blue workspace, menu bar, toolbar, line gutter and function-key strip.
- C syntax highlighting for common C and GBDK tokens.
- Open and save C/header/text files through Android's Storage Access Framework.
- Local project creation with main.c, Makefile and a README.
- Starter examples for Hello World, button input and background tiles.
- Find, go-to-line, quick GBDK API insertion, font size, line numbers and word wrap.
- Local draft recovery.
- Game Boy ROM header inspector.
- GitHub Actions workflow for building a debug APK.

## Build status

The Build command checks for an Android-compatible GBDK compiler at:

    files/toolchain/gbdk/bin/lcc

The current APK workflow does not package that compiler yet. Official GBDK Linux ARM64 binaries are not automatically Android/Bionic executables, so the app reports the missing toolchain instead of claiming that a ROM was built.

The Run/ROM action currently inspects a selected .gb / .gbc ROM header. A real embedded emulator core is a separate integration step and is not falsely represented as working in this prototype.

## Build the Android APK

The GitHub Actions workflow runs on every push to main and can also be started manually. Download the KIX-Game-Boy-Studio-debug artifact from the completed workflow.

## Target

- Android portrait UI
- Minimum Android API 23
- Java 17
- GBDK-2020 C projects

## Credits

Made by **khalilxmodz™**.
