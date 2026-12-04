package com.kix.gameboystudio;

import android.app.Activity;
import android.util.Base64;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

public final class GBDKCompiler {
    public interface Listener {
        void onReady(String version);
        void onLog(String line);
        void onSuccess(byte[] rom, String compilerVersion);
        void onFailure(String message);
    }

    private final Activity activity;
    private final Listener listener;
    private final WebView webView;
    private boolean ready = false;
    private boolean destroyed = false;

    public GBDKCompiler(Activity activity, ViewGroup hiddenHost, Listener listener) {
        this.activity = activity;
        this.listener = listener;

        webView = new WebView(activity);
        webView.setVisibility(View.INVISIBLE);
        webView.setBackgroundColor(0x00000000);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);
        webView.addJavascriptInterface(new Bridge(this), "AndroidCompiler");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!"kix.local".equals(uri.getHost())) {
                    return errorResponse("External WebView requests are disabled");
                }
                String path = uri.getPath();
                String prefix = "/assets/";
                if (path == null || !path.startsWith(prefix) || path.contains("..")) {
                    return errorResponse("Invalid local asset path");
                }
                String assetPath = path.substring(prefix.length());
                try {
                    InputStream data = activity.getAssets().open(assetPath);
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Access-Control-Allow-Origin", "*");
                    headers.put("Cache-Control", "no-store");
                    return new WebResourceResponse(
                            mimeType(assetPath), "UTF-8", 200, "OK", headers, data);
                } catch (Exception error) {
                    return errorResponse("Asset not found: " + assetPath);
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"kix.local".equals(request.getUrl().getHost());
            }
        });

        hiddenHost.addView(webView, new ViewGroup.LayoutParams(1, 1));
        webView.loadUrl("https://kix.local/assets/compiler/index.html");
    }

    private static String mimeType(String path) {
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".js")) return "application/javascript";
        if (lower.endsWith(".wasm")) return "application/wasm";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".txt")) return "text/plain";
        return "application/octet-stream";
    }

    private static WebResourceResponse errorResponse(String message) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        return new WebResourceResponse(
                "text/plain", "UTF-8", 404, "Not Found", headers,
                new ByteArrayInputStream(message.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    public boolean isReady() {
        return ready && !destroyed;
    }

    public void compile(String source) {
        Map<String, String> files = new HashMap<>();
        files.put("main.c", source == null ? "" : source);
        compile(files);
    }

    public void compile(Map<String, String> files) {
        if (!isReady()) {
            listener.onFailure("GBDK compiler modules are still loading.");
            return;
        }
        try {
            JSONObject payload = new JSONObject(files);
            String quoted = JSONObject.quote(payload.toString());
            webView.evaluateJavascript("window.compileProject(JSON.parse(" + quoted + "));", null);
        } catch (Exception error) {
            listener.onFailure("Could not prepare project files: " + error.getMessage());
        }
    }

    private void notifyReady(String version) {
        activity.runOnUiThread(() -> {
            if (destroyed) return;
            ready = true;
            listener.onReady(version);
        });
    }

    private void notifyLog(String line) {
        activity.runOnUiThread(() -> {
            if (!destroyed) listener.onLog(line);
        });
    }

    private void notifySuccess(String encoded, String version) {
        activity.runOnUiThread(() -> {
            if (destroyed) return;
            try {
                byte[] rom = Base64.decode(encoded, Base64.DEFAULT);
                listener.onSuccess(rom, version);
            } catch (Exception error) {
                listener.onFailure("Could not decode compiled ROM: " + error.getMessage());
            }
        });
    }

    private void notifyFailure(String message) {
        activity.runOnUiThread(() -> {
            if (!destroyed) listener.onFailure(message);
        });
    }

    public void destroy() {
        destroyed = true;
        ready = false;
        webView.stopLoading();
        webView.removeJavascriptInterface("AndroidCompiler");
        webView.destroy();
    }

    private static final class Bridge {
        private final WeakReference<GBDKCompiler> owner;

        Bridge(GBDKCompiler compiler) {
            owner = new WeakReference<>(compiler);
        }

        @JavascriptInterface
        public void onCompilerReady(String version) {
            GBDKCompiler compiler = owner.get();
            if (compiler != null) compiler.notifyReady(version);
        }

        @JavascriptInterface
        public void onCompilerLog(String line) {
            GBDKCompiler compiler = owner.get();
            if (compiler != null) compiler.notifyLog(line);
        }

        @JavascriptInterface
        public void onCompilerSuccess(String encodedRom, String version) {
            GBDKCompiler compiler = owner.get();
            if (compiler != null) compiler.notifySuccess(encodedRom, version);
        }

        @JavascriptInterface
        public void onCompilerError(String message) {
            GBDKCompiler compiler = owner.get();
            if (compiler != null) compiler.notifyFailure(message);
        }
    }
}
