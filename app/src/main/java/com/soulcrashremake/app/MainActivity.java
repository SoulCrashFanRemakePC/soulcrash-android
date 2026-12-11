package com.soulcrashremake.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/**
 * Soul Crash for Android: a full-screen window onto https://playsoulcrash.com, held sideways or upright.
 *
 * The app holds no game files. Everything (the game, your account, your save) comes from the website, exactly as in a
 * browser. The only permission it asks for is internet access. Links to other websites open in your normal browser.
 */
public class MainActivity extends Activity {

    static final String HOME = "https://playsoulcrash.com/";
    static final int PICK_FILE = 1;

    WebView web;
    ValueCallback<Uri[]> pending;      // a file picker the page is waiting on (profile pictures)
    int keyboard;                      // the on-screen keyboard's height (Android 10 and older)

    /** Addresses that belong to the game: they stay in the app. Everything else opens in the browser. */
    static boolean ours(Uri u) {
        String h = u == null ? null : u.getHost();
        if (h == null) return false;
        h = h.toLowerCase(java.util.Locale.ROOT);
        return h.equals("playsoulcrash.com") || h.endsWith(".playsoulcrash.com") || h.endsWith(".cloudapp.azure.com");
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // keep the game clear of a camera notch, and the page above the keyboard (typing your name and password): the
        // window is full screen, so Android does not shrink it for the keyboard by itself
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int l = 0, t = 0, r = 0, b = 0;
            if (Build.VERSION.SDK_INT >= 28 && ins.getDisplayCutout() != null) {
                android.view.DisplayCutout c = ins.getDisplayCutout();
                l = c.getSafeInsetLeft(); t = c.getSafeInsetTop(); r = c.getSafeInsetRight(); b = c.getSafeInsetBottom();
            }
            if (Build.VERSION.SDK_INT >= 30) b = Math.max(b, ins.getInsets(WindowInsets.Type.ime()).bottom);
            else b = Math.max(b, keyboard);
            v.setPadding(l, t, r, b);
            return ins;
        });
        if (Build.VERSION.SDK_INT < 30) {
            // older Android: the keyboard's height is what the visible part of the window lost
            root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                android.graphics.Rect seen = new android.graphics.Rect();
                root.getWindowVisibleDisplayFrame(seen);
                int full = root.getRootView().getHeight();
                int kb = full - seen.bottom;
                if (kb < full * 0.15) kb = 0;
                if (kb != keyboard) { keyboard = kb; root.requestApplyInsets(); }
            });
        }
        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);                      // the game keeps settings in local storage
        s.setMediaPlaybackRequiresUserGesture(false);      // music and sounds start with the game
        s.setTextZoom(100);                                // the phone's font size must not stretch the game's text
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setLoadWithOverviewMode(false);                  // the page's own viewport: sharp at the phone's real pixel density
        s.setUseWideViewPort(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(true);                 // so a link meant for a new tab can go to the browser
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        // the website knows the app by this word, and hides the PC toolbar beside the game
        s.setUserAgentString(s.getUserAgentString() + " SoulCrashApp/" + BuildConfig.VERSION_NAME);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);                          // your login

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("https".equals(u.getScheme()) && ours(u)) return false;
                outside(u);
                return true;
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) offline(v);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView v, boolean dialog, boolean user, Message msg) {
                // a link that wants a new tab: read where it goes, then send it to the browser (or load it here if it is ours)
                WebView probe = new WebView(MainActivity.this);
                probe.setWebViewClient(new WebViewClient() {
                    boolean done;
                    void go(WebView pv, Uri u) {
                        if (done || u == null || "about".equals(u.getScheme())) return;
                        done = true;
                        if ("https".equals(u.getScheme()) && ours(u)) web.loadUrl(u.toString()); else outside(u);
                        pv.post(pv::destroy);
                    }
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView pv, WebResourceRequest r) { go(pv, r.getUrl()); return true; }
                    @Override
                    public void onPageStarted(WebView pv, String url, android.graphics.Bitmap icon) { go(pv, Uri.parse(url)); }
                });
                ((WebView.WebViewTransport) msg.obj).setWebView(probe);
                msg.sendToTarget();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pending != null) pending.onReceiveValue(null);
                pending = cb;
                try {
                    startActivityForResult(p.createIntent(), PICK_FILE);
                } catch (ActivityNotFoundException e) {
                    pending = null;
                    return false;
                }
                return true;
            }
        });

        if (saved != null) web.restoreState(saved);
        else web.loadUrl(HOME);
    }

    void outside(Uri u) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException e) { /* nothing can open it */ }
    }

    void offline(WebView v) {
        String page = "<!doctype html><html><head><meta name=viewport content='width=device-width,initial-scale=1'><style>"
                + "body{margin:0;height:100vh;display:grid;place-items:center;background:#05070f;color:#e8eefc;font:16px sans-serif;text-align:center}"
                + "h1{color:#ffd45a;font:700 28px Georgia,serif;letter-spacing:2px;margin:0 0 10px}"
                + "button{margin-top:18px;padding:12px 28px;border-radius:9px;border:2px solid #0c4a12;background:#2fb52a;color:#fff;font:700 17px sans-serif}"
                + "</style></head><body><div><h1>SOUL CRASH</h1>Can't reach the game server.<br>Check your internet connection.<br>"
                + "<button onclick=\"location.href='" + HOME + "'\">TRY AGAIN</button></div></body></html>";
        v.loadDataWithBaseURL(HOME, page, "text/html", "utf-8", HOME);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == PICK_FILE && pending != null) {
            pending.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            pending = null;
            return;
        }
        super.onActivityResult(req, res, data);
    }

    /** Full screen: no status bar, no navigation bar (a swipe from the edge shows them for a moment). */
    void immersive() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        web.resumeTimers();
        immersive();
    }

    @Override
    protected void onPause() {
        // the game's music stops while the app is in the background; the login is written to disk
        web.onPause();
        web.pauseTimers();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        // on the website's pages (your account, the news), Back goes back a page; in the game it asks before leaving
        String at = web.getUrl();
        if (web.canGoBack() && at != null && Uri.parse(at).getPath() != null && Uri.parse(at).getPath().startsWith("/site")) { web.goBack(); return; }
        new AlertDialog.Builder(this)
                .setMessage("Leave Soul Crash?")
                .setPositiveButton("Leave", (d, i) -> finish())
                .setNegativeButton("Stay", null)
                .show();
    }
}
