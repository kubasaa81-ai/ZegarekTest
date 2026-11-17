package pl.kuba.zegarektest;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.util.Calendar;
import java.util.Locale;

/**
 * „Zapomniany telefon”: w pracy zegarek wibruje, gdy oddalisz się od telefonu (rozłączenie Bluetooth).
 * Praca = godziny pracy, Wi-Fi z pracy albo procedura Samsunga wyłączająca szybkie ładowanie bezprzewodowe.
 */
public class WorkMode {

    /** 0 = wyłączone, 1 = zawsze, 2 = tylko w pracy */
    public static final String[] MODES = {"Wyłączone", "Zawsze", "Tylko w pracy"};
    /** {pierwszy dzień, ostatni dzień (1 = pon … 7 = nd), od godz., do godz.}; dni 0 = brak godzin */
    public static final int[][] HOURS = {{1, 5, 6, 14}, {1, 5, 7, 15}, {1, 5, 8, 16}, {1, 5, 6, 18}, {1, 6, 6, 14}, {0, 0, 0, 0}};
    static final String[] SAMSUNG_KEYS = {"wireless_fast_charging", "fast_wireless_charging", "wireless_fast_charging_mode"};

    public static SharedPreferences sp(Context c) { return c.getSharedPreferences("praca", Context.MODE_PRIVATE); }

    public static int mode(Context c) { return sp(c).getInt("tryb", 2); }

    public static String hoursLabel(Context c) {
        int[] h = HOURS[Math.min(HOURS.length - 1, sp(c).getInt("godz", 0))];
        if (h[0] == 0) return "nie używaj godzin";
        String[] d = {"", "pon", "wt", "śr", "czw", "pt", "sob", "nd"};
        return String.format(Locale.US, "%s–%s  %d:00–%d:00", d[h[0]], d[h[1]], h[2], h[3]);
    }

    static boolean inHours(Context c) {
        int[] h = HOURS[Math.min(HOURS.length - 1, sp(c).getInt("godz", 0))];
        if (h[0] == 0) return false;
        Calendar cal = Calendar.getInstance();
        int dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1; // pon = 1 … nd = 7
        int hr = cal.get(Calendar.HOUR_OF_DAY);
        return dow >= h[0] && dow <= h[1] && hr >= h[2] && hr < h[3];
    }

    /** Aktualna nazwa Wi-Fi albo "" (wymaga zgody na lokalizację i włączonej lokalizacji). */
    public static String currentWifi(Context c) {
        try {
            android.net.wifi.WifiManager wm = c.getApplicationContext().getSystemService(android.net.wifi.WifiManager.class);
            String s = wm.getConnectionInfo().getSSID();
            if (s == null || s.contains("unknown ssid")) return "";
            return s.replace("\"", "").trim();
        } catch (Throwable t) {
            return "";
        }
    }

    static boolean onWorkWifi(Context c) {
        String w = sp(c).getString("wifi", "");
        return !w.isEmpty() && w.equals(currentWifi(c));
    }

    /** Wartość ustawienia Samsunga „szybkie ładowanie bezprzewodowe”: 1 wł., 0 wył., -1 niedostępne. */
    public static int samsungFastWireless(Context c) {
        for (String k : SAMSUNG_KEYS) {
            try {
                int v = Settings.System.getInt(c.getContentResolver(), k, -99);
                if (v != -99) return v;
            } catch (Throwable ignored) { }
            try {
                int v = Settings.Global.getInt(c.getContentResolver(), k, -99);
                if (v != -99) return v;
            } catch (Throwable ignored) { }
        }
        return -1;
    }

    public static boolean atWork(Context c) {
        SharedPreferences s = sp(c);
        if (inHours(c)) return true;
        if (onWorkWifi(c)) return true;
        return s.getBoolean("samsung", false) && samsungFastWireless(c) == 0;
    }

    /** Dlaczego „w pracy” – do wyświetlenia. */
    public static String why(Context c) {
        StringBuilder b = new StringBuilder();
        if (inHours(c)) b.append("godziny pracy");
        if (onWorkWifi(c)) b.append(b.length() > 0 ? ", " : "").append("Wi-Fi z pracy");
        if (sp(c).getBoolean("samsung", false) && samsungFastWireless(c) == 0)
            b.append(b.length() > 0 ? ", " : "").append("procedura Samsunga");
        return b.toString();
    }

    /** Czy zegarek ma teraz wibrować przy rozłączeniu. */
    public static boolean wantRemind(Context c) {
        int m = mode(c);
        return m == 1 || (m == 2 && atWork(c));
    }
}
