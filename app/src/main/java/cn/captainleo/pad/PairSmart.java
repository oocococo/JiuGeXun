package cn.captainleo.pad;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.widget.RemoteViews;
import android.widget.Toast;

/** The launcher supplies this widget's screen rectangle when its pairing surface is tapped. */
public class PairSmart extends Activity {
  static final String PAIR = "pairUntil",
      PAD = "linkedPad",
      SMART = "linkedSmart",
      AREA = "smartArea",
      MARKED = "smartMeasured",
      SCALE = "smartHostScale",
      MANUAL = "pairManual",
      SCOPE = "smartDisplay";

  static boolean waiting(Context c) {
    long left = Pad.prefs(c).getLong(PAIR, 0) - System.currentTimeMillis();
    return left > 0 && left <= 90000;
  }

  static boolean picking(Context c) {
    return waiting(c) && Pad.prefs(c).getInt(SMART, 0) == 0;
  }

  static void reset(Context c) {
    Pad.prefs(c)
        .edit()
        .remove(PAIR)
        .remove(PAD)
        .remove(SMART)
        .remove(AREA)
        .remove(MARKED)
        .remove(SCALE)
        .remove(MANUAL)
        .remove(SCOPE)
        .apply();
  }

  static void forget(Context c, String kind, int id) {
    if (Pad.prefs(c).getInt(kind, 0) == id) reset(c);
  }

  static void begin(Context c, boolean manual) {
    reset(c);
    Pad.prefs(c)
        .edit()
        .putBoolean(MANUAL, manual)
        .putLong(PAIR, System.currentTimeMillis() + 90000)
        .apply();
    Smart.refresh(c);
    Context app = c.getApplicationContext();
    new Handler(Looper.getMainLooper())
        .postDelayed(
            () -> {
              if (!waiting(app) && Pad.prefs(app).contains(PAIR)) {
                reset(app);
                Smart.refresh(app);
              }
            },
            90500);
  }

  private static String scope(Context c) {
    DisplayMetrics m = new DisplayMetrics();
    android.view.Display d =
        c.getSystemService(android.view.WindowManager.class).getDefaultDisplay();
    // Two activities can have different status/navigation bar insets on one display.
    d.getRealMetrics(m);
    return d.getDisplayId()
        + "/"
        + d.getRotation()
        + "/"
        + m.widthPixels
        + "/"
        + m.heightPixels
        + "/"
        + m.densityDpi;
  }

  static float markerScale(Context c, Intent intent) {
    Bundle markers = intent.getBundleExtra(RemoteViews.EXTRA_SHARED_ELEMENT_BOUNDS);
    if (markers == null) return 0;
    Rect origin = markers.getParcelable(Pad.ORIGIN);
    Rect point = markers.getParcelable(Pad.SCALE);
    if (origin == null || point == null || origin.isEmpty() || point.isEmpty()) return 0;
    return PairBounds.measuredScale(
        point.left - origin.left,
        point.top - origin.top,
        c.getResources().getDimensionPixelSize(R.dimen.scale_dx),
        c.getResources().getDimensionPixelSize(R.dimen.scale_dy));
  }

  static Rect pairedArea(Context c, int id) {
    SharedPreferences p = Pad.prefs(c);
    if (id <= 0
        || id != p.getInt(SMART, 0)
        || p.getInt(PAD, 0) <= 0
        || !scope(c).equals(p.getString(SCOPE, ""))) return null;
    Rect bounds = Rect.unflattenFromString(p.getString(AREA, ""));
    return bounds == null || bounds.isEmpty() ? null : bounds;
  }

  @Override
  public void onCreate(Bundle saved) {
    super.onCreate(saved);
    int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0);
    String message;
    if (!picking(this) || id <= 0) message = "配对已结束，请从九格寻的「常用」重新开始";
    else {
      Rect area = Search.markerBounds(getIntent());
      boolean measured = area != null && area.width() >= 48 && area.height() >= 32;
      float scale = markerScale(this, getIntent());
      Rect click = getIntent().getSourceBounds();
      if (scale == 0 && measured && click != null) {
        scale =
            PairBounds.measuredScale(area.width(), area.height(), click.width(), click.height());
        // Equal bounds can also mean the host returned screen dimensions for both.
        if (scale == 1) scale = 0;
      }
      if (!measured) area = click;
      Pad.prefs(this)
          .edit()
          .putInt(SMART, id)
          .putString(AREA, area == null ? null : area.flattenToString())
          .putBoolean(MARKED, measured)
          .putFloat(SCALE, scale)
          .putString(SCOPE, scope(this))
          .apply();
      message = "现在点同一桌面上九格寻键盘的任意数字";
    }
    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    Smart.refresh(this);
    finish();
  }

  static boolean selected(Context c) {
    return waiting(c) && Pad.prefs(c).getInt(SMART, 0) > 0;
  }

  static void save(Activity c, int pad, Anchor result, int[] origin) {
    int x = result.x + origin[0], y = result.y + origin[1];
    Pad.prefs(c)
        .edit()
        .putInt(PAD, pad)
        .remove(PAIR)
        .remove(MANUAL)
        .putString(AREA, new Rect(x, y, x + result.width, y + result.height).flattenToString())
        .putString(SCOPE, scope(c))
        .putBoolean(MARKED, true)
        .apply();
    Smart.refresh(c);
    Toast.makeText(c, "联动已开启", Toast.LENGTH_SHORT).show();
  }

  static Anchor target(
      Search c, int pad, Anchor keys, int[] origin, int width, int height, Grid grid, Rect key) {
    if (pad <= 0) return null;
    SharedPreferences p = Pad.prefs(c);
    boolean pairing = selected(c);
    if (!pairing && p.getInt(PAD, 0) != pad) return null;
    if (pairing && p.getBoolean(MANUAL, false)) return null;
    String display = scope(c);
    String old = p.getString(SCOPE, "");
    // 0.15 stored the app viewport height, excluding some system bars.
    String[] before = old.split("/"), now = display.split("/");
    boolean legacy =
        !p.contains(MARKED)
            && before.length == 5
            && before[0].equals(now[0])
            && before[1].equals(now[1])
            && before[2].equals(now[2])
            && before[4].equals(now[4]);
    if (!display.equals(old) && !legacy) {
      if (!pairing) Toast.makeText(c, "屏幕方向或尺寸已变化，请转回原方向或重新配对", Toast.LENGTH_SHORT).show();
      return null;
    }
    Rect raw = Rect.unflattenFromString(p.getString(AREA, ""));
    if (raw == null || raw.isEmpty()) return null;
    Anchor source =
        new Anchor(raw.left - origin[0], raw.top - origin[1], raw.width(), raw.height());
    Anchor measured = source;
    if (pairing && !p.getBoolean(MARKED, false) && key != null)
      measured = PairBounds.scaled(source, keys, grid, key.width(), key.height());
    Anchor result = PairBounds.fit(measured, keys, width, height, c.dp(12), c.dp(28));
    if (result == null && measured != source)
      result = PairBounds.fit(source, keys, width, height, c.dp(12), c.dp(28));
    if (result != null && pairing) save(c, pad, result, origin);
    if (result == null && !pairing)
      Toast.makeText(c, "常用挂件的位置已失效，请在「常用」中重新配对", Toast.LENGTH_SHORT).show();
    return result;
  }
}
