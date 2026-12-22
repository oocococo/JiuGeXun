package cn.captainleo.pad;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import java.util.Arrays;

/**
 * Renders pure-white minimal transparent symbols with a subtle dark shadow, including
 * automatic monochrome / foreground / background-keying / contour fallbacks for unlisted apps.
 */
final class MinimalIcon {
  static final float MIN_COVERAGE = 0.015f;
  static final float MAX_COVERAGE = 0.62f;

  static Bitmap renderVector(Drawable vector, int size, int alphaPercent) {
    int s = Math.max(1, size);
    Bitmap mask = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(mask);
    int pad = Math.max(1, Math.round(s * 0.05f));
    vector.setBounds(pad, pad, s - pad, s - pad);
    vector.draw(c);
    return finishMinimal(mask, s, alphaPercent);
  }

  static Bitmap fromDrawable(Drawable d, int size, int alphaPercent) {
    int s = Math.max(1, size);
    int work = Math.min(s, 96);
    int[] mask = null;

    // 1. Android 13+ native monochrome adaptive layer
    if (Build.VERSION.SDK_INT >= 33 && d instanceof AdaptiveIconDrawable) {
      Drawable mono = ((AdaptiveIconDrawable) d).getMonochrome();
      if (mono != null) {
        int[] px = rasterizeAdaptiveLayer(mono, work);
        mask = extractFromMonochrome(px, work, work);
      }
    }

    // 2. Adaptive foreground layer without background plate
    if (mask == null && d instanceof AdaptiveIconDrawable) {
      Drawable fg = ((AdaptiveIconDrawable) d).getForeground();
      if (fg != null) {
        int[] px = rasterizeAdaptiveLayer(fg, work);
        mask = extractFromForeground(px, work, work);
      }
    }

    // 3. Full icon raster -> background keying -> Sobel contour -> hollow frame safety net
    if (mask == null) {
      int[] px = rasterizeFull(d, work);
      mask = extractFromColorBitmap(px, work, work);
    }

    Bitmap raw = Bitmap.createBitmap(mask, work, work, Bitmap.Config.ARGB_8888);
    Bitmap scaled =
        work == s ? raw : Bitmap.createScaledBitmap(raw, s, s, true);
    Bitmap inset = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
    int pad = Math.max(1, Math.round(s * 0.09f));
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    new Canvas(inset).drawBitmap(scaled, null, new Rect(pad, pad, s - pad, s - pad), p);
    return finishMinimal(inset, s, alphaPercent);
  }

  static Bitmap renderExternalPack(Drawable d, int size, int alphaPercent) {
    int s = Math.max(1, size);
    Bitmap raw = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(raw);
    int pad = Math.max(1, Math.round(s * 0.05f));
    d.setBounds(pad, pad, s - pad, s - pad);
    d.draw(c);
    int sample = Math.min(s, 48);
    Bitmap small = sample == s ? raw : Bitmap.createScaledBitmap(raw, sample, sample, true);
    int[] px = new int[sample * sample];
    small.getPixels(px, 0, sample, 0, 0, sample, sample);
    if (isWhiteMonochrome(px)) return finishMinimal(raw, s, alphaPercent);
    int alpha = IconStyle.clampAlpha(alphaPercent) * 255 / 100;
    if (alpha >= 254) return raw;
    Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    paint.setAlpha(alpha);
    new Canvas(out).drawBitmap(raw, 0, 0, paint);
    return out;
  }

  /** Composites a subtle dark shadow (matching Pad style=3) behind a pure-white glyph mask. */
  static Bitmap finishMinimal(Bitmap whiteMask, int size, int alphaPercent) {
    int s = Math.max(1, size);
    int clamped = IconStyle.clampAlpha(alphaPercent);
    int glyphAlpha = Math.round(clamped * 255f / 100f);
    int shadowAlpha = Math.round(clamped * 118f / 100f);

    Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(out);

    Bitmap alphaOnly = whiteMask.extractAlpha();
    float blur = Math.max(1.5f, s * 0.036f);
    float dy = Math.max(1f, s * 0.018f);

    Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    shadow.setColor(Color.argb(shadowAlpha, 0, 0, 0));
    shadow.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
    canvas.drawBitmap(alphaOnly, 0, dy, shadow);

    Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    glyph.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
    glyph.setAlpha(glyphAlpha);
    canvas.drawBitmap(whiteMask, 0, 0, glyph);
    return out;
  }

  private static int[] rasterizeAdaptiveLayer(Drawable layer, int size) {
    // Adaptive foreground/monochrome layers are 108dp canvas with 72dp safe viewport (overscan 1/6 each side).
    int overscan = Math.round(size * 0.20f);
    Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    layer.setBounds(-overscan, -overscan, size + overscan, size + overscan);
    layer.draw(c);
    int[] px = new int[size * size];
    b.getPixels(px, 0, size, 0, 0, size, size);
    return px;
  }

  private static int[] rasterizeFull(Drawable d, int size) {
    Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    d.setBounds(0, 0, size, size);
    if (d instanceof AdaptiveIconDrawable) {
      AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
      if (a.getBackground() != null) a.getBackground().draw(c);
      if (a.getForeground() != null) a.getForeground().draw(c);
    } else {
      d.draw(c);
    }
    int[] px = new int[size * size];
    b.getPixels(px, 0, size, 0, 0, size, size);
    return px;
  }

  // ---- Pure-Java pixel extraction algorithms (directly unit-tested on JVM) ----

  static float alphaCoverage(int[] argb) {
    if (argb == null || argb.length == 0) return 0f;
    int hit = 0;
    for (int px : argb) if ((px >>> 24) >= 32) hit++;
    return (float) hit / argb.length;
  }

  static boolean isWhiteMonochrome(int[] argb) {
    if (argb == null || argb.length == 0) return false;
    int opaque = 0;
    double lumSum = 0;
    double satSum = 0;
    for (int px : argb) {
      int a = px >>> 24;
      if (a < 48) continue;
      opaque++;
      int r = (px >> 16) & 255, g = (px >> 8) & 255, b = px & 255;
      lumSum += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
      int hi = Math.max(r, Math.max(g, b)), lo = Math.min(r, Math.min(g, b));
      satSum += (hi - lo) / 255.0;
    }
    if (opaque == 0) return false;
    float cov = (float) opaque / argb.length;
    return cov <= 0.62f && (lumSum / opaque) >= 0.85 && (satSum / opaque) <= 0.12;
  }

  static int[] extractFromMonochrome(int[] argb, int w, int h) {
    float cov = alphaCoverage(argb);
    if (cov < MIN_COVERAGE || cov > MAX_COVERAGE) return null;
    int[] out = new int[w * h];
    for (int i = 0; i < argb.length; i++) {
      int a = argb[i] >>> 24;
      out[i] = a == 0 ? 0 : (a << 24) | 0x00ffffff;
    }
    return out;
  }

  static int[] extractFromForeground(int[] argb, int w, int h) {
    if (argb == null || argb.length != w * h || w < 4 || h < 4) return null;
    float transparentBorder = borderTransparency(argb, w, h);
    if (transparentBorder < 0.65f) return extractFromColorBitmap(argb, w, h);

    int minX = w, minY = h, maxX = -1, maxY = -1, opaque = 0;
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        if ((argb[y * w + x] >>> 24) >= 48) {
          opaque++;
          if (x < minX) minX = x;
          if (x > maxX) maxX = x;
          if (y < minY) minY = y;
          if (y > maxY) maxY = y;
        }
      }
    }
    float cov = (float) opaque / (w * h);
    if (cov < MIN_COVERAGE) return null;

    int boxArea = Math.max(1, (maxX - minX + 1) * (maxY - minY + 1));
    float fillRatio = (float) opaque / boxArea;

    // Already a crisp sparse silhouette/symbol (not a solid disc or square plate)
    if (cov <= 0.50f && fillRatio <= 0.66f) {
      return toPureWhiteAlpha(argb);
    }

    // Solid badge floating on transparent canvas (e.g. colored circle with white logo inside):
    // sample the badge's outer ring color and key out the badge plate.
    int[] plate = sampleOpaquePlateColor(argb, w, h, minX, minY, maxX, maxY);
    if (plate != null) {
      int[] keyed = keyByColor(argb, w, h, plate[0], plate[1], plate[2], plate[3], true);
      float keyedCov = alphaCoverage(keyed);
      if (keyedCov >= 0.025f && keyedCov <= 0.54f) return keyed;
    }

    if (cov <= 0.56f) return toPureWhiteAlpha(argb);
    int[] contours = extractContours(argb, w, h);
    return alphaCoverage(contours) >= MIN_COVERAGE ? contours : hollowFrame(w, h);
  }

  static int[] extractFromColorBitmap(int[] argb, int w, int h) {
    if (argb == null || argb.length != w * h || w < 4 || h < 4) return hollowFrame(w, h);
    if (borderTransparency(argb, w, h) >= 0.65f) {
      int[] fg = extractFromForeground(argb, w, h);
      if (fg != null) return fg;
    }

    // Sample dominant background color along an inset perimeter ring (skips rounded corner AA)
    int[] bg = sampleBorderColor(argb, w, h);
    if (bg != null) {
      int[] keyed = keyByColor(argb, w, h, bg[0], bg[1], bg[2], bg[3], false);
      float cov = alphaCoverage(keyed);
      if (cov >= 0.025f && cov <= 0.56f) return keyed;
    }

    // Fallback to clean adaptive Sobel contour line-art so dense/gradient icons never turn solid
    int[] contours = extractContours(argb, w, h);
    if (alphaCoverage(contours) >= MIN_COVERAGE) return contours;
    return hollowFrame(w, h);
  }

  private static int[] toPureWhiteAlpha(int[] argb) {
    int[] out = new int[argb.length];
    for (int i = 0; i < argb.length; i++) {
      int a = argb[i] >>> 24;
      out[i] = a < 8 ? 0 : (a << 24) | 0x00ffffff;
    }
    return out;
  }

  private static float borderTransparency(int[] argb, int w, int h) {
    int total = 0, trans = 0;
    for (int x = 0; x < w; x++) {
      total += 2;
      if ((argb[x] >>> 24) < 32) trans++;
      if ((argb[(h - 1) * w + x] >>> 24) < 32) trans++;
    }
    for (int y = 1; y < h - 1; y++) {
      total += 2;
      if ((argb[y * w] >>> 24) < 32) trans++;
      if ((argb[y * w + (w - 1)] >>> 24) < 32) trans++;
    }
    return total == 0 ? 0f : (float) trans / total;
  }

  private static int[] sampleBorderColor(int[] argb, int w, int h) {
    int inset = Math.max(1, Math.min(w, h) / 14);
    int[] rs = new int[2 * (w + h)];
    int[] gs = new int[2 * (w + h)];
    int[] bs = new int[2 * (w + h)];
    int n = 0;
    for (int x = inset; x < w - inset; x++) {
      n = collectOpaque(argb[inset * w + x], rs, gs, bs, n);
      n = collectOpaque(argb[(h - 1 - inset) * w + x], rs, gs, bs, n);
    }
    for (int y = inset + 1; y < h - 1 - inset; y++) {
      n = collectOpaque(argb[y * w + inset], rs, gs, bs, n);
      n = collectOpaque(argb[y * w + (w - 1 - inset)], rs, gs, bs, n);
    }
    if (n < 8) return null;
    return medianWithSpread(rs, gs, bs, n);
  }

  private static int[] sampleOpaquePlateColor(
      int[] argb, int w, int h, int minX, int minY, int maxX, int maxY) {
    int bw = maxX - minX + 1, bh = maxY - minY + 1;
    int[] rs = new int[bw * bh];
    int[] gs = new int[bw * bh];
    int[] bs = new int[bw * bh];
    int n = 0;
    // Collect opaque pixels near the outer shell of the opaque shape
    for (int y = minY; y <= maxY; y++) {
      for (int x = minX; x <= maxX; x++) {
        int px = argb[y * w + x];
        if ((px >>> 24) < 200) continue;
        boolean nearEdge =
            x <= minX + 2
                || x >= maxX - 2
                || y <= minY + 2
                || y >= maxY - 2
                || (x > 0 && (argb[y * w + x - 1] >>> 24) < 64)
                || (x + 1 < w && (argb[y * w + x + 1] >>> 24) < 64)
                || (y > 0 && (argb[(y - 1) * w + x] >>> 24) < 64)
                || (y + 1 < h && (argb[(y + 1) * w + x] >>> 24) < 64);
        if (nearEdge) n = collectOpaque(px, rs, gs, bs, n);
      }
    }
    if (n < 8) return null;
    return medianWithSpread(rs, gs, bs, n);
  }

  private static int collectOpaque(int px, int[] rs, int[] gs, int[] bs, int n) {
    if ((px >>> 24) < 200 || n >= rs.length) return n;
    rs[n] = (px >> 16) & 255;
    gs[n] = (px >> 8) & 255;
    bs[n] = px & 255;
    return n + 1;
  }

  private static int[] medianWithSpread(int[] rs, int[] gs, int[] bs, int n) {
    int[] rCopy = Arrays.copyOf(rs, n);
    int[] gCopy = Arrays.copyOf(gs, n);
    int[] bCopy = Arrays.copyOf(bs, n);
    Arrays.sort(rCopy);
    Arrays.sort(gCopy);
    Arrays.sort(bCopy);
    int mr = rCopy[n / 2], mg = gCopy[n / 2], mb = bCopy[n / 2];
    int spreadSum = 0;
    for (int i = 0; i < n; i++) {
      spreadSum += Math.abs(rs[i] - mr) + Math.abs(gs[i] - mg) + Math.abs(bs[i] - mb);
    }
    int spread = spreadSum / (3 * n);
    return new int[] {mr, mg, mb, spread};
  }

  private static int[] keyByColor(
      int[] argb, int w, int h, int bgR, int bgG, int bgB, int spread, boolean requireOpaque) {
    float low = Math.max(22f, Math.min(54f, 24f + spread * 1.15f));
    float high = low + 34f;
    int margin = Math.max(1, Math.min(w, h) / 28);
    int[] out = new int[w * h];
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        int idx = y * w + x;
        int px = argb[idx];
        int a = px >>> 24;
        if (a < 24) continue;
        if (!requireOpaque
            && (x < margin || x >= w - margin || y < margin || y >= h - margin)
            && a < 220) {
          continue;
        }
        int r = (px >> 16) & 255, g = (px >> 8) & 255, b = px & 255;
        float dr = r - bgR, dg = g - bgG, db = b - bgB;
        float perceptual = (float) Math.sqrt(0.30f * dr * dr + 0.59f * dg * dg + 0.11f * db * db);
        float maxCh = Math.max(Math.abs(dr), Math.max(Math.abs(dg), Math.abs(db)));
        float dist = perceptual * 1.25f + maxCh * 0.25f;
        if (dist <= low) continue;
        float t = dist >= high ? 1f : (dist - low) / (high - low);
        int outA = Math.min(255, Math.round(t * a));
        if (outA >= 12) out[idx] = (outA << 24) | 0x00ffffff;
      }
    }
    return out;
  }

  /** Adaptive Sobel gradient line-art extractor for complex/gradient/photographic icons. */
  static int[] extractContours(int[] argb, int w, int h) {
    float[] mag = new float[w * h];
    float maxMag = 0f;
    int margin = Math.max(2, Math.min(w, h) / 14);
    for (int y = margin; y < h - margin; y++) {
      for (int x = margin; x < w - margin; x++) {
        int c00 = argb[(y - 1) * w + (x - 1)],
            c01 = argb[(y - 1) * w + x],
            c02 = argb[(y - 1) * w + (x + 1)];
        int c10 = argb[y * w + (x - 1)], c12 = argb[y * w + (x + 1)];
        int c20 = argb[(y + 1) * w + (x - 1)],
            c21 = argb[(y + 1) * w + x],
            c22 = argb[(y + 1) * w + (x + 1)];
        float g =
            Math.max(
                sobelChannel(c00, c01, c02, c10, c12, c20, c21, c22, 16),
                Math.max(
                    sobelChannel(c00, c01, c02, c10, c12, c20, c21, c22, 8),
                    Math.max(
                        sobelChannel(c00, c01, c02, c10, c12, c20, c21, c22, 0),
                        sobelChannel(c00, c01, c02, c10, c12, c20, c21, c22, 24))));
        mag[y * w + x] = g;
        if (g > maxMag) maxMag = g;
      }
    }
    if (maxMag < 38f) return new int[w * h];

    // Pick adaptive threshold around 26% of peak gradient (clamped to reject flat noise)
    float low = Math.max(28f, maxMag * 0.22f);
    float high = Math.max(low + 24f, maxMag * 0.48f);
    int[] out = new int[w * h];
    for (int i = 0; i < mag.length; i++) {
      float m = mag[i];
      if (m <= low) continue;
      float t = m >= high ? 1f : (m - low) / (high - low);
      int a = Math.min(255, Math.round(t * 255f));
      if (a >= 16) out[i] = (a << 24) | 0x00ffffff;
    }
    return out;
  }

  private static float sobelChannel(
      int c00, int c01, int c02, int c10, int c12, int c20, int c21, int c22, int shift) {
    int p00 = (c00 >>> shift) & 255,
        p01 = (c01 >>> shift) & 255,
        p02 = (c02 >>> shift) & 255,
        p10 = (c10 >>> shift) & 255,
        p12 = (c12 >>> shift) & 255,
        p20 = (c20 >>> shift) & 255,
        p21 = (c21 >>> shift) & 255,
        p22 = (c22 >>> shift) & 255;
    float gx = -p00 + p02 - 2f * p10 + 2f * p12 - p20 + p22;
    float gy = -p00 - 2f * p01 - p02 + p20 + 2f * p21 + p22;
    return (float) Math.hypot(gx, gy) * 0.25f;
  }

  /** Degenerate fallback for a completely uniform solid-color icon: crisp minimal hollow frame. */
  static int[] hollowFrame(int w, int h) {
    int[] out = new int[w * h];
    float pad = Math.max(2f, Math.min(w, h) * 0.16f);
    float stroke = Math.max(1.5f, Math.min(w, h) * 0.085f);
    float radius = Math.min(w, h) * 0.20f;
    float cx = (w - 1) * 0.5f, cy = (h - 1) * 0.5f;
    float halfW = (w - 1) * 0.5f - pad, halfH = (h - 1) * 0.5f - pad;
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        float qx = Math.abs(x - cx) - (halfW - radius);
        float qy = Math.abs(y - cy) - (halfH - radius);
        float sdf =
            (float) Math.hypot(Math.max(qx, 0f), Math.max(qy, 0f))
                + Math.min(Math.max(qx, qy), 0f)
                - radius;
        float d = Math.abs(sdf) - stroke * 0.5f;
        if (d < 0.75f) {
          float t = d <= -0.5f ? 1f : (0.75f - d) / 1.25f;
          int a = Math.max(0, Math.min(255, Math.round(t * 255f)));
          if (a >= 12) out[y * w + x] = (a << 24) | 0x00ffffff;
        }
      }
    }
    return out;
  }
}
