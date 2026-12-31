package app.qinweather;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pick a city, add one by name, or hold OK on one to remove it. */
public class CitiesActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Typeface medium, bold;
    private LinearLayout list;
    private List<City> cities;
    private float unit;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        medium = Typeface.createFromAsset(getAssets(), "sf_medium.otf");
        bold = Typeface.createFromAsset(getAssets(), "sf_bold.otf");
        unit = getResources().getDisplayMetrics().widthPixels / 480f;
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(10), px(12), px(10), px(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        setContentView(scroll);
        show();
    }

    private int px(float v) {
        return Math.round(v * unit);
    }

    private TextView text(String s, float size, int color, Typeface face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * unit);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    private View row(String s, View.OnClickListener click) {
        TextView t = text(s, 22, 0xFFE5E5EA, medium);
        t.setPadding(px(20), px(16), px(20), px(16));
        StateListDrawable look = new StateListDrawable();
        look.addState(new int[]{android.R.attr.state_focused}, new Frame(0xFF2C2C2E, px(18)));
        look.addState(new int[]{}, new Frame(0xFF141416, px(18)));
        t.setBackground(look);
        t.setFocusable(true);
        t.setDefaultFocusHighlightEnabled(false);
        t.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = px(8);
        list.addView(t, p);
        return t;
    }

    private void head(String s) {
        list.removeAllViews();
        TextView t = text(s, 33, 0xFFFFFFFF, bold);
        t.setPadding(px(11), 0, 0, px(14));
        list.addView(t);
    }

    private void note(String s) {
        TextView t = text(s, 15, 0xFF7C7C80, medium);
        t.setPadding(px(11), px(8), px(11), 0);
        list.addView(t);
    }

    private void show() {
        head("Cities");
        cities = City.all(this);
        int selected = City.prefs(this).getInt("selected", 0);
        for (int i = 0; i < cities.size(); i++) {
            int n = i;
            View row = row(cities.get(i).name, v -> {
                City.save(this, cities, n);
                finish();
            });
            row.setOnLongClickListener(v -> {
                if (cities.size() == 1) {
                    Toast.makeText(this, "Add another city first", Toast.LENGTH_SHORT).show();
                    return true;
                }
                Toast.makeText(this, "Removed " + cities.get(n).name, Toast.LENGTH_SHORT).show();
                cities.remove(n);
                int now = City.prefs(this).getInt("selected", 0);
                City.save(this, cities, Math.max(0, Math.min(now > n ? now - 1 : now, cities.size() - 1)));
                show();
                return true;
            });
            if (i == selected) row.requestFocus();
        }
        row("Add a city", v -> add());
        note("OK: show  Hold OK: remove\nWeather: Open-Meteo.com (CC BY 4.0)  AQI: aqi.in\nIcons: Weather Now (CC BY-SA 4.0), muted");
    }

    private void add() {
        head("Add a city");
        EditText field = new EditText(this);
        field.setHint("City name");
        field.setSingleLine(true);
        field.setTypeface(medium);
        field.setTextColor(0xFFE5E5EA);
        field.setHintTextColor(0xFF7C7C80);
        field.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 22 * unit);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setOnEditorActionListener((v, action, event) -> {
            if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) search(field.getText().toString().trim());
            return true;
        });
        list.addView(field, new LinearLayout.LayoutParams(-1, -2));
        row("Search", v -> search(field.getText().toString().trim()));
        field.requestFocus();
    }

    private void search(String name) {
        if (name.length() < 2) return;
        head("Searching...");
        io.execute(() -> {
            JSONArray found = null;
            try {
                found = new JSONObject(Weather.search(name)).optJSONArray("results");
                if (found == null) found = new JSONArray();
            } catch (IOException | JSONException e) {
                // Reported below as no connection.
            }
            JSONArray out = found;
            ui.post(() -> {
                if (!isDestroyed()) results(out);
            });
        });
    }

    private void results(JSONArray found) {
        head(found == null ? "No connection" : found.length() == 0 ? "Nothing found" : "Which one?");
        for (int i = 0; found != null && i < found.length(); i++) {
            JSONObject o = found.optJSONObject(i);
            String name = o.optString("name");
            String region = o.optString("admin1"), country = o.optString("country");
            String where = region.isEmpty() ? country : region + ", " + country;
            View row = row(name + "\n" + where, v -> {
                cities.add(new City(name, o.optDouble("latitude"), o.optDouble("longitude")));
                City.save(this, cities, cities.size() - 1);
                finish();
            });
            if (i == 0) row.requestFocus();
        }
        View again = row("Search again", v -> add());
        if (found == null || found.length() == 0) again.requestFocus();
    }

    /** Holding # does what holding OK does, like the menus of the other apps. */
    @Override
    public boolean onKeyDown(int key, KeyEvent e) {
        if (key == KeyEvent.KEYCODE_POUND) {
            View focus = getCurrentFocus();
            if (e.getRepeatCount() == 1 && focus != null) focus.performLongClick();
            return true;
        }
        return super.onKeyDown(key, e);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }
}
