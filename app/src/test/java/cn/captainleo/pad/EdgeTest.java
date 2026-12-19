package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class EdgeTest {
  @Test
  public void screenSpaceCornersKeepTheFullExtentIncludingRemainders() {
    for (Grid grid : Grid.values()) {
      Anchor a = Anchor.measured(grid, 45, 1209, 622, 1881, 1080, 2280, 33, 44);
      assertEquals(45, a.x);
      assertEquals(1209, a.y);
      assertEquals(577, a.width);
      assertEquals(672, a.height);
      assertNull(Anchor.measured(grid, 45, 1209, 45, 1209, 1080, 2280, 33, 44));
      assertNull(Anchor.measured(grid, 622, 1209, 45, 1881, 1080, 2280, 33, 44));
      assertNull(Anchor.measured(grid, 45, 1209, 1200, 1881, 1080, 2280, 33, 44));
    }
  }

  @Test
  public void centeredScaledKeyboardWithoutMarkersUsesTheSamePitchForEveryFirstKey() {
    for (Grid g : Grid.values()) {
      for (int key = 0; key < 12; key++) {
        int x = 110, y = 300;
        int left = x + 80 * g.column(key), top = y + 72 * g.row(key);
        Anchor a =
            Anchor.resolve(
                g, key, left, top, 100, 90, 640, 960, 80 * g.columns, 72 * g.keyRows, 12, 16);
        assertEquals(x, a.x);
        assertEquals(y, a.y);
        assertEquals(80 * g.columns, a.width);
        assertEquals(72 * g.keyRows, a.height);
        // A tap just inside 3 used to land on 2 when the first key was 4.
        assertEquals(x + 160, a.x + 2 * a.width / g.columns);
      }
    }
  }

  @Test
  public void scaledOriginsAndUnscaledCellsAtAllFourCorners() {
    int failures = 0;
    for (Grid g : Grid.values()) {
      int w = 80 * g.columns, h = 72 * g.keyRows;
      for (int x : new int[] {0, 360 - w})
        for (int y : new int[] {0, 800 - h})
          for (int k = 0; k < 12; k++) {
            // The launcher scales cell origins by 0.8 but reports the unscaled view dimensions.
            int left = x + 80 * g.column(k), top = y + 72 * g.row(k);
            Anchor a = Anchor.resolve(g, k, left, top, 100, 90, 360, 800, w, h, 12, 16);
            if (a == null) {
              failures++;
              continue;
            }
            assertEquals(x, a.x);
            assertEquals(y, a.y);
            assertEquals(w, a.width);
            assertEquals(h, a.height);
            Placement p = Placement.choose(0, 0, 360, 800, a.x, a.y, a.width, a.height, 88, 4);
            assertTrue(p.usableAlongside(a.x, a.y, w, h, 32));
          }
    }
    assertEquals(0, failures);
  }

  @Test
  public void bottomRowCanBeRecoveredWithoutSizeHint() {
    Anchor a = Anchor.resolve(Grid.LARGE, 10, 120, 720, 100, 100, 360, 800, 0, 0, 12, 16);
    assertNotNull(a);
    assertEquals(720, a.y + a.height * 3 / 4);
    assertEquals(800, a.y + a.height);
    assertEquals(20, a.x);
    assertEquals(300, a.width);
  }
}
