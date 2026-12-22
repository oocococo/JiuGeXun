package cn.captainleo.pad;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.widget.RemoteViews;
import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Pad extends AppWidgetProvider {
  static final int[] KEYS = {
    R.id.k0, R.id.k1, R.id.k2, R.id.k3, R.id.k4, R.id.k5, R.id.k6, R.id.k7, R.id.k8, R.id.k9,
    R.id.k10, R.id.k11
  };
  static final String[] LETTERS = {
    "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "", ""
  };
  static final String[] LABELS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "清空", "0", "退格"};
  static final String ORIGIN = "padOrigin", END = "padEnd", SCALE = "padScale";
  static final int BASE = 0xff133b36;
  private static final ExecutorService updates = Executors.newSingleThreadExecutor();

  static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("look", 0);
  }

  static File file(Context c, String key) {
    return new File(c.getFilesDir(), key + ".png");
  }

  static Bitmap background(Context c) {
    SharedPreferences p = prefs(c);
    Bitmap src =
        p.getBoolean("image", false) ? BitmapFactory.decodeFile(file(c, "bg").getPath()) : null;
    if (src != null) return src;
    Bitmap b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
    b.eraseColor(p.getInt("color", BASE));
    return b;
  }

  static boolean showLetters(Context c) {
    return prefs(c).getBoolean(PadGlyph.PREF_SHOW_LETTERS, PadGlyph.DEFAULT_SHOW_LETTERS);
  }

  static int keysAlphaPercent(Context c) {
    return PadGlyph.clampKeysAlpha(
        prefs(c).getInt(PadGlyph.PREF_KEYS_ALPHA, PadGlyph.DEFAULT_KEYS_ALPHA));
  }

  private static Bitmap glyph(int i, int style, Grid grid, int widthDp, boolean showLetters) {
    PadGlyph.Spec spec = PadGlyph.spec(i, style, grid, widthDp, showLetters);
    Bitmap b = Bitmap.createBitmap(spec.width, spec.height, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(b);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(spec.color);
    if (spec.hasShadow) p.setShadowLayer(spec.shadowRadius, 0, spec.shadowDy, spec.shadowColor);

    if (spec.kind != PadGlyph.Kind.DIGIT) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      for (PadGlyph.Stroke s : spec.strokes) {
        p.setStrokeWidth(s.width);
        Path path = new Path();
        path.moveTo(s.xs[0], s.ys[0]);
        for (int k = 1; k < s.xs.length; k++) path.lineTo(s.xs[k], s.ys[k]);
        if (s.closed) path.close();
        canvas.drawPath(path, p);
      }
      return b;
    }

    p.setTextAlign(Paint.Align.CENTER);
    p.setTypeface(Typeface.create(Typeface.SANS_SERIF, spec.fontWeight, false));
    p.setTextSize(spec.digitSize);
    canvas.drawText(spec.digit, spec.digitX, spec.digitY - (p.ascent() + p.descent()) / 2f, p);
    if (!spec.letters.isEmpty()) {
      p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
      p.setTextSize(spec.lettersSize);
      p.setLetterSpacing(spec.lettersSpacing);
      p.setAlpha(spec.lettersAlpha);
      canvas.drawText(
          spec.letters, spec.lettersX, spec.lettersY - (p.ascent() + p.descent()) / 2f, p);
    }
    return b;
  }

  static Bitmap keyboard(int style, Grid grid) {
    Bitmap b = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(b);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setTextAlign(Paint.Align.CENTER);
    int[] fills = {0x30ffffff, 0xe9fff8e8, 0xdc232633, 0};
    for (int i = 0; i < 12; i++) {
      float cellWidth = 600f / grid.columns, cellHeight = 400f / grid.keyRows;
      float x = (grid.column(i) + .5f) * cellWidth;
      float y = (grid.row(i) + .5f) * cellHeight;
      float dx = cellWidth / 2 - 7, dy = cellHeight / 2 - 7;
      p.setColor(fills[style]);
      int radius = style == 1 ? 42 : 22;
      canvas.drawRoundRect(x - dx, y - dy, x + dx, y + dy, radius, radius, p);
    }
    return b;
  }

  static int backgroundAlpha(Context c) {
    return prefs(c).getInt("bgAlpha", 100) * 255 / 100;
  }

  static final Anchor.Recent recent = new Anchor.Recent();

  static RemoteViews views(Context c, Grid grid, int widgetId) {
    return views(c, grid, widgetId, 0, 0);
  }

  private static RemoteViews views(Context c, Grid grid, int widgetId, int widthDp, int heightDp) {
    SharedPreferences p = prefs(c);
    int style = PadGlyph.clampStyle(p.getInt("style", 0));
    boolean showLetters = showLetters(c);
    int keysAlpha = PadGlyph.alphaByte(keysAlphaPercent(c));
    RemoteViews r =
        new RemoteViews(
            c.getPackageName(), grid == Grid.COMPACT ? R.layout.pad_compact : R.layout.pad);
    r.setImageViewBitmap(R.id.bg, background(c));
    r.setImageViewBitmap(R.id.skin, keyboard(style, grid));
    r.setInt(R.id.bg, "setImageAlpha", backgroundAlpha(c));
    r.setInt(R.id.skin, "setImageAlpha", keysAlpha);
    for (int i = 0; i < 12; i++) {
      r.setImageViewBitmap(KEYS[i], glyph(i, style, grid, widthDp, showLetters));
      r.setInt(KEYS[i], "setImageAlpha", keysAlpha);
      Intent intent =
          new Intent(c, Search.class)
              .setIdentifier("pad-" + widgetId)
              .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
              .putExtra("key", i)
              .putExtra("widthDp", widthDp)
              .putExtra("heightDp", heightDp)
              .putExtra("compact", grid == Grid.COMPACT)
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
      // Mutable so the host can attach both marker positions and the tapped cell bounds.
      int mutable = android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
      r.setOnClickResponse(
          KEYS[i],
          RemoteViews.RemoteResponse.fromPendingIntent(
                  PendingIntent.getActivity(
                      c,
                      (grid == Grid.COMPACT ? 30 : 10) + i,
                      intent,
                      mutable | PendingIntent.FLAG_UPDATE_CURRENT))
              .addSharedElement(R.id.pad_origin, ORIGIN)
              .addSharedElement(R.id.pad_end, END)
              .addSharedElement(R.id.scale_point, SCALE));
      r.setContentDescription(KEYS[i], PadGlyph.contentDescription(i, showLetters));
    }
    return r;
  }

  static void update(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    ComponentName provider = new ComponentName(c, Pad.class);
    int[] ids = m.getAppWidgetIds(provider);
    if (ids.length == 0) return;
    for (int id : ids) {
      android.os.Bundle options = m.getAppWidgetOptions(id);
      boolean landscape =
          c.getResources().getConfiguration().orientation
              == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
      int width =
          options.getInt(
              landscape
                  ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                  : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
      int height =
          options.getInt(
              landscape
                  ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                  : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
      Grid grid = Grid.select(width, height);
      m.updateAppWidget(id, views(c, grid, id, width, height));
    }
  }

  @Override
  public void onAppWidgetOptionsChanged(
      Context c, AppWidgetManager m, int id, android.os.Bundle options) {
    recent.forget(id);
    Calibration.forget(c, id);
    onUpdate(c, m, new int[] {id});
  }

  @Override
  public void onDeleted(Context c, int[] ids) {
    for (int id : ids) {
      PairSmart.forget(c, PairSmart.PAD, id);
      recent.forget(id);
      Calibration.forget(c, id);
    }
  }

  @Override
  public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
    PendingResult result = goAsync();
    AppIndex.warm(c);
    updates.execute(
        () -> {
          try {
            update(c);
          } finally {
            result.finish();
          }
        });
  }
}
