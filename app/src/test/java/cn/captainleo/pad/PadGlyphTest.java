package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class PadGlyphTest {

  private static float pointToSegmentDist(
      float px, float py, float x1, float y1, float x2, float y2) {
    float dx = x2 - x1;
    float dy = y2 - y1;
    float lenSq = dx * dx + dy * dy;
    if (lenSq == 0f) return (float) Math.hypot(px - x1, py - y1);
    float t = Math.max(0f, Math.min(1f, ((px - x1) * dx + (py - y1) * dy) / lenSq));
    float projX = x1 + t * dx;
    float projY = y1 + t * dy;
    return (float) Math.hypot(px - projX, py - projY);
  }

  /** Rasterizes exact vector strokes with round caps/joins onto a pixel grid. */
  private static boolean[] rasterize(PadGlyph.Spec spec) {
    boolean[] pixels = new boolean[spec.width * spec.height];
    for (int y = 0; y < spec.height; y++) {
      float py = y + 0.5f;
      for (int x = 0; x < spec.width; x++) {
        float px = x + 0.5f;
        boolean hit = false;
        for (PadGlyph.Stroke s : spec.strokes) {
          float halfW = s.width * 0.5f;
          int n = s.xs.length;
          int segs = s.closed ? n : n - 1;
          for (int i = 0; i < segs; i++) {
            int j = (i + 1) % n;
            if (pointToSegmentDist(px, py, s.xs[i], s.ys[i], s.xs[j], s.ys[j]) <= halfW) {
              hit = true;
              break;
            }
          }
          if (hit) break;
        }
        pixels[y * spec.width + x] = hit;
      }
    }
    return pixels;
  }

  @Test
  public void digitsOnlyHidesLettersAndCentersEveryDigit() {
    Grid[] grids = {Grid.COMPACT, Grid.LARGE, Grid.LARGE};
    int[] widths = {360, 320, 200};
    for (int g = 0; g < grids.length; g++) {
      Grid grid = grids[g];
      int widthDp = widths[g];
      for (int key = 0; key < 12; key++) {
        if (key == 9 || key == 11) continue;
        PadGlyph.Spec digitsOnly =
            PadGlyph.spec(key, PadGlyph.STYLE_MINIMAL, grid, widthDp, false);
        PadGlyph.Spec withLetters =
            PadGlyph.spec(key, PadGlyph.STYLE_MINIMAL, grid, widthDp, true);

        assertEquals(PadGlyph.Kind.DIGIT, digitsOnly.kind);
        assertEquals(PadGlyph.Kind.DIGIT, withLetters.kind);
        assertEquals("", digitsOnly.letters);
        assertEquals(digitsOnly.width / 2f, digitsOnly.digitX, 0.01f);
        assertEquals(digitsOnly.height / 2f, digitsOnly.digitY, 0.01f);
        assertEquals("sans-serif-light", digitsOnly.fontFamily);
        assertTrue(
            "Digits-only minimal weight should stay lighter than regular 400",
            digitsOnly.fontWeight < 400 && digitsOnly.fontWeight >= 300);

        boolean expectsLetters = !Pad.LETTERS[key].isEmpty();
        if (expectsLetters) {
          assertEquals(Pad.LETTERS[key], withLetters.letters);
          assertTrue(
              "Letters should be much smaller than digit",
              withLetters.lettersSize < withLetters.digitSize * 0.5f);
          assertTrue("Letters should use softened alpha", withLetters.lettersAlpha < 200);
          if (widthDp < 245 && grid == Grid.LARGE) {
            assertTrue(
                "Stacked digit should sit above letters",
                withLetters.digitY < withLetters.lettersY);
          } else {
            assertTrue(
                "Horizontal digit should sit left of letters",
                withLetters.digitX < withLetters.lettersX);
          }
        } else {
          assertEquals("", withLetters.letters);
          assertEquals(withLetters.width / 2f, withLetters.digitX, 0.01f);
        }
      }
    }
  }

  @Test
  public void clearAndBackspaceRenderNonEmptyCenteredSymmetricGeometry() {
    Grid[] grids = {Grid.COMPACT, Grid.LARGE, Grid.LARGE};
    int[] widths = {360, 320, 200};
    int[] styles = {PadGlyph.STYLE_MIST, PadGlyph.STYLE_MINIMAL};

    for (int style : styles) {
      for (int g = 0; g < grids.length; g++) {
        Grid grid = grids[g];
        int widthDp = widths[g];
        for (int key : new int[] {9, 11}) {
          PadGlyph.Spec spec = PadGlyph.spec(key, style, grid, widthDp, false);
          assertEquals(key == 9 ? PadGlyph.Kind.CLEAR : PadGlyph.Kind.BACKSPACE, spec.kind);
          assertEquals("Action keys must not render Chinese text labels", "", spec.digit);
          assertTrue("Action keys must define vector strokes", spec.strokes.length >= 2);

          boolean[] px = rasterize(spec);
          int count = 0;
          int minX = spec.width, maxX = -1, minY = spec.height, maxY = -1;
          for (int y = 0; y < spec.height; y++) {
            for (int x = 0; x < spec.width; x++) {
              if (!px[y * spec.width + x]) continue;
              count++;
              if (x < minX) minX = x;
              if (x > maxX) maxX = x;
              if (y < minY) minY = y;
              if (y > maxY) maxY = y;
            }
          }

          float coverage = count / (float) (spec.width * spec.height);
          assertTrue("Rendered glyph must be non-empty, count=" + count, count > 40);
          assertTrue(
              "Geometric stroke coverage should stay airy, got " + coverage,
              coverage > 0.01f && coverage < 0.18f);

          // Must have generous margins and never clip canvas edges.
          assertTrue("Left margin too tight: " + minX, minX >= 10);
          assertTrue("Right margin too tight: " + maxX, maxX <= spec.width - 11);
          assertTrue("Top margin too tight: " + minY, minY >= 10);
          assertTrue("Bottom margin too tight: " + maxY, maxY <= spec.height - 11);

          // Optical bounding box center must match canvas center.
          float bboxCx = (minX + maxX + 1) / 2f;
          float bboxCy = (minY + maxY + 1) / 2f;
          assertEquals("Horizontal center mismatch", spec.width / 2f, bboxCx, 1.0f);
          assertEquals("Vertical center mismatch", spec.height / 2f, bboxCy, 1.0f);

          // Exact vertical symmetry for both Clear (X) and Backspace (pentagon + X).
          for (int y = 0; y < spec.height; y++) {
            int my = spec.height - 1 - y;
            for (int x = 0; x < spec.width; x++) {
              assertEquals(
                  "Vertical symmetry failed at (" + x + "," + y + ") for key " + key,
                  px[y * spec.width + x],
                  px[my * spec.width + x]);
            }
          }

          // Clear (X) must also be strictly horizontally symmetric.
          if (key == 9) {
            for (int y = 0; y < spec.height; y++) {
              for (int x = 0; x < spec.width; x++) {
                int mx = spec.width - 1 - x;
                assertEquals(
                    "Horizontal symmetry failed at (" + x + "," + y + ") for clear",
                    px[y * spec.width + x],
                    px[y * spec.width + mx]);
              }
            }
          } else {
            // Backspace pentagon tapers on the left: pixel column at minX is narrower than right wall.
            int leftSpan = 0, rightSpan = 0;
            int rightProbe = maxX - 1;
            for (int y = 0; y < spec.height; y++) {
              if (px[y * spec.width + minX]) leftSpan++;
              if (px[y * spec.width + rightProbe]) rightSpan++;
            }
            assertTrue(
                "Backspace left tip (" + leftSpan + ") must be narrower than right edge (" + rightSpan + ")",
                leftSpan < rightSpan);
          }
        }
      }
    }
  }

  @Test
  public void contentDescriptionsKeepActionNamesAndReflectLetterMode() {
    assertEquals("清空", PadGlyph.contentDescription(9, false));
    assertEquals("清空", PadGlyph.contentDescription(9, true));
    assertEquals("退格", PadGlyph.contentDescription(11, false));
    assertEquals("退格", PadGlyph.contentDescription(11, true));
    assertEquals("2", PadGlyph.contentDescription(1, false));
    assertEquals("2 ABC", PadGlyph.contentDescription(1, true));
    assertEquals("1", PadGlyph.contentDescription(0, true));
    assertEquals("0", PadGlyph.contentDescription(10, true));
  }

  @Test
  public void keysAlphaClampsTranslucentBoundsCorrectly() {
    assertTrue(
        "Default opacity should sit in recommended 68..75 range",
        PadGlyph.DEFAULT_KEYS_ALPHA >= 68 && PadGlyph.DEFAULT_KEYS_ALPHA <= 75);
    assertEquals(20, PadGlyph.clampKeysAlpha(-50));
    assertEquals(20, PadGlyph.clampKeysAlpha(0));
    assertEquals(20, PadGlyph.clampKeysAlpha(19));
    assertEquals(20, PadGlyph.clampKeysAlpha(20));
    assertEquals(72, PadGlyph.clampKeysAlpha(72));
    assertEquals(100, PadGlyph.clampKeysAlpha(100));
    assertEquals(100, PadGlyph.clampKeysAlpha(150));

    assertEquals(51, PadGlyph.alphaByte(0));
    assertEquals(51, PadGlyph.alphaByte(20));
    assertEquals(184, PadGlyph.alphaByte(72));
    assertEquals(255, PadGlyph.alphaByte(100));
    assertEquals(255, PadGlyph.alphaByte(200));

    int prev = 0;
    for (int p = -10; p <= 120; p++) {
      int next = PadGlyph.alphaByte(p);
      assertTrue("alphaByte must be monotonic at " + p, next >= prev);
      prev = next;
    }
  }
}
