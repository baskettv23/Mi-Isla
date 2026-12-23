package com.miisla.app;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/** Notificaciones de Mi Isla: canal, envío y programación del chequeo cada 15 minutos. */
public class Avisos {
    public static final String CANAL = "avisos";

    public static SharedPreferences prefs(Context c) { return c.getSharedPreferences("miisla", Context.MODE_PRIVATE); }

    public static void canal(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CANAL, "Avisos de Puerto Rico", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Temblores, alertas del tiempo, ríos, huracanes y lotería");
            c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
            NotificationChannel r = new NotificationChannel("radio", "Radio", NotificationManager.IMPORTANCE_LOW);
            c.getSystemService(NotificationManager.class).createNotificationChannel(r);
        }
    }

    public static void enviar(Context c, int id, String titulo, String texto, String tab) {
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        canal(c);
        Intent i = new Intent(c, MainActivity.class).putExtra("tab", tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new android.app.Notification.Builder(c, CANAL) : new android.app.Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_notif).setContentTitle(titulo).setContentText(texto)
                .setStyle(new android.app.Notification.BigTextStyle().bigText(texto))
                .setAutoCancel(true).setContentIntent(pi);
        c.getSystemService(NotificationManager.class).notify(id, b.build());
    }

    public static void programar(Context c) {
        Constraints k = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        PeriodicWorkRequest w = new PeriodicWorkRequest.Builder(AvisosWorker.class, 15, TimeUnit.MINUTES).setConstraints(k).build();
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("avisos", ExistingPeriodicWorkPolicy.UPDATE, w);
    }
}
