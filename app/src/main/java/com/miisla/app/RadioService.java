package com.miisla.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/** Toca la emisora en segundo plano, aunque la pantalla esté apagada. */
public class RadioService extends Service {
    public static volatile String estado = "parado", nombre = "", url = "";
    private MediaPlayer mp;
    private WifiManager.WifiLock wifi;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        String acc = i != null ? i.getAction() : null;
        if ("parar".equals(acc)) { parar(); stopSelf(); return START_NOT_STICKY; }
        if (i != null && i.getStringExtra("url") != null) {
            url = i.getStringExtra("url"); nombre = i.getStringExtra("nombre");
            primerPlano();
            tocar();
        }
        return START_NOT_STICKY;
    }

    private void primerPlano() {
        Avisos.canal(this);
        Intent abrir = new Intent(this, MainActivity.class).putExtra("tab", "radio");
        PendingIntent pa = PendingIntent.getActivity(this, 90, abrir, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent pp = PendingIntent.getService(this, 91, new Intent(this, RadioService.class).setAction("parar"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "radio") : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_notif).setContentTitle("📻 " + nombre).setContentText("Mi Isla · Radio en vivo")
                .setContentIntent(pa).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Parar", pp).build()).build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(9, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(9, n);
    }

    private void tocar() {
        liberar();
        estado = "cargando";
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setDataSource(url);
            mp.setOnPreparedListener(m -> { m.start(); estado = "tocando"; });
            mp.setOnErrorListener((m, a, b) -> { estado = "error"; return true; });
            mp.setOnCompletionListener(m -> estado = "parado");
            mp.prepareAsync();
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null) { wifi = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "miisla:radio"); wifi.acquire(); }
        } catch (Exception e) { estado = "error"; }
    }

    private void liberar() {
        if (mp != null) { try { mp.release(); } catch (Exception ignored) { } mp = null; }
        if (wifi != null && wifi.isHeld()) wifi.release();
    }

    private void parar() { liberar(); estado = "parado"; nombre = ""; stopForeground(true); }

    @Override public void onDestroy() { liberar(); estado = "parado"; super.onDestroy(); }
}
