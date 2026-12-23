package com.miisla.app;

/** Textos en español para las notificaciones y el widget. */
public class Traduce {
    public static String alerta(String e) {
        switch (e) {
            case "Flood Advisory": return "Advertencia de inundaciones";
            case "Flood Watch": return "Vigilancia de inundaciones";
            case "Flood Warning": return "Aviso de inundaciones";
            case "Flash Flood Warning": return "Aviso de inundaciones repentinas";
            case "Flash Flood Watch": return "Vigilancia de inundaciones repentinas";
            case "Heat Advisory": return "Advertencia de calor";
            case "Extreme Heat Warning": case "Excessive Heat Warning": return "Aviso de calor extremo";
            case "High Surf Advisory": return "Advertencia de marejada";
            case "High Surf Warning": return "Aviso de marejada";
            case "Rip Current Statement": return "Riesgo de corrientes marinas";
            case "Small Craft Advisory": return "Advertencia para embarcaciones pequeñas";
            case "Coastal Flood Advisory": return "Advertencia de inundaciones costeras";
            case "Tropical Storm Watch": return "Vigilancia de tormenta tropical";
            case "Tropical Storm Warning": return "Aviso de tormenta tropical";
            case "Hurricane Watch": return "Vigilancia de huracán";
            case "Hurricane Warning": return "Aviso de huracán";
            case "Special Weather Statement": return "Declaración especial del tiempo";
            case "Severe Thunderstorm Warning": return "Aviso de tronada severa";
            case "Wind Advisory": return "Advertencia de viento";
            case "Tsunami Warning": return "Aviso de tsunami";
            case "Tsunami Advisory": return "Advertencia de tsunami";
            case "Tsunami Watch": return "Vigilancia de tsunami";
            default: return e;
        }
    }
    public static String clase(String c) {
        switch (c) {
            case "HU": return "Huracán";
            case "TS": return "Tormenta tropical";
            case "TD": return "Depresión tropical";
            case "PTC": return "Potencial ciclón tropical";
            case "STS": return "Tormenta subtropical";
            default: return "Ciclón";
        }
    }
    public static String icono(int w) {
        if (w == 0) return "☀️"; if (w == 1) return "🌤️"; if (w == 2) return "⛅"; if (w == 3) return "☁️";
        if (w == 45 || w == 48) return "🌫️"; if (w >= 95) return "⛈️"; if (w == 65 || w == 82) return "🌧️";
        if (w >= 51) return "🌦️"; return "🌡️";
    }
    public static String cielo(int w) {
        if (w == 0) return "Despejado"; if (w == 1) return "Mayormente despejado"; if (w == 2) return "Parcialmente nublado"; if (w == 3) return "Nublado";
        if (w == 45 || w == 48) return "Neblina"; if (w >= 95) return "Tronadas"; if (w >= 80) return "Aguaceros"; if (w >= 61) return "Lluvia";
        if (w >= 51) return "Llovizna"; return "";
    }
}
