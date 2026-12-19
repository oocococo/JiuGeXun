package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class IconInsetTest {
  private static final int WHITE = 0xffffffff, GREEN = 0xff08c569, YELLOW = 0xffffd300;

  private static int edge(int x, int y) {
    return Math.min(Math.min(x, 99 - x), Math.min(y, 99 - y));
  }

  @Test
  public void removePaddingAroundColoredTiles() {
    for (int tile : new int[] {GREEN, YELLOW})
      for (int surround : new int[] {WHITE, 0, 0xfffafafa, 0x33000000})
        for (int margin : new int[] {1, 4, 12, 18})
          assertEquals(
              margin,
              IconInset.detect(
                  100, (x, y) -> edge(x, y) < margin ? surround : edge(x, y) < 30 ? tile : WHITE));
  }

  @Test
  public void preserveWhiteTileAroundCircularLogo() {
    for (int margin : new int[] {0, 3, 7}) {
      assertEquals(
          margin,
          IconInset.detect(
              100,
              (x, y) -> edge(x, y) < margin ? 0 : Math.hypot(x - 50, y - 50) < 40 ? GREEN : WHITE));
    }
  }

  @Test
  public void compensateForWhiteCornersOnlyWhereMaskExposesThem() {
    IconInset.Pixels rounded =
        (x, y) -> {
          int dx = Math.max(0, 24 - Math.min(x, 99 - x));
          int dy = Math.max(0, 24 - Math.min(y, 99 - y));
          return dx * dx + dy * dy > 24 * 24 ? WHITE : YELLOW;
        };
    assertEquals(0, IconInset.detect(100, rounded));
    assertEquals(0, IconInset.fitCorners(100, 0, .15f, rounded));
    assertTrue(IconInset.fitCorners(100, 0, .06f, rounded) > 0);
    assertEquals(0, IconInset.fitCorners(100, 0, .06f, (x, y) -> x < 20 && y < 20 ? WHITE : GREEN));
    assertEquals(0, IconInset.fitCorners(100, 0, .06f, (x, y) -> WHITE));
  }

  @Test
  public void doNotZoomIrregularOrFullBleedArt() {
    assertEquals(0, IconInset.detect(100, (x, y) -> WHITE));
    assertEquals(0, IconInset.detect(100, (x, y) -> GREEN));
    assertEquals(0, IconInset.detect(100, (x, y) -> 0));
    assertEquals(0, IconInset.detect(100, (x, y) -> edge(x, y) < 23 ? WHITE : GREEN));
    assertEquals(0, IconInset.detect(100, (x, y) -> edge(x, y) < 4 || x < 12 ? WHITE : GREEN));
  }
}
