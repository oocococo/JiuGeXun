package cn.captainleo.pad;

import java.time.*;
import java.util.*;

/** Foreground sessions, aggregated by hour. No activity names or individual events are stored. */
final class Habits {
  static final long HOUR = 3600000L, WINDOW = 7 * 24 * HOUR;
  final Map<Long, Map<String, Integer>> hours = new TreeMap<>();
  final Map<String, Long> last = new HashMap<>();
  String front = "";

  void enter(String pkg, long time, boolean eligible) {
    if (front.equals(pkg)) return;
    front = pkg;
    if (!eligible) return;
    Long previous = last.get(pkg);
    if (previous != null && time - previous < 10000) return;
    last.put(pkg, time);
    hours.computeIfAbsent(time / HOUR, k -> new HashMap<>()).merge(pkg, 1, Integer::sum);
  }

  void trim(long now, Set<String> installed) {
    long since = now - WINDOW;
    last.entrySet().removeIf(e -> e.getValue() < since || !installed.contains(e.getKey()));
    hours
        .entrySet()
        .removeIf(
            e -> {
              e.getValue().keySet().retainAll(last.keySet());
              return e.getKey() < since / HOUR || e.getValue().isEmpty();
            });
  }

  private static boolean weekend(ZonedDateTime t) {
    return t.getDayOfWeek().getValue() >= 6;
  }

  List<String> rank(long now, ZoneId zone, List<String> previous) {
    ZonedDateTime current = Instant.ofEpochMilli(now).atZone(zone);
    Map<String, Double> scores = new HashMap<>();
    hours.forEach(
        (hour, counts) -> {
          ZonedDateTime then = Instant.ofEpochMilli(hour * HOUR).atZone(zone);
          int gap = Math.abs(then.getHour() - current.getHour());
          int distance = Math.min(gap, 24 - gap);
          double context =
              (distance <= 1 ? 1.8 : distance <= 3 ? 1.25 : 1)
                  * (weekend(then) == weekend(current) ? 1.3 : 1);
          double decay = Math.pow(.5, (now / (double) HOUR - hour) / 48);
          counts.forEach(
              (pkg, n) -> scores.merge(pkg, Math.log1p(n) * context * decay, Double::sum));
        });
    last.forEach(
        (pkg, time) ->
            scores.merge(pkg, .6 * Math.pow(.5, (now - time) / (3.0 * HOUR)), Double::sum));
    List<String> order = new ArrayList<>(scores.keySet());
    order.sort(Comparator.<String>comparingDouble(scores::get).reversed().thenComparing(s -> s));
    // Preserve order within a small score band, using a fixed leader to keep the sort transitive.
    Map<String, Integer> old = new HashMap<>();
    for (int i = 0; i < previous.size(); i++) old.put(previous.get(i), i);
    for (int i = 0; i < order.size(); ) {
      int j = i + 1;
      double threshold = scores.get(order.get(i)) * .88;
      while (j < order.size() && scores.get(order.get(j)) >= threshold) j++;
      order
          .subList(i, j)
          .sort(Comparator.comparingInt(s -> old.getOrDefault(s, Integer.MAX_VALUE)));
      i = j;
    }
    return order;
  }
}
