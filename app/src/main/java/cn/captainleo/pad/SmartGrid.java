package cn.captainleo.pad;

final class SmartGrid {
  final int cols, rows, iconDp;
  final boolean names;
  final float scale;

  SmartGrid(int hostW, int hostH, int visibleW, int visibleH, boolean labels, int size) {
    cols = Math.min(6, Math.max(2, Math.round(visibleW / 68f)));
    rows = visibleH < 106 ? 1 : visibleH < 270 ? 2 : 3;
    names = labels && visibleH / rows >= 52;
    scale = IconStyle.layoutScale(hostW, hostH, visibleW, visibleH);
    iconDp = Math.round(size / scale);
  }

  // Equal LinearLayout weights give remaining pixels to the last cells.
  // Repeat the same boundaries on every page, including partially filled pages.
  static int edge(int index, int cells, int span) {
    int local = index % cells;
    return index / cells * span
        + local * (span / cells)
        + Math.max(0, local - (cells - span % cells));
  }

  static int index(int col, int row, int cols, int rows) {
    return (col / cols * rows + row) * cols + col % cols;
  }

  static int width(int n, int cols, int rows) {
    int page = cols * rows;
    return n / page * cols + Math.min(cols, n % page);
  }
}
