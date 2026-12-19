package cn.captainleo.pad;

/** Physical cells in pad.xml and pad_compact.xml, indexed by logical key. */
enum Grid {
  COMPACT(4, 3),
  LARGE(3, 4);
  final int columns, keyRows;

  Grid(int columns, int keyRows) {
    this.columns = columns;
    this.keyRows = keyRows;
  }

  static Grid select(int widthDp, int heightDp) {
    return widthDp > 0 && heightDp >= widthDp ? LARGE : COMPACT;
  }

  int column(int key) {
    return this == COMPACT && key >= 9 ? 3 : key % 3;
  }

  int row(int key) {
    if (this == COMPACT && key >= 9) {
      // Right column: backspace, clear, zero.
      return key == 11 ? 0 : key - 8;
    }
    return key / 3;
  }
}
