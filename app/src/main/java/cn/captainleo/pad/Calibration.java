package cn.captainleo.pad;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.widget.Toast;
import java.util.HashMap;
import java.util.Map;

/** Per-widget launcher measurements. Test presses on the overlay never enter this history. */
final class Calibration {
  private static final long GUIDE_MS = 60000;
  private static final Map<Integer, History> samples = new HashMap<>();

  private static final class History {
    final String scope;
    final KeySpacing.Observations observations = new KeySpacing.Observations();
    KeySpacing.Cell backspace;
    long started;

    History(String scope) {
      this.scope = scope;
    }
  }

  private static SharedPreferences store(Context context, int id) {
    return context.getSharedPreferences("spacing-" + id, Context.MODE_PRIVATE);
  }

  static void missing(Context context, int id, int key) {
    History history = samples.remove(id);
    if (key == 11 || (history != null && history.backspace != null))
      Toast.makeText(context, "桌面没有提供挂件位置，无法校准。请重新添加挂件后再试。", Toast.LENGTH_LONG).show();
  }

  static void forget(Context context, int id) {
    samples.remove(id);
    store(context, id).edit().clear().apply();
  }

  final Grid grid;
  final KeySpacing.Cell cell;
  final String scope;
  final int id;
  final SharedPreferences saved;
  final boolean guided;
  final boolean whole;
  final KeySpacing spacing;

  private Calibration(
      Context context,
      int id,
      Grid grid,
      String scope,
      KeySpacing.Cell cell,
      KeySpacing.Cell first) {
    this.id = id;
    this.scope = scope;
    this.cell = cell;
    this.grid = grid;
    saved = store(context, id);
    guided = first != null;
    whole = guided && first.left == cell.left && first.top == cell.top;
    if (guided) {
      spacing = whole ? KeySpacing.host(cell) : KeySpacing.guided(grid, first, cell);
    } else if (scope.equals(saved.getString("scope", null))
        && Math.abs(saved.getInt("cellW", 0) - cell.width) <= 1
        && Math.abs(saved.getInt("cellH", 0) - cell.height) <= 1) {
      spacing =
          new KeySpacing(
              saved.getInt("width", 0),
              saved.getInt("height", 0),
              saved.getBoolean("whole", false),
              saved.getInt("dx", 0),
              saved.getInt("dy", 0));
    } else {
      spacing = samples.get(id).observations.add(grid, cell, SystemClock.elapsedRealtime());
      if (spacing != null) save(spacing);
    }
  }

  void save(KeySpacing value) {
    saved
        .edit()
        .putString("scope", scope)
        .putInt("cellW", cell.width)
        .putInt("cellH", cell.height)
        .putInt("width", value.width)
        .putInt("height", value.height)
        .putBoolean("whole", value.whole)
        .putInt("dx", value.dx)
        .putInt("dy", value.dy)
        .apply();
    samples.remove(id);
    Pad.recent.forget(id);
  }

  static Calibration observe(
      Context context, int id, Grid grid, String scope, KeySpacing.Cell cell) {
    long now = SystemClock.elapsedRealtime();
    History history = samples.get(id);
    if (history == null || !scope.equals(history.scope)) {
      history = new History(scope);
      samples.put(id, history);
    }
    if (cell.key == 11) {
      history.backspace = cell;
      history.started = now;
      Toast.makeText(context, "校准按键？请在 1 分钟内点同一挂件上的 4。点清空可取消。", Toast.LENGTH_LONG).show();
      return null;
    }
    KeySpacing.Cell first = history.backspace;
    history.backspace = null;
    if (first != null && (cell.key != 3 || now - history.started > GUIDE_MS)) {
      Toast.makeText(
              context,
              cell.key == 3 ? "校准已超时。退出搜索后，重新点退格、4。" : "已取消校准，原来的设置没有改变。",
              Toast.LENGTH_LONG)
          .show();
      first = null;
    }
    if (cell.key == 9) return null;
    return new Calibration(context, id, grid, scope, cell, first);
  }
}
