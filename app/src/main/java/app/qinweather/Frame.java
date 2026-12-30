package app.qinweather;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** A panel with continuous ("squircle") corners, the same curve as the other apps. */
final class Frame extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float radius;

    Frame(int fill, float radius) {
        paint.setColor(fill);
        this.radius = radius;
    }

    static void path(Path path, float l, float t, float r, float b, float radius) {
        float k = Math.min(radius * 1.35f, Math.min(r - l, b - t) / 2f);
        float h = k * 0.245f;
        path.rewind();
        path.moveTo(l + k, t);
        path.lineTo(r - k, t);
        path.cubicTo(r - h, t, r, t + h, r, t + k);
        path.lineTo(r, b - k);
        path.cubicTo(r, b - h, r - h, b, r - k, b);
        path.lineTo(l + k, b);
        path.cubicTo(l + h, b, l, b - h, l, b - k);
        path.lineTo(l, t + k);
        path.cubicTo(l, t + h, l + h, t, l + k, t);
        path.close();
    }

    @Override
    public void draw(Canvas canvas) {
        path(path, getBounds().left, getBounds().top, getBounds().right, getBounds().bottom, radius);
        canvas.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
