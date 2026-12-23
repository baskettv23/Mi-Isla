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
        else web.loadUrl("file:///android_asset/www/index.html" + tabDe(getIntent()));
        try { Avisos.canal(this); Avisos.programar(this); } catch (Exception ignored) { }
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
        public void setPref(String k, String v) {
            android.content.SharedPreferences.Editor e = Avisos.prefs(MainActivity.this).edit();
            if ("true".equals(v) || "false".equals(v)) e.putBoolean(k, Boolean.parseBoolean(v));
            else if (k.endsWith("_min")) { try { e.putFloat(k, Float.parseFloat(v)); } catch (Exception ex) { } }
            else e.putString(k, v);
            e.apply();
            if (k.startsWith("w_") || k.startsWith("pueblo")) MiIslaWidget.actualizar(MainActivity.this);
        }

        @JavascriptInterface
        public String getPref(String k) {
            Object o = Avisos.prefs(MainActivity.this).getAll().get(k);
            return o == null ? "" : String.valueOf(o);
        }

        @JavascriptInterface
        public boolean notifPermitido() {
            return Build.VERSION.SDK_INT < 33 || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }

        @JavascriptInterface
        public void pedirNotif() {
            if (Build.VERSION.SDK_INT >= 33) runOnUiThread(() -> requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 5));
        }

        @JavascriptInterface
        public void radioPlay(String url, String nombre) {
            Intent i = new Intent(MainActivity.this, RadioService.class).putExtra("url", url).putExtra("nombre", nombre);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        }

        @JavascriptInterface
        public void radioStop() { startService(new Intent(MainActivity.this, RadioService.class).setAction("parar")); }

        @JavascriptInterface
        public String radioEstado() { return RadioService.estado + "|" + RadioService.nombre + "|" + RadioService.url; }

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

    private String tabDe(Intent i) {
        String t = i != null ? i.getStringExtra("tab") : null;
        return t != null && t.matches("[a-z]+") ? "#" + t : "";
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String t = tabDe(i);
        if (!t.isEmpty()) web.evaluateJavascript("window.go && go('" + t.substring(1) + "')", null);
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
