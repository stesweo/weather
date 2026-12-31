package app.qinweather;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The weather pictures: one for every Open-Meteo weather code, drawn in a 100 x 100 box. */
final class Sky {
    private Sky() {}

    private static final float GAP = 6;
    private static final Path CLOUD = new Path(), MOON = new Path(), BOLT = new Path();

    static {
        // One cloud, 86 x 62, its flat base running smoothly into both side lobes.
        CLOUD.addCircle(43, 30, 28, Path.Direction.CW);
        add(CLOUD, 21, 43, 19);
        add(CLOUD, 67, 43, 19);
        Path base = new Path();
        base.addRect(21, 43, 67, 62, Path.Direction.CW);
        CLOUD.op(base, Path.Op.UNION);

        // A crescent around (0, 0), open to the upper right.
        MOON.addCircle(0, 0, 34, Path.Direction.CW);
        Path bite = new Path();
        bite.addCircle(13.5f, -11.5f, 29, Path.Direction.CW);
        MOON.op(bite, Path.Op.DIFFERENCE);

        BOLT.moveTo(54, 68);
        BOLT.lineTo(37, 87);
        BOLT.lineTo(48, 87);
        BOLT.lineTo(43, 101);
        BOLT.lineTo(64, 80);
        BOLT.lineTo(52, 80);
        BOLT.lineTo(57, 68);
        BOLT.close();
    }

    private static void add(Path to, float x, float y, float r) {
        Path circle = new Path();
        circle.addCircle(x, y, r, Path.Direction.CW);
        to.op(circle, Path.Op.UNION);
    }

    /**
     * Draws the picture for [code] with what is visible of it centred on (x, y), [size] wide for
     * its 100 units. [back] is the colour behind it, which cuts the gap in front of the sun,
     * the moon or a second cloud.
     */
    static void draw(Canvas c, Paint p, int code, boolean day, float x, float y, float size, int color, int back) {
        c.save();
        c.translate(x, y);
        c.scale(size / 100f, size / 100f);
        c.translate(-centreX(code, day), -centreY(code, day));
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        switch (code) {
            case 0:
                if (day) sun(c, p, 50, 50, 20, 32, 42);
                else moon(c, p, 50, 50, 1, false);
                break;
            case 1:
                if (day) sun(c, p, 44, 42, 20, 31, 40);
                else moon(c, p, 48, 44, .92f, false);
                cloud(c, p, 38, 56, .66f, color, back);
                break;
            case 2:
                // No ray straight down: only a crumb of it would show under the cloud.
                if (day) sun(c, p, 68, 32, 17, 26, 32, 2);
                else moon(c, p, 68, 32, .76f, true);
                cloud(c, p, 0, 41, .86f, color, back);
                break;
            case 3:
                // The second cloud is dimmer, so it reads as further off.
                p.setStyle(Paint.Style.FILL);
                p.setColor(mix(color, back));
                c.save();
                c.translate(34, 8);
                c.scale(.76f, .76f);
                c.drawPath(CLOUD, p);
                c.restore();
                cloud(c, p, 2, 28, 1, color, back);
                break;
            case 45:
            case 48:
                cloud(c, p, 7, 6, .98f, color, back);
                line(c, p, 16, 77, 84, 77, 7);
                if (code == 45) {
                    line(c, p, 24, 93, 76, 93, 7);
                } else {
                    line(c, p, 16, 93, 54, 93, 7);
                    flake(c, p, 75, 91, 9, 4.2f);
                }
                break;
            case 80:
            case 81:
            case 82:
            case 85:
            case 86:
                if (day) sun(c, p, 72, 25, 14, 21.5f, 26);
                else moon(c, p, 73, 24, .66f, true);
                cloud(c, p, 1, 19, .82f, color, back);
                falling(c, p, code);
                break;
            case 51:
            case 53:
            case 55:
            case 56:
            case 57:
            case 61:
            case 63:
            case 65:
            case 66:
            case 67:
            case 71:
            case 73:
            case 75:
            case 77:
                cloud(c, p, 7, 4, 1, color, back);
                falling(c, p, code);
                break;
            case 95:
            case 96:
            case 99:
                cloud(c, p, 7, 4, 1, color, back);
                c.save();
                if (code == 96) c.translate(-10, 0);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
                p.setStrokeWidth(2);
                c.drawPath(BOLT, p);
                c.restore();
                if (code == 96) hail(c, p, 70, 86);
                if (code == 99) {
                    hail(c, p, 22, 83);
                    hail(c, p, 78, 83);
                }
                break;
            default:
                cloud(c, p, 7, 18, 1, color, back);
                break;
        }
        c.restore();
    }

    /** What falls from the cloud. */
    private static void falling(Canvas c, Paint p, int code) {
        switch (code) {
            case 51:
                drops(c, p, 5, 7, 40, 79, 64, 79);
                break;
            case 53:
                drops(c, p, 5, 7, 30, 77, 52, 86, 74, 77);
                break;
            case 55:
                drops(c, p, 5, 7, 28, 75, 51, 75, 74, 75, 39, 91, 62, 91);
                break;
            case 56:
                drops(c, p, 5, 7, 33, 77, 33, 92);
                flake(c, p, 65, 86, 10, 4.2f);
                break;
            case 57:
                drops(c, p, 5, 7, 24, 76, 42, 76, 24, 92, 42, 92);
                flake(c, p, 70, 86, 11, 4.2f);
                break;
            case 61:
            case 80:
                drops(c, p, 17, 7, 42, 75, 66, 75);
                break;
            case 63:
            case 81:
                drops(c, p, 19, 7, 31, 75, 54, 75, 77, 75);
                break;
            case 65:
            case 82:
                drops(c, p, 23, 8, 25, 74, 43, 74, 61, 74, 79, 74);
                break;
            case 66:
                drops(c, p, 19, 7, 36, 75);
                flake(c, p, 66, 86, 10, 4.2f);
                break;
            case 67:
                drops(c, p, 21, 8, 25, 75, 45, 75);
                flake(c, p, 71, 86, 12, 5);
                break;
            case 71:
                flake(c, p, 50, 85, 11, 4.2f);
                break;
            case 73:
            case 85:
                flake(c, p, 34, 85, 11, 4.2f);
                flake(c, p, 66, 85, 11, 4.2f);
                break;
            case 75:
            case 86:
                flake(c, p, 24, 81, 10, 4.2f);
                flake(c, p, 50, 91, 10, 4.2f);
                flake(c, p, 76, 81, 10, 4.2f);
                break;
            case 77:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(28, 78, 4, p);
                c.drawCircle(50, 78, 4, p);
                c.drawCircle(72, 78, 4, p);
                c.drawCircle(39, 92, 4, p);
                c.drawCircle(61, 92, 4, p);
                break;
            default:
                break;
        }
    }

    private static void line(Canvas c, Paint p, float x1, float y1, float x2, float y2, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, p);
    }

    /** Slanted drops [length] long, starting at each x, y pair in [at]. */
    private static void drops(Canvas c, Paint p, float length, float width, float... at) {
        for (int i = 0; i + 1 < at.length; i += 2) {
            line(c, p, at[i], at[i + 1], at[i] - length * .38f, at[i + 1] + length, width);
        }
    }

    private static void flake(Canvas c, Paint p, float x, float y, float r, float width) {
        for (int degrees = 30; degrees <= 150; degrees += 60) {
            float dx = (float) Math.cos(Math.toRadians(degrees)) * r;
            float dy = (float) Math.sin(Math.toRadians(degrees)) * r;
            line(c, p, x - dx, y - dy, x + dx, y + dy, width);
        }
    }

    private static void hail(Canvas c, Paint p, float x, float y) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        c.drawCircle(x, y, 5, p);
    }

    private static void sun(Canvas c, Paint p, float x, float y, float disc, float from, float to) {
        sun(c, p, x, y, disc, from, to, -1);
    }

    private static void sun(Canvas c, Paint p, float x, float y, float disc, float from, float to, int without) {
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, disc, p);
        for (int i = 0; i < 8; i++) {
            if (i == without) continue;
            float dx = (float) Math.cos(Math.toRadians(i * 45)), dy = (float) Math.sin(Math.toRadians(i * 45));
            line(c, p, x + dx * from, y + dy * from, x + dx * to, y + dy * to, 7);
        }
    }

    /** [mirrored] opens it to the upper left, so the thick side stays clear of a cloud. */
    private static void moon(Canvas c, Paint p, float x, float y, float scale, boolean mirrored) {
        c.save();
        c.translate(x, y);
        c.scale(mirrored ? -scale : scale, scale);
        p.setStyle(Paint.Style.FILL);
        c.drawPath(MOON, p);
        c.restore();
    }

    private static void cloud(Canvas c, Paint p, float x, float y, float scale, int color, int back) {
        c.save();
        c.translate(x, y);
        c.scale(scale, scale);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * GAP / scale);
        p.setColor(back);
        c.drawPath(CLOUD, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(CLOUD, p);
        c.restore();
    }

    /** Half way between two opaque colours. */
    private static int mix(int a, int b) {
        return 0xFF000000 | ((a & 0xFEFEFE) >>> 1) + ((b & 0xFEFEFE) >>> 1);
    }

    private static float centreX(int code, boolean day) {
        if (code == 0) return 50;
        if (code == 1) return day ? 47.5f : 56;
        if (code == 2) return day ? 52.5f : 47.5f;
        if (code == 3) return 51.5f;
        if (code >= 80 && code <= 86) return day ? 52 : 49;
        return code == 45 || code == 48 ? 50 : 51;
    }

    private static float centreY(int code, boolean day) {
        switch (code) {
            case 0: return 50;
            case 1: return day ? 48 : 55.5f;
            case 2: return day ? 45.5f : 50.5f;
            case 3: return 50;
            case 45: return 52;
            case 48: return 55;
            case 51: return 47;
            case 53: return 50;
            case 55: case 56: case 57: case 67: return 53;
            case 65: return 53.5f;
            case 75: return 54.5f;
            case 80: return day ? 46 : 49;
            case 81: return day ? 47 : 50;
            case 82: return day ? 48.5f : 51.5f;
            case 85: return day ? 47 : 50;
            case 86: return day ? 49.5f : 52.5f;
            case 95: case 96: case 99: return 54;
            default: return 51.5f;
        }
    }
}
