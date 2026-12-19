package cn.captainleo.pad;

/** A launcher's source origin can be in screen pixels while the size still uses layout pixels. */
final class PairBounds {
  // The two origins are in screen pixels. The reference distance is in layout
  // pixels, independent of widget size hints and display density. Zero means unknown.
  static float measuredScale(int screenW, int screenH, int layoutW, int layoutH) {
    if (layoutW <= 0 || layoutH <= 0) return 0;
    float x = (float) screenW / layoutW, y = (float) screenH / layoutH;
    if (x < .5f || y < .5f || x > 1.03f || y > 1.03f || Math.abs(x - y) > .04f) return 0;
    float scale = (x + y) * .5f;
    return scale > .98f ? 1 : scale;
  }

  static float searchScale(
      float smart, float keyboard, float hint, Anchor keys, Grid grid, int cellW, int cellH) {
    if (smart > 0) return smart;
    if (keyboard > 0) return keyboard;
    // Older hosts may only supply the clicked key's pre-transform dimensions.
    float keyScale =
        measuredScale(keys.width, keys.height, grid.columns * cellW, grid.keyRows * cellH);
    return keyScale > 0 && keyScale < 1 ? keyScale : hint;
  }

  static Anchor scaled(Anchor source, Anchor keyboard, Grid grid, int keyWidth, int keyHeight) {
    if (source == null || keyWidth <= 0 || keyHeight <= 0) return source;
    float sx = keyboard.width / (grid.columns * (float) keyWidth);
    float sy = keyboard.height / (grid.keyRows * (float) keyHeight);
    if (sx < .5f
        || sy < .5f
        || sx > 1.25f
        || sy > 1.25f
        || Math.abs(sx - sy) > .05f
        || (Math.abs(1 - sx) < .035f && Math.abs(1 - sy) < .035f)) return source;
    return new Anchor(
        source.x, source.y, Math.round(source.width * sx), Math.round(source.height * sy));
  }

  // Never move the keyboard or invent a candidate position. Trim just the offending
  // edge for rounding errors, host padding and small differences in window insets.
  static Anchor fit(Anchor area, Anchor keys, int width, int height, int tolerance, int minimum) {
    if (area == null || area.width < minimum || area.height < minimum) return null;
    int l = Math.max(0, area.x), t = Math.max(0, area.y);
    int r = Math.min(width, area.x + area.width), b = Math.min(height, area.y + area.height);
    int kr = keys.x + keys.width, kb = keys.y + keys.height;
    if (l < kr && t < kb && r > keys.x && b > keys.y) {
      int loss = Math.min(Math.min(r - keys.x, kr - l), Math.min(b - keys.y, kb - t));
      if (loss == r - keys.x) r = keys.x;
      else if (loss == kr - l) l = kr;
      else if (loss == b - keys.y) b = keys.y;
      else t = kb;
    }
    if (r - l < minimum
        || b - t < minimum
        || area.width - (r - l) > Math.min(tolerance, area.width / 6)
        || area.height - (b - t) > Math.min(tolerance, area.height / 6)) return null;
    return new Anchor(l, t, r - l, b - t);
  }
}
