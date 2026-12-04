(function () {
"use strict";

var moduleNames = ["sdcpp", "sdcc", "as-gbz80", "link-gbz80"];
var moduleFrames = {};
var modules = {};
var readyNames = {};
var moduleWaiters = {};
var readyCount = 0;
var compilerReady = false;
var loadingPromise = null;
var loadingResolve = null;
var loadingReject = null;
var loadingTimeout = null;
var generation = 0;
var startupNotified = false;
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

function destroyCompilerModules() {
    if (loadingTimeout) {
        clearTimeout(loadingTimeout);
        loadingTimeout = null;
    }
    moduleNames.forEach(function (name) {
        var frame = moduleFrames[name];
        if (frame) {
            try {
                frame.src = "about:blank";
                if (frame.parentNode) frame.parentNode.removeChild(frame);
            } catch (error) { }
        }
    });
    moduleFrames = {};
    modules = {};
    readyNames = {};
    readyCount = 0;
    compilerReady = false;
    loadingPromise = null;
    loadingResolve = null;
    loadingReject = null;
}

function frameFor(name, currentGeneration) {
    var frame = document.createElement("iframe");
    frame.style.display = "none";
    frame.setAttribute("aria-hidden", "true");
    frame.setAttribute("data-module", name);
    frame.setAttribute("data-generation", String(currentGeneration));
    frame.src = "runtime.html?name=" + encodeURIComponent(name)
        + "&generation=" + encodeURIComponent(String(currentGeneration));
    moduleFrames[name] = frame;
    document.body.appendChild(frame);
}

function reloadCompilerModule(name) {
    return new Promise(function (resolve, reject) {
        var oldFrame = moduleFrames[name];
        if (oldFrame) {
            try {
                oldFrame.src = "about:blank";
                if (oldFrame.parentNode) oldFrame.parentNode.removeChild(oldFrame);
            } catch (error) { }
        }
        delete moduleFrames[name];
        delete modules[name];
        if (readyNames[name]) {
            delete readyNames[name];
            readyCount = Math.max(0, readyCount - 1);
        }
        compilerReady = false;

        var waiter = { resolve: resolve, reject: reject, timer: null };
        moduleWaiters[name] = waiter;
        waiter.timer = setTimeout(function () {
            if (moduleWaiters[name] !== waiter) return;
            delete moduleWaiters[name];
            reject(new Error("Timed out while reloading GBDK tool: " + name));
        }, 45000);

        generation += 1;
        frameFor(name, generation);
        log("[RUNTIME] Starting a clean " + name + " instance for the next source file.");
    });
}

function loadCompilerModules() {
    if (compilerReady && readyCount === moduleNames.length) {
        return Promise.resolve();
    }
    if (loadingPromise) return loadingPromise;

    generation += 1;
    var currentGeneration = generation;
    loadingPromise = new Promise(function (resolve, reject) {
        loadingResolve = resolve;
        loadingReject = reject;
        loadingTimeout = setTimeout(function () {
            loadingTimeout = null;
            if (loadingReject) {
                var rejectLoad = loadingReject;
                loadingResolve = null;
                loadingReject = null;
                loadingPromise = null;
                rejectLoad(new Error("Timed out while loading GBDK WebAssembly compiler modules."));
            }
        }, 45000);
        moduleNames.forEach(function (name) {
            frameFor(name, currentGeneration);
        });
    });
    return loadingPromise;
}

window.addEventListener("message", function (event) {
    var data = event.data || {};
    if (!data.kind || !data.name) return;

    var frame = moduleFrames[data.name];
    if (!frame || event.source !== frame.contentWindow) return;

    if (data.kind === "ready") {
        try {
            var module = frame.contentWindow.Module;
            if (!module) throw new Error("Runtime module did not expose its Emscripten Module");
            modules[data.name] = module;
            if (!readyNames[data.name]) {
                readyNames[data.name] = true;
                readyCount += 1;
            }
            var waiter = moduleWaiters[data.name];
            if (waiter) {
                clearTimeout(waiter.timer);
                delete moduleWaiters[data.name];
                waiter.resolve(module);
            }
            log("[RUNTIME] " + data.name + " ready (" + readyCount + "/" + moduleNames.length + ")");
            if (readyCount === moduleNames.length && !compilerReady) {
                compilerReady = true;
                if (loadingTimeout) {
                    clearTimeout(loadingTimeout);
                    loadingTimeout = null;
                }
                if (!startupNotified) {
                    startupNotified = true;
                    androidCall("onCompilerReady", "GBDK Emscripten 1.0.2");
                }
                if (loadingResolve) loadingResolve();
                loadingResolve = null;
                loadingReject = null;
            }
        } catch (error) {
            if (loadingReject) loadingReject(error);
            loadingResolve = null;
            loadingReject = null;
            fail(error && error.message ? error.message : error);
        }
    } else if (data.kind === "log") {
        log("[" + data.name + "] " + data.value);
    } else if (data.kind === "runtime-error") {
        var message = data.name + ": " + data.value;
        var waiter = moduleWaiters[data.name];
        if (waiter) {
            clearTimeout(waiter.timer);
            delete moduleWaiters[data.name];
            waiter.reject(new Error(message));
        }
        if (loadingReject) loadingReject(new Error(message));
        loadingResolve = null;
        loadingReject = null;
        fail(message);
    }
});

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

function formatToolDiagnostics(module) {
    var stderr = Array.isArray(module.__stderrLines) ? module.__stderrLines : [];
    var stdout = Array.isArray(module.__stdoutLines) ? module.__stdoutLines : [];
    var details = [];
    stderr.slice(-16).forEach(function (line) {
        if (line && details.indexOf("[stderr] " + line) < 0) details.push("[stderr] " + line);
    });
    stdout.slice(-8).forEach(function (line) {
        if (line && details.indexOf(line) < 0) details.push(line);
    });
    return details.join("\n");
}

function validateProjectIncludes(files, bundledHeaders) {
    var projectNames = Object.create(null);
    var bundledNames = Object.create(null);
    files.forEach(function (file) { projectNames[file.name] = true; });
    (bundledHeaders || []).forEach(function (path) {
        var normalized = String(path).replace(/^include\//, "");
        bundledNames[normalized] = true;
    });

    var includePattern = /^\s*#\s*include\s*"([^"]+)"/gm;
    files.forEach(function (file) {
        var match;
        while ((match = includePattern.exec(file.content)) !== null) {
            var includeName = match[1].replace(/^\.\//, "");
            if (!projectNames[includeName] && !bundledNames[includeName]) {
                throw new Error("Missing header '" + includeName + "' included by "
                    + file.name + ". Add the matching .h file to this project (FILES), "
                    + "or correct the #include filename and letter casing.");
            }
        }
        includePattern.lastIndex = 0;
    });
}

function callTool(module, args, expectedOutput, label) {
    log("[BUILD] " + label);
    module.__exitStatus = 0;
    if (Array.isArray(module.__stdoutLines)) module.__stdoutLines.length = 0;
    if (Array.isArray(module.__stderrLines)) module.__stderrLines.length = 0;

    var thrown = null;
    try {
        module.callMain(args);
    } catch (error) {
        thrown = error;
    }

    var status = Number(module.__exitStatus || 0);
    if (thrown && status === 0) {
        var thrownText = thrown && (thrown.stack || thrown.message)
            ? (thrown.stack || thrown.message) : String(thrown);
        throw new Error(label + " threw an exception: " + thrownText);
    }

    if (status !== 0) {
        var diagnostics = formatToolDiagnostics(module);
        log("[DIAGNOSTIC] " + label + " command: " + args.join(" "));
        if (!diagnostics) {
            diagnostics = "The tool returned exit code " + status
                + " without writing to stdout/stderr. Check the source path and every #include path.";
            log("[DIAGNOSTIC] " + diagnostics);
        }
        throw new Error(label + " exited with code " + status
            + (diagnostics ? "\nCompiler diagnostics:\n" + diagnostics : ""));
    }

    try {
        return readVirtualFile(module, expectedOutput);
    } catch (error) {
        var fsError = error && error.message ? error.message : String(error);
        var detail = formatToolDiagnostics(module);
        throw new Error(label + " did not create its expected output " + expectedOutput
            + ". " + fsError + (detail ? "\nCompiler output:\n" + detail : ""));
    }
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

window.compileSource = function (source) {
    return window.compileProject({ "main.c": String(source == null ? "" : source) });
};

window.compileProject = async function (projectFiles) {
    if (busy) {
        fail("A build is already running.");
        return;
    }
    busy = true;
    var started = Date.now();
    var buildSucceeded = false;
    try {
        var filenames = Object.keys(projectFiles || {}).sort();
        var normalizedFiles = [];
        filenames.forEach(function (name) {
            var path = String(name);
            if (!/^[A-Za-z0-9_.-]+$/.test(path))
                throw new Error("Invalid project filename: " + name);
            var lowerPath = path.toLowerCase();
            if (!lowerPath.endsWith(".c") && !lowerPath.endsWith(".h"))
                throw new Error("Only .c and .h project files are accepted: " + path);
            normalizedFiles.push({ name: path, content: String(projectFiles[name] == null ? "" : projectFiles[name]) });
        });
        var sourceFiles = normalizedFiles.filter(function (file) { return file.name.toLowerCase().endsWith(".c"); });
        if (!sourceFiles.length) throw new Error("The project contains no .c source files.");

        log("GBDK Emscripten 1.0.2 / GBZ80 target");
        log("[BUILD] " + sourceFiles.length + " C source file(s), "
            + (normalizedFiles.length - sourceFiles.length) + " header file(s).");
        await loadCompilerModules();

        var manifest = await loadResources();
        validateProjectIncludes(normalizedFiles, manifest.headers);
        log("[BUILD] Project header references validated.");
        var headerData = await Promise.all(manifest.headers.map(function (path) { return loadAsset(path); }));
        var linkerData = await Promise.all(manifest.linkerFiles.map(function (path) { return loadAsset(path); }));
        var preprocessor = modules.sdcpp;
        var compiler = modules.sdcc;
        var assembler = modules["as-gbz80"];
        var linker = modules["link-gbz80"];
        if (!preprocessor || !compiler || !assembler || !linker)
            throw new Error("A GBDK compiler module is missing from this clean session.");

        manifest.headers.forEach(function (path, index) {
            writeVirtualFile(preprocessor, "/gbdk/" + path, headerData[index]);
        });
        normalizedFiles.forEach(function (file) {
            writeVirtualFile(preprocessor, "/src/" + file.name, encoder.encode(file.content));
        });

        // The upstream GBDK runner starts a new Emscripten instance for every tool invocation.
        // Recreate per-file tools to clear SDCC/parser and assembler global state between translation units.
        ensureDirectory(preprocessor, "/build");
        var objectPaths = [];
        var objectFiles = [];
        for (var index = 0; index < sourceFiles.length; index++) {
            var file = sourceFiles[index];
            if (index > 0) {
                preprocessor = await reloadCompilerModule("sdcpp");
                compiler = await reloadCompilerModule("sdcc");
                assembler = await reloadCompilerModule("as-gbz80");
                manifest.headers.forEach(function (path, headerIndex) {
                    writeVirtualFile(preprocessor, "/gbdk/" + path, headerData[headerIndex]);
                });
                normalizedFiles.forEach(function (projectFile) {
                    writeVirtualFile(preprocessor, "/src/" + projectFile.name, encoder.encode(projectFile.content));
                });
                ensureDirectory(preprocessor, "/build");
            }

            var stem = "/build/unit_" + index;
            var preprocessedPath = stem + ".i";
            var assemblyPath = stem + ".asm";
            var objectPath = stem + ".o";
            var sourceVirtualPath = "/src/" + file.name;
            if (!preprocessor.FS.analyzePath(sourceVirtualPath).exists) {
                throw new Error("Project source was not copied into the compiler: " + sourceVirtualPath);
            }
            if (!preprocessor.FS.analyzePath("/gbdk/include/gb/gb.h").exists) {
                throw new Error("The bundled GBDK headers are incomplete: /gbdk/include/gb/gb.h is missing.");
            }
            var preprocessorArgs = [
                "-Wall", "-lang-c++", "-DSDCC=1", "-DSDCC_PORT=gbz80",
                "-DSDCC_PLAT=gb", "-DSDCC_MODEL_SMALL", "-DGB=1",
                "-DGAMEBOY=1", "-DINT_16_BITS", "-D__LCC__",
                "-I/gbdk/include", "-I/src", sourceVirtualPath, preprocessedPath
            ];
            log("[DIAGNOSTIC] Preprocessor input: " + sourceVirtualPath
                + " (" + preprocessor.FS.stat(sourceVirtualPath).size + " bytes)");
            log("[DIAGNOSTIC] Include roots: /gbdk/include, /src");
            callTool(preprocessor, preprocessorArgs, preprocessedPath, "C preprocessor · " + file.name);
            writeVirtualFile(compiler, preprocessedPath, readVirtualFile(preprocessor, preprocessedPath));
            var compilerArgs = [
                "-mgbz80", "--noinvariant", "--noinduction", "--nostdinc",
                "--nostdlib", "--model-small", "--c1mode", preprocessedPath, assemblyPath
            ];
            callTool(compiler, compilerArgs, assemblyPath, "SDCC compiler · " + file.name);
            writeVirtualFile(assembler, assemblyPath, readVirtualFile(compiler, assemblyPath));
            var objectBytes = callTool(assembler, ["-pog", "-l", objectPath, assemblyPath],
                objectPath, "GBZ80 assembler · " + file.name);
            objectPaths.push(objectPath);
            objectFiles.push({ path: objectPath, bytes: objectBytes });
        }

        manifest.linkerFiles.forEach(function (path, index) {
            writeVirtualFile(linker, "/gbdk/" + path, linkerData[index]);
        });
        objectFiles.forEach(function (objectFile) {
            writeVirtualFile(linker, objectFile.path, objectFile.bytes);
        });
        var linkerArgs = [
            "-n", "--", "-z", "-m", "-j", "-yt0", "-yo2", "-ya0",
            "-k/gbdk/lib/small/asxxxx/gbz80/", "-lgbz80.lib",
            "-k/gbdk/lib/small/asxxxx/gb/", "-lgb.lib",
            "main.gb", "/gbdk/lib/small/asxxxx/gb/crt0.o"
        ].concat(objectPaths);
        callTool(linker, linkerArgs, "/main.gb", "GBDK ROM linker");

        var rom = readVirtualFile(linker, "/main.gb");
        if (!rom || rom.length < 0x150) throw new Error("The compiler produced an invalid or incomplete ROM.");
        log("[BUILD] ROM created: " + rom.length + " bytes");
        log("[BUILD] Compiled " + sourceFiles.length + " C file(s) and linked " + objectPaths.length + " object file(s).");
        log("[BUILD] Completed in " + (Date.now() - started) + " ms");
        buildSucceeded = true;
        androidCall("onCompilerSuccess", toBase64(rom), "GBDK Emscripten 1.0.2");
    } catch (error) {
        var message = error && error.message ? error.message : String(error);
        log("[BUILD ERROR] " + message);
        fail(message);
    } finally {
        destroyCompilerModules();
        busy = false;
        log(buildSucceeded ? "[BUILD] Compiler session cleaned." : "[BUILD] Failed session cleaned.");
    }
};

ensureModulesReadyAtStartup();

function ensureModulesReadyAtStartup() {
    loadCompilerModules().catch(function (error) {
        fail(error && error.message ? error.message : error);
    });
}

})();