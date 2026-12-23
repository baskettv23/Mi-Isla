package com.miisla.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Widget de la pantalla de inicio: el tiempo de tu pueblo y el Pega 3. */
public class MiIslaWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        pintar(c, m, ids);
        Avisos.programar(c);
    }

    public static void actualizar(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, MiIslaWidget.class));
        if (ids.length > 0) pintar(c, m, ids);
    }

    private static void pintar(Context c, AppWidgetManager m, int[] ids) {
        SharedPreferences p = Avisos.prefs(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.w_pueblo, "📍 " + p.getString("pueblo", "San Juan"));
        v.setTextViewText(R.id.w_temp, p.getString("w_temp", "--°"));
        v.setTextViewText(R.id.w_icon, p.getString("w_icon", "🌤️"));
        v.setTextViewText(R.id.w_desc, p.getString("w_desc", "Abre Mi Isla para cargar"));
        v.setTextViewText(R.id.w_hilo, p.getString("w_hilo", ""));
        v.setTextViewText(R.id.w_lot, "🎱 " + p.getString("w_lot", "Pega 3: —"));
        long t = p.getLong("w_t", 0);
        v.setTextViewText(R.id.w_upd, t > 0 ? new SimpleDateFormat("h:mm a", Locale.US).format(new Date(t)).toLowerCase() : "");
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, v);
    }
}
