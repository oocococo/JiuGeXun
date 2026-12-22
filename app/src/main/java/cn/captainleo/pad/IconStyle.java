package cn.captainleo.pad;

import android.content.*;
import android.graphics.Path;
import android.os.Build;

final class IconStyle {
  static final int SYSTEM = -1, SMOOTH = -2;
  static final int MODE_COLOR = 0, MODE_MINIMAL = 1, MODE_PACK = 2;
  static final int DEFAULT_ALPHA = 90, MIN_ALPHA = 40, MAX_ALPHA = 100;
  static final int LEGACY_SEARCH_DP = 54, DEFAULT_DP = 62, MIN_DP = 40, MAX_DP = 72;

  static int mode(Context c) {
    SharedPreferences p = Pad.prefs(c);
    int m = p.getInt("iconMode", MODE_COLOR);
    if (m == MODE_PACK && pack(c).isEmpty()) return MODE_MINIMAL;
    return m == MODE_MINIMAL || m == MODE_PACK ? m : MODE_COLOR;
  }

  static int alpha(Context c) {
    return clampAlpha(Pad.prefs(c).getInt("iconAlpha", DEFAULT_ALPHA));
  }

  static int clampAlpha(int percent) {
    return Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, percent));
  }

  static String pack(Context c) {
    String pkg = Pad.prefs(c).getString("iconPack", "");
    return pkg == null ? "" : pkg.trim();
  }

  static boolean packFallbackMinimal(Context c) {
    return Pad.prefs(c).getBoolean("packFallbackMinimal", true);
  }

  static String cacheKey(
      String id,
      int size,
      int mode,
      int shape,
      int alpha,
      String pack,
      boolean packFallbackMinimal,
      int uiMode) {
    String safePack = pack == null ? "" : pack;
    return id
        + ":"
        + size
        + ":"
        + mode
        + ":"
        + shape
        + ":"
        + clampAlpha(alpha)
        + ":"
        + safePack
        + ":"
        + (packFallbackMinimal ? 1 : 0)
        + ":"
        + uiMode;
  }

  static int shape(Context c) {
    SharedPreferences p = Pad.prefs(c);
    if (!p.getBoolean("systemShape", true)) return p.getInt("corner", 22);
    boolean vivo =
        "vivo".equalsIgnoreCase(Build.MANUFACTURER)
            || "vivo".equalsIgnoreCase(Build.BRAND)
            || "iQOO".equalsIgnoreCase(Build.BRAND);
    return p.getBoolean("smoothCorners", vivo) ? SMOOTH : SYSTEM;
  }

  static int size(Context c) {
    SharedPreferences p = Pad.prefs(c);
    return p.getInt("idleIconDp", legacySize(p.getInt("smartIconDp", LEGACY_SEARCH_DP)));
  }

  // Match the 0.17 idle widget for upgrades where the user never touched its slider.
  static int legacySize(int oldSearchDp) {
    return Math.max(DEFAULT_DP, Math.min(MAX_DP, oldSearchDp + DEFAULT_DP - LEGACY_SEARCH_DP));
  }

  // A launcher may shrink the entire RemoteViews tree after layout. Only undo a
  // consistent scale on both axes. The ImageView fits its actual remaining space.
  static float layoutScale(int w, int h, int visibleW, int visibleH) {
    if (w <= 0 || h <= 0) return 1f;
    float sx = (float) visibleW / w, sy = (float) visibleH / h;
    float scale = (sx + sy) / 2;
    if (Math.abs(sx - sy) > .05f || scale < .6f || scale > .95f) return 1f;
    return scale;
  }

  // Cubic fit to the outline of a 126 px launcher tile. A circular arc leaves
  // a harder transition where the corners meet the four straight edges.
  static void smooth(Path mask, float size) {
    float r = size * 35 / 126, d = size * 12 / 126;
    mask.moveTo(r, 0);
    mask.lineTo(size - r, 0);
    mask.cubicTo(size - d, 0, size, d, size, r);
    mask.lineTo(size, size - r);
    mask.cubicTo(size, size - d, size - d, size, size - r, size);
    mask.lineTo(r, size);
    mask.cubicTo(d, size, 0, size - d, 0, size - r);
    mask.lineTo(0, r);
    mask.cubicTo(0, d, d, 0, r, 0);
    mask.close();
  }
}
