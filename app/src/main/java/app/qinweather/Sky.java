package app.qinweather;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;

/** The weather pictures: one for each WMO weather code, some with a night version. */
final class Sky {
    private Sky() {}

    private static final HashMap<String, Bitmap> LOADED = new HashMap<>();

    private static String name(int code, boolean day) {
        switch (code) {
            case 0: case 1: case 2: case 80: case 81: case 82: case 85: case 86:
                return file(code) + (day ? "" : "_night");
            case 3: case 45: case 48: case 51: case 53: case 55: case 56: case 57: case 61: case 63: case 65:
            case 66: case 67: case 71: case 73: case 75: case 77: case 95: case 96: case 99:
                return file(code);
            default:
                return file(3);
        }
    }

    private static String file(int code) {
        return (code < 10 ? "wmo_0" : "wmo_") + code;
    }

    /** Draws the icon [size] wide, centred on (x, y). */
    static void draw(Canvas c, Paint p, AssetManager assets, int code, boolean day, float x, float y, float size) {
        String name = name(code, day);
        Bitmap b = LOADED.get(name);
        if (b == null) {
            try (InputStream in = assets.open("icons/" + name + ".png")) {
                b = BitmapFactory.decodeStream(in);
            } catch (IOException missing) {
                return;
            }
            LOADED.put(name, b);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawBitmap(b, null, new RectF(x - size / 2, y - size / 2, x + size / 2, y + size / 2), p);
    }
}
