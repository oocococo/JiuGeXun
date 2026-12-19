package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class AnchorTest {
  @Test
  public void eachKeyResolvesToSameWidget() {
    for (Grid grid : Grid.values())
      for (int key = 0; key < 12; key++) {
        Anchor a =
            Anchor.resolve(
                grid,
                key,
                30 + grid.column(key) * 72,
                500 + grid.row(key) * 48,
                72,
                48,
                360,
                800,
                grid.columns * 72,
                grid.keyRows * 48,
                12,
                16);
        assertEquals(30, a.x);
        assertEquals(500, a.y);
        assertEquals(grid.columns * 72, a.width);
        assertEquals(grid.keyRows * 48, a.height);
      }
  }

  @Test
  public void acceptsHostBoundsOnlyWhenBothDimensionsAgree() {
    Anchor a = Anchor.resolve(Grid.COMPACT, 8, 45, 400, 210, 155, 360, 800, 215, 150, 12, 16);
    assertEquals(45, a.x);
    assertEquals(400, a.y);
    assertEquals(210, a.width);
    assertEquals(155, a.height);
    assertNull(Anchor.resolve(Grid.COMPACT, 8, 45, 400, 210, 155, 360, 800, 215, 230, 12, 16));
  }

  @Test
  public void toleratesSmallOverhangWithoutShiftingCellCenters() {
    Anchor a = Anchor.resolve(Grid.COMPACT, 1, 65, 460, 75, 65, 360, 800, 300, 195, 12, 16);
    assertEquals(-10, a.x);
    assertEquals(65, a.x + a.width / 4);
    assertNull(Anchor.resolve(Grid.COMPACT, 1, 10, 460, 75, 65, 360, 800, 300, 195, 12, 16));
    assertNull(Anchor.resolve(Grid.COMPACT, 1, 65, 460, 0, 0, 360, 800, 300, 195, 12, 16));
  }

  @Test
  public void recentCoordinatesAreShortLivedAndScoped() {
    Anchor.Recent recent = new Anchor.Recent();
    Grid grid = Grid.COMPACT;
    Anchor a = new Anchor(10, 430, 200, 150);
    assertNull(recent.lookup(7, grid, 360, 800, 0, 0, 20));
    recent.remember(a, 7, grid, 360, 800, 0, 0, 20);
    assertSame(a, recent.lookup(7, grid, 360, 800, 0, 0, 30020));
    assertNull(recent.lookup(7, grid, 360, 800, 0, 0, 30021));
    assertNull(recent.lookup(7, grid, 360, 800, 2, 0, 30));
    assertNull(recent.lookup(7, grid, 360, 800, 0, 1, 30));
    assertNull(recent.lookup(7, grid, 800, 360, 0, 0, 30));
    assertNull(recent.lookup(7, Grid.LARGE, 360, 800, 0, 0, 30));
    assertNull(recent.lookup(8, grid, 360, 800, 0, 0, 30));
    recent.forget(7);
    assertNull(recent.lookup(7, grid, 360, 800, 0, 0, 30));
  }

  @Test
  public void finalColumnRoundingDoesNotShiftOtherKeys() {
    Anchor previous = new Anchor(45, 1209, 576, 672);
    Anchor rightmost = new Anchor(42, 1209, 580, 672);
    Anchor refined = rightmost.refine(previous, Grid.COMPACT, 10);
    assertEquals(45, refined.x);
    assertEquals(577, refined.width);
    Anchor moved = new Anchor(120, 420, 580, 672).refine(refined, Grid.COMPACT, 10);
    assertEquals(120, moved.x);
    assertEquals(420, moved.y);
  }
}
