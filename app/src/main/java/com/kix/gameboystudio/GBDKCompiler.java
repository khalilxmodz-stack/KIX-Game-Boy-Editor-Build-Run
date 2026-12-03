package com.kix.gameboystudio;

import android.app.Activity;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.webkit.WebViewAssetLoader;

import org.json.JSONObject;

import java.lang.ref.WeakReference;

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

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(activity))
                .build();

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
            public android.webkit.WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }
        });

        hiddenHost.addView(webView, new ViewGroup.LayoutParams(1, 1));
        webView.loadUrl("https://appassets.androidplatform.net/assets/compiler/index.html");
    }

    public boolean isReady() {
        return ready && !destroyed;
    }

    public void compile(String source) {
        if (!isReady()) {
            listener.onFailure("GBDK compiler modules are still loading.");
            return;
        }
        String quoted = JSONObject.quote(source == null ? "" : source);
        webView.evaluateJavascript("window.compileSource(" + quoted + ");", null);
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
