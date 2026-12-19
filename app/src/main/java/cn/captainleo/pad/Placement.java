package cn.captainleo.pad;

/** Screen and keyboard coordinates use the same pixel space. */
final class Placement {
  enum Side {
    ABOVE,
    BELOW,
    LEFT,
    RIGHT
  }

  final Side side;
  final int x, y, width, height;

  Placement(Side side, int x, int y, int w, int h) {
    this.side = side;
    this.x = x;
    this.y = y;
    width = w;
    height = h;
  }

  static Placement choose(
      int l, int t, int r, int b, int x, int y, int w, int h, int preferredHeight, int gap) {
    int limit = Math.max(w, h);
    int above = y - t, below = b - y - h, left = x - l, right = r - x - w;
    int vertical = Math.max(above, below), horizontal = Math.max(left, right);
    // Prefer a full row above/below unless a side offers more room for a useful strip.
    boolean side =
        horizontal > vertical
            && (horizontal >= preferredHeight * 2 || vertical < preferredHeight + gap);
    int room = side ? horizontal : vertical;
    int space = Math.min(gap, Math.max(0, room - preferredHeight));
    int width = Math.min(Math.min(limit, r - l), side ? Math.max(1, horizontal - space) : w);
    int height =
        Math.min(
            Math.min(limit, b - t),
            Math.min(preferredHeight, side ? b - t : Math.max(1, vertical - space)));
    int px = x, py = y;
    Side direction;
    if (side) {
      direction = left >= right ? Side.LEFT : Side.RIGHT;
      px = left >= right ? x - width - space : x + w + space;
      py = y + (h - height) / 2;
    } else {
      direction = above >= below ? Side.ABOVE : Side.BELOW;
      py = above >= below ? y - height - space : y + h + space;
    }
    return new Placement(
        direction,
        Math.max(l, Math.min(px, r - width)),
        Math.max(t, Math.min(py, b - height)),
        width,
        height);
  }

  boolean usableAlongside(int keyX, int keyY, int keyWidth, int keyHeight, int minSize) {
    return width >= minSize
        && height >= minSize
        && (x + width <= keyX
            || x >= keyX + keyWidth
            || y + height <= keyY
            || y >= keyY + keyHeight);
  }
}
