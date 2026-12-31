package app.qinweather;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The weather pictures, drawn in a 100 x 100 box. */
final class Sky {
    private Sky() {}

    private static final Path CLOUD = new Path();

    static {
        // One cloud, 86 wide and 62 tall from (0, 0): a dome, a lobe each side, a flat base.
        CLOUD.addCircle(41, 28, 28, Path.Direction.CW);
        Path part = new Path();
        part.addCircle(21, 42, 19, Path.Direction.CW);
        CLOUD.op(part, Path.Op.UNION);
        part.rewind();
        part.addCircle(68, 45, 17, Path.Direction.CW);
        CLOUD.op(part, Path.Op.UNION);
        part.rewind();
        part.addRoundRect(0, 36, 86, 62, 15, 15, Path.Direction.CW);
        CLOUD.op(part, Path.Op.UNION);
    }

    /** The height of the middle of what [draw] puts in its 100 x 100 box. */
    static float middle(int code, boolean day) {
        if (code <= 1) return 50;
        if (code == 2) return day ? 48.5f : 56;
        if (code == 3) return 53.5f;
        if (code == 45 || code == 48) return 51;
        if (code >= 95) return 52.5f;
        return 51;
    }

    /** [back] is the colour behind the picture, used to cut a gap between a cloud and the sun. */
    static void draw(Canvas c, Paint p, int code, boolean day, float x, float y, float size, int color, int back) {
        c.save();
        c.translate(x, y);
        c.scale(size / 100f, size / 100f);
        p.setColor(color);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (code <= 1) {
            if (day) sun(c, p, 50, 50, 21, 33, 43, 0, 8);
            else moon(c, p, back, color);
        } else if (code == 2) {
            if (day) {
                sun(c, p, 63, 41, 21, 28, 35, -135, 5);
            } else {
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(64, 38, 21, p);
            }
            cloud(c, p, 1, 33, 1, color, back);
        } else if (code == 3) {
            cloud(c, p, 1, 18, 1.14f, color, back);
        } else if (code == 45 || code == 48) {
            cloud(c, p, 10, 6, 0.93f, color, back);
            lines(c, p, 16, 76, 84, 76);
            lines(c, p, 24, 92, 76, 92);
        } else {
            cloud(c, p, 7, 4, 1, color, back);
            if (code >= 95) {
                Path bolt = new Path();
                bolt.moveTo(55, 70);
                bolt.lineTo(38, 88);
                bolt.lineTo(49, 88);
                bolt.lineTo(43, 101);
                bolt.lineTo(64, 81);
                bolt.lineTo(52, 81);
                bolt.close();
                p.setStyle(Paint.Style.FILL);
                c.drawPath(bolt, p);
            } else if (code >= 71 && code <= 77 || code == 85 || code == 86) {
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(28, 79, 5, p);
                c.drawCircle(50, 92, 5, p);
                c.drawCircle(72, 79, 5, p);
            } else {
                lines(c, p, 31, 76, 24, 94);
                lines(c, p, 53, 76, 46, 94);
                lines(c, p, 75, 76, 68, 94);
            }
        }
        c.restore();
    }

    private static void lines(Canvas c, Paint p, float x1, float y1, float x2, float y2) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(8);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private static void sun(Canvas c, Paint p, float x, float y, float disc, float from, float to, int start,
                            int rays) {
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, disc, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(8);
        for (int i = 0; i < rays; i++) {
            double a = Math.toRadians(start + i * 45);
            c.drawLine(x + (float) Math.cos(a) * from, y + (float) Math.sin(a) * from,
                    x + (float) Math.cos(a) * to, y + (float) Math.sin(a) * to, p);
        }
    }

    private static void moon(Canvas c, Paint p, int back, int color) {
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(50, 50, 34, p);
        p.setColor(back);
        c.drawCircle(66, 38, 29, p);
        p.setColor(color);
    }

    private static void cloud(Canvas c, Paint p, float x, float y, float scale, int color, int back) {
        c.save();
        c.translate(x, y);
        c.scale(scale, scale);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(12);
        p.setColor(back);
        c.drawPath(CLOUD, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(CLOUD, p);
        c.restore();
    }
}
