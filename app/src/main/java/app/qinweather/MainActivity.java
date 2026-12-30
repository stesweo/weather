package app.qinweather;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import org.json.JSONException;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Down: the week. Up: now. Left and Right: the next city. *: cities. OK: the aqi.in widget.
 * The last reply for each city is kept, so the screen is there at once and without a connection.
 */
public class MainActivity extends Activity {
    private static final long FRESH = 20 * 60 * 1000;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WeatherView view;
    private List<City> cities;
    private int at;
    private boolean week;
    private String loading, failed;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new WeatherView(this);
        setContentView(view);
        view.requestFocus();
        week = b != null && b.getBoolean("week");
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putBoolean("week", week);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cities = City.all(this);
        at = Math.max(0, Math.min(City.prefs(this).getInt("selected", 0), cities.size() - 1));
        failed = null;
        refresh();
    }

    private void refresh() {
        City city = cities.get(at);
        render();
        SharedPreferences saved = City.prefs(this);
        long age = System.currentTimeMillis() - saved.getLong("when " + city.key(), 0);
        if (age >= 0 && age < FRESH && saved.contains("air " + city.key())) return;
        String key = city.key();
        if (key.equals(loading)) return;
        loading = key;
        failed = null;
        io.execute(() -> {
            String forecast = null, air = null;
            try {
                forecast = Weather.fetchForecast(city);
                Weather.parse(forecast, null);
            } catch (IOException | JSONException | RuntimeException e) {
                forecast = null;
            }
            try {
                air = Weather.fetchAir(city);
            } catch (IOException | RuntimeException ignored) {
                // The weather still shows; the air panel keeps what it had.
            }
            SharedPreferences.Editor edit = City.prefs(this).edit();
            if (forecast != null) {
                edit.putString("forecast " + key, forecast).putLong("when " + key, System.currentTimeMillis());
            }
            if (air != null) edit.putString("air " + key, air);
            edit.apply();
            boolean ok = forecast != null;
            ui.post(() -> {
                if (key.equals(loading)) loading = null;
                if (isDestroyed() || !key.equals(cities.get(at).key())) return;
                failed = ok ? null : key;
                render();
            });
        });
    }

    private void render() {
        City city = cities.get(at);
        SharedPreferences saved = City.prefs(this);
        String forecast = saved.getString("forecast " + city.key(), null);
        Weather w = null;
        if (forecast != null) {
            try {
                w = Weather.parse(forecast, saved.getString("air " + city.key(), null));
            } catch (JSONException | RuntimeException damaged) {
                saved.edit().remove("forecast " + city.key()).remove("when " + city.key()).apply();
            }
        }
        String note = null;
        if (city.key().equals(failed)) {
            note = w == null ? "No connection. OK to retry."
                    : "Offline, updated " + new SimpleDateFormat("d MMM HH:mm", Locale.US)
                    .format(new Date(saved.getLong("when " + city.key(), 0)));
        }
        view.show(city, w, note, week);
    }

    private void change(int by) {
        if (cities.size() < 2) return;
        at = (at + by + cities.size()) % cities.size();
        City.save(this, cities, at);
        failed = null;
        refresh();
    }

    @Override
    public boolean onKeyDown(int key, KeyEvent e) {
        switch (key) {
            case KeyEvent.KEYCODE_DPAD_DOWN:
                week = true;
                render();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                week = false;
                render();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                change(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                change(1);
                return true;
            case KeyEvent.KEYCODE_STAR:
                startActivity(new Intent(this, CitiesActivity.class));
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (e.getRepeatCount() > 0) return true;
                if (failed != null) {
                    failed = null;
                    refresh();
                } else {
                    startActivity(new Intent(this, WidgetActivity.class));
                }
                return true;
            default:
                return super.onKeyDown(key, e);
        }
    }

    @Override
    public void onBackPressed() {
        if (week) {
            week = false;
            render();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }
}
