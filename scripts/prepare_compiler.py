#!/usr/bin/env python3
import json
import shutil
import subprocess
import tarfile
import tempfile
from pathlib import Path
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[1]
ASSET_ROOT = ROOT / "app" / "src" / "main" / "assets" / "compiler"
VERSION = "1.0.2"
PACKAGE = "gbdk-emscripten"

def main():
    ASSET_ROOT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="kix-gbdk-") as temporary:
        temp = Path(temporary)
        subprocess.run(
            ["npm", "pack", PACKAGE + "@" + VERSION, "--pack-destination", str(temp)],
            check=True,
        )
        archives = list(temp.glob("*.tgz"))
        if len(archives) != 1:
            raise RuntimeError("Expected exactly one npm package archive")
        with tarfile.open(archives[0], "r:gz") as archive:
            archive.extractall(temp / "unpacked", filter="data")

        package_root = temp / "unpacked" / "package"
        distribution = package_root / "dist" / "gbdk"
        if not (distribution / "sdcc.js").is_file():
            raise RuntimeError("GBDK Emscripten package is missing its compiler runtime")

        # Exercise the actual C -> object -> Game Boy ROM toolchain in CI.
        subprocess.run(
            ["npm", "install", "--prefix", str(package_root), "--omit=dev", "--ignore-scripts", "--no-audit", "--no-fund"],
            check=True,
        )
        smoke_source = temp / "kix_compiler_smoke.c"
        smoke_object = temp / "kix_compiler_smoke.o"
        smoke_rom = temp / "kix_compiler_smoke.gb"
        smoke_source_again = temp / "kix_compiler_smoke_again.c"
        smoke_object_again = temp / "kix_compiler_smoke_again.o"
        smoke_rom_again = temp / "kix_compiler_smoke_again.gb"
        smoke_source.write_text(
            "#include <gb/gb.h>\\n"
            "void main(void) { DISPLAY_ON; SHOW_BKG; "
            "while (1) { wait_vbl_done(); } }\\n",
            encoding="utf-8",
        )
        smoke_source_again.write_text(
            "#include <gb/gb.h>\\n"
            "void main(void) { UINT8 keys = 0; DISPLAY_ON; SHOW_BKG; "
            "while (1) { keys = joypad(); if (keys & J_A) SHOW_SPRITES; "
            "wait_vbl_done(); } }\\n",
            encoding="utf-8",
        )
        smoke_test = r"""
const GBDK = require(process.argv[1]);
const fs = require("fs");
(async function () {
  const source = process.argv[2];
  const object = process.argv[3];
  const rom = process.argv[4];
  const sourceAgain = process.argv[5];
  const objectAgain = process.argv[6];
  const romAgain = process.argv[7];
  const options = { include: [], mbcType: 0, romBanks: 2, ramBanks: 0 };
  await GBDK.compile(source, object, options);
  await GBDK.link([object], rom, options);
  const size = fs.statSync(rom).size;
  if (size < 0x150) throw new Error("First GBDK smoke ROM is too small: " + size);

  // Run a second full compile/link cycle in the same Node process.
  await GBDK.compile(sourceAgain, objectAgain, options);
  await GBDK.link([objectAgain], romAgain, options);
  const secondSize = fs.statSync(romAgain).size;
  if (secondSize < 0x150) throw new Error("Second GBDK smoke ROM is too small: " + secondSize);
  console.log("GBDK repeat-build smoke test OK: " + size + " + " + secondSize + " byte ROMs");
})().catch(function (error) {
  console.error(error && error.stack ? error.stack : error);
  process.exit(1);
});
"""
        subprocess.run(
            [
                "node", "-e", smoke_test,
                str(package_root / "dist" / "index.js"),
                str(smoke_source), str(smoke_object), str(smoke_rom),
                str(smoke_source_again), str(smoke_object_again), str(smoke_rom_again),
            ],
            cwd=temp,
            check=True,
        )

        destination = ASSET_ROOT / "gbdk"
        if destination.exists():
            shutil.rmtree(destination)
        shutil.copytree(distribution, destination)

        headers = sorted(
            str(path.relative_to(destination)).replace("\\\\", "/")
            for path in (destination / "include").rglob("*.h")
        )
        linker_files = sorted(
            str(path.relative_to(destination)).replace("\\\\", "/")
            for folder in (
                destination / "lib" / "small" / "asxxxx" / "gbz80",
                destination / "lib" / "small" / "asxxxx" / "gb",
            )
            for path in folder.iterdir()
            if path.is_file() and path.suffix in (".o", ".lib")
        )
        required = {
            "lib/small/asxxxx/gb/crt0.o",
            "lib/small/asxxxx/gb/gb.lib",
            "lib/small/asxxxx/gbz80/gbz80.lib",
        }
        missing = sorted(required.difference(linker_files))
        if missing:
            raise RuntimeError("Missing GBDK linker files: " + ", ".join(missing))

        manifest = {
            "package": PACKAGE,
            "version": VERSION,
            "target": "gbz80",
            "headers": headers,
            "linkerFiles": linker_files,
        }
        (ASSET_ROOT / "gbdk-resources.json").write_text(
            json.dumps(manifest, separators=(",", ":")), encoding="utf-8"
        )

        copying = package_root / "sdcc" / "COPYING"
        if copying.is_file():
            shutil.copy2(copying, ASSET_ROOT / "SDCC-COPYING")
        else:
            source_url = "https://raw.githubusercontent.com/chrismaltby/gbdk-emscripten/master/sdcc/COPYING"
            with urlopen(source_url, timeout=30) as response:
                (ASSET_ROOT / "SDCC-COPYING").write_bytes(response.read())

        print(
            "Prepared GBDK Emscripten " + VERSION
            + ": " + str(len(headers)) + " headers, "
            + str(len(linker_files)) + " linker resources"
        )

if __name__ == "__main__":
    main()
