package cn.captainleo.pad;

/** Logical key order is 1..9, clear, 0, backspace for both keypad layouts. */
final class SearchInput {
  static String edit(String digits, int key) {
    if (key == 9) return "";
    if (key == 11) return digits.isEmpty() ? "" : digits.substring(0, digits.length() - 1);
    if (digits.length() >= 24) return digits;
    if (key == 10) return digits + "0";
    if (key >= 0 && key < 9) return digits + (key + 1);
    return digits;
  }
}
