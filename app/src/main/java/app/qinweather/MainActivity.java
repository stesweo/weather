package app.qinweather;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONException;
import org.json.JSONTokener;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The AQI panel takes its number and word from the user's aqi.in widget, which loads out of sight
 * behind the screen.
 * Down: the week. Up: the details. Tap the AQI panel to reload it, hold it to open aqi.in.
 * Left and Right: the next city. *: cities. OK: the aqi.in widget.
 * The last reply for each city is kept, so the screen is there at once and without a connection.
 */
public class MainActivity extends Activity {
    private static final long FRESH = 20 * 60 * 1000, TOO_OLD = 3 * 60 * 60 * 1000;
    /** Every piece of text on the widget's page, one to a line. */
    private static final String PAGE_TEXT = "(function(){var w=document.createTreeWalker(document.body,4),n,a=[];"
            + "while(n=w.nextNode()){var p=n.parentNode.nodeName;if(p!='SCRIPT'&&p!='STYLE'){"
            + "var t=n.nodeValue.trim();if(t)a.push(t)}}return a.join('\\n')})()";

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WeatherView view;
    private List<City> cities;
    private int at;
    private int page;
    /** Set while a tap on the AQI panel is being answered. */
    private boolean asked;
    private String loading, failed;
    private FrameLayout root;
    private WebView widget;
    private boolean widgetBusy, widgetFailed;
    /** Counts widget loads, so reading an earlier one stops. */
    private int load;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new WeatherView(this);
        root = new FrameLayout(this);
        root.addView(view);
        addWidget();
        root.removeView(view);
        root.addView(view);
        setContentView(root);
        view.requestFocus();
        page = b == null ? WeatherView.NOW : b.getInt("page");
        view.onPanel(new WeatherView.Panel() {
            @Override
            public void reload() {
                asked = true;
                loadWidget();
                render();
            }

            @Override
            public void open() {
                startActivity(new Intent(MainActivity.this, WidgetActivity.class)
                        .putExtra(WidgetActivity.URL, cities.get(at).aqiPage()));
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("page", page);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cities = City.all(this);
        at = Math.max(0, Math.min(City.prefs(this).getInt("selected", 0), cities.size() - 1));
        failed = null;
        widget.onResume();
        refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        widget.onPause();
    }

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    private void addWidget() {
        widget = new WebView(this);
        widget.setBackgroundColor(0xFF000000);
        widget.getSettings().setJavaScriptEnabled(true);
        widget.getSettings().setAllowFileAccess(false);
        // A reload has to fetch the number again.
        widget.getSettings().setCacheMode(android.webkit.WebSettings.LOAD_NO_CACHE);
        widget.setVerticalScrollBarEnabled(false);
        widget.setHorizontalScrollBarEnabled(false);
        // Keys stay with the weather screen; touches do nothing.
        widget.setFocusable(false);
        widget.setOnTouchListener((v, e) -> true);
        widget.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                return request.isForMainFrame();
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) widgetBroke();
            }

            @Override
            public void onReceivedHttpError(WebView v, WebResourceRequest request, WebResourceResponse reply) {
                if (request.isForMainFrame()) widgetBroke();
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (!widgetFailed && widgetBusy) readWidget(load, null, 30);
            }
        });
        float density = getResources().getDisplayMetrics().density;
        root.addView(widget, new FrameLayout.LayoutParams(Math.round(400 * density), Math.round(220 * density)));
    }

    private void loadWidget() {
        load++;
        widgetBusy = true;
        widgetFailed = false;
        widget.loadUrl(WidgetActivity.WIDGET);
    }

    /** The widget fills itself in after loading: read until two looks in a row agree. */
    private void readWidget(int of, String before, int tries) {
        ui.postDelayed(() -> {
            if (of != load || !widgetBusy || isDestroyed()) return;
            widget.evaluateJavascript(PAGE_TEXT, value -> {
                if (of != load || !widgetBusy || isDestroyed()) return;
                String found = reading(value);
                if (found != null && found.equals(before)) {
                    String[] parts = found.split("\n");
                    widgetBusy = false;
                    asked = false;
                    City.prefs(this).edit().putInt("aqi", Integer.parseInt(parts[0])).putString("aqiStatus", parts[1])
                            .putLong("aqiWhen", System.currentTimeMillis()).apply();
                    render();
                } else if (tries > 0) {
                    readWidget(of, found, tries - 1);
                } else {
                    widgetBroke();
                }
            });
        }, 700);
    }

    /** "255\nSevere", or null while the widget does not show both. */
    private static String reading(String value) {
        String page;
        try {
            page = String.valueOf(new JSONTokener(value).nextValue());
        } catch (JSONException e) {
            return null;
        }
        Matcher number = Pattern.compile("\\b(\\d{1,4})\\s*AQI\\s*\\(\\s*US\\s*\\)").matcher(page);
        Matcher word = Pattern.compile("(?i)Air\\s+Quality\\s+is\\s+([A-Za-z][A-Za-z ]{1,30})").matcher(page);
        if (!number.find() || !word.find() || Integer.parseInt(number.group(1)) == 0) return null;
        String status = word.group(1).trim().toLowerCase(Locale.US);
        return number.group(1) + "\n" + Character.toUpperCase(status.charAt(0)) + status.substring(1);
    }

    private void widgetBroke() {
        load++;
        widgetBusy = false;
        widgetFailed = true;
        if (asked) {
            asked = false;
            android.widget.Toast.makeText(this, "Could not reload the AQI", android.widget.Toast.LENGTH_SHORT).show();
        }
        render();
    }

    private void refresh() {
        City city = cities.get(at);
        long read = System.currentTimeMillis() - City.prefs(this).getLong("aqiWhen", 0);
        if (city.hasWidget() && !widgetBusy && (read < 0 || read >= FRESH)) loadWidget();
        render();
        SharedPreferences saved = City.prefs(this);
        long age = System.currentTimeMillis() - saved.getLong("when " + city.key(), 0);
        if (age >= 0 && age < FRESH && saved.getString("forecast " + city.key(), "").contains("dew_point_2m")) return;
        String key = city.key();
        if (key.equals(loading)) return;
        loading = key;
        failed = null;
        io.execute(() -> {
            String forecast = null;
            try {
                forecast = Weather.fetchForecast(city);
                Weather.parse(forecast);
            } catch (IOException | JSONException | RuntimeException e) {
                forecast = null;
            }
            SharedPreferences.Editor edit = City.prefs(this).edit();
            if (forecast != null) {
                edit.putString("forecast " + key, forecast).putLong("when " + key, System.currentTimeMillis());
            }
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
                w = Weather.parse(forecast);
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
        long read = saved.getLong("aqiWhen", 0), age = System.currentTimeMillis() - read;
        if (asked && widgetBusy) {
            view.air(Weather.NONE, "Reading aqi.in...");
        } else if (read > 0 && age >= 0 && age < TOO_OLD) {
            view.air(saved.getInt("aqi", 0), saved.getString("aqiStatus", ""));
        } else {
            view.air(Weather.NONE, widgetFailed ? "No reading. OK to see widget" : "Reading aqi.in...");
        }
        view.show(city, w, note, page);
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
                page = Math.min(WeatherView.WEEK, page + 1);
                render();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                page = Math.max(WeatherView.DETAILS, page - 1);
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
                } else if (cities.get(at).hasWidget()) {
                    startActivity(new Intent(this, WidgetActivity.class));
                }
                return true;
            default:
                return super.onKeyDown(key, e);
        }
    }

    @Override
    public void onBackPressed() {
        if (page != WeatherView.NOW) {
            page = WeatherView.NOW;
            render();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
        ui.removeCallbacksAndMessages(null);
        widget.destroy();
    }
}
