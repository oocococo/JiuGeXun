package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class KeySpacingTest {
  private static KeySpacing.Cell cell(int key, int left, int top) {
    return new KeySpacing.Cell(key, left, top, 141, 106);
  }

  @Test
  public void scaledVerticalWidgetFromScreenshot() {
    Grid grid = Grid.LARGE;
    // Screenshot estimates: centers at x=545,655,765, but a 141px press effect.
    KeySpacing.Cell six = cell(5, 710, 1287);
    Anchor raw = Anchor.resolve(grid, 5, 710, 1287, 141, 106, 900, 2000, 423, 424, 30, 40);
    assertEquals(428, raw.x);
    assertEquals(423, raw.width);
    KeySpacing spacing = KeySpacing.between(grid, cell(11, 710, 1452), cell(3, 490, 1287));
    assertNotNull(spacing);
    assertFalse(spacing.agreesWith(raw, grid, six));
    assertEquals(82, spacing.rowEdge(grid, 1));
    assertEquals(165, spacing.rowEdge(grid, 2));
    assertEquals(247, spacing.rowEdge(grid, 3));
    for (int key = 0; key < 12; key++) {
      KeySpacing.Cell current =
          cell(key, 490 + 110 * grid.column(key), 1205 + (int) (82.5f * grid.row(key)));
      Anchor a = spacing.align(grid, current, 900, 2000, 30, 40);
      assertEquals(490, a.x);
      assertEquals(1205, a.y);
      assertEquals(330, a.width);
      assertEquals(330, a.height);
      assertEquals(710, a.x + 2 * a.width / 3);
      assertTrue(spacing.agreesWith(a, grid, current));
    }
  }

  @Test
  public void scaleFollowsCurrentClickWhenWidgetMoves() {
    for (Grid grid : Grid.values()) {
      KeySpacing.Cell a = cell(11, 50 + 110 * grid.column(11), 200 + 83 * grid.row(11));
      KeySpacing.Cell b = cell(3, 50, 283);
      for (KeySpacing spacing :
          new KeySpacing[] {KeySpacing.between(grid, a, b), KeySpacing.between(grid, b, a)}) {
        assertNotNull(spacing);
        Anchor moved = spacing.align(grid, cell(8, 420, 1366), 900, 2000, 30, 40);
        assertEquals(200, moved.x);
        assertEquals(1200, moved.y);
        assertEquals(110 * grid.columns, moved.width);
        assertEquals(83 * grid.keyRows, moved.height);
        assertNull(spacing.align(grid, cell(8, 50, 42), 900, 2000, 30, 40));
      }
    }
  }

  @Test
  public void refusesSingleAxisRepeatedHostAndContradictoryMeasurements() {
    Grid grid = Grid.LARGE;
    KeySpacing.Cell start = cell(0, 50, 200);
    assertNull(KeySpacing.between(grid, start, cell(1, 160, 200)));
    assertNull(KeySpacing.between(grid, start, cell(3, 50, 283)));
    assertNull(KeySpacing.between(grid, start, cell(8, 50, 200)));
    assertNull(KeySpacing.between(grid, start, cell(8, 270, 480)));
    assertNull(KeySpacing.between(grid, start, new KeySpacing.Cell(8, 270, 366, 162, 106)));
    assertNotNull(KeySpacing.between(grid, start, new KeySpacing.Cell(8, 270, 366, 142, 105)));
  }

  @Test
  public void exactLauncherBoundsRetainRoundingRemainders() {
    KeySpacing spacing = new KeySpacing(576, 672);
    Anchor exact = new Anchor(45, 1209, 577, 672);
    KeySpacing.Cell three = new KeySpacing.Cell(2, 429, 1209, 193, 168);
    assertTrue(spacing.agreesWith(exact, Grid.LARGE, three));
    assertFalse(spacing.agreesWith(new Anchor(70, 1209, 577, 672), Grid.LARGE, three));
  }
}
