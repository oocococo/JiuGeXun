package cn.captainleo.pad;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SearchInputTest {
  private String type(int... keys) {
    String q = "";
    for (int k : keys) q = SearchInput.edit(q, k);
    return q;
  }

  @Test
  public void clearThenRetry() {
    assertEquals("225", type(1, 1, 4, 9, 1, 1, 4));
    assertEquals("225", type(8, 8, 9, 9, 1, 1, 4));
  }

  @Test
  public void backspaceThroughEmptyThenRetry() {
    assertEquals("225", type(1, 1, 4, 11, 11, 11, 11, 1, 1, 4));
    assertEquals("225", type(1, 1, 4, 11, 11, 1, 4));
  }

  @Test
  public void zeroIsADigit() {
    assertEquals("994610", type(8, 8, 3, 5, 0, 10, 10, 11));
  }
}
