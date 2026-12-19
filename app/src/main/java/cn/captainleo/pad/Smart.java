package cn.captainleo.pad;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;
import java.util.function.Consumer;

/**
 * Smart launcher tiles remain in the host. During a linked search only the tile layer is hidden.
 */
public class Smart extends AppWidgetProvider {
  private static final Handler main = new Handler(Looper.getMainLooper());
  private static int hidden;
  private static AppOpsManager.OnOpChangedListener permissions;

  private static void watchUsage(Context app) {
    if (permissions != null) return;
    permissions =
        (op, pkg) ->
            main.post(
                () -> {
                  if (!Usage.allowed(app)) Usage.clear(app);
                  refresh(app);
                });
    app.getSystemService(AppOpsManager.class)
        .startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, app.getPackageName(), permissions);
  }

  private static volatile int generation;

  static int[] ids(Context c, Class<?> provider) {
    return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, provider));
  }

  static void cover(Context c, int id, boolean searching) {
    if (id <= 0 || (!searching && hidden != id) || (searching && hidden == id)) return;
    if (searching && hidden != 0) cover(c, hidden, false);
    hidden = searching ? id : 0;
    RemoteViews change = new RemoteViews(c.getPackageName(), R.layout.smart);
    change.setViewVisibility(R.id.smart_content, searching ? View.INVISIBLE : View.VISIBLE);
    AppWidgetManager.getInstance(c).partiallyUpdateAppWidget(id, change);
  }

  static boolean light(Context c) {
    SharedPreferences p = Pad.prefs(c);
    return !p.getBoolean("image", false) && Color.luminance(p.getInt("color", Pad.BASE)) > .38f;
  }

  static Point hostSize(Context app, int id) {
    boolean wide =
        app.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    Bundle options = AppWidgetManager.getInstance(app).getAppWidgetOptions(id);
    int w =
        options.getInt(
            wide
                ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            270);
    int h =
        options.getInt(
            wide
                ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
            150);
    return new Point(w, h);
  }

  static SmartGrid grid(Context c, int w, int h, Rect area) {
    float density = c.getResources().getDisplayMetrics().density;
    return new SmartGrid(
        w,
        h,
        area == null ? w : Math.round(area.width() / density),
        area == null ? h : Math.round(area.height() / density),
        Pad.prefs(c).getBoolean("smartLabels", true),
        IconStyle.size(c));
  }

  static RemoteViews views(Context c, int id, int w, int h, List<Apps> ranked) {
    String pkg = c.getPackageName();
    RemoteViews result = new RemoteViews(pkg, R.layout.smart);
    result.setImageViewBitmap(R.id.bg, Pad.background(c));
    result.setInt(R.id.bg, "setImageAlpha", Pad.backgroundAlpha(c));
    result.removeAllViews(R.id.smart_grid);
    boolean pick = id > 0 && PairSmart.picking(c);
    boolean allowed = Usage.allowed(c);
    int color = light(c) ? 0xff102f2c : Color.WHITE;
    boolean hint = pick || !allowed || ranked.isEmpty();
    result.setViewVisibility(R.id.smart_hint, hint ? View.VISIBLE : View.GONE);
    Intent settings =
        new Intent(c, Main.class)
            .putExtra("smart", true)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent open =
        PendingIntent.getActivity(
            c, 100, settings, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    result.setOnClickPendingIntent(R.id.bg, open);
    if (hint) {
      String title = pick ? "点这里选择常用挂件" : !allowed ? "点此开启使用情况访问权限" : "打开几个应用后，点此刷新推荐";
      result.setTextViewText(R.id.smart_hint, title);
      result.setTextColor(R.id.smart_hint, color);
      if (pick) {
        Intent select =
            new Intent(c, PairSmart.class)
                .setIdentifier("smart-" + id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        int mutable = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
        open =
            PendingIntent.getActivity(c, id, select, mutable | PendingIntent.FLAG_UPDATE_CURRENT);
        result.setOnClickResponse(
            R.id.smart_hint,
            RemoteViews.RemoteResponse.fromPendingIntent(open)
                .addSharedElement(R.id.smart_start, Pad.ORIGIN)
                .addSharedElement(R.id.smart_end, Pad.END)
                .addSharedElement(R.id.scale_point, Pad.SCALE));
      } else result.setOnClickPendingIntent(R.id.smart_hint, open);
      return result;
    }

    SmartGrid grid = grid(c, w, h, PairSmart.pairedArea(c, id));
    int cols = grid.cols, rows = grid.rows;
    for (int y = 0; y < rows; y++) {
      RemoteViews row = new RemoteViews(pkg, R.layout.smart_row);
      for (int x = 0; x < cols; x++) {
        int i = y * cols + x;
        RemoteViews cell = new RemoteViews(pkg, R.layout.smart_item);
        if (i < ranked.size()) {
          Apps app = ranked.get(i);
          cell.setImageViewBitmap(R.id.smart_icon, app.icon(c, grid.iconDp));
          cell.setViewVisibility(R.id.smart_label, grid.names ? View.VISIBLE : View.GONE);
          cell.setTextViewText(R.id.smart_label, app.label);
          cell.setTextColor(R.id.smart_label, color);
          cell.setContentDescription(R.id.smart_item, app.label);
          cell.setOnClickPendingIntent(
              R.id.smart_item,
              PendingIntent.getActivity(c, 0, app.intent(), PendingIntent.FLAG_IMMUTABLE));
        } else cell.setViewVisibility(R.id.smart_item, View.INVISIBLE);
        row.addView(R.id.smart_row, cell);
      }
      result.addView(R.id.smart_grid, row);
    }
    return result;
  }

  static void refresh(Context context) {
    refresh(context, null, null);
  }

  static void refresh(Context context, Consumer<List<Apps>> preview) {
    refresh(context, preview, null);
  }

  private static void refresh(Context context, Consumer<List<Apps>> preview, Runnable done) {
    Context app = context.getApplicationContext();
    int[] ids = ids(app, Smart.class);
    if (ids.length == 0 && preview == null) {
      if (done != null) done.run();
      return;
    }
    if (ids.length > 0) watchUsage(app);
    int ticket = ++generation;
    Consumer<List<Apps>> ready =
        new Consumer<List<Apps>>() {
          @Override
          public void accept(List<Apps> apps) {
            AppIndex.remove(this);
            Apps.worker.execute(
                () -> {
                  try {
                    Map<String, Apps> byPackage = Usage.launchable(app, apps);
                    List<Apps> ranked = new ArrayList<>();
                    for (String name : Usage.update(app, byPackage.keySet())) {
                      Apps a = byPackage.get(name);
                      if (a != null) ranked.add(a);
                    }
                    if (preview != null) main.post(() -> preview.accept(ranked));
                    if (ticket == generation) publish(app, ids, ticket, ranked);
                  } finally {
                    if (done != null) main.post(done);
                  }
                });
          }
        };
    List<Apps> current = AppIndex.watch(app, ready);
    if (current != null) ready.accept(current);
  }

  private static void publish(Context app, int[] ids, int ticket, List<Apps> ranked) {
    AppWidgetManager manager = AppWidgetManager.getInstance(app);
    for (int id : ids) {
      Point size = hostSize(app, id);
      RemoteViews v = views(app, id, size.x, size.y, ranked);
      main.post(
          () -> {
            if (ticket != generation) return;
            v.setViewVisibility(R.id.smart_content, hidden == id ? View.INVISIBLE : View.VISIBLE);
            manager.updateAppWidget(id, v);
          });
    }
  }

  @Override
  public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
    PendingResult result = goAsync();
    refresh(c, null, result::finish);
  }

  @Override
  public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
    PairSmart.forget(c, PairSmart.SMART, id);
    onUpdate(c, m, new int[] {id});
  }

  @Override
  public void onDeleted(Context c, int[] ids) {
    for (int id : ids) PairSmart.forget(c, PairSmart.SMART, id);
  }

  @Override
  public void onDisabled(Context c) {
    if (permissions != null) {
      c.getSystemService(AppOpsManager.class).stopWatchingMode(permissions);
      permissions = null;
    }
    generation++;
    Context app = c.getApplicationContext();
    Apps.worker.execute(() -> Usage.clear(app));
  }
}
