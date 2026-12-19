package cn.captainleo.pad;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.os.Build;
import android.os.Process;
import android.util.Log;
import java.time.ZoneId;
import java.util.*;
import org.json.*;

final class Usage {
  static boolean allowed(Context c) {
    return c.getSystemService(AppOpsManager.class)
            .unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName())
        == AppOpsManager.MODE_ALLOWED;
  }

  private static SharedPreferences store(Context c) {
    return c.getSharedPreferences("smart_usage", Context.MODE_PRIVATE);
  }

  static void clear(Context c) {
    store(c).edit().clear().apply();
  }

  static List<String> order(Context c) {
    String value = store(c).getString("order", "");
    return value.isEmpty() ? Collections.emptyList() : Arrays.asList(value.split(","));
  }

  static Map<String, Apps> launchable(Context c, List<Apps> apps) {
    Map<String, Apps> result = new HashMap<>();
    Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    ResolveInfo info =
        c.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
    String launcher = info == null ? "" : info.activityInfo.packageName;
    for (Apps app : apps) {
      String pkg = app.pkg();
      if (!pkg.equals(launcher) && !pkg.equals(c.getPackageName())) result.putIfAbsent(pkg, app);
    }
    return result;
  }

  private static Habits read(JSONObject saved) throws JSONException {
    Habits h = new Habits();
    h.front = saved.optString("front");
    JSONObject times = saved.getJSONObject("last");
    for (Iterator<String> it = times.keys(); it.hasNext(); ) {
      String s = it.next();
      h.last.put(s, times.getLong(s));
    }
    JSONObject all = saved.getJSONObject("hours");
    for (Iterator<String> it = all.keys(); it.hasNext(); ) {
      String key = it.next();
      JSONObject row = all.getJSONObject(key);
      Map<String, Integer> counts = new HashMap<>();
      for (Iterator<String> keys = row.keys(); keys.hasNext(); ) {
        String pkg = keys.next();
        counts.put(pkg, row.getInt(pkg));
      }
      h.hours.put(Long.parseLong(key), counts);
    }
    return h;
  }

  static List<String> update(Context c, Set<String> packages) {
    if (!allowed(c)) {
      clear(c);
      return Collections.emptyList();
    }
    SharedPreferences p = store(c);
    long end = System.currentTimeMillis(), start = p.getLong("until", 0);
    Habits h = new Habits();
    if (start > end || start < end - Habits.WINDOW) start = end - Habits.WINDOW;
    else
      try {
        h = read(new JSONObject(p.getString("counts", "")));
      } catch (JSONException | NumberFormatException ignored) {
        start = end - Habits.WINDOW;
      }
    try {
      UsageStatsManager manager = c.getSystemService(UsageStatsManager.class);
      UsageEvents events =
          Build.VERSION.SDK_INT >= 35
              ? manager.queryEvents(
                  new UsageEventsQuery.Builder(start, end)
                      .setEventTypes(
                          UsageEvents.Event.ACTIVITY_RESUMED,
                          UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                          UsageEvents.Event.DEVICE_STARTUP)
                      .build())
              : manager.queryEvents(start, end);
      if (events == null) return order(c);
      UsageEvents.Event e = new UsageEvents.Event();
      while (events.getNextEvent(e)) {
        int type = e.getEventType();
        if (type == UsageEvents.Event.SCREEN_NON_INTERACTIVE
            || type == UsageEvents.Event.DEVICE_STARTUP) h.front = "";
        if (type != UsageEvents.Event.ACTIVITY_RESUMED || e.getPackageName() == null) continue;
        String name = e.getPackageName();
        h.enter(name, e.getTimeStamp(), packages.contains(name));
      }
      h.trim(end, packages);
      List<String> ranking = h.rank(end, ZoneId.systemDefault(), order(c));
      JSONObject hours = new JSONObject();
      for (Map.Entry<Long, Map<String, Integer>> row : h.hours.entrySet())
        hours.put(Long.toString(row.getKey()), new JSONObject(row.getValue()));
      JSONObject saved =
          new JSONObject()
              .put("hours", hours)
              .put("last", new JSONObject(h.last))
              .put("front", packages.contains(h.front) ? h.front : "");
      if (!allowed(c)) {
        clear(c);
        return Collections.emptyList();
      }
      p.edit()
          .putString("counts", saved.toString())
          .putLong("until", end)
          .putString("order", String.join(",", ranking))
          .apply();
      return ranking;
    } catch (JSONException | RuntimeException error) {
      Log.w("Smart", "Could not refresh usage counts", error);
      return order(c);
    }
  }
}
