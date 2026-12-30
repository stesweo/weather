package app.qinweather;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A saved place, and the list of them. */
final class City {
    final String name;
    final double latitude, longitude;

    City(String name, double latitude, double longitude) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /** Names the saved weather of this place. */
    String key() {
        return latitude + "," + longitude;
    }

    /** The user's aqi.in widget is for New Delhi only. */
    boolean hasWidget() {
        return Math.abs(latitude - 28.6139) < 0.3 && Math.abs(longitude - 77.209) < 0.3;
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("weather", Context.MODE_PRIVATE);
    }

    /** Never empty: New Delhi is there until another city is added. */
    static List<City> all(Context c) {
        List<City> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("cities", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new City(o.getString("name"), o.getDouble("lat"), o.getDouble("lon")));
            }
        } catch (JSONException damaged) {
            out.clear();
        }
        if (out.isEmpty()) out.add(new City("New Delhi", 28.6139, 77.209));
        return out;
    }

    static void save(Context c, List<City> cities, int selected) {
        JSONArray a = new JSONArray();
        try {
            for (City city : cities) {
                a.put(new JSONObject().put("name", city.name).put("lat", city.latitude).put("lon", city.longitude));
            }
        } catch (JSONException impossible) {
            return;
        }
        prefs(c).edit().putString("cities", a.toString()).putInt("selected", selected).apply();
    }
}
