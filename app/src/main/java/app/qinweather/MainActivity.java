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
import android.view.ViewGroup;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONException;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The AQI panel is the live aqi.in widget, scaled down; the app never reads what is in it.
 * Down: the next hours, then the week. Up: back. Left and Right: the next city. *: cities. OK: the aqi.in widget.
 * The last reply for each city is kept, so the screen is there at once and without a connection.
 */
public class MainActivity extends Activity {
    private static final long FRESH = 20 * 60 * 1000;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WeatherView view;
    private List<City> cities;
    private int at;
    private int screen;
    private String loading, failed;
    private FrameLayout root;
    private WebView widget;
    private boolean widgetReady, widgetFailed;
    private long widgetLoaded;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new WeatherView(this);
        root = new FrameLayout(this);
        root.addView(view);
        addWidget();
        setContentView(root);
        view.requestFocus();
        root.addOnLayoutChangeListener((v, l, t, r, btm, ol, ot, or, ob) -> ui.post(this::fitWidget));
        screen = b == null ? WeatherView.NOW : b.getInt("screen");
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("screen", screen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        cities = City.all(this);
        at = Math.max(0, Math.min(City.prefs(this).getInt("selected", 0), cities.size() - 1));
        failed = null;
        widget.onResume();
        refresh();
        if (widgetFailed || System.currentTimeMillis() - widgetLoaded > FRESH) loadWidget();
    }

    @Override
    protected void onPause() {
        super.onPause();
        widget.onPause();
    }

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    private void addWidget() {
        widget = new WebView(this);
        widget.setBackgroundColor(0xFF141416);
        widget.getSettings().setJavaScriptEnabled(true);
        widget.getSettings().setAllowFileAccess(false);
        widget.setVerticalScrollBarEnabled(false);
        widget.setHorizontalScrollBarEnabled(false);
        // Keys stay with the weather screen; touches do nothing.
        widget.setFocusable(false);
        widget.setOnTouchListener((v, e) -> true);
        widget.setVisibility(View.INVISIBLE);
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
                if (widgetFailed) return;
                widgetReady = true;
                render();
                // The widget fills itself in after the page loads, and may grow.
                for (int wait : new int[]{300, 1000, 2500, 5000}) ui.postDelayed(MainActivity.this::fitWidget, wait);
            }
        });
        float density = getResources().getDisplayMetrics().density;
        root.addView(widget, new FrameLayout.LayoutParams(Math.round(360 * density), Math.round(60 * density)));
    }

    private void loadWidget() {
        widgetReady = false;
        widgetFailed = false;
        widgetLoaded = System.currentTimeMillis();
        widget.loadUrl(WidgetActivity.WIDGET);
        render();
    }

    private void widgetBroke() {
        widgetReady = false;
        widgetFailed = true;
        render();
    }

    /** Shrinks the whole widget into the mockup's AQI panel, keeping its shape. */
    private void fitWidget() {
        if (isDestroyed() || view.getWidth() == 0) return;
        float density = getResources().getDisplayMetrics().density;
        int width = Math.round(360 * density);
        int height = Math.max(Math.round(widget.getContentHeight() * density), Math.round(60 * density));
        ViewGroup.LayoutParams p = widget.getLayoutParams();
        if (p.height != height) {
            p.height = height;
            widget.setLayoutParams(p);
        }
        // The same grid WeatherView draws on; the panel is 10..470 by 326..600.
        float scale = Math.min(view.getWidth() / 480f, view.getHeight() / 640f);
        float squeeze = Math.min(1, view.getHeight() / scale / 640);
        float left = (view.getWidth() - 480 * scale) / 2;
        float slotWidth = 440 * scale, slotHeight = 258 * scale * squeeze;
        float fit = Math.min(slotWidth / width, slotHeight / height);
        widget.setPivotX(0);
        widget.setPivotY(0);
        widget.setScaleX(fit);
        widget.setScaleY(fit);
        widget.setTranslationX(left + 20 * scale + (slotWidth - width * fit) / 2);
        widget.setTranslationY(330 * scale * squeeze + (slotHeight - height * fit) / 2);
    }

    private void refresh() {
        City city = cities.get(at);
        render();
        SharedPreferences saved = City.prefs(this);
        long age = System.currentTimeMillis() - saved.getLong("when " + city.key(), 0);
        if (age >= 0 && age < FRESH && saved.contains("forecast " + city.key())) return;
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
        view.show(city, w, note, screen);
        boolean shown = city.hasWidget() && widgetReady && w != null && screen == WeatherView.NOW;
        view.air(shown, !city.hasWidget() ? "aqi.in widget is for Nagpur only"
                : widgetFailed ? "No connection to aqi.in" : "Loading aqi.in...");
        widget.setVisibility(shown ? View.VISIBLE : View.INVISIBLE);
        if (shown) fitWidget();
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
                screen = Math.min(screen + 1, WeatherView.WEEK);
                render();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                screen = Math.max(screen - 1, WeatherView.NOW);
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
                if (failed != null || widgetFailed) {
                    failed = null;
                    refresh();
                    loadWidget();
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
        if (screen != WeatherView.NOW) {
            screen = WeatherView.NOW;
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
