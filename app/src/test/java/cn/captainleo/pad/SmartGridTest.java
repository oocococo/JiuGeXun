package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class SmartGridTest {
  @Test
  public void preserveThePreviousIdleDefault() {
    for (int old = 40; old <= 68; old++)
      assertEquals(Math.max(62, Math.min(72, old + 8)), IconStyle.legacySize(old));
  }

  @Test
  public void matchWeightedCellsAcrossMultiplePages() {
    for (int count = 1; count <= 6; count++) {
      for (int span = 103; span <= 1500; span++) {
        int position = 0;
        for (int page = 0; page < 3; page++) {
          int remaining = span;
          for (int cell = 0; cell < count; cell++) {
            assertEquals(position, SmartGrid.edge(page * count + cell, count, span));
            int width = remaining / (count - cell);
            position += width;
            remaining -= width;
          }
          assertEquals(position, SmartGrid.edge((page + 1) * count, count, span));
        }
      }
    }
  }

  @Test
  public void useTheVisibleGridAndCompensateForScalingOnce() {
    for (int size : new int[] {40, 54, 62, 72}) {
      SmartGrid grid = new SmartGrid(340, 180, 266, 141, true, size);
      assertEquals(4, grid.cols);
      assertEquals(2, grid.rows);
      assertTrue(grid.names);
      assertEquals(size, Math.round(grid.iconDp * grid.scale));
    }
  }

  @Test
  public void respectLabelVisibilityAndRowBoundaries() {
    for (int h : new int[] {48, 52, 105, 106, 269, 270}) {
      for (boolean labels : new boolean[] {true, false}) {
        SmartGrid grid = new SmartGrid(280, h, 280, h, labels, 62);
        assertEquals(h < 106 ? 1 : h < 270 ? 2 : 3, grid.rows);
        assertEquals(labels && h >= 52, grid.names);
        assertEquals(62, grid.iconDp);
      }
    }
  }
}
