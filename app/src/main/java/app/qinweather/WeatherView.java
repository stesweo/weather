package app.qinweather;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * The screens, drawn on a 480 x 640 grid (the F21 Pro's own pixels) and scaled to whatever the
 * window is.
 */
final class WeatherView extends View {
    private static final int BLACK = 0xFF000000, CARD = 0xFF141416, LINE = 0xFF2C2C2E, GRAPH = 0xFF7C7C80,
            DIM = 0xFF7C7C80, TEXT = 0xFFC7C7CC, BRIGHT = 0xFFE5E5EA, WHITE = 0xFFFFFFFF;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path path = new Path();
    private final Typeface medium, bold;

    private City city;
    private Weather weather;
    private String note, status;
    private int aqi = Weather.NONE;
    private boolean week;
    /** How far the slide between the two screens has got: 0 is Now, 1 is the week. */
    private float slide;
    private ValueAnimator sliding;

    WeatherView(Context c) {
        super(c);
        medium = Typeface.createFromAsset(c.getAssets(), "sf_medium.otf");
        bold = Typeface.createFromAsset(c.getAssets(), "sf_bold.otf");
        setFocusable(true);
        setDefaultFocusHighlightEnabled(false);
    }

    /** [note] replaces the date when there is something to say about the data. */
    void show(City city, Weather weather, String note, boolean week) {
        boolean turn = week != this.week && this.city != null && this.weather != null && weather != null;
        this.city = city;
        this.weather = weather;
        this.note = note;
        this.week = week;
        float to = week ? 1 : 0;
        if (turn) {
            if (sliding != null) sliding.cancel();
            sliding = ValueAnimator.ofFloat(slide, to);
            sliding.setDuration(260);
            sliding.setInterpolator(new DecelerateInterpolator(1.6f));
            sliding.addUpdateListener(a -> {
                slide = (float) a.getAnimatedValue();
                invalidate();
            });
            sliding.start();
        } else if (sliding == null || !sliding.isRunning()) {
            slide = to;
        }
        invalidate();
    }

    /** What the AQI panel says: [aqi] may be [Weather.NONE], then [status] says why. */
    void air(int aqi, String status) {
        this.aqi = aqi;
        this.status = status;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(BLACK);
        if (city == null) return;
        float scale = Math.min(getWidth() / 480f, getHeight() / 640f);
        canvas.translate((getWidth() - 480 * scale) / 2, 0);
        canvas.scale(scale, scale);
        // A shorter window (status bar showing) squeezes the height, not the width.
        float tall = getHeight() / scale;
        if (tall < 640) canvas.scale(1, tall / 640);
        if (weather == null) {
            text(canvas, city.name, 240, 280, 26, true, BRIGHT, Paint.Align.CENTER);
            text(canvas, note == null ? "Getting the weather..." : note, 240, 318, 17, false, DIM, Paint.Align.CENTER);
        } else {
            // The screens slide past above the key hints, which stay put.
            canvas.save();
            canvas.clipRect(0, 0, 480, 606);
            if (slide < 1) {
                canvas.save();
                canvas.translate(0, -606 * slide);
                drawNow(canvas);
                canvas.restore();
            }
            if (slide > 0) {
                canvas.save();
                canvas.translate(0, 606 * (1 - slide));
                drawWeek(canvas);
                canvas.restore();
            }
            canvas.restore();
        }
        text(canvas, "*  Cities", 16.5f, 625, 15, false, DIM, Paint.Align.LEFT);
        if (weather != null) {
            String to = week ? "Now" : "Week";
            text(canvas, to, 464, 625, 15, false, DIM, Paint.Align.RIGHT);
            chevron(canvas, 464 - width(to, 15, false) - 13, 620, week);
        }
    }

    /** The arrow of the other apps' key hints. */
    private void chevron(Canvas c, float x, float y, boolean up) {
        float way = up ? -1 : 1;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.6f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(DIM);
        c.drawLine(x - 4.5f, y - way * 2.2f, x, y + way * 2.2f, paint);
        c.drawLine(x, y + way * 2.2f, x + 4.5f, y - way * 2.2f, paint);
    }

    private void text(Canvas c, String s, float x, float y, float size, boolean heavy, int color, Paint.Align align) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(heavy ? bold : medium);
        paint.setTextSize(size);
        paint.setColor(color);
        paint.setTextAlign(align);
        c.drawText(s, x, y, paint);
    }

    private float width(String s, float size, boolean heavy) {
        paint.setTypeface(heavy ? bold : medium);
        paint.setTextSize(size);
        return paint.measureText(s);
    }

    private void card(Canvas c, float top, float bottom) {
        Frame.path(path, 10, top, 470, bottom, 22);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(CARD);
        c.drawPath(path, paint);
    }

    private static String degrees(int v) {
        return v == Weather.NONE ? "--" : v + "\u00b0";
    }

    private void drawNow(Canvas c) {
        Weather w = weather;
        float size = 26, room = width(city.name, size, true);
        if (room > 440) size *= 440 / room;
        text(c, city.name, 240, 43, size, true, BRIGHT, Paint.Align.CENTER);
        text(c, note != null ? note : w.date, 240, 67, 16.5f, false, DIM, Paint.Align.CENTER);
        Sky.draw(c, paint, w.code, w.day, 208, 71.5f, 70, TEXT, BLACK);
        text(c, degrees(w.now), 251, 237, 108, true, WHITE, Paint.Align.CENTER);
        text(c, w.condition, 240, 281, 22, false, TEXT, Paint.Align.CENTER);
        text(c, "High " + degrees(w.high) + "   Low " + degrees(w.low), 240, 309, 17, false, DIM, Paint.Align.CENTER);

        boolean panel = city.hasWidget();
        if (panel) {
            card(c, 326, 394);
            text(c, "AQI", 30, 368, 19, true, DIM, Paint.Align.LEFT);
            boolean has = aqi != Weather.NONE;
            text(c, has ? String.valueOf(aqi) : "--", 80, 373, 35.5f, true, WHITE, Paint.Align.LEFT);
            if (status != null) {
                text(c, status, 450, 367, has ? 20.5f : 15.5f, has, has ? BRIGHT : DIM, Paint.Align.RIGHT);
            }
        }

        card(c, panel ? 404 : 326, 600);
        float low = panel ? 520 : 515, rise = panel ? 56 : 100;
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int t : w.hourTemps) {
            if (t == Weather.NONE) continue;
            min = Math.min(min, t);
            max = Math.max(max, t);
        }
        float[] x = new float[Weather.HOURS], y = new float[Weather.HOURS];
        for (int i = 0; i < Weather.HOURS; i++) {
            x[i] = 48 + i * 76.8f;
            int t = w.hourTemps[i] == Weather.NONE ? min : w.hourTemps[i];
            y[i] = max > min ? low - rise * (t - min) / (max - min) : low - rise / 2;
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(GRAPH);
        for (int i = 1; i < Weather.HOURS; i++) c.drawLine(x[i - 1], y[i - 1], x[i], y[i], paint);
        for (int i = 0; i < Weather.HOURS; i++) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(CARD);
            c.drawCircle(x[i], y[i], i == 0 ? 9.5f : 7.5f, paint);
            paint.setColor(i == 0 ? WHITE : TEXT);
            c.drawCircle(x[i], y[i], i == 0 ? 6.5f : 4.5f, paint);
            text(c, degrees(w.hourTemps[i]), x[i], y[i] - 17, 21, true, BRIGHT, Paint.Align.CENTER);
            text(c, w.hourNames[i], x[i], 581, 17, i == 0, i == 0 ? BRIGHT : DIM, Paint.Align.CENTER);
        }
    }

    private void drawWeek(Canvas c) {
        Weather w = weather;
        text(c, "This week", 21, 52, 32, true, WHITE, Paint.Align.LEFT);
        text(c, city.name, 459, 52, 18, false, DIM, Paint.Align.RIGHT);
        card(c, 76, 476);
        for (int i = 0; i < Weather.DAYS; i++) {
            float middle = 112 + i * 65.6f;
            if (i > 0) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(LINE);
                c.drawRect(30, middle - 33.3f, 450, middle - 32.3f, paint);
            }
            text(c, w.dayNames[i], 30, middle + 8, 22, i == 0, BRIGHT, Paint.Align.LEFT);
            Sky.draw(c, paint, w.dayCodes[i], true, 284, middle - 16, 32, TEXT, CARD);
            text(c, degrees(w.dayHighs[i]), 391, middle + 8, 22, true, WHITE, Paint.Align.RIGHT);
            text(c, degrees(w.dayLows[i]), 449, middle + 8, 22, false, DIM, Paint.Align.RIGHT);
        }
        card(c, 486, 594);
        String[] names = {"Feels", "Rain", "Humidity", "Wind"};
        String[] values = {degrees(w.feels), w.rain == Weather.NONE ? "--" : w.rain + "%",
                w.humidity == Weather.NONE ? "--" : w.humidity + "%",
                w.wind == Weather.NONE ? "--" : w.wind + " km/h"};
        float[] x = {67, 182, 297.5f, 413};
        for (int i = 0; i < 4; i++) {
            text(c, names[i], x[i], 528, 16.5f, false, DIM, Paint.Align.CENTER);
            text(c, values[i], x[i], 566, 23, true, WHITE, Paint.Align.CENTER);
        }
    }
}
