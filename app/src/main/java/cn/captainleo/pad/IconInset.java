package cn.captainleo.pad;

/** Detect padding around a square tile without treating the white parts of a logo as padding. */
final class IconInset {
  interface Pixels {
    int at(int x, int y);
  }

  static int detect(int size, Pixels pixels) {
    if (size < 16) return 0;
    int inset = border(size, pixels, true);
    // A white tile can itself have transparent padding. Preserve the tile.
    return inset > 0 ? inset : border(size, pixels, false);
  }

  private static int border(int size, Pixels pixels, boolean white) {
    int min = size, max = 0, tolerance = Math.max(1, size / 55);
    // Require straight, equally inset edges across the middle of all four sides.
    // A circle or a letter on a white background will fail this check.
    for (int side = 0; side < 4; side++) {
      for (int i = 5; i <= 13; i++) {
        int along = Math.round((size - 1) * i / 18f);
        int depth = 0;
        for (; depth <= size / 5; depth++) {
          int across = side < 2 ? depth : size - 1 - depth;
          int pixel = side % 2 == 0 ? pixels.at(along, across) : pixels.at(across, along);
          if ((pixel >>> 24) >= 200 && (!white || !nearWhite(pixel))) break;
        }
        if (depth == 0 || depth > size / 5) return 0;
        min = Math.min(min, depth);
        max = Math.max(max, depth);
        if (max - min > tolerance) return 0;
      }
    }
    return max;
  }

  // The source may already be rounded against white. Only zoom past its corners
  // if all four diagonals meet the same colored tile at approximately the same depth.
  static int fitCorners(int size, int inset, float maskCorner, Pixels pixels) {
    if (size < 16) return inset;
    int inner = size - 2 * inset;
    int mid = size / 2, low = inset + 1, high = size - 1 - low;
    if (blank(pixels.at(low, mid))
        || blank(pixels.at(high, mid))
        || blank(pixels.at(mid, low))
        || blank(pixels.at(mid, high))) return inset;
    int min = size, max = 0;
    for (int i = 0; i < 4; i++) {
      int d = 0;
      while (d <= inner / 9) {
        int a = inset + d, b = size - 1 - a;
        if (!blank(pixels.at(i < 2 ? a : b, i % 2 == 0 ? a : b))) break;
        d++;
      }
      if (d == 0 || d > inner / 9) return inset;
      min = Math.min(d, min);
      max = Math.max(d, max);
    }
    if (max - min > Math.max(1, inner / 50)) return inset;
    // After cropping by x on each side, the mask diagonal starts at x + (inner - 2x) * corner.
    int extra = (int) Math.ceil((max + 1 - inner * maskCorner) / (1 - 2 * maskCorner));
    return inset + Math.max(0, Math.min(inner / 10, extra));
  }

  private static boolean blank(int pixel) {
    return (pixel >>> 24) < 200 || nearWhite(pixel);
  }

  static boolean nearWhite(int pixel) {
    return ((pixel >> 16) & 255) >= 235 && ((pixel >> 8) & 255) >= 235 && (pixel & 255) >= 235;
  }
}
