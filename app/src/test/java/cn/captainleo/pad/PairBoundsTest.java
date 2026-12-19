package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class PairBoundsTest {
  private final Anchor keyboard = new Anchor(490, 1200, 330, 330);

  private void check(Anchor a, int x, int y, int w, int h) {
    assertNotNull(a);
    assertArrayEquals(new int[] {x, y, w, h}, new int[] {a.x, a.y, a.width, a.height});
  }

  @Test
  public void launcherReportsVisibleSizeButShrinksTheWidgetAfterLayout() {
    SmartGrid idle = new SmartGrid(285, 244, 285, 244, true, 62);
    assertEquals(1, idle.scale, 0f);
    float measured = PairBounds.measuredScale(75, 50, 96, 64);
    float scale = PairBounds.searchScale(measured, 1, idle.scale, keyboard, Grid.LARGE, 110, 83);
    assertEquals(.78125f, scale, 0f);
    assertEquals(134, Math.round(Math.round(idle.iconDp * 2.75f) * scale));
  }

  @Test
  public void existingPairUsesKeyboardMarkersOrCalibratedPitch() {
    assertEquals(.85f, PairBounds.searchScale(0, .85f, 1, keyboard, Grid.LARGE, 141, 106), 0f);
    assertEquals(.78f, PairBounds.searchScale(0, 0, 1, keyboard, Grid.LARGE, 141, 106), .002f);
    assertEquals(.78f, PairBounds.searchScale(0, 0, 1, keyboard, Grid.COMPACT, 106, 141), .002f);
  }

  @Test
  public void rejectBadScaleAndKeepUnscaledHostsStable() {
    assertEquals(0, PairBounds.measuredScale(75, 64, 96, 64), 0f);
    assertEquals(0, PairBounds.measuredScale(0, 0, 96, 64), 0f);
    assertEquals(0, PairBounds.measuredScale(96, 64, 0, 0), 0f);
    assertEquals(1, PairBounds.measuredScale(95, 64, 96, 64), 0f);
    assertEquals(1, PairBounds.searchScale(0, 0, 1, keyboard, Grid.LARGE, 330, 330), 0f);
    assertEquals(.9f, PairBounds.searchScale(0, 0, .9f, keyboard, Grid.LARGE, 0, 0), 0f);
  }

  @Test
  public void neverApplyTheHostTransformTwice() {
    SmartGrid idle = new SmartGrid(340, 180, 266, 141, true, 62);
    float scale =
        PairBounds.searchScale(.78125f, .78125f, idle.scale, keyboard, Grid.LARGE, 141, 106);
    assertEquals(62, Math.round(idle.iconDp * scale));
  }

  @Test
  public void vivoScaledOriginsAndUnscaledExtents() {
    Anchor wrong = new Anchor(490, 845, 423, 424);
    assertNull(PairBounds.fit(wrong, keyboard, 900, 2000, 30, 70));
    Anchor measured = PairBounds.scaled(wrong, keyboard, Grid.LARGE, 141, 106);
    check(PairBounds.fit(measured, keyboard, 900, 2000, 30, 70), 490, 845, 330, 330);
  }

  @Test
  public void preserveIndependentCoordinatesAcrossScalesAndLayouts() {
    for (Grid grid : Grid.values())
      for (int pct : new int[] {55, 70, 80, 90, 100, 115}) {
        Anchor keys = new Anchor(0, 0, grid.columns * pct, grid.keyRows * pct);
        Anchor src = new Anchor(100, 630, 800, 400);
        check(PairBounds.scaled(src, keys, grid, 100, 100), 100, 630, pct * 8, pct * 4);
      }
  }

  @Test
  public void rejectWholeWidgetAsKeyAndMismatchedRatios() {
    Anchor src = new Anchor(0, 0, 400, 400);
    assertSame(src, PairBounds.scaled(src, keyboard, Grid.LARGE, 330, 330));
    assertSame(src, PairBounds.scaled(src, keyboard, Grid.LARGE, 141, 83));
    assertSame(src, PairBounds.scaled(src, keyboard, Grid.LARGE, 0, 0));
  }

  @Test
  public void trimsRoundingErrorsOnAllFourSides() {
    check(
        PairBounds.fit(new Anchor(490, 903, 330, 300), keyboard, 900, 2000, 30, 70),
        490,
        903,
        330,
        297);
    check(
        PairBounds.fit(new Anchor(490, 1527, 330, 300), keyboard, 900, 2000, 30, 70),
        490,
        1530,
        330,
        297);
    check(
        PairBounds.fit(new Anchor(-3, 1200, 497, 350), keyboard, 900, 2000, 30, 70),
        0,
        1200,
        490,
        350);
    check(
        PairBounds.fit(new Anchor(818, 1200, 90, 350), keyboard, 900, 2000, 30, 70),
        820,
        1200,
        80,
        350);
  }

  @Test
  public void requiresExplicitCorrectionForMissingAndInvalidBounds() {
    for (Anchor a :
        new Anchor[] {
          null,
          keyboard,
          new Anchor(0, 900, 900, 600),
          new Anchor(880, 150, 350, 320),
          new Anchor(100, 500, 40, 70),
          new Anchor(0, 0, -80, 300)
        }) {
      assertNull(PairBounds.fit(a, keyboard, 900, 2000, 30, 70));
    }
  }

  @Test
  public void compensateOnlyForUniformLauncherShrink() {
    assertEquals(54, IconStyle.LEGACY_SEARCH_DP);
    assertEquals(62, IconStyle.DEFAULT_DP);
    assertEquals(79, new SmartGrid(340, 180, 266, 141, true, 62).iconDp);
    assertEquals(62, new SmartGrid(340, 180, 266, 180, true, 62).iconDp);
    assertEquals(62, new SmartGrid(340, 180, 339, 179, true, 62).iconDp);
    assertEquals(62, new SmartGrid(340, 180, 5, 3, true, 62).iconDp);
  }
}
