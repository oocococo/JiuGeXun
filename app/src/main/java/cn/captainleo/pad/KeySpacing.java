package cn.captainleo.pad;

/** Screen-space grid measured by launcher clicks or an explicit two-point adjustment. */
final class KeySpacing {
  final int width, height;
  final boolean whole;
  final int dx, dy;

  KeySpacing(int width, int height) {
    this(width, height, false, 0, 0);
  }

  KeySpacing(int width, int height, boolean whole, int dx, int dy) {
    this.whole = whole;
    this.dx = dx;
    this.dy = dy;
    this.width = width;
    this.height = height;
  }

  static final class Cell {
    final int key, left, top, width, height;

    Cell(int key, int left, int top, int width, int height) {
      this.key = key;
      this.left = left;
      this.top = top;
      this.width = width;
      this.height = height;
    }
  }

  static KeySpacing between(Grid grid, Cell a, Cell b) {
    return measure(grid, a, b, false);
  }

  static KeySpacing host(Cell cell) {
    return new KeySpacing(cell.width, cell.height, true, 0, 0);
  }

  static KeySpacing guided(Grid grid, Cell a, Cell b) {
    return measure(grid, a, b, true);
  }

  private static KeySpacing measure(Grid grid, Cell a, Cell b, boolean guided) {
    if (Math.abs(a.width - b.width) > 1
        || Math.abs(a.height - b.height) > 1
        || b.width <= 0
        || b.height <= 0) return null;
    int dc = grid.column(b.key) - grid.column(a.key);
    int dr = grid.row(b.key) - grid.row(a.key);
    if (dc == 0 || dr == 0) return null;
    float dx = ((float) b.left - a.left) / dc;
    float dy = ((float) b.top - a.top) / dr;
    // Reject host-wide rectangles, page changes and unrelated moves. Both axes must
    // independently support the same scale, allowing single-pixel layout rounding.
    float sx = dx / b.width, sy = dy / b.height;
    if (sx < .5f
        || sy < .5f
        || sx > 1.25f
        || sy > 1.25f
        || !guided && Math.abs(sx - sy) > .025f + 1f / b.width + 1f / b.height) return null;
    return new KeySpacing(Math.round(dx * grid.columns), Math.round(dy * grid.keyRows));
  }

  // A host that returns the same rectangle for every key still provides a moving
  // reference point. Keep offsets relative to it, never absolute screen coordinates.
  static KeySpacing fromCenters(
      Grid grid,
      Cell cell,
      boolean whole,
      float x1,
      float y1,
      float x9,
      float y9,
      int screenW,
      int screenH,
      int minCell,
      int tolerance) {
    float cw = (x9 - x1) / 2, ch = (y9 - y1) / 2;
    if (cw < minCell || ch < minCell) return null;
    int width = Math.round(cw * grid.columns), height = Math.round(ch * grid.keyRows);
    int x = Math.round(x1 - cw / 2), y = Math.round(y1 - ch / 2);
    KeySpacing result =
        new KeySpacing(width, height, whole, whole ? x - cell.left : 0, whole ? y - cell.top : 0);
    Anchor a = result.align(grid, cell, screenW, screenH, minCell, tolerance);
    if (a == null || Math.abs(a.x - x) > cw * .45f || Math.abs(a.y - y) > ch * .45f) return null;
    if (whole
        && (Math.abs(result.dx) > cell.width * .5f
            || Math.abs(result.dy) > cell.height * .5f
            || width > cell.width * 1.5f
            || height > cell.height * 1.5f)) return null;
    return result;
  }

  // Keep multiple recent starts: a same-row click must not displace the only useful
  // measurement from another row. Prefer the most widely separated pair.
  static final class Observations {
    private final Cell[] cells = new Cell[12];
    private final long[] times = new long[12];

    KeySpacing add(Grid grid, Cell current, long now) {
      KeySpacing result = null;
      int best = 0;
      for (int i = 0; i < cells.length; i++) {
        Cell old = cells[i];
        if (old == null || now < times[i] || now - times[i] > 120000) continue;
        KeySpacing candidate = between(grid, old, current);
        // Non-uniform scaling needs a third independent measurement. Require a
        // non-collinear sample that agrees in both axes before accepting it.
        if (candidate == null) {
          candidate = guided(grid, old, current);
          if (candidate == null || !confirmed(grid, candidate, old, current, now)) continue;
        }
        int span =
            Math.abs(
                (grid.column(i) - grid.column(current.key))
                    * (grid.row(i) - grid.row(current.key)));
        if (span > best) {
          result = candidate;
          best = span;
        }
      }
      cells[current.key] = current;
      times[current.key] = now;
      return result;
    }

    private boolean confirmed(Grid grid, KeySpacing candidate, Cell a, Cell b, long now) {
      int x = grid.column(a.key), y = grid.row(a.key);
      for (int i = 0; i < cells.length; i++) {
        Cell c = cells[i];
        if (c == null
            || now < times[i]
            || now - times[i] > 120000
            || Math.abs(c.width - a.width) > 1
            || Math.abs(c.height - a.height) > 1) continue;
        int dc = grid.column(i) - x, dr = grid.row(i) - y;
        if (dc * (grid.row(b.key) - y) == dr * (grid.column(b.key) - x)) continue;
        if (Math.abs(c.left - a.left - candidate.width * dc / (float) grid.columns) <= 2
            && Math.abs(c.top - a.top - candidate.height * dr / (float) grid.keyRows) <= 2)
          return true;
      }
      return false;
    }
  }

  // Divide the whole span before rounding. Adjacent keys must share the very same edge.
  int columnEdge(Grid grid, int column) {
    return width * column / grid.columns;
  }

  int rowEdge(Grid grid, int row) {
    return height * row / grid.keyRows;
  }

  Anchor align(Grid grid, Cell cell, int screenW, int screenH, int minCell, int tolerance) {
    int x = cell.left + (whole ? dx : -columnEdge(grid, grid.column(cell.key)));
    int y = cell.top + (whole ? dy : -rowEdge(grid, grid.row(cell.key)));
    return Anchor.measured(grid, x, y, x + width, y + height, screenW, screenH, minCell, tolerance);
  }

  boolean agreesWith(Anchor anchor, Grid grid, Cell cell) {
    if (anchor == null) return false;
    if (whole)
      return anchor.x == cell.left + dx
          && anchor.y == cell.top + dy
          && anchor.width == width
          && anchor.height == height;
    int left = anchor.x + Math.round(anchor.width * (float) grid.column(cell.key) / grid.columns);
    int top = anchor.y + Math.round(anchor.height * (float) grid.row(cell.key) / grid.keyRows);
    return Math.abs(left - cell.left) <= 2
        && Math.abs(top - cell.top) <= 2
        && Math.abs(width - anchor.width) <= grid.columns
        && Math.abs(height - anchor.height) <= grid.keyRows;
  }
}
