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

  private static Bitmap glyph(int i, int style, Grid grid, int widthDp) {
    boolean compact = grid == Grid.COMPACT;
    boolean stacked = !compact && widthDp > 0 && widthDp < 245;
    Bitmap b =
        Bitmap.createBitmap(stacked ? 160 : 240, stacked ? 132 : 110, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(b);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setTextAlign(Paint.Align.CENTER);
    int[] inks = {Color.WHITE, 0xff353326, 0xffe8e2ff, Color.WHITE};
    p.setColor(inks[style]);
    if (style == 0 || style == 3) p.setShadowLayer(4, 0, 1, 0x88000000);
    boolean small = i == 9 || i == 11;
    p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    if (stacked) {
      boolean hasLetters = !LETTERS[i].isEmpty();
      p.setTextSize(small ? 50 : 70);
      canvas.drawText(LABELS[i], 80, (hasLetters ? 44 : 66) - (p.ascent() + p.descent()) / 2, p);
      if (hasLetters) {
        p.setTextSize(36);
        canvas.drawText(LETTERS[i], 80, 96 - (p.ascent() + p.descent()) / 2, p);
      }
      return b;
    }
    p.setTextSize(small ? (compact ? 50 : 32) : (compact ? 68 : 56));
    canvas.drawText(
        LABELS[i],
        LETTERS[i].isEmpty() ? 120 : (compact ? 55 : 79),
        55 - (p.ascent() + p.descent()) / 2,
        p);
    p.setTextSize(compact ? 39 : 24);
    canvas.drawText(LETTERS[i], compact ? 149 : 153, 55 - (p.ascent() + p.descent()) / 2, p);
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
    RemoteViews r =
        new RemoteViews(
            c.getPackageName(), grid == Grid.COMPACT ? R.layout.pad_compact : R.layout.pad);
    r.setImageViewBitmap(R.id.bg, background(c));
    r.setImageViewBitmap(R.id.skin, keyboard(p.getInt("style", 0), grid));
    r.setInt(R.id.bg, "setImageAlpha", backgroundAlpha(c));
    r.setInt(R.id.skin, "setImageAlpha", p.getInt("keysAlpha", 100) * 255 / 100);
    for (int i = 0; i < 12; i++) {
      r.setImageViewBitmap(KEYS[i], glyph(i, p.getInt("style", 0), grid, widthDp));
      r.setInt(KEYS[i], "setImageAlpha", p.getInt("keysAlpha", 100) * 255 / 100);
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
      r.setContentDescription(KEYS[i], LABELS[i] + " " + LETTERS[i]);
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
