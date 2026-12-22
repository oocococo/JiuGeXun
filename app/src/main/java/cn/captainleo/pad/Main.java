package cn.captainleo.pad;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;

public class Main extends Ui {
  private static final int INK = 0xff152e2a, GREEN = 0xff136757, MUTED = 0xff536b66;
  private SharedPreferences pref;
  static final int PREVIEW_SURFACE = 0xffb7cbc1;
  private TextView previewHint;
  private FrameLayout preview;
  private LinearLayout heading, tabs, body;
  private int tab;
  private TextView pinButton;
  private int previewRequest;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Runnable publish =
      () -> {
        Context app = getApplicationContext();
        Apps.worker.execute(() -> Pad.update(app));
        Smart.refresh(app);
      };

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    pref = Pad.prefs(this);
    AppIndex.warm(this);
    if (state != null) tab = state.getInt("tab");
    else if (getIntent().getBooleanExtra("smart", false)) tab = 3;
    ScrollView scroll = new ScrollView(this);
    scroll.setPadding(dp(18), dp(10), dp(18), dp(18));
    scroll.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(
              dp(18),
              i.getSystemWindowInsetTop() + dp(10),
              dp(18),
              i.getSystemWindowInsetBottom() + dp(18));
          return i;
        });
    scroll.setClipToPadding(false);
    LinearLayout page = column();
    scroll.addView(page, -1, -2);
    heading = new LinearLayout(this);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    heading.addView(title("九格寻", 26), new LinearLayout.LayoutParams(0, -2, 1));
    pinButton = button("添加到桌面", true, this::pin);
    heading.addView(pinButton, -2, dp(44));
    page.addView(heading, -1, dp(54));
    previewHint = text("3 × 2 预览  ·  点按键盘试搜", 13, MUTED);
    page.addView(previewHint, -1, dp(28));
    preview = new FrameLayout(this);
    preview.setBackground(round(PREVIEW_SURFACE, 20));
    preview.setClipToOutline(true);
    int size = Math.min(dp(288), getResources().getDisplayMetrics().widthPixels - dp(44));
    page.addView(preview, size, size * 2 / 3);
    tabs = new LinearLayout(this);
    tabs.setGravity(Gravity.CENTER);
    page.addView(tabs, -1, dp(60));
    body = column();
    body.setPadding(dp(14), dp(8), dp(14), dp(14));
    body.setBackground(round(Color.WHITE, 22));
    page.addView(body, -1, -2);
    setContentView(scroll);
    controls();
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("tab", tab);
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    if (intent.getBooleanExtra("smart", false)) tab = 3;
  }

  @Override
  protected void onResume() {
    super.onResume();
    setControlsVisible(true);
    if (tab == 2 || tab == 3) controls();
    refresh();
  }

  private TextView title(String s, int size) {
    TextView t = text(s, size, INK);
    t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    return t;
  }

  private TextView button(String name, boolean active, Runnable click) {
    TextView v = text(name, 14, active ? Color.WHITE : GREEN);
    v.setPadding(dp(12), 0, dp(12), 0);
    v.setBackground(round(active ? GREEN : 0xffe9f1ec, 16));
    v.setOnClickListener(x -> click.run());
    v.setFocusable(true);
    return v;
  }

  private void choice(LinearLayout row, String name, boolean active, Runnable click) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
    lp.setMargins(dp(2), 0, dp(2), 0);
    row.addView(button(name, active, click), lp);
  }

  private LinearLayout row() {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER);
    body.addView(r, -1, dp(48));
    return r;
  }

  private void message(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  private void pin() {
    AppWidgetManager m = getSystemService(AppWidgetManager.class);
    if (!m.isRequestPinAppWidgetSupported()
        || !m.requestPinAppWidget(
            new ComponentName(this, tab == 3 ? Smart.class : Pad.class), null, null))
      message(tab == 3 ? "长按桌面空白处，在九格寻里添加「智能常用」" : "长按桌面空白处，在小组件里添加「九格寻」");
  }

  private void setControlsVisible(boolean visible) {
    for (View view : new View[] {heading, previewHint, tabs, body})
      view.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
  }

  private void refresh() {
    int request = ++previewRequest;
    preview.removeAllViews();
    boolean smartPreview = tab == 2 || tab == 3;
    int padStyle = PadGlyph.clampStyle(pref.getInt("style", 0));
    boolean lightInkPad =
        !smartPreview
            && (padStyle == PadGlyph.STYLE_MIST || padStyle == PadGlyph.STYLE_MINIMAL)
            && Pad.backgroundAlpha(this) < 120;
    boolean minimalSurface =
        (smartPreview && IconStyle.mode(this) != IconStyle.MODE_COLOR && Pad.backgroundAlpha(this) < 120)
            || lightInkPad;
    preview.setBackground(round(minimalSurface ? 0xff2b4557 : PREVIEW_SURFACE, 20));
    pinButton.setText(tab == 3 ? "添加常用挂件" : "添加键盘挂件");
    preview.getLayoutParams().height = smartPreview ? dp(168) : preview.getLayoutParams().width * 2 / 3;
    previewHint.setText(
        tab == 2
            ? "图标效果实时预览  ·  切换即同步桌面"
            : tab == 3
                ? "智能常用  ·  4 × 2 预览"
                : "3 × 2 预览  ·  点按键盘试搜");
    if (smartPreview) {
      preview.addView(text("正在整理推荐…", 14, minimalSurface ? Color.WHITE : INK), -1, -1);
      Smart.refresh(
          this,
          apps -> {
            if (isDestroyed() || isFinishing() || request != previewRequest) return;
            preview.removeAllViews();
            View demo = Smart.views(this, 0, 300, 168, apps).apply(this, preview);
            demo.findViewById(R.id.smart_hint).setOnClickListener(v -> usageOrRefresh());
            demo.findViewById(R.id.bg).setOnClickListener(v -> refresh());
            preview.addView(demo, -1, -1);
          });
      return;
    }
    View view =
        Pad.views(this, Grid.COMPACT, AppWidgetManager.INVALID_APPWIDGET_ID).apply(this, preview);
    preview.addView(view, -1, -1);
    for (int i = 0; i < 12; i++) {
      int k = i;
      view.findViewById(Pad.KEYS[i])
          .setOnClickListener(
              v -> {
                if (k == 9 || k == 11) return;
                int[] pos = new int[2];
                view.getLocationOnScreen(pos);
                Intent intent =
                    new Intent(this, Search.class).putExtra("key", k).putExtra("compact", true);
                intent.setSourceBounds(
                    new Rect(pos[0], pos[1], pos[0] + view.getWidth(), pos[1] + view.getHeight()));
                setControlsVisible(false);
                startActivity(intent);
              });
    }
    schedule();
  }

  private void schedule() {
    handler.removeCallbacks(publish);
    handler.postDelayed(publish, 160);
  }

  private void change(SharedPreferences.Editor e) {
    e.apply();
    if (tab == 2) Apps.clearIcons();
    refresh();
    controls();
  }

  private void slider(String name, String key, int target, int min, int max, int initial) {
    TextView label = title("", 14);
    body.addView(label, -1, dp(34));
    SeekBar bar = new SeekBar(this);
    bar.setContentDescription(name + "不透明度");
    bar.setMax(max - min);
    int clamped = Math.max(min, Math.min(max, initial));
    bar.setProgress(clamped - min);
    label.setText(name + "不透明度    " + clamped + "%");
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar b, int raw, boolean user) {
            if (!user) return;
            int percent = raw + min;
            label.setText(name + "不透明度    " + percent + "%");
            int alpha = Math.round(percent * 255f / 100f);
            ImageView layer = preview.findViewById(target);
            if (layer != null) {
              layer.setImageAlpha(alpha);
              if (target == R.id.skin)
                for (int id : Pad.KEYS)
                  ((ImageView) preview.findViewById(id)).setImageAlpha(alpha);
            }
            pref.edit().putInt(key, percent).apply();
            schedule();
          }

          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}
        });
    body.addView(bar, -1, dp(42));
  }

  private void controls() {
    body.removeAllViews();
    tabs.removeAllViews();
    String[] names = {"键盘", "背景", "图标", "常用"};
    for (int i = 0; i < names.length; i++) {
      int n = i;
      choice(
          tabs,
          names[i],
          tab == i,
          () -> {
            boolean switchPreview = (tab >= 2) != (n >= 2) || tab == 2 || n == 2;
            tab = n;
            controls();
            if (switchPreview) refresh();
          });
    }
    if (tab == 3) smartSettings();
    else if (tab == 2) {
      iconSettings();
    } else if (tab == 1) {
      body.addView(title("挂件底色", 16), -1, dp(36));
      LinearLayout r = row();
      for (int color :
          new int[] {Pad.BASE, 0xff232532, 0xff675273, 0xffc58666, 0xffbfd7cb, 0xfff9f4e7}) {
        TextView swatch =
            text(
                !pref.getBoolean("image", false) && pref.getInt("color", Pad.BASE) == color
                    ? "✓"
                    : "",
                18,
                Color.green(color) > 170 ? INK : Color.WHITE);
        swatch.setBackground(round(color, 18));
        swatch.setContentDescription(String.format("#%06X", color & 0xffffff));
        swatch.setOnClickListener(
            v -> change(pref.edit().putBoolean("image", false).putInt("color", color)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        r.addView(swatch, lp);
      }
      body.addView(button("选择背景图并裁剪  ·  1∶1", false, () -> pick()), -1, dp(44));
      slider("背景", "bgAlpha", R.id.bg, 0, 100, pref.getInt("bgAlpha", 100));
    } else {
      body.addView(title("按键皮肤", 16), -1, dp(36));
      String[] styles = {"薄雾", "奶油", "夜幕", "极简"};
      for (int j = 0; j < 2; j++) {
        LinearLayout r = row();
        for (int i = j * 2; i < j * 2 + 2; i++) {
          int n = i;
          choice(
              r,
              styles[i],
              pref.getInt("style", 0) == i,
              () -> change(pref.edit().putInt("style", n)));
        }
      }
      body.addView(title("按键显示", 16), -1, dp(34));
      LinearLayout displayRow = row();
      boolean showLetters = Pad.showLetters(this);
      choice(
          displayRow,
          "仅数字",
          !showLetters,
          () -> change(pref.edit().putBoolean(PadGlyph.PREF_SHOW_LETTERS, false)));
      choice(
          displayRow,
          "带字母",
          showLetters,
          () -> change(pref.edit().putBoolean(PadGlyph.PREF_SHOW_LETTERS, true)));
      slider(
          "键盘",
          PadGlyph.PREF_KEYS_ALPHA,
          R.id.skin,
          PadGlyph.MIN_KEYS_ALPHA,
          PadGlyph.MAX_KEYS_ALPHA,
          Pad.keysAlphaPercent(this));
      body.addView(title("桌面按键", 16), -1, dp(36));
      TextView hint = text("键盘会自动适应挂件大小。若点到相邻的键，可单独校准这个挂件。", 14, MUTED);
      hint.setGravity(Gravity.START);
      hint.setPadding(0, 0, 0, dp(10));
      body.addView(hint, -1, -2);
      body.addView(button("查看校准步骤", false, this::showCalibration), -1, dp(46));
    }
  }

  private void hint(String value) {
    TextView t = text(value, 13, MUTED);
    t.setGravity(Gravity.START);
    t.setLineSpacing(dp(2), 1);
    t.setPadding(0, dp(3), 0, dp(10));
    body.addView(t, -1, -2);
  }

  private void usageOrRefresh() {
    if (Usage.allowed(this)) {
      refresh();
      return;
    }
    try {
      startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
    } catch (ActivityNotFoundException e) {
      message("请在系统设置中搜索「使用情况访问权限」");
    }
  }

  private void smartSettings() {
    boolean granted = Usage.allowed(this);
    body.addView(title("智能常用", 17), -1, dp(34));
    hint(
        granted
            ? "结合最近 7 天的使用频次、时段和工作日习惯推荐。仅在本机统计，约每半小时刷新。"
            : "在系统的使用情况访问列表里选择「九格寻」并允许访问。用于统计常用应用，数据只保存在本机。");
    body.addView(
        button(granted ? "立即刷新推荐" : "去开启使用情况访问权限", !granted, this::usageOrRefresh), -1, dp(42));
    LinearLayout labels = row();
    boolean show = pref.getBoolean("smartLabels", true);
    choice(labels, "显示名称", show, () -> change(pref.edit().putBoolean("smartLabels", true)));
    choice(labels, "只看图标", !show, () -> change(pref.edit().putBoolean("smartLabels", false)));
    boolean paired = pref.getInt(PairSmart.PAD, 0) > 0;
    boolean waiting = PairSmart.waiting(this);
    body.addView(
        title("键盘联动" + (paired ? "  ·  已开启" : waiting ? "  ·  配对中" : "  ·  已关闭"), 16), -1, dp(36));
    hint(
        paired
            ? "输入时在常用挂件里左右滑动查看候选。清空或退出恢复推荐。移动或缩放常用挂件后，请重新配对。"
            : "把两个挂件放在桌面同一页。配对后，输入时常用挂件会显示搜索结果，清空后恢复推荐。");
    LinearLayout link = row();
    choice(link, paired || waiting ? "重新配对" : "开始配对", true, this::pair);
    if (paired || waiting)
      choice(
          link,
          paired ? "关闭联动" : "取消配对",
          false,
          () -> {
            PairSmart.reset(this);
            controls();
            refresh();
          });
  }

  private void pair() {
    if (Smart.ids(this, Smart.class).length == 0 || Smart.ids(this, Pad.class).length == 0) {
      message("请先在同一页添加键盘挂件和智能常用挂件");
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("选择要联动的两个挂件")
        .setMessage(
            "请在 90 秒内完成配对。\n\n"
                + "1　回到桌面，点「智能常用」里的配对提示。\n\n"
                + "2　点同一页九格寻键盘的任意数字。\n\n"
                + "如果之前候选位置有偏差，选「手动框选」，完成上面两步后按提示标出常用挂件的两个角。重新配对会解除原有联动。")
        .setNegativeButton("取消", null)
        .setNeutralButton("手动框选", (d, i) -> startPair(true))
        .setPositiveButton("回桌面配对", (d, i) -> startPair(false))
        .show();
  }

  private void startPair(boolean manual) {
    PairSmart.begin(this, manual);
    startActivity(
        new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  private void showCalibration() {
    boolean installed =
        getSystemService(AppWidgetManager.class)
                .getAppWidgetIds(new ComponentName(this, Pad.class))
                .length
            > 0;
    AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("校准桌面按键");
    if (!installed) {
      dialog
          .setMessage("请先把九格寻添加到桌面。试用时如果按键有偏移，再从桌面挂件开始校准。")
          .setPositiveButton("添加到桌面", (d, i) -> pin());
    } else {
      dialog
          .setMessage(
              "1　回到桌面，找到要校准的挂件。如果正在搜索，先按返回退出。\n\n"
                  + "2　点一下「退格」，再在同一个挂件上点「4」。请在 1 分钟内完成。\n\n"
                  + "3　试按几个键，亮起的键跟手指一致就点「保存」。若有偏移，点「手动定位」，按提示依次点 1 和 9 的中心。\n\n"
                  + "试按时不会搜索应用。点「取消」可保留原设置。")
          .setPositiveButton("回到桌面", (d, i) -> moveTaskToBack(true));
    }
    dialog.setNegativeButton("关闭", null).show();
  }

  private void shape(int mode) {
    change(
        pref.edit()
            .putBoolean("systemShape", mode < 0)
            .putBoolean("smoothCorners", mode == IconStyle.SMOOTH));
  }

  private void bindIconSample(LinearLayout strip, int iconDp, int alphaPercent) {
    strip.removeAllViews();
    int iconMode = IconStyle.mode(this);
    int shape = IconStyle.shape(this);
    int px = dp(iconDp);
    if (iconMode == IconStyle.MODE_COLOR) {
      ImageView sample = new ImageView(this);
      sample.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
      sample.setImageBitmap(Apps.iconBitmap(getDrawable(R.drawable.icon), px, shape));
      strip.addView(sample, -1, dp(76));
      return;
    }
    String pack = IconStyle.pack(this);
    String[] keys = MinimalGlyphs.sampleKeys();
    String[] sampleComponents = {
      "com.tencent.mm/com.tencent.mm.ui.LauncherUI",
      "com.xingin.xhs/com.xingin.xhs.index.v2.IndexActivityV2",
      "com.android.settings/com.android.settings.Settings",
      "com.autonavi.minimap/com.autonavi.map.activity.SplashActivity",
      "com.android.gallery3d/com.android.gallery3d.app.GalleryActivity"
    };
    int previewPx = dp(Math.min(iconDp, 46));
    for (int i = 0; i < keys.length; i++) {
      ImageView iv = new ImageView(this);
      iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
      Bitmap b = null;
      if (iconMode == IconStyle.MODE_PACK && !pack.isEmpty()) {
        android.graphics.drawable.Drawable ext = IconPack.loadDrawable(this, pack, sampleComponents[i]);
        if (ext != null) b = MinimalIcon.renderExternalPack(ext, previewPx, alphaPercent);
      }
      if (b == null) {
        int res = MinimalGlyphs.drawableRes(keys[i]);
        b =
            res != 0
                ? MinimalIcon.renderVector(getDrawable(res), previewPx, alphaPercent)
                : MinimalIcon.fromDrawable(getDrawable(R.drawable.icon), previewPx, alphaPercent);
      }
      iv.setImageBitmap(b);
      strip.addView(iv, new LinearLayout.LayoutParams(0, dp(56), 1));
    }
  }

  private void iconSize(LinearLayout sampleStrip) {
    int size = IconStyle.size(this);
    String name = "图标大小";
    TextView label = title(name + "    " + size + " dp", 14);
    body.addView(label, -1, dp(32));
    SeekBar bar = new SeekBar(this);
    bar.setContentDescription(name);
    bar.setMax(IconStyle.MAX_DP - IconStyle.MIN_DP);
    bar.setProgress(size - IconStyle.MIN_DP);
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar b, int value, boolean user) {
            if (!user) return;
            int size = value + IconStyle.MIN_DP;
            label.setText(name + "    " + size + " dp");
            bindIconSample(sampleStrip, size, IconStyle.alpha(Main.this));
            pref.edit().putInt("idleIconDp", size).apply();
            Apps.clearIcons();
            schedule();
          }

          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}
        });
    body.addView(bar, -1, dp(42));
  }

  private void iconAlpha(LinearLayout sampleStrip) {
    int alpha = IconStyle.alpha(this);
    String name = "图标不透明度";
    TextView label = title(name + "    " + alpha + "%", 14);
    body.addView(label, -1, dp(32));
    SeekBar bar = new SeekBar(this);
    bar.setContentDescription(name);
    bar.setMax(IconStyle.MAX_ALPHA - IconStyle.MIN_ALPHA);
    bar.setProgress(alpha - IconStyle.MIN_ALPHA);
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar b, int value, boolean user) {
            if (!user) return;
            int next = value + IconStyle.MIN_ALPHA;
            label.setText(name + "    " + next + "%");
            bindIconSample(sampleStrip, IconStyle.size(Main.this), next);
            pref.edit().putInt("iconAlpha", next).apply();
            Apps.clearIcons();
            schedule();
          }

          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}
        });
    body.addView(bar, -1, dp(42));
  }

  private void iconSettings() {
    java.util.List<IconPack.Info> packs = IconPack.discover(this);
    int iconMode = IconStyle.mode(this);
    String activePack = IconStyle.pack(this);
    if (iconMode == IconStyle.MODE_PACK && packs.isEmpty()) iconMode = IconStyle.MODE_MINIMAL;

    body.addView(title("图标风格", 16), -1, dp(36));
    LinearLayout styleRow = row();
    choice(
        styleRow,
        "原色",
        iconMode == IconStyle.MODE_COLOR,
        () -> change(pref.edit().putInt("iconMode", IconStyle.MODE_COLOR)));
    choice(
        styleRow,
        "极简透明",
        iconMode == IconStyle.MODE_MINIMAL,
        () -> change(pref.edit().putInt("iconMode", IconStyle.MODE_MINIMAL)));
    if (!packs.isEmpty()) {
      String defaultPack = activePack.isEmpty() ? packs.get(0).pkg : activePack;
      choice(
          styleRow,
          "图标包",
          iconMode == IconStyle.MODE_PACK,
          () ->
              change(
                  pref.edit()
                      .putInt("iconMode", IconStyle.MODE_PACK)
                      .putString("iconPack", defaultPack)));
    }

    LinearLayout sampleStrip = new LinearLayout(this);
    sampleStrip.setGravity(Gravity.CENTER);
    sampleStrip.setPadding(dp(10), dp(10), dp(10), dp(10));
    if (iconMode != IconStyle.MODE_COLOR) {
      android.graphics.drawable.GradientDrawable backdrop =
          new android.graphics.drawable.GradientDrawable(
              android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
              new int[] {0xffeb9b25, 0xff223c58});
      backdrop.setCornerRadius(dp(16));
      sampleStrip.setBackground(backdrop);
    }
    bindIconSample(sampleStrip, IconStyle.size(this), IconStyle.alpha(this));
    LinearLayout.LayoutParams stripLp = new LinearLayout.LayoutParams(-1, dp(76));
    stripLp.setMargins(0, dp(4), 0, dp(6));
    body.addView(sampleStrip, stripLp);

    if (iconMode == IconStyle.MODE_MINIMAL) {
      hint("纯白极简符号直接浮于壁纸，无彩色底块；内置 50+ 高频矢量图标，未收录应用自动智能提取纯白轮廓。");
      iconAlpha(sampleStrip);
    } else if (iconMode == IconStyle.MODE_PACK) {
      body.addView(title("已安装图标包", 15), -1, dp(34));
      for (IconPack.Info pack : packs) {
        boolean selected = pack.pkg.equals(activePack);
        TextView item =
            button(
                (selected ? "✓  " : "") + pack.label,
                selected,
                () ->
                    change(
                        pref.edit()
                            .putInt("iconMode", IconStyle.MODE_PACK)
                            .putString("iconPack", pack.pkg)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
        lp.setMargins(0, dp(2), 0, dp(4));
        body.addView(item, lp);
      }
      boolean fallbackMin = IconStyle.packFallbackMinimal(this);
      body.addView(title("未收录应用回退", 14), -1, dp(32));
      LinearLayout fb = row();
      choice(
          fb,
          "极简符号",
          fallbackMin,
          () -> change(pref.edit().putBoolean("packFallbackMinimal", true)));
      choice(
          fb,
          "原色图标",
          !fallbackMin,
          () -> change(pref.edit().putBoolean("packFallbackMinimal", false)));
      iconAlpha(sampleStrip);
    } else {
      int mode = IconStyle.shape(this);
      body.addView(title("图标形状", 15), -1, dp(34));
      LinearLayout r = row();
      choice(r, "系统", mode == IconStyle.SYSTEM, () -> shape(IconStyle.SYSTEM));
      choice(r, "柔和圆角", mode == IconStyle.SMOOTH, () -> shape(IconStyle.SMOOTH));
      choice(r, "自定义", mode >= 0, () -> shape(pref.getInt("corner", 22)));
      if (mode == IconStyle.SMOOTH) hint("参考 vivo 桌面轮廓，其他主题可选「自定义」。");
      if (mode == IconStyle.SYSTEM) hint("系统图标形状可能与桌面主题不同，可试试「柔和圆角」。");
    }

    iconSize(sampleStrip);
    hint("常用和搜索共用图标风格与大小。格子较小时会自动缩小，可在「常用」中选「只看图标」腾出空间。");

    if (iconMode != IconStyle.MODE_COLOR || IconStyle.shape(this) < 0) return;
    TextView value = title("圆角半径    " + pref.getInt("corner", 22) + "%", 14);
    body.addView(value, -1, dp(36));
    SeekBar bar = new SeekBar(this);
    bar.setMax(50);
    bar.setProgress(pref.getInt("corner", 22));
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar b, int i, boolean user) {
            if (!user) return;
            value.setText("圆角半径    " + i + "%");
            pref.edit().putInt("corner", i).apply();
            bindIconSample(sampleStrip, IconStyle.size(Main.this), IconStyle.alpha(Main.this));
            Apps.clearIcons();
            schedule();
          }

          public void onStartTrackingTouch(SeekBar b) {}

          public void onStopTrackingTouch(SeekBar b) {}
        });
    body.addView(bar, -1, dp(44));
  }

  private void pick() {
    Intent i =
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*");
    try {
      startActivityForResult(i, 1);
    } catch (ActivityNotFoundException ex) {
      message("未找到图片选择器");
    }
  }

  @Override
  protected void onActivityResult(int request, int code, Intent data) {
    super.onActivityResult(request, code, data);
    if (request != 1 || code != RESULT_OK || data == null || data.getData() == null) return;
    Apps.worker.execute(
        () -> {
          try {
            Bitmap src =
                ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(getContentResolver(), data.getData()),
                    (d, info, s) -> {
                      d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                      int longest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                      if (longest > 2400) d.setTargetSampleSize((longest + 2399) / 2400);
                    });
            runOnUiThread(
                () -> {
                  if (!isFinishing() && !isDestroyed()) crop(src);
                });
          } catch (IOException | RuntimeException e) {
            runOnUiThread(() -> message("无法读取图片，请换一张"));
          }
        });
  }

  private void crop(Bitmap src) {
    LinearLayout panel = column();
    Crop crop = new Crop(this, src);
    int w =
        Math.min(
            getResources().getDisplayMetrics().widthPixels - dp(88),
            getResources().getDisplayMetrics().heightPixels / 2);
    panel.addView(text("拖动定位，双指缩放", 14, MUTED), -1, dp(44));
    panel.addView(crop, w, w);
    new AlertDialog.Builder(this)
        .setTitle("裁剪预览  1∶1")
        .setView(panel)
        .setNegativeButton("取消", null)
        .setPositiveButton(
            "使用图片",
            (dialog, id) -> {
              try (FileOutputStream out = new FileOutputStream(Pad.file(this, "bg"))) {
                if (!crop.export().compress(Bitmap.CompressFormat.PNG, 100, out))
                  throw new IOException();
                change(pref.edit().putBoolean("image", true));
              } catch (IOException e) {
                message("保存图片失败");
              }
            })
        .show();
  }
}
