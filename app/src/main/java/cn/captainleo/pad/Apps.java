package cn.captainleo.pad;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.icu.text.Transliterator;
import android.widget.Toast;
import java.util.*;
import java.util.concurrent.*;

final class Apps {
  static final ExecutorService worker = Executors.newSingleThreadExecutor();
  private static Transliterator pinyin;
  private static final Map<String, String> syllables = new HashMap<>();
  final String label, id;
  final Match match;

  Apps(String id, String label, Match match) {
    this.id = id;
    this.label = label;
    this.match = match;
  }

  // The index worker owns the transliterator. Restoring existing matches does not load ICU.
  private static String romanize(String ch) {
    return syllables.computeIfAbsent(
        ch,
        s -> {
          if (pinyin == null) pinyin = Transliterator.getInstance("Han-Latin");
          return pinyin.transliterate(s);
        });
  }

  static List<Apps> scan(Context c, List<Apps> previous) {
    Map<String, Apps> byId = new HashMap<>();
    Map<String, Match> matches = new HashMap<>();
    for (Apps old : previous) {
      byId.put(old.id, old);
      matches.put(old.label, old.match);
    }
    PackageManager pm = c.getPackageManager();
    Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    List<Apps> out = new ArrayList<>();
    for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
      ActivityInfo info = r.activityInfo;
      if (!info.exported || c.getPackageName().equals(info.packageName)) continue;
      String id = new ComponentName(info.packageName, info.name).flattenToString();
      String label = r.loadLabel(pm).toString();
      Apps old = byId.get(id);
      if (old != null && old.label.equals(label)) out.add(old);
      else
        out.add(
            new Apps(id, label, matches.computeIfAbsent(label, s -> new Match(s, Apps::romanize))));
    }
    out.sort(Comparator.comparing(a -> a.label, String.CASE_INSENSITIVE_ORDER));
    return Collections.unmodifiableList(out);
  }

  String pkg() {
    return id.substring(0, id.indexOf('/'));
  }

  Intent intent() {
    return Intent.makeMainActivity(ComponentName.unflattenFromString(id))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
  }

  void open(Context c) {
    try {
      c.startActivity(intent());
    } catch (ActivityNotFoundException | SecurityException e) {
      Toast.makeText(c, "应用暂不可用", Toast.LENGTH_SHORT).show();
    }
  }

  private static final class Icons {
    static final android.util.LruCache<String, Bitmap> cache =
        new android.util.LruCache<String, Bitmap>(4 * 1024 * 1024) {
          @Override
          protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getAllocationByteCount();
          }
        };
  }

  static void clearIcons() {
    Icons.cache.evictAll();
    IconPack.clearCache();
  }

  Bitmap icon(Context c, int dp) {
    int size = Math.max(1, Math.round(dp * c.getResources().getDisplayMetrics().density));
    int mode = IconStyle.mode(c);
    int radius = IconStyle.shape(c);
    int alpha = IconStyle.alpha(c);
    String pack = mode == IconStyle.MODE_PACK ? IconStyle.pack(c) : "";
    boolean fallbackMinimal = IconStyle.packFallbackMinimal(c);
    String key =
        IconStyle.cacheKey(
            id,
            size,
            mode,
            radius,
            alpha,
            pack,
            fallbackMinimal,
            c.getResources().getConfiguration().uiMode);
    Bitmap cached = Icons.cache.get(key);
    if (cached != null) return cached;
    Bitmap bitmap = renderIcon(c, size, mode, radius, alpha, pack, fallbackMinimal);
    Icons.cache.put(key, bitmap);
    return bitmap;
  }

  private Bitmap renderIcon(
      Context c,
      int size,
      int mode,
      int radius,
      int alpha,
      String pack,
      boolean fallbackMinimal) {
    if (mode == IconStyle.MODE_PACK && !pack.isEmpty()) {
      Drawable ext = IconPack.loadDrawable(c, pack, id);
      if (ext != null) return MinimalIcon.renderExternalPack(ext, size, alpha);
      if (fallbackMinimal) return renderMinimal(c, size, alpha);
    } else if (mode == IconStyle.MODE_MINIMAL) {
      return renderMinimal(c, size, alpha);
    }
    try {
      Drawable d = c.getPackageManager().getActivityIcon(ComponentName.unflattenFromString(id));
      return iconBitmap(d, size, radius);
    } catch (PackageManager.NameNotFoundException ignored) {
      return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    }
  }

  private Bitmap renderMinimal(Context c, int size, int alpha) {
    Drawable curated = MinimalGlyphs.load(c, id);
    if (curated != null) return MinimalIcon.renderVector(curated, size, alpha);
    try {
      Drawable d = c.getPackageManager().getActivityIcon(ComponentName.unflattenFromString(id));
      return MinimalIcon.fromDrawable(d, size, alpha);
    } catch (PackageManager.NameNotFoundException ignored) {
      return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    }
  }

  static Bitmap iconBitmap(Drawable icon, int size, int radiusPercent) {
    Bitmap pixels = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(pixels);
    icon.setBounds(0, 0, size, size);
    if (icon instanceof AdaptiveIconDrawable) {
      AdaptiveIconDrawable adaptive = (AdaptiveIconDrawable) icon;
      // The two layers already have the adaptive icon's overscan bounds.
      if (adaptive.getBackground() != null) adaptive.getBackground().draw(canvas);
      if (adaptive.getForeground() != null) adaptive.getForeground().draw(canvas);
    } else {
      icon.draw(canvas);
    }
    int inset = IconInset.detect(size, pixels::getPixel);
    Path mask = new Path();
    if (radiusPercent == IconStyle.SMOOTH) IconStyle.smooth(mask, size);
    else if (radiusPercent == IconStyle.SYSTEM) {
      AdaptiveIconDrawable system =
          icon instanceof AdaptiveIconDrawable
              ? (AdaptiveIconDrawable) icon
              : new AdaptiveIconDrawable(new ColorDrawable(Color.TRANSPARENT), null);
      system.setBounds(0, 0, size, size);
      mask.set(system.getIconMask());
    } else {
      float radius = size * radiusPercent / 100f;
      mask.addRoundRect(0, 0, size, size, radius, radius, Path.Direction.CW);
    }
    if (inset > 0 || IconInset.nearWhite(pixels.getPixel(0, 0))) {
      float corner = .25f;
      float[] points = mask.approximate(.5f);
      for (int i = 0; i < points.length; i += 3) {
        corner = Math.min(corner, (points[i + 1] + points[i + 2]) / (2 * size));
      }
      inset = IconInset.fitCorners(size, inset, corner, pixels::getPixel);
      // Keep bilinear filtering from sampling the original border.
      if (inset > 0) inset++;
    }
    Bitmap clipped = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    BitmapShader shader = new BitmapShader(pixels, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    if (inset > 0) {
      Matrix transform = new Matrix();
      transform.setRectToRect(
          new RectF(inset, inset, size - inset, size - inset),
          new RectF(0, 0, size, size),
          Matrix.ScaleToFit.FILL);
      shader.setLocalMatrix(transform);
    }
    paint.setShader(shader);
    new Canvas(clipped).drawPath(mask, paint);
    return clipped;
  }
}
