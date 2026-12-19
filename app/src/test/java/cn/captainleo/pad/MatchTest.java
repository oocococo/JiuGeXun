package cn.captainleo.pad;

import static org.junit.Assert.*;

import org.junit.Test;

public class MatchTest {
  private Match name(String s) {
    return new Match(s, ch -> ch.equals("微") ? "wēi" : "xìn");
  }

  @Test
  public void pinyin() {
    Match m = name("微信");
    assertTrue(m.cost("99") < Match.MISS);
    assertTrue(m.cost("934946") < Match.MISS);
    assertTrue(m.cost("949") < Match.MISS);
    assertEquals(Match.MISS, m.cost("999"));
  }

  @Test
  public void mixed() {
    for (String label : new String[] {"微信 Go 10", "微信Go10", "微 信  Go-10"}) {
      assertTrue(name(label).cost("994610") < Match.MISS);
      assertTrue(name(label).cost("94610") < Match.MISS);
      assertTrue(name(label).cost("9349464610") < Match.MISS);
    }
  }

  @Test
  public void literalAndRank() {
    assertTrue(name("123").cost("23") < Match.MISS);
    assertTrue(name("23").cost("23") < name("ad").cost("23"));
    assertTrue(name("微信").cost("99") < name("webxyz").cost("99"));
    assertTrue(name("go").cost("46") < name("g o").cost("6"));
    assertEquals(Match.MISS, name("go").cost("64"));
    assertEquals(Match.MISS, name("GO").cost("0"));
  }

  @Test
  public void matchesEnglishAcrossWords() {
    assertTrue(name("WebView Browser Tester").cost("9288") < Match.MISS);
    assertEquals(name("Chat GPT").cost("2428478"), name("ChatGPT").cost("2428478"));
  }
}
