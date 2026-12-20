package com.pickle.blacktearecipes;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Single-screen wrapper around the offline "홍차 레시피 수첩" page.
 * The whole app (141 recipes, timer voice, localStorage data) lives in
 * app/src/main/assets/index.html, loaded through file:///android_asset/index.html.
 */
public class MainActivity extends Activity {

    private static final String APP_URL = "file:///android_asset/index.html";
    private static final String ASSET_PREFIX = "file:///android_asset/";

    // Match --bg of index.html in both palettes so the system bars blend with the page.
    private static final String COLOR_LIGHT_BG = "#FFFFFF";
    private static final String COLOR_DARK_BG = "#12151A";

    private WebView webView;

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor(COLOR_LIGHT_BG));
        webView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(webView);

        applySystemBarColors(false);

        WebSettings settings = webView.getSettings();
        // The page is a single self-contained HTML/JS app.
        settings.setJavaScriptEnabled(true);
        // localStorage: favorites, notes and custom recipes survive app restarts.
        settings.setDomStorageEnabled(true);
        // Load file:///android_asset/index.html (file access defaults to false on API 30+).
        settings.setAllowFileAccess(true);
        // Let the steep timer's voice alarm (audio element + WebAudio) play without a fresh tap.
        settings.setMediaPlaybackRequiresUserGesture(false);
        // Honor the page's responsive <meta name="viewport">.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        // App-like feel: no pinch zoom controls bouncing around.
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The page carries its own light/dark palettes; don't force algorithmic darkening.
            settings.setAlgorithmicDarkeningAllowed(false);
        }

        // The page reports which palette is on screen so the status/navigation bars can follow it.
        webView.addJavascriptInterface(new ThemeBridge(), "AndroidTea");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Offline app: keep every navigation inside the bundled assets.
                Uri uri = request.getUrl();
                return !(uri != null
                        && "file".equals(uri.getScheme())
                        && uri.toString().startsWith(ASSET_PREFIX));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url != null && url.startsWith(ASSET_PREFIX)) {
                    view.evaluateJavascript(THEME_SYNC_JS, null);
                }
            }
        });

        webView.loadUrl(APP_URL);
    }

    public class ThemeBridge {
        @JavascriptInterface
        public void setTheme(final String mode) {
            final boolean dark = "dark".equals(mode);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    applySystemBarColors(dark);
                }
            });
        }
    }

    @SuppressWarnings("deprecation")
    private void applySystemBarColors(boolean dark) {
        int color = Color.parseColor(dark ? COLOR_DARK_BG : COLOR_LIGHT_BG);
        getWindow().setStatusBarColor(color);
        getWindow().setNavigationBarColor(color);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(dark ? 0 : lightBars, lightBars);
            }
        } else {
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (dark) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    // Runs once per page load: reports the current prefers-color-scheme and keeps listening for changes.
    private static final String THEME_SYNC_JS =
            "(function(){"
            + "function report(){"
            + "try{"
            + "var dark=window.matchMedia&&window.matchMedia('(prefers-color-scheme: dark)').matches;"
            + "if(window.AndroidTea&&window.AndroidTea.setTheme){window.AndroidTea.setTheme(dark?'dark':'light');}"
            + "}catch(e){}"
            + "}"
            + "try{"
            + "var mq=window.matchMedia?window.matchMedia('(prefers-color-scheme: dark)'):null;"
            + "if(mq){if(mq.addEventListener){mq.addEventListener('change',report);}else if(mq.addListener){mq.addListener(report);}}"
            + "}catch(e){}"
            + "report();"
            + "})()";

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (webView == null) {
            finish();
            return;
        }
        // Close an open recipe sheet first, then walk the WebView history, then exit.
        webView.evaluateJavascript(
                "(function(){"
                + "try{"
                + "var add=document.getElementById('addOverlay');"
                + "if(add&&add.classList.contains('show')&&typeof closeAddModal==='function'){closeAddModal();return 'handled';}"
                + "var detail=document.getElementById('detailOverlay');"
                + "if(detail&&detail.classList.contains('show')&&typeof closeDetail==='function'){closeDetail();return 'handled';}"
                + "}catch(e){}"
                + "return 'none';"
                + "})()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if ("\"handled\"".equals(value)) {
                            return;
                        }
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack();
                        } else {
                            finish();
                        }
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidTea");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
