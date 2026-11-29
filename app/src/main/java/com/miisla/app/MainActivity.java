package com.miisla.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private WebView web;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.parseColor("#0c1220"));
        getWindow().setNavigationBarColor(Color.parseColor("#111a2e"));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0c1220"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        web.addJavascriptInterface(new Bridge(), "Android");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if ("file".equals(u.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); }
                catch (ActivityNotFoundException ignored) { }
                return true;
            }
        });

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/www/index.html");
    }

    /** La página pide datos por aquí: se bajan desde Java, así no hay bloqueos de CORS. */
    private class Bridge {
        @JavascriptInterface
        public void get(final String id, final String url) {
            pool.execute(() -> {
                String js;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("User-Agent", "MiIsla/1.0 (Android; app Puerto Rico)");
                    c.setRequestProperty("Accept", "*/*");
                    int code = c.getResponseCode();
                    InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    if (in != null) {
                        byte[] b = new byte[16384]; int n;
                        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                        in.close();
                    }
                    String body = bo.toString("UTF-8");
                    js = "window.__net(" + JSONObject.quote(id) + "," + (code < 400) + "," + JSONObject.quote(body) + ")";
                } catch (Exception e) {
                    js = "window.__net(" + JSONObject.quote(id) + ",false," + JSONObject.quote(String.valueOf(e)) + ")";
                }
                final String fjs = js;
                runOnUiThread(() -> web.evaluateJavascript(fjs, null));
            });
        }

        @JavascriptInterface
        public String versionName() { return BuildConfig.VERSION_NAME; }

        @JavascriptInterface
        public void openWeb(String url) {
            runOnUiThread(() -> startActivity(new Intent(MainActivity.this, WebActivity.class).putExtra("url", url)));
        }

        @JavascriptInterface
        public int versionCode() { return BuildConfig.VERSION_CODE; }

        @JavascriptInterface
        public void installUpdate(String apkUrl) {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                // Hay que permitir "instalar apps desconocidas" para esta app una sola vez
                runOnUiThread(() -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName())));
                    } catch (ActivityNotFoundException ignored) { }
                });
                sendUpdate(-2);
                return;
            }
            new Thread(() -> Updater.run(MainActivity.this, apkUrl, MainActivity.this::sendUpdate)).start();
        }
    }

    private void sendUpdate(int p) {
        runOnUiThread(() -> web.evaluateJavascript("window.onUpdate && window.onUpdate(" + p + ")", null));
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.appBack ? String(window.appBack()) : 'false'", value -> {
            if (value == null || !value.contains("true")) finish();
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onPause() { super.onPause(); web.onPause(); }

    @Override
    protected void onResume() { super.onResume(); web.onResume(); }
}
