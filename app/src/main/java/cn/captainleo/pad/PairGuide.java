package cn.captainleo.pad;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Touch the visible recommendation area directly, without depending on launcher coordinates. */
final class PairGuide extends FrameLayout {
  private final Search page;
  private final Anchor keys;
  private final TextView prompt, confirm;
  private final View outline;
  private Point first;
  private Anchor selection;

  PairGuide(Search page, Anchor keys, int id, int[] origin, Runnable resume) {
    super(page);
    setLayoutDirection(LAYOUT_DIRECTION_LTR);
    this.page = page;
    this.keys = keys;
    outline = new View(page);
    GradientDrawable border = page.round(0x2246fad6, 12);
    border.setStroke(page.dp(2), 0xff46fad6);
    outline.setBackground(border);
    addView(outline, 0, 0);
    // Place the instructions on the keyboard so neither corner to be measured is covered.
    LinearLayout panel = page.column();
    panel.setBackground(page.round(0xfa123c36, 16));
    panel.setPadding(page.dp(6), page.dp(5), page.dp(6), page.dp(5));
    prompt = page.text("", 14, Color.WHITE);
    prompt.setAutoSizeTextTypeUniformWithConfiguration(
        9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    panel.addView(prompt, -1, 0);
    ((LinearLayout.LayoutParams) prompt.getLayoutParams()).weight = 1;
    LinearLayout actions = new LinearLayout(page);
    panel.addView(actions, -1, Math.min(page.dp(44), keys.height / 3));
    TextView cancel = page.text("取消", 13, Color.WHITE);
    cancel.setOnClickListener(v -> page.finish());
    actions.addView(cancel, new LinearLayout.LayoutParams(0, -1, 1));
    confirm = page.text("重选", 13, 0xffb6f7d7);
    actions.addView(confirm, new LinearLayout.LayoutParams(0, -1, 1));
    confirm.setOnClickListener(
        v -> {
          if (selection == null) {
            reset("点常用挂件的左上角");
            return;
          }
          if (!PairSmart.selected(page)) {
            Toast.makeText(page, "配对超时，请重新开始", Toast.LENGTH_SHORT).show();
            page.finish();
            return;
          }
          PairSmart.save(page, id, selection, origin);
          resume.run();
        });
    panel.setClickable(true);
    addView(panel, at(keys.x, keys.y, keys.width, keys.height));
    reset("点常用挂件的左上角");
  }

  private static LayoutParams at(int x, int y, int w, int h) {
    LayoutParams p = new LayoutParams(w, h, Gravity.TOP | Gravity.START);
    p.leftMargin = x;
    p.topMargin = y;
    return p;
  }

  private void reset(String label) {
    first = null;
    selection = null;
    outline.setVisibility(INVISIBLE);
    outline.setClickable(false);
    prompt.setText(label);
    confirm.setText("重选");
  }

  @Override
  public boolean onTouchEvent(MotionEvent e) {
    if (e.getActionMasked() != MotionEvent.ACTION_UP || selection != null) return true;
    int x = Math.round(e.getX()), y = Math.round(e.getY());
    if (first == null) {
      first = new Point(x, y);
      int dot = page.dp(8);
      outline.setLayoutParams(at(x - dot / 2, y - dot / 2, dot, dot));
      outline.setVisibility(VISIBLE);
      prompt.setText("再点常用挂件的右下角");
    } else {
      selection =
          PairBounds.fit(
              new Anchor(first.x, first.y, x - first.x, y - first.y),
              keys,
              getWidth(),
              getHeight(),
              0,
              page.dp(28));
      if (selection == null) {
        reset("选区过小或碰到键盘，请重新点左上角");
        return true;
      }
      outline.setLayoutParams(at(first.x, first.y, selection.width, selection.height));
      confirm.setText("保存");
      outline.setContentDescription("重选常用挂件区域");
      outline.setOnClickListener(v -> reset("重新点常用挂件的左上角"));
      prompt.setText("框选正确请保存，点框内重选");
    }
    return true;
  }
}
