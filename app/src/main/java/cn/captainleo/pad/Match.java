package cn.captainleo.pad;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Function;

/** Alignment costs reward literal digits, consecutive letters and syllable starts. */
final class Match {
  static final int MISS = 1000000;
  private static final String MAP = "22233344455566677778889999";
  final String digits;
  final boolean[] boundary, literal;

  Match(String name, Function<String, String> romanize) {
    StringBuilder codes = new StringBuilder(), flags = new StringBuilder();
    boolean start = true;
    int prev = 0;
    for (int i = 0; i < name.length(); ) {
      int c = name.codePointAt(i);
      i += Character.charCount(c);
      boolean han = Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN;
      String part = new String(Character.toChars(c));
      if (han) part = romanize.apply(part);
      part = Normalizer.normalize(part.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
      start |=
          han
              || Character.isUpperCase(c) && Character.isLowerCase(prev)
              || Character.isDigit(c) != Character.isDigit(prev);
      prev = c;
      for (char a : part.toCharArray()) {
        if (Character.getType(a) == Character.NON_SPACING_MARK) continue;
        int n = Character.digit(a, 10);
        if (n < 0 && (a < 'a' || a > 'z')) {
          start = true;
          continue;
        }
        codes.append(n >= 0 ? (char) ('0' + n) : MAP.charAt(a - 'a'));
        flags.append(n >= 0 ? 'd' : start ? 'b' : '-');
        start = false;
      }
      start |= han;
    }
    digits = codes.toString();
    boundary = new boolean[digits.length()];
    literal = new boolean[digits.length()];
    for (int i = 0; i < digits.length(); i++) {
      boundary[i] = flags.charAt(i) != '-';
      literal[i] = flags.charAt(i) == 'd';
    }
  }

  Match(String digits, boolean[] boundary, boolean[] literal) {
    this.digits = digits;
    this.boundary = boundary;
    this.literal = literal;
  }

  int cost(String query) {
    if (query.isEmpty()) return 0;
    int n = digits.length();
    if (query.length() > n) return MISS;
    int[] last = new int[n], next = new int[n];
    for (int j = 0; j < query.length(); j++) {
      int best = MISS, word = MISS;
      for (int i = 0; i < n; i++) {
        if (boundary[i]) word = best;
        int value = MISS;
        if (digits.charAt(i) == query.charAt(j)) {
          if (j == 0) value = i == 0 ? 0 : (boundary[i] ? 10 : 26) + i;
          else if (i > 0) {
            value = Math.min(last[i - 1], best + 16);
            if (boundary[i]) value = Math.min(value, word + 2);
          }
        }
        next[i] = value >= MISS ? MISS : value + (literal[i] ? 0 : 1);
        best = Math.min(best, last[i]);
      }
      int[] tmp = last;
      last = next;
      next = tmp;
    }
    int score = MISS;
    for (int v : last) score = Math.min(score, v);
    return score;
  }
}
