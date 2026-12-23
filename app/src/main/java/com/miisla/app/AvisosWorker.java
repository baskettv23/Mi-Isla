package com.miisla.app;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/** Cada 15 minutos: revisa temblores, alertas, ríos, huracanes y lotería, y actualiza el widget. */
public class AvisosWorker extends Worker {
    public AvisosWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    @NonNull @Override
    public Result doWork() {
        Context c = getApplicationContext();
        SharedPreferences p = Avisos.prefs(c);
        try { if (p.getBoolean("n_sismos", true)) sismos(c, p); } catch (Exception ignored) { }
        try { if (p.getBoolean("n_alertas", true)) alertas(c, p); } catch (Exception ignored) { }
        try { if (p.getBoolean("n_rios", true)) rios(c, p); } catch (Exception ignored) { }
        try { if (p.getBoolean("n_huracanes", true)) huracanes(c, p); } catch (Exception ignored) { }
        try { loteria(c, p, p.getBoolean("n_loteria", false)); } catch (Exception ignored) { }
        try { tiempo(c, p); } catch (Exception ignored) { }
        MiIslaWidget.actualizar(c);
        return Result.success();
    }

    /** Guarda los ids ya vistos; la primera vez solo aprende, sin avisar. */
    private static boolean nuevo(SharedPreferences p, String grupo, String id) {
        Set<String> vistos = new HashSet<>(p.getStringSet("v_" + grupo, new HashSet<>()));
        boolean primera = !p.getBoolean("ini_" + grupo, false);
        if (vistos.contains(id)) return false;
        vistos.add(id);
        if (vistos.size() > 300) vistos.clear();
        p.edit().putStringSet("v_" + grupo, vistos).apply();
        return !primera;
    }
    private static void listo(SharedPreferences p, String grupo) { p.edit().putBoolean("ini_" + grupo, true).apply(); }

    private void sismos(Context c, SharedPreferences p) throws Exception {
        float min = p.getFloat("n_sismos_min", 3.5f);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        String start = f.format(new Date(System.currentTimeMillis() - 6 * 3600_000L));
        JSONArray fs = new JSONObject(Net.get("https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&catalog=pr&starttime=" + start
                + "&minlatitude=17.2&maxlatitude=19.9&minlongitude=-68.6&maxlongitude=-64.4&minmagnitude=" + min))
                .getJSONArray("features");
        for (int i = 0; i < fs.length(); i++) {
            JSONObject q = fs.getJSONObject(i), pr = q.getJSONObject("properties");
            if (nuevo(p, "sis", q.getString("id"))) {
                double m = pr.optDouble("mag", 0);
                Avisos.enviar(c, 1000 + (q.getString("id").hashCode() & 0xfff), String.format(Locale.US, "🔴 Temblor de %.1f", m),
                        pr.optString("place", "Región de Puerto Rico") + " · Red Sísmica de Puerto Rico", "sismos");
            }
        }
        listo(p, "sis");
    }

    private void alertas(Context c, SharedPreferences p) throws Exception {
        JSONArray fs = new JSONObject(Net.get("https://api.weather.gov/alerts/active?area=PR")).getJSONArray("features");
        for (int i = 0; i < fs.length(); i++) {
            JSONObject pr = fs.getJSONObject(i).getJSONObject("properties");
            String ev = pr.optString("event");
            if (ev.contains("Rip Current") && !p.getBoolean("n_corrientes", false)) continue;
            if (nuevo(p, "ale", pr.optString("id", ev))) {
                Avisos.enviar(c, 2000 + (pr.optString("id").hashCode() & 0xfff), "⚠️ " + Traduce.alerta(ev), pr.optString("areaDesc", "Puerto Rico"), "tiempo");
            }
        }
        listo(p, "ale");
    }

    private void rios(Context c, SharedPreferences p) throws Exception {
        JSONObject j = new JSONObject(Net.get("https://api.water.noaa.gov/nwps/v1/gauges?bbox.xmin=-67.95&bbox.ymin=17.85&bbox.xmax=-65.2&bbox.ymax=18.55&srid=EPSG_4326"));
        JSONArray gs = j.getJSONArray("gauges");
        for (int i = 0; i < gs.length(); i++) {
            JSONObject g = gs.getJSONObject(i);
            String cat = g.getJSONObject("status").getJSONObject("observed").optString("floodCategory");
            if (!cat.equals("minor") && !cat.equals("moderate") && !cat.equals("major")) continue;
            String hoy = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
            if (nuevo(p, "rio", g.getString("lid") + cat + hoy)) {
                String n = cat.equals("major") ? "mayor" : cat.equals("moderate") ? "moderada" : "menor";
                Avisos.enviar(c, 3000 + (g.getString("lid").hashCode() & 0xfff), "🌊 Inundación " + n,
                        g.optString("name").replace("Rio", "Río") + " está en inundación " + n + ".", "rios");
            }
        }
        listo(p, "rio");
    }

    private void huracanes(Context c, SharedPreferences p) throws Exception {
        JSONArray st = new JSONObject(Net.get("https://www.nhc.noaa.gov/CurrentStorms.json")).getJSONArray("activeStorms");
        for (int i = 0; i < st.length(); i++) {
            JSONObject s = st.getJSONObject(i);
            if (!s.optString("id").toLowerCase().startsWith("al")) continue;
            String clase = s.optString("classification");
            if (nuevo(p, "hur", s.optString("id") + clase)) {
                Avisos.enviar(c, 4000 + (s.optString("id").hashCode() & 0xfff), "🌀 " + Traduce.clase(clase) + " " + s.optString("name"),
                        "Vientos de " + Math.round(s.optDouble("intensity", 0) * 1.15078) + " mph en el Atlántico. Toca para ver el mapa.", "huracanes");
            }
        }
        listo(p, "hur");
    }

    /** Lee los números del Pega en LotteryUSA (texto de la página). */
    private void loteria(Context c, SharedPreferences p, boolean avisar) throws Exception {
        String t = Net.get("https://www.lotteryusa.com/puerto-rico/").replaceAll("(?s)<script.*?</script>", " ").replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ").replaceAll("\\s+", " ");
        String[][] juegos = {{"Pega 2 Día", "2"}, {"Pega 3 Día", "3"}, {"Pega 4 Día", "4"}, {"Pega 2 Noche", "2"}, {"Pega 3 Noche", "3"}, {"Pega 4 Noche", "4"}};
        StringBuilder w = new StringBuilder();
        for (String[] jg : juegos) {
            int k = t.indexOf(jg[0]);
            if (k < 0) continue;
            String[] tok = t.substring(k + jg[0].length(), Math.min(t.length(), k + jg[0].length() + 300)).split("[\\s,:]+");
            StringBuilder nums = new StringBuilder(); int n = Integer.parseInt(jg[1]), got = 0; String wb = "";
            for (int i = 0; i < tok.length; i++) {
                if (got < n && tok[i].matches("\\d")) { nums.append(tok[i]); got++; }
                else if (got == n && tok[i].equalsIgnoreCase("WB") && i + 1 < tok.length && tok[i + 1].matches("\\d")) { wb = tok[i + 1]; break; }
                else if (got > 0 && got < n && !tok[i].matches("\\d")) { nums.setLength(0); got = 0; }
            }
            if (got < n) continue;
            String linea = jg[0] + ": " + nums + (wb.isEmpty() ? "" : " W" + wb);
            p.edit().putString("lot_" + jg[0], linea).apply();
            if (jg[0].startsWith("Pega 3")) { if (w.length() > 0) w.append("  "); w.append(jg[0].replace("Pega 3 ", "P3 ")).append(" ").append(nums).append(wb.isEmpty() ? "" : "·W" + wb); }
            if (nuevo(p, "lot", jg[0] + nums + wb) && avisar) {
                Avisos.enviar(c, 5000 + (jg[0].hashCode() & 0xff), "🎱 Salió el " + jg[0], linea + (wb.isEmpty() ? "" : " (Wild Ball " + wb + ")"), "loteria");
            }
        }
        if (w.length() > 0) p.edit().putString("w_lot", w.toString()).apply();
        listo(p, "lot");
    }

    private void tiempo(Context c, SharedPreferences p) throws Exception {
        String lat = p.getString("pueblo_lat", "18.466"), lon = p.getString("pueblo_lon", "-66.106");
        boolean f = !"C".equals(p.getString("unidad", "F"));
        JSONObject cur = new JSONObject(Net.get("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=America%2FPuerto_Rico&temperature_unit=" + (f ? "fahrenheit" : "celsius")));
        JSONObject cu = cur.getJSONObject("current"), d = cur.getJSONObject("daily");
        p.edit().putString("w_temp", Math.round(cu.getDouble("temperature_2m")) + "°")
                .putString("w_icon", Traduce.icono(cu.getInt("weather_code")))
                .putString("w_desc", Traduce.cielo(cu.getInt("weather_code")))
                .putString("w_hilo", "Máx " + Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)) + "° · Mín " + Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)) + "°")
                .putLong("w_t", System.currentTimeMillis()).apply();
    }
}
