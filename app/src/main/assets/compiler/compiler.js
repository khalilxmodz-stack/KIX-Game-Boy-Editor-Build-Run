(function () {
"use strict";

var moduleNames = ["sdcpp", "sdcc", "as-gbz80", "link-gbz80"];
var moduleFrames = {};
var modules = {};
var readyNames = {};
var readyCount = 0;
var compilerReady = false;
var busy = false;
var resourceManifest = null;
var resourceCache = {};
var encoder = new TextEncoder();

function androidCall(method) {
    try {
        var bridge = window.AndroidCompiler;
        if (bridge && typeof bridge[method] === "function") {
            bridge[method].apply(bridge, Array.prototype.slice.call(arguments, 1));
        }
    } catch (error) { }
}

function log(line) {
    androidCall("onCompilerLog", String(line));
}

function fail(error) {
    androidCall("onCompilerError", String(error));
}

function frameFor(name) {
    var frame = document.createElement("iframe");
    frame.style.display = "none";
    frame.setAttribute("aria-hidden", "true");
    frame.src = "runtime.html?name=" + encodeURIComponent(name);
    document.body.appendChild(frame);
    moduleFrames[name] = frame;
}

window.addEventListener("message", function (event) {
    var data = event.data || {};
    if (!data.kind || !data.name) return;

    if (data.kind === "ready") {
        try {
            var frame = moduleFrames[data.name];
            var module = frame && frame.contentWindow && frame.contentWindow.Module;
            if (!module) throw new Error("Runtime module did not expose its Emscripten Module");
            modules[data.name] = module;
            if (!readyNames[data.name]) {
                readyNames[data.name] = true;
                readyCount += 1;
            }
            log("[RUNTIME] " + data.name + " ready");
            if (readyCount === moduleNames.length && !compilerReady) {
                compilerReady = true;
                androidCall("onCompilerReady", "GBDK Emscripten 1.0.2");
            }
        } catch (error) {
            fail(error && error.message ? error.message : error);
        }
    } else if (data.kind === "log") {
        log("[" + data.name + "] " + data.value);
    } else if (data.kind === "runtime-error") {
        fail(data.name + ": " + data.value);
    }
});

moduleNames.forEach(frameFor);

function ensureDirectory(module, path) {
    var parts = path.split("/").filter(Boolean);
    var current = "";
    for (var i = 0; i < parts.length; i++) {
        current += "/" + parts[i];
        try {
            if (!module.FS.analyzePath(current).exists) module.FS.mkdir(current);
        } catch (error) {
            if (!module.FS.analyzePath(current).exists) throw error;
        }
    }
}

function writeVirtualFile(module, path, bytes) {
    var normalized = path.charAt(0) === "/" ? path : "/" + path;
    var lastSlash = normalized.lastIndexOf("/");
    var parent = lastSlash <= 0 ? "/" : normalized.slice(0, lastSlash);
    var filename = normalized.slice(lastSlash + 1);
    ensureDirectory(module, parent);
    try {
        module.FS_createDataFile(parent, filename, bytes, true, true);
    } catch (error) {
        try {
            module.FS.unlink(normalized);
            module.FS_createDataFile(parent, filename, bytes, true, true);
        } catch (secondError) {
            throw secondError;
        }
    }
}

function readVirtualFile(module, path) {
    if (!module.FS.analyzePath(path).exists) {
        throw new Error("Compiler output file was not created: " + path);
    }
    return module.FS.readFile(path);
}

function loadResources() {
    if (resourceManifest) return Promise.resolve(resourceManifest);
    return fetch("gbdk-resources.json")
        .then(function (response) {
            if (!response.ok) throw new Error("GBDK resource manifest is missing. Rebuild the APK with the compiler assets step.");
            return response.json();
        })
        .then(function (manifest) {
            resourceManifest = manifest;
            return manifest;
        });
}

function loadAsset(path) {
    if (resourceCache[path]) return Promise.resolve(resourceCache[path]);
    return fetch("gbdk/" + path)
        .then(function (response) {
            if (!response.ok) throw new Error("Missing compiler resource: " + path);
            return response.arrayBuffer();
        })
        .then(function (buffer) {
            var bytes = new Uint8Array(buffer);
            resourceCache[path] = bytes;
            return bytes;
        });
}

function callTool(module, args, expectedOutput, label) {
    log("[BUILD] " + label);
    module.__exitStatus = 0;
    module.callMain(args);
    if (module.__exitStatus && module.__exitStatus !== 0) {
        throw new Error(label + " exited with code " + module.__exitStatus);
    }
    return readVirtualFile(module, expectedOutput);
}

function toBase64(bytes) {
    var result = "";
    var chunkSize = 0x6000;
    for (var i = 0; i < bytes.length; i += chunkSize) {
        var chunk = bytes.subarray(i, Math.min(bytes.length, i + chunkSize));
        result += String.fromCharCode.apply(null, chunk);
    }
    return btoa(result);
}

window.compileSource = async function (source) {
    if (busy) {
        fail("A build is already running.");
        return;
    }
    if (!compilerReady || readyCount !== moduleNames.length) {
        fail("GBDK WebAssembly modules are still loading. Wait until the compiler status says READY.");
        return;
    }

    busy = true;
    var started = Date.now();
    try {
        log("GBDK Emscripten " + "1.0.2" + " / GBZ80 target");
        log("[BUILD] Preparing C source and GBDK libraries...");

        var manifest = await loadResources();
        var headerData = await Promise.all(manifest.headers.map(function (path) {
            return loadAsset(path);
        }));
        var linkerData = await Promise.all(manifest.linkerFiles.map(function (path) {
            return loadAsset(path);
        }));

        var preprocessor = modules.sdcpp;
        var compiler = modules.sdcc;
        var assembler = modules["as-gbz80"];
        var linker = modules["link-gbz80"];

        manifest.headers.forEach(function (path, index) {
            writeVirtualFile(preprocessor, "/gbdk/" + path, headerData[index]);
        });
        writeVirtualFile(preprocessor, "/src/main.c", encoder.encode(String(source)));

        var preprocessorArgs = [
            "-Wall",
            "-lang-c++",
            "-DSDCC=1",
            "-DSDCC_PORT=gbz80",
            "-DSDCC_PLAT=gb",
            "-DSDCC_MODEL_SMALL",
            "-DGB=1",
            "-DGAMEBOY=1",
            "-DINT_16_BITS",
            "-D__LCC__",
            "-I/gbdk/include",
            "/src/main.c",
            "/main.i"
        ];
        callTool(preprocessor, preprocessorArgs, "/main.i", "C preprocessor");

        var preprocessed = readVirtualFile(preprocessor, "/main.i");
        writeVirtualFile(compiler, "/main.i", preprocessed);
        var compilerArgs = [
            "-mgbz80",
            "--noinvariant",
            "--noinduction",
            "--nostdinc",
            "--nostdlib",
            "--model-small",
            "--c1mode",
            "/main.i",
            "/main.asm"
        ];
        callTool(compiler, compilerArgs, "/main.asm", "SDCC C compiler");

        var assembly = readVirtualFile(compiler, "/main.asm");
        writeVirtualFile(assembler, "/main.asm", assembly);
        var assemblerArgs = ["-pog", "-l", "/main.o", "/main.asm"];
        callTool(assembler, assemblerArgs, "/main.o", "GBZ80 assembler");

        manifest.linkerFiles.forEach(function (path, index) {
            writeVirtualFile(linker, "/gbdk/" + path, linkerData[index]);
        });
        writeVirtualFile(linker, "/main.o", readVirtualFile(assembler, "/main.o"));

        var linkerArgs = [
            "-n",
            "--",
            "-z",
            "-m",
            "-j",
            "-yt0",
            "-yo2",
            "-ya0",
            "-k/gbdk/lib/small/asxxxx/gbz80/",
            "-lgbz80.lib",
            "-k/gbdk/lib/small/asxxxx/gb/",
            "-lgb.lib",
            "main.gb",
            "/gbdk/lib/small/asxxxx/gb/crt0.o",
            "/main.o"
        ];
        callTool(linker, linkerArgs, "/main.gb", "GBDK ROM linker");

        var rom = readVirtualFile(linker, "/main.gb");
        if (!rom || rom.length < 0x150) throw new Error("The compiler produced an invalid or incomplete ROM.");
        log("[BUILD] ROM created: " + rom.length + " bytes");
        log("[BUILD] Completed in " + (Date.now() - started) + " ms");
        androidCall("onCompilerSuccess", toBase64(rom), "GBDK Emscripten 1.0.2");
    } catch (error) {
        var message = error && error.message ? error.message : String(error);
        log("[BUILD ERROR] " + message);
        fail(message);
    } finally {
        busy = false;
    }
};

})();
