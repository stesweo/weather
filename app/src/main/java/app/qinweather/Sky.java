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

/** The weather pictures: the Weather Now icons (CC BY-SA 4.0), muted. See assets/icons/LICENSE.txt. */
final class Sky {
    private Sky() {}

    private static final HashMap<String, Bitmap> LOADED = new HashMap<>();

    /** The icon for a WMO weather code. */
    private static String name(int code, boolean day) {
        String when = day ? "1" : "0";
        if (code == 0) return "clear" + when;
        if (code == 1) return "pcloudy" + when;
        if (code == 2) return "mcloudy" + when;
        if (code == 3) return "mcloudy";
        if (code == 45 || code == 48) return "fog";
        if (code == 56 || code == 57 || code == 66 || code == 67) return "sleet";
        if (code >= 51 && code <= 55 || code >= 80 && code <= 82) return "shower";
        if (code >= 61 && code <= 65) return "rain";
        if (code == 71 || code == 77 || code == 85) return "lsnow";
        if (code == 73 || code == 75 || code == 86) return "snow";
        if (code == 95) return "tshower";
        if (code == 96 || code == 99) return "tstorm";
        return "unknown";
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
