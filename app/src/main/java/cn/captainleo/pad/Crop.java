package cn.captainleo.pad;

import android.content.Context;
import android.graphics.*;
import android.view.*;

final class Crop extends View {
  private final Bitmap source;
  private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
  private float zoom = 1, x = .5f, y = .5f, lastX, lastY;
  private final ScaleGestureDetector pinch;

  Crop(Context c, Bitmap source) {
    super(c);
    this.source = source;
    pinch =
        new ScaleGestureDetector(
            c,
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
              @Override
              public boolean onScale(ScaleGestureDetector d) {
                zoom(zoom * d.getScaleFactor());
                return true;
              }
            });
  }

  void zoom(float v) {
    zoom = Math.max(1, Math.min(6, v));
    invalidate();
  }

  private float scale() {
    return Math.max(
            (float) getWidth() / source.getWidth(), (float) getHeight() / source.getHeight())
        * zoom;
  }

  private void drawPhoto(Canvas canvas) {
    float w = source.getWidth() * scale(), h = source.getHeight() * scale();
    float dx = getWidth() * .5f / w, dy = getHeight() * .5f / h;
    x = Math.max(dx, Math.min(1 - dx, x));
    y = Math.max(dy, Math.min(1 - dy, y));
    float l = getWidth() * .5f - x * w, t = getHeight() * .5f - y * h;
    canvas.drawBitmap(source, null, new RectF(l, t, l + w, t + h), paint);
  }

  @Override
  protected void onDraw(Canvas canvas) {
    int n = 24;
    for (int a = 0; a < getWidth(); a += n)
      for (int b = 0; b < getHeight(); b += n) {
        paint.setColor(((a + b) / n) % 2 == 0 ? 0xffcecece : 0xffeeeeee);
        canvas.drawRect(a, b, a + n, b + n, paint);
      }
    drawPhoto(canvas);
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    pinch.onTouchEvent(e);
    if (e.getActionMasked() == MotionEvent.ACTION_MOVE && e.getPointerCount() == 1) {
      x -= (e.getX() - lastX) / (source.getWidth() * scale());
      y -= (e.getY() - lastY) / (source.getHeight() * scale());
      invalidate();
    }
    int p = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == 0 ? 1 : 0;
    lastX = e.getX(p);
    lastY = e.getY(p);
    return true;
  }

  Bitmap export() {
    Bitmap b = Bitmap.createBitmap(540, 540, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(b);
    canvas.scale(540f / getWidth(), (float) b.getHeight() / getHeight());
    drawPhoto(canvas);
    return b;
  }
}
