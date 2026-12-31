package app.qinweather;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The forecast of one place, from Open-Meteo (free, no key). */
final class Weather {
    static final int HOURS = 6, DAYS = 6;
    /** Stands for a reading the service did not give. */
    static final int NONE = Integer.MIN_VALUE;

    String date, condition;
    int now, high, low, code, feels, rain, humidity, wind;
    boolean day;
    /** The rest, for the details screen. */
    int gusts, gustsMax, direction, pressure, cloud, dew, chance;
    double uv, uvMax, rainNow, rainToday, visibility, sunshine, daylight;
    String sunrise, sunset;
    final int[] hourTemps = new int[HOURS];
    final String[] hourNames = new String[HOURS];
    final String[] dayNames = new String[DAYS];
    final int[] dayCodes = new int[DAYS], dayHighs = new int[DAYS], dayLows = new int[DAYS];

    private static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(10_000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) {
                out.write(buf, 0, n);
                if (out.size() > 1_000_000) throw new IOException("Reply too big");
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }

    static String fetchForecast(City c) throws IOException {
        return get("https://api.open-meteo.com/v1/forecast?latitude=" + c.latitude + "&longitude=" + c.longitude
                + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m,is_day"
                + ",precipitation,cloud_cover,pressure_msl,wind_direction_10m,wind_gusts_10m,dew_point_2m,visibility,uv_index"
                + "&hourly=temperature_2m,precipitation_probability"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                + ",sunrise,sunset,daylight_duration,sunshine_duration,uv_index_max,precipitation_sum"
                + ",precipitation_probability_max,wind_gusts_10m_max&timezone=auto&forecast_days=7");
    }

    static String search(String name) throws IOException {
        return get("https://geocoding-api.open-meteo.com/v1/search?count=10&language=en&name="
                + java.net.URLEncoder.encode(name, "UTF-8"));
    }

    private static int round(JSONArray a, int i) {
        double v = a.optDouble(i);
        return Double.isNaN(v) ? NONE : (int) Math.round(v);
    }

    private static int round(JSONObject o, String key) {
        double v = o.optDouble(key);
        return Double.isNaN(v) ? NONE : (int) Math.round(v);
    }

    private static int round(double v) {
        return Double.isNaN(v) ? NONE : (int) Math.round(v);
    }

    private static double number(JSONObject daily, String key, int i) {
        JSONArray a = daily.optJSONArray(key);
        return a == null ? Double.NaN : a.optDouble(i);
    }

    /** "06:52" out of "2026-12-31T06:52". */
    private static String clock(JSONObject daily, String key, int i) {
        JSONArray a = daily.optJSONArray(key);
        String t = a == null ? "" : a.optString(i);
        return t.length() >= 16 ? t.substring(11, 16) : "--";
    }

    static Weather parse(String forecast) throws JSONException {
        Weather w = new Weather();
        JSONObject root = new JSONObject(forecast);
        JSONObject current = root.getJSONObject("current");
        LocalDateTime time = LocalDateTime.parse(current.getString("time"));
        w.now = round(current, "temperature_2m");
        w.feels = round(current, "apparent_temperature");
        w.humidity = round(current, "relative_humidity_2m");
        w.wind = round(current, "wind_speed_10m");
        w.code = current.optInt("weather_code");
        w.day = current.optInt("is_day", 1) == 1;
        w.condition = describe(w.code);

        // The saved forecast can be hours old, so the hours are counted from now in that city.
        LocalDateTime here = LocalDateTime.ofEpochSecond(System.currentTimeMillis() / 1000
                + root.optInt("utc_offset_seconds"), 0, java.time.ZoneOffset.UTC);
        if (here.isAfter(time.plusHours(1))) time = here;

        JSONObject hourly = root.getJSONObject("hourly");
        JSONArray times = hourly.getJSONArray("time");
        JSONArray temps = hourly.getJSONArray("temperature_2m");
        String hour = time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH", Locale.US));
        int at = 0;
        while (at < times.length() - 1 && !times.getString(at).startsWith(hour)) at++;
        JSONArray chance = hourly.optJSONArray("precipitation_probability");
        w.rain = chance == null ? NONE : round(chance, at);
        boolean old = time == here;
        if (old) w.now = round(temps, at);
        for (int i = 0; i < HOURS; i++) {
            int j = Math.min(at + 2 * i, temps.length() - 1);
            w.hourTemps[i] = i == 0 ? w.now : round(temps, j);
            w.hourNames[i] = i == 0 ? "Now" : times.getString(j).substring(11, 13);
        }

        JSONObject daily = root.getJSONObject("daily");
        JSONArray days = daily.getJSONArray("time");
        int today = 0;
        while (today < days.length() - 1 && LocalDate.parse(days.getString(today)).isBefore(time.toLocalDate())) {
            today++;
        }
        for (int i = 0; i < DAYS; i++) {
            int j = Math.min(today + i, days.length() - 1);
            w.dayNames[i] = i == 0 ? "Today"
                    : LocalDate.parse(days.getString(j)).format(DateTimeFormatter.ofPattern("EEEE", Locale.US));
            w.dayCodes[i] = daily.getJSONArray("weather_code").optInt(j);
            w.dayHighs[i] = round(daily.getJSONArray("temperature_2m_max"), j);
            w.dayLows[i] = round(daily.getJSONArray("temperature_2m_min"), j);
        }
        w.high = w.dayHighs[0];
        w.low = w.dayLows[0];
        w.gusts = round(current, "wind_gusts_10m");
        w.direction = round(current, "wind_direction_10m");
        w.pressure = round(current, "pressure_msl");
        w.cloud = round(current, "cloud_cover");
        w.dew = round(current, "dew_point_2m");
        w.uv = current.optDouble("uv_index");
        w.rainNow = current.optDouble("precipitation");
        w.visibility = current.optDouble("visibility");
        w.gustsMax = round(number(daily, "wind_gusts_10m_max", today));
        w.chance = round(number(daily, "precipitation_probability_max", today));
        w.uvMax = number(daily, "uv_index_max", today);
        w.rainToday = number(daily, "precipitation_sum", today);
        w.sunshine = number(daily, "sunshine_duration", today);
        w.daylight = number(daily, "daylight_duration", today);
        w.sunrise = clock(daily, "sunrise", today);
        w.sunset = clock(daily, "sunset", today);
        w.date = time.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US));
        return w;
    }

    /** The WMO weather code in words. */
    static String describe(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mostly clear";
        if (code == 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if (code >= 61 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorm";
        return "Cloudy";
    }
}
