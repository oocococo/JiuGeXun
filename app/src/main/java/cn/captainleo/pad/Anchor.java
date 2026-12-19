package cn.captainleo.pad;

/** Geometry in the search window, in pixels. No default screen position. */
final class Anchor {
  final int x, y, width, height;

  Anchor(int x, int y, int width, int height) {
    this.x = x;
    this.y = y;
    this.width = width;
    this.height = height;
  }

  // The two markers already include the launcher's scale and translation.
  static Anchor measured(
      Grid grid,
      int left,
      int top,
      int right,
      int bottom,
      int screenW,
      int screenH,
      int minCell,
      int tolerance) {
    long width = (long) right - left, height = (long) bottom - top;
    if (width < grid.columns * minCell
        || height < grid.keyRows * minCell
        || width > screenW
        || height > screenH) return null;
    return fit(left, top, (int) width, (int) height, screenW, screenH, tolerance);
  }

  static Anchor resolve(
      Grid grid,
      int key,
      int left,
      int top,
      int cellW,
      int cellH,
      int screenW,
      int screenH,
      int expectedW,
      int expectedH,
      int minCell,
      int tolerance) {
    if (key < 0 || key >= 12 || cellW <= 0 || cellH <= 0 || cellW > screenW || cellH > screenH)
      return null;
    // Only accept a host-wide rectangle when both dimensions corroborate it.
    if (close(cellW, expectedW) && close(cellH, expectedH)) {
      return fit(left, top, cellW, cellH, screenW, screenH, tolerance);
    }
    if (cellW < minCell || cellH < minCell) return null;
    int col = grid.column(key), row = grid.row(key);
    int width = cellW * grid.columns, height = cellH * grid.keyRows;
    int x = left - col * cellW, y = top - row * cellH;
    // A scaled host may report screen-space origins with layout-space cell sizes.
    // Even a centered widget can have scaled cell origins. Corroborate both axes before
    // using size hints, and keep the tapped cell's leading edge fixed on each axis.
    float sx = expectedW / (float) width, sy = expectedH / (float) height;
    if (sx >= .75f && sy >= .75f && sx <= .96f && sy <= .96f && Math.abs(sx - sy) < .04f) {
      Anchor hinted =
          fit(
              left - Math.round(col * expectedW / (float) grid.columns),
              top - Math.round(row * expectedH / (float) grid.keyRows),
              expectedW,
              expectedH,
              screenW,
              screenH,
              tolerance);
      if (hinted != null) return hinted;
    }
    Anchor direct = fit(x, y, width, height, screenW, screenH, tolerance);
    if (direct != null) return direct;

    // Constrain only the overflowing axis. The tapped key's leading edge must stay fixed.
    int cw = fitPitch(left, cellW, col, grid.columns, screenW);
    int ch = fitPitch(top, cellH, row, grid.keyRows, screenH);
    if (cw < minCell || ch < minCell || cw * 4 < cellW * 3 || ch * 4 < cellH * 3) return null;
    return fit(
        left - col * cw,
        top - row * ch,
        cw * grid.columns,
        ch * grid.keyRows,
        screenW,
        screenH,
        tolerance);
  }

  private static int fitPitch(int start, int pitch, int index, int count, int extent) {
    if (start < 0 || start >= extent) return 0;
    int maxAfter = (extent - start) / (count - index);
    int maxBefore = index == 0 ? pitch : start / index;
    return Math.min(pitch, Math.min(maxBefore, maxAfter));
  }

  private static boolean close(int size, int expected) {
    return expected > 0 && Math.abs(size - expected) <= expected / 6;
  }

  private static Anchor fit(int x, int y, int w, int h, int sw, int sh, int tolerance) {
    // Keep the actual cell centers. The window clips the excess instead of shifting the grid.
    int dx = Math.min(tolerance, w / 10), dy = Math.min(tolerance, h / 10);
    if (x < -dx || y < -dy || (long) x + w > sw + dx || (long) y + h > sh + dy) return null;
    return new Anchor(x, y, w, h);
  }

  // LinearLayout distributes leftover pixels to later cells. Prefer a directly observed
  // outer edge to one extrapolated by multiplying the last cell's width or height.
  Anchor refine(Anchor previous, Grid grid, int key) {
    if (previous == null) return this;
    int left = x, top = y, right = x + width, bottom = y + height;
    if (Math.abs(x - previous.x) < grid.columns
        && Math.abs(right - previous.x - previous.width) < grid.columns) {
      if (grid.column(key) > 0) left = previous.x;
      if (grid.column(key) < grid.columns - 1) right = previous.x + previous.width;
    }
    if (Math.abs(y - previous.y) < grid.keyRows
        && Math.abs(bottom - previous.y - previous.height) < grid.keyRows) {
      if (grid.row(key) > 0) top = previous.y;
      if (grid.row(key) < grid.keyRows - 1) bottom = previous.y + previous.height;
    }
    return new Anchor(left, top, right - left, bottom - top);
  }

  static final class Recent {
    private Anchor last;
    private int widgetId, screenW, screenH, rotation, display;
    private Grid grid;
    private long time;

    void remember(Anchor a, int id, Grid grid, int w, int h, int rotation, int display, long now) {
      if (id <= 0) return;
      last = a;
      widgetId = id;
      this.grid = grid;
      screenW = w;
      screenH = h;
      this.rotation = rotation;
      this.display = display;
      time = now;
    }

    Anchor lookup(int id, Grid grid, int w, int h, int rotation, int display, long now) {
      return id > 0
              && id == widgetId
              && this.grid == grid
              && screenW == w
              && screenH == h
              && this.rotation == rotation
              && this.display == display
              && now >= time
              && now - time <= 30000
          ? last
          : null;
    }

    void forget(int id) {
      if (id == widgetId) last = null;
    }
  }
}
