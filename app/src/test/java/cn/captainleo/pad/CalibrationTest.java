package cn.captainleo.pad;

import static org.junit.Assert.*;

import cn.captainleo.pad.KeySpacing.Cell;
import org.junit.Test;

public class CalibrationTest {
  @Test
  public void differentDisplaysAndLauncherScales() {
    for (int[] screen :
        new int[][] {{720, 1600}, {900, 2000}, {1080, 2280}, {1440, 3200}, {2560, 1600}}) {
      int sw = screen[0], sh = screen[1], unit = Math.min(sw, sh) / 10;
      for (Grid grid : Grid.values())
        for (int percent : new int[] {60, 78, 90, 100, 115}) {
          int cw = Math.round(unit * percent / 100f), ch = Math.round(unit * percent / 125f);
          int x = sw - grid.columns * cw, y = sh - grid.keyRows * ch;
          Cell one = new Cell(0, x, y, unit, unit * 4 / 5);
          Cell nine = new Cell(8, x + 2 * cw, y + 2 * ch, unit, unit * 4 / 5);
          KeySpacing spacing = KeySpacing.between(grid, one, nine);
          assertNotNull(spacing);
          for (int k = 0; k < 12; k++) {
            Cell first =
                new Cell(k, x + grid.column(k) * cw, y + grid.row(k) * ch, unit, unit * 4 / 5);
            Anchor a = spacing.align(grid, first, sw, sh, 12, 16);
            assertEquals(x, a.x);
            assertEquals(y, a.y);
            assertEquals(sw, a.x + a.width);
            assertEquals(sh, a.y + a.height);
          }
        }
    }
  }

  @Test
  public void unevenScaleRequiresAnIndependentThirdPointOrExplicitTest() {
    for (Grid grid : Grid.values()) {
      Cell one = new Cell(0, 50, 700, 120, 100);
      Cell three = new Cell(2, 218, 700, 120, 100);
      Cell nine = new Cell(8, 218, 890, 120, 100);
      assertNull(KeySpacing.between(grid, one, nine));
      assertNotNull(KeySpacing.guided(grid, one, nine));
      KeySpacing.Observations history = new KeySpacing.Observations();
      assertNull(history.add(grid, one, 0));
      assertNull(history.add(grid, three, 60000));
      KeySpacing result = history.add(grid, nine, 70000);
      assertEquals(84 * grid.columns, result.width);
      assertEquals(95 * grid.keyRows, result.height);
    }
  }

  @Test
  public void staleOrMovedSamplesAreIgnored() {
    KeySpacing.Observations history = new KeySpacing.Observations();
    assertNull(history.add(Grid.LARGE, new Cell(0, 50, 700, 120, 100), 0));
    assertNull(history.add(Grid.LARGE, new Cell(8, 290, 900, 120, 100), 120001));
    assertNull(history.add(Grid.LARGE, new Cell(0, 50, 500, 120, 100), 120002));
    assertNull(history.add(Grid.LARGE, new Cell(2, 200, 500, 120, 100), 120003));
  }

  @Test
  public void centerTapsWithHostOnlyBoundsFollowTheWidgetAfterMoving() {
    for (Grid grid : Grid.values()) {
      Cell host = new Cell(3, 100, 600, grid.columns * 126, grid.keyRows * 100);
      KeySpacing spacing =
          KeySpacing.fromCenters(grid, host, true, 170, 658, 370, 818, 1080, 2280, 33, 44);
      assertNotNull(spacing);
      Anchor moved =
          spacing.align(grid, new Cell(7, 400, 900, host.width, host.height), 1080, 2280, 33, 44);
      assertEquals(420, moved.x);
      assertEquals(918, moved.y);
      assertEquals(100 * grid.columns, moved.width);
      assertEquals(80 * grid.keyRows, moved.height);
    }
  }

  @Test
  public void rejectCrossedOrIrrelevantTaps() {
    Cell cell = new Cell(3, 120, 698, 100, 80);
    assertNull(
        KeySpacing.fromCenters(Grid.LARGE, cell, false, 370, 818, 170, 658, 1080, 2280, 33, 44));
    assertNull(
        KeySpacing.fromCenters(Grid.LARGE, cell, false, 170, 658, 170, 658, 1080, 2280, 33, 44));
    assertNull(
        KeySpacing.fromCenters(Grid.LARGE, cell, false, 500, 658, 700, 818, 1080, 2280, 33, 44));
    assertNotNull(
        KeySpacing.fromCenters(Grid.LARGE, cell, false, 170, 658, 370, 818, 1080, 2280, 33, 44));
  }
}
