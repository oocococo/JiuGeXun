package cn.captainleo.pad;

import static cn.captainleo.pad.Placement.Side.*;
import static org.junit.Assert.*;

import org.junit.Test;

public class PlacementTest {
  @Test
  public void choosesAvailableSide() {
    assertEquals(BELOW, Placement.choose(0, 20, 400, 780, 40, 28, 210, 150, 88, 4).side);
    assertEquals(ABOVE, Placement.choose(0, 20, 400, 780, 40, 620, 210, 150, 88, 4).side);
    assertEquals(RIGHT, Placement.choose(0, 20, 800, 400, 10, 130, 210, 150, 88, 4).side);
    assertEquals(LEFT, Placement.choose(0, 20, 800, 400, 550, 130, 210, 150, 88, 4).side);
  }

  @Test
  public void staysInsideSafeAreaAndOutsideKeyboard() {
    for (int sw : new int[] {360, 800, 1200})
      for (int sh : new int[] {320, 740, 1024})
        for (int w : new int[] {150, 210, 280})
          for (int h : new int[] {96, 180, 270})
            for (int x : new int[] {12, (sw - w) / 2, sw - w - 12})
              for (int y : new int[] {24, (sh - h) / 2, sh - h - 24}) {
                Placement p = Placement.choose(12, 24, sw - 12, sh - 24, x, y, w, h, 88, 4);
                assertTrue(p.x >= 12 && p.y >= 24);
                assertTrue(p.x + p.width <= sw - 12 && p.y + p.height <= sh - 24);
                assertTrue(p.width > 0 && p.height > 0);
                assertTrue(Math.max(p.width, p.height) <= Math.max(w, h));
                assertTrue(
                    p.x + p.width <= x || p.x >= x + w || p.y + p.height <= y || p.y >= y + h);
              }
  }

  @Test
  public void sidePanelStopsAtKeyboardLongestEdge() {
    Placement p = Placement.choose(0, 0, 1300, 500, 20, 140, 150, 208, 88, 4);
    assertEquals(RIGHT, p.side);
    assertEquals(208, p.width);
  }

  @Test
  public void rejectSliverOrOverlapInsteadOfMovingKeyboard() {
    Placement full = Placement.choose(0, 0, 360, 740, 0, 0, 360, 740, 88, 4);
    assertFalse(full.usableAlongside(0, 0, 360, 740, 40));
    Placement narrow = Placement.choose(0, 0, 360, 740, 10, 12, 340, 700, 88, 4);
    assertFalse(narrow.usableAlongside(10, 12, 340, 700, 40));
    Placement above = Placement.choose(0, 0, 360, 740, 10, 56, 340, 680, 88, 4);
    assertTrue(above.usableAlongside(10, 56, 340, 680, 40));
  }
}
