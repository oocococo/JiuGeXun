package cn.captainleo.pad.icons.minimal;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;

public class MainActivity extends Activity {
  private static final int[] SAMPLES = {
    R.drawable.ic_min_wechat,
    R.drawable.ic_min_xiaohongshu,
    R.drawable.ic_min_amap,
    R.drawable.ic_min_bilibili,
    R.drawable.ic_min_douyin,
    R.drawable.ic_min_douban,
    R.drawable.ic_min_dianping,
    R.drawable.ic_min_xianyu,
    R.drawable.ic_min_weread,
    R.drawable.ic_min_settings,
    R.drawable.ic_min_gallery,
    R.drawable.ic_min_files,
    R.drawable.ic_min_camera,
    R.drawable.ic_min_tailscale,
    R.drawable.ic_min_tiana
  };

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    float d = getResources().getDisplayMetrics().density;
    int pad = Math.round(20 * d);
    ScrollView scroll = new ScrollView(this);
    scroll.setPadding(pad, pad * 2, pad, pad);
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(page, -1, -2);

    TextView title = new TextView(this);
    title.setText(R.string.app_name);
    title.setTextSize(22);
    title.setTextColor(0xff152e2a);
    title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    page.addView(title);

    TextView desc = new TextView(this);
    desc.setText("内置 51 款纯白极简线条图标与标准 appfilter.xml 映射，可在「九格寻 · 图标」或 Nova Launcher 外观设置中启用。");
    desc.setTextSize(14);
    desc.setTextColor(0xff536b66);
    desc.setPadding(0, Math.round(8 * d), 0, Math.round(16 * d));
    page.addView(desc);

    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(Math.round(14 * d), Math.round(18 * d), Math.round(14 * d), Math.round(18 * d));
    GradientDrawable bg =
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xffeb9b25, 0xff1c3554});
    bg.setCornerRadius(20 * d);
    card.setBackground(bg);

    for (int r = 0; r < 3; r++) {
      LinearLayout row = new LinearLayout(this);
      row.setGravity(Gravity.CENTER);
      for (int c = 0; c < 5; c++) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(SAMPLES[r * 5 + c]);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        iv.setPadding(Math.round(8 * d), Math.round(10 * d), Math.round(8 * d), Math.round(10 * d));
        row.addView(iv, new LinearLayout.LayoutParams(0, Math.round(60 * d), 1));
      }
      card.addView(row, -1, -2);
    }
    page.addView(card, -1, -2);
    setContentView(scroll);
  }
}
