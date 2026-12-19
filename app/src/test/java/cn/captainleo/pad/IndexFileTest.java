package cn.captainleo.pad;

import static org.junit.Assert.*;

import java.io.*;
import java.util.*;
import org.junit.Test;

public class IndexFileTest {
  private final List<Apps> original =
      Arrays.asList(
          app("pkg/One", "微信 Go 10"), app("pkg/Two", "微信 Go 10"),
          app("pkg/Three", "Gemini"), app("other/App", "Go🚀Fast 23"));

  private Apps app(String id, String label) {
    return new Apps(id, label, new Match(label, s -> s.equals("微") ? "wēi" : "xìn"));
  }

  private byte[] snapshot() throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    new IndexFile(original, 3, 18, 1000).write(out, "zh-CN");
    return out.toByteArray();
  }

  private List<Apps> read(byte[] bytes) throws IOException {
    return IndexFile.read(new ByteArrayInputStream(bytes), "zh-CN").apps;
  }

  @Test
  public void restorePreservesTargetsBoundariesAndScoring() throws IOException {
    List<Apps> restored = read(snapshot());
    assertEquals(original.size(), restored.size());
    for (int i = 0; i < original.size(); i++) {
      Apps before = original.get(i), after = restored.get(i);
      assertEquals(before.id, after.id);
      assertEquals(before.label, after.label);
      assertEquals(before.match.digits, after.match.digits);
      assertArrayEquals(before.match.boundary, after.match.boundary);
      assertArrayEquals(before.match.literal, after.match.literal);
      for (String q :
          new String[] {"", "9", "99", "994610", "436464", "23", "0", "1", "99999", "463"})
        assertEquals(before.match.cost(q), after.match.cost(q));
    }
    assertThrows(UnsupportedOperationException.class, restored::clear);
  }

  @Test
  public void localeChangeRequiresNewLabels() throws IOException {
    byte[] bytes = snapshot();
    assertThrows(IOException.class, () -> IndexFile.read(new ByteArrayInputStream(bytes), "en-US"));
  }

  @Test
  public void partialOrDamagedCacheCanNeverBecomeAPartialList() throws IOException {
    byte[] bytes = snapshot();
    assertThrows(IOException.class, () -> read(Arrays.copyOf(bytes, bytes.length - 2)));
    assertThrows(IOException.class, () -> read(Arrays.copyOf(bytes, bytes.length + 1)));
    bytes[bytes.length - 1] ^= 1;
    assertThrows(IOException.class, () -> read(bytes));
    Arrays.fill(bytes, 0, 4, (byte) 127);
    assertThrows(IOException.class, () -> read(bytes));
  }

  @Test
  public void packageSequenceOnlyValidDuringSameBootAndWithinTimeLimit() throws IOException {
    IndexFile file = IndexFile.read(new ByteArrayInputStream(snapshot()), "zh-CN");
    assertEquals(18, file.sequence);
    assertTrue(file.canCheckChanges(3, 1200));
    assertFalse(file.canCheckChanges(4, 1200));
    assertFalse(file.canCheckChanges(-1, 1200));
    assertFalse(file.canCheckChanges(3, 900));
    assertFalse(file.canCheckChanges(3, 1000 + IndexFile.CHECK_INTERVAL));
    assertFalse(new IndexFile(original, 3, -1, 1000).canCheckChanges(3, 1200));
  }
}
