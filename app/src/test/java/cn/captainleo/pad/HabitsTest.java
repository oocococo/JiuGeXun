package cn.captainleo.pad;

import static cn.captainleo.pad.Habits.HOUR;
import static org.junit.Assert.*;

import java.time.*;
import java.util.*;
import org.junit.Test;

public class HabitsTest {
  private final Habits habits = new Habits();
  private static final long NOW = Instant.parse("2026-12-18T08:00:00Z").toEpochMilli();

  private List<String> rank() {
    return habits.rank(NOW, ZoneOffset.UTC, Collections.emptyList());
  }

  @Test
  public void sameAppPageTransitionsAndBriefBouncesAreNotLaunches() {
    habits.enter("A", NOW, true);
    habits.enter("A", NOW + 15000, true);
    habits.enter("home", NOW + 17000, false);
    habits.enter("A", NOW + 18000, true);
    habits.enter("home", NOW + 20000, false);
    habits.enter("A", NOW + 21000, true);
    assertEquals(Collections.singletonMap("A", 2), habits.hours.get(NOW / HOUR));
  }

  @Test
  public void frequentAppBeatsSingleRecentVisit() {
    habits.enter("A", NOW - 60000, true);
    habits.enter("B", NOW - 30000, true);
    habits.enter("A", NOW - 25000, true);
    habits.enter("B", NOW - 10000, true);
    habits.enter("A", NOW - 5000, true);
    habits.enter("C", NOW, true);
    assertEquals("A", rank().get(0));
  }

  @Test
  public void sameHourYesterdayCanOutrankDifferentHourLastNight() {
    habits.enter("A", NOW - 24 * HOUR, true);
    habits.enter("B", NOW - 12 * HOUR, true);
    assertEquals("A", rank().get(0));
  }

  @Test
  public void weekdayPreferenceBreaksCloseScores() {
    long monday = Instant.parse("2026-12-21T08:00:00Z").toEpochMilli();
    habits.enter("work", monday - 72 * HOUR, true);
    habits.enter("home", monday - 72 * HOUR + 10000, false);
    habits.enter("work", monday - 72 * HOUR + 20000, true);
    habits.enter("leisure", monday - 48 * HOUR, true);
    assertEquals("work", habits.rank(monday, ZoneOffset.UTC, Collections.emptyList()).get(0));
  }

  @Test
  public void smallScoreChangesKeepThePreviousOrder() {
    habits.enter("B", NOW - 5000, true);
    habits.enter("A", NOW, true);
    List<String> prior = Arrays.asList("B", "A");
    assertEquals(prior, habits.rank(NOW, ZoneOffset.UTC, prior));
  }

  @Test
  public void expiresOldCountsAndForgetsUninstalledPackages() {
    habits.enter("old", NOW - 8 * 24 * HOUR, true);
    habits.enter("removed", NOW - HOUR, true);
    habits.enter("A", NOW, true);
    habits.trim(NOW, new HashSet<>(Arrays.asList("old", "A")));
    assertEquals(Collections.singletonList("A"), rank());
    assertEquals(1, habits.hours.size());
  }

  @Test
  public void everyCandidateHasExactlyOneSlotAcrossHorizontalPages() {
    for (int cols = 1; cols <= 6; cols++)
      for (int rows = 1; rows <= 3; rows++)
        for (int n = 0; n <= 100; n++) {
          int width = SmartGrid.width(n, cols, rows);
          Set<Integer> seen = new HashSet<>();
          for (int x = 0; x < width; x++)
            for (int y = 0; y < rows; y++) {
              int i = SmartGrid.index(x, y, cols, rows);
              if (i < n) assertTrue(seen.add(i));
            }
          assertEquals(n, seen.size());
        }
  }
}
