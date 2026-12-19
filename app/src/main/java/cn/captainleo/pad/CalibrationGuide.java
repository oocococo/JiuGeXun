package cn.captainleo.pad;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** A temporary test surface over the real widget. No search input or app launches here. */
final class CalibrationGuide {
  private final Search page;
  private final FrameLayout root;
  private final Calibration session;
  private final KeySpacing.Cell cell;
  private final Rect safe;
  private final TextView heading, detail, save, retry;
  private final Runnable relayout;
  private View highlighted;
  private float x1, y1;
  private boolean first, locating;
  private float x, y;

  CalibrationGuide(
      Search page,
      FrameLayout root,
      Calibration session,
      KeySpacing.Cell cell,
      Rect safe,
      Anchor anchor,
      Runnable relayout) {
    this.page = page;
    this.session = session;
    this.cell = cell;
    this.safe = safe;
    this.root = root;
    this.relayout = relayout;
    LinearLayout card = page.column();
    card.setPadding(page.dp(14), page.dp(14), page.dp(14), page.dp(10));
    card.setBackground(page.round(0xfff7fbf8, 22));
    card.setClickable(true);
    heading = page.text("试按桌面键盘", 17, 0xff123c34);
    heading.setTypeface(Typeface.DEFAULT_BOLD);
    heading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    detail = page.text("点几个按键，检查亮起的键是否正确。", 14, 0xff38564e);
    detail.setPadding(0, page.dp(5), 0, page.dp(9));
    card.addView(heading, -1, -2);
    card.addView(detail, -1, -2);
    LinearLayout actions = new LinearLayout(page);
    card.addView(actions, -1, -2);
    action(actions, "取消", false, page::finish);
    retry = action(actions, "手动定位", false, this::locate);
    save =
        action(
            actions,
            "保存",
            true,
            () -> {
              session.save(page.spacing);
              Toast.makeText(page, "已保存。现在可以在这个挂件上搜索了。", Toast.LENGTH_LONG).show();
              page.finish();
            });
    enableSave(false);
    int width = Math.min(page.dp(368), safe.width() - page.dp(24));
    int above = anchor != null ? anchor.y - safe.top : cell.top - safe.top;
    int below =
        anchor != null
            ? safe.bottom - anchor.y - anchor.height
            : safe.bottom - cell.top - cell.height;
    boolean top = above >= below;
    int room = Math.max(above, below) - page.dp(20);
    ScrollView scroll = new ScrollView(page);
    scroll.addView(card, -1, -2);
    FrameLayout.LayoutParams lp =
        new FrameLayout.LayoutParams(
            width, -2, Gravity.CENTER_HORIZONTAL | (top ? Gravity.TOP : Gravity.BOTTOM));
    lp.topMargin = safe.top + page.dp(10);
    lp.bottomMargin = root.getHeight() - safe.bottom + page.dp(10);
    int height = Math.max(page.dp(86), room);
    if (top) lp.bottomMargin = Math.max(lp.bottomMargin, root.getHeight() - lp.topMargin - height);
    else lp.topMargin = Math.max(lp.topMargin, root.getHeight() - lp.bottomMargin - height);
    root.addView(scroll, lp);
    if (anchor == null || page.spacing == null) locate();
  }

  private TextView action(LinearLayout row, String text, boolean primary, Runnable click) {
    TextView v = page.text(text, 14, primary ? Color.WHITE : 0xff136757);
    v.setBackground(page.round(primary ? 0xff136757 : 0xffe4f1eb, 14));
    v.setFocusable(true);
    v.setMinHeight(page.dp(46));
    v.setOnClickListener(b -> click.run());
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
    lp.setMargins(page.dp(3), 0, page.dp(3), 0);
    row.addView(v, lp);
    return v;
  }

  private void enableSave(boolean enabled) {
    save.setEnabled(enabled);
    save.setAlpha(enabled ? 1f : .4f);
  }

  void test(View button, int k) {
    if (highlighted != null) highlighted.setBackgroundColor(Color.TRANSPARENT);
    highlighted = button;
    GradientDrawable highlight = page.round(0x5519e4ad, 12);
    highlight.setStroke(page.dp(2), 0xff3afbc2);
    button.setBackground(highlight);
    heading.setText(page.getString(R.string.test_key, Pad.LABELS[k]));
    detail.setText("亮对了就点「保存」。亮错了请点「手动定位」。");
    enableSave(true);
  }

  private void locate() {
    if (highlighted != null) highlighted.setBackgroundColor(Color.TRANSPARENT);
    locating = true;
    first = true;
    heading.setText("第 1 步  ·  点 1 的中心");
    detail.setText("请点桌面挂件上的数字 1。键盘位置保持不动。");
    retry.setText("重新开始");
    enableSave(false);
    if (root.getChildCount() > 1) root.getChildAt(0).setVisibility(View.INVISIBLE);
  }

  void record(MotionEvent event) {
    int[] origin = new int[2];
    root.getLocationOnScreen(origin);
    x = event.getRawX() - origin[0];
    y = event.getRawY() - origin[1];
  }

  void backgroundTap() {
    if (!locating) {
      heading.setText("没有识别到按键");
      detail.setText("请再试一次。如果点在键上仍没亮，请点「手动定位」。");
      enableSave(false);
      return;
    }
    if (!safe.contains((int) x, (int) y)) return;
    if (first) {
      x1 = x;
      y1 = y;
      first = false;
      heading.setText("第 2 步  ·  点 9 的中心");
      detail.setText("请点同一挂件上的数字 9。点错了可以重新开始。");
    } else {
      KeySpacing value =
          KeySpacing.fromCenters(
              session.grid,
              cell,
              session.whole,
              x1,
              y1,
              x,
              y,
              root.getWidth(),
              root.getHeight(),
              page.dp(12),
              page.dp(16));
      if (value == null) {
        first = true;
        heading.setText("没有对准，请再点 1 的中心");
        detail.setText("先点左上角的 1，再点数字区右下角的 9。");
      } else {
        locating = false;
        page.spacing = value;
        root.post(relayout);
      }
    }
  }
}
