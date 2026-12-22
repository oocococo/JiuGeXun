package cn.captainleo.pad;

/**
 * Pure-Java layout, typography, opacity, and vector geometry specification for keypad keys.
 * Consumed directly by {@link Pad} for Android Canvas rendering and verified by JVM unit tests.
 */
final class PadGlyph {
  static final String PREF_SHOW_LETTERS = "showLetters";
  static final String PREF_KEYS_ALPHA = "keysAlpha";
  static final boolean DEFAULT_SHOW_LETTERS = true;
  static final int MIN_KEYS_ALPHA = 20;
  static final int MAX_KEYS_ALPHA = 100;
  static final int DEFAULT_KEYS_ALPHA = 72;

  static final int STYLE_MIST = 0;
  static final int STYLE_CREAM = 1;
  static final int STYLE_NIGHT = 2;
  static final int STYLE_MINIMAL = 3;

  private static final int[] INKS = {0xffffffff, 0xff353326, 0xffe8e2ff, 0xffffffff};

  enum Kind {
    DIGIT,
    CLEAR,
    BACKSPACE
  }

  static final class Stroke {
    final float[] xs;
    final float[] ys;
    final boolean closed;
    final float width;

    Stroke(float[] xs, float[] ys, boolean closed, float width) {
      this.xs = xs;
      this.ys = ys;
      this.closed = closed;
      this.width = width;
    }
  }

  static final class Spec {
    final Kind kind;
    final int width;
    final int height;
    final int color;
    final boolean hasShadow;
    final float shadowRadius;
    final float shadowDy;
    final int shadowColor;
    final String fontFamily;
    final int fontWeight;
    final String digit;
    final float digitSize;
    final float digitX;
    final float digitY;
    final String letters;
    final float lettersSize;
    final float lettersX;
    final float lettersY;
    final float lettersSpacing;
    final int lettersAlpha;
    final Stroke[] strokes;

    Spec(
        Kind kind,
        int width,
        int height,
        int color,
        boolean hasShadow,
        float shadowRadius,
        float shadowDy,
        int shadowColor,
        String fontFamily,
        int fontWeight,
        String digit,
        float digitSize,
        float digitX,
        float digitY,
        String letters,
        float lettersSize,
        float lettersX,
        float lettersY,
        float lettersSpacing,
        int lettersAlpha,
        Stroke[] strokes) {
      this.kind = kind;
      this.width = width;
      this.height = height;
      this.color = color;
      this.hasShadow = hasShadow;
      this.shadowRadius = shadowRadius;
      this.shadowDy = shadowDy;
      this.shadowColor = shadowColor;
      this.fontFamily = fontFamily;
      this.fontWeight = fontWeight;
      this.digit = digit;
      this.digitSize = digitSize;
      this.digitX = digitX;
      this.digitY = digitY;
      this.letters = letters;
      this.lettersSize = lettersSize;
      this.lettersX = lettersX;
      this.lettersY = lettersY;
      this.lettersSpacing = lettersSpacing;
      this.lettersAlpha = lettersAlpha;
      this.strokes = strokes;
    }
  }

  static int clampStyle(int style) {
    return style >= 0 && style < INKS.length ? style : STYLE_MIST;
  }

  static int clampKeysAlpha(int percent) {
    return Math.max(MIN_KEYS_ALPHA, Math.min(MAX_KEYS_ALPHA, percent));
  }

  static int alphaByte(int percent) {
    return Math.round(clampKeysAlpha(percent) * 255f / 100f);
  }

  static String contentDescription(int key, boolean showLetters) {
    if (key < 0 || key >= Pad.LABELS.length) return "";
    String label = Pad.LABELS[key];
    String letters = showLetters ? Pad.LETTERS[key] : "";
    return letters.isEmpty() ? label : label + " " + letters;
  }

  static Spec spec(int key, int style, Grid grid, int widthDp, boolean showLetters) {
    int s = clampStyle(style);
    boolean compact = grid == Grid.COMPACT;
    boolean stacked = !compact && widthDp > 0 && widthDp < 245;
    int width = stacked ? 160 : 240;
    int height = stacked ? 132 : 110;
    float cx = width / 2f;
    float cy = height / 2f;
    int ink = INKS[s];
    boolean hasShadow = s == STYLE_MIST || s == STYLE_MINIMAL;
    float shadowRadius = s == STYLE_MINIMAL ? 8f : 6f;
    float shadowDy = s == STYLE_MINIMAL ? 1.5f : 1f;
    int shadowColor = s == STYLE_MINIMAL ? 0x80000000 : 0x55000000;
    boolean lightWeight = s == STYLE_MINIMAL || !showLetters;
    String font = lightWeight ? "sans-serif-light" : "sans-serif";
    int fontWeight = lightWeight ? 350 : 400;

    if (key == 9 || key == 11) {
      Kind kind = key == 9 ? Kind.CLEAR : Kind.BACKSPACE;
      float box = stacked ? 64f : (compact ? 62f : 54f);
      float strokeUnits = lightWeight ? 1.78f : 1.90f;
      Stroke[] strokes =
          kind == Kind.CLEAR
              ? clearStrokes(cx, cy, box, strokeUnits)
              : backspaceStrokes(cx, cy, box, strokeUnits);
      return new Spec(
          kind,
          width,
          height,
          ink,
          hasShadow,
          shadowRadius,
          shadowDy,
          shadowColor,
          font,
          fontWeight,
          "",
          0f,
          cx,
          cy,
          "",
          0f,
          cx,
          cy,
          0f,
          0,
          strokes);
    }

    String digit = Pad.LABELS[key];
    String letters = showLetters ? Pad.LETTERS[key] : "";
    boolean hasLetters = !letters.isEmpty();
    int lettersAlpha = s == STYLE_CREAM ? 185 : 182;

    if (stacked) {
      float digitSize = hasLetters ? 60f : 66f;
      float digitY = hasLetters ? 48f : cy;
      float lettersSize = 24f;
      float lettersY = 95f;
      return new Spec(
          Kind.DIGIT,
          width,
          height,
          ink,
          hasShadow,
          shadowRadius,
          shadowDy,
          shadowColor,
          font,
          fontWeight,
          digit,
          digitSize,
          cx,
          digitY,
          letters,
          lettersSize,
          cx,
          lettersY,
          0.08f,
          lettersAlpha,
          new Stroke[0]);
    }

    float digitSize;
    if (!showLetters) {
      digitSize = compact ? 66f : 56f;
    } else {
      digitSize = compact ? 58f : 52f;
    }
    float digitX = hasLetters ? (compact ? 68f : 78f) : cx;
    float lettersSize = compact ? 24f : 20f;
    float lettersX = compact ? 152f : 154f;

    return new Spec(
        Kind.DIGIT,
        width,
        height,
        ink,
        hasShadow,
        shadowRadius,
        shadowDy,
        shadowColor,
        font,
        fontWeight,
        digit,
        digitSize,
        digitX,
        cy,
        letters,
        lettersSize,
        lettersX,
        cy,
        0.08f,
        lettersAlpha,
        new Stroke[0]);
  }

  private static Stroke[] clearStrokes(float cx, float cy, float box, float strokeUnits) {
    float scale = box / 24f;
    float sw = strokeUnits * scale;
    float lo = 5.6f, hi = 18.4f;
    return new Stroke[] {
      stroke(cx, cy, scale, false, sw, new float[] {lo, hi}, new float[] {lo, hi}),
      stroke(cx, cy, scale, false, sw, new float[] {hi, lo}, new float[] {lo, hi})
    };
  }

  private static Stroke[] backspaceStrokes(float cx, float cy, float box, float strokeUnits) {
    float scale = box / 24f;
    float sw = strokeUnits * scale;
    // Left-pointing pentagon with rounded right corners, centered optically at (12, 12).
    float[] outlineX = {
      2.8f, 8.5f, 19.1f, 20.15f, 20.92f, 21.2f, 21.2f, 20.92f, 20.15f, 19.1f, 8.5f
    };
    float[] outlineY = {
      12.0f, 5.4f, 5.4f, 5.68f, 6.45f, 7.5f, 16.5f, 17.55f, 18.32f, 18.6f, 18.6f
    };
    // Subtle internal cross centered in the rectangular body of the pentagon.
    float xLo = 12.05f, xHi = 17.15f;
    float yLo = 9.45f, yHi = 14.55f;
    return new Stroke[] {
      stroke(cx, cy, scale, true, sw, outlineX, outlineY),
      stroke(cx, cy, scale, false, sw * 0.94f, new float[] {xLo, xHi}, new float[] {yLo, yHi}),
      stroke(cx, cy, scale, false, sw * 0.94f, new float[] {xHi, xLo}, new float[] {yLo, yHi})
    };
  }

  private static Stroke stroke(
      float cx, float cy, float scale, boolean closed, float width, float[] vx, float[] vy) {
    float[] xs = new float[vx.length];
    float[] ys = new float[vy.length];
    for (int i = 0; i < vx.length; i++) {
      xs[i] = cx + (vx[i] - 12f) * scale;
      ys[i] = cy + (vy[i] - 12f) * scale;
    }
    return new Stroke(xs, ys, closed, width);
  }
}
