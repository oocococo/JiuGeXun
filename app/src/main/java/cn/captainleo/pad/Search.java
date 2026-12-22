package cn.captainleo.pad;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Search extends Ui {
  // Keep receiving rapid retries in the same window instead of handing touches
  // back to the launcher and opening a new Activity for the very next digit.
  private static final int RETRY_MS = 1500;
  private String query = "";
  private final Runnable releaseKeyboard =
      () -> {
        if (query.isEmpty()) finish();
      };
  private FrameLayout panel, idle;
  private TextView message;
  private List<Apps> apps;
  private final java.util.function.Consumer<List<Apps>> indexChanged =
      snapshot -> {
        if (apps != snapshot && !isFinishing() && !isDestroyed()) {
          apps = snapshot;
          render();
        }
      };
  private FrameLayout root;
  private View dots;
  private HorizontalScrollView strip;
  private FrameLayout results;
  private final List<Apps> hits = new ArrayList<>();
  private final List<View> pool = new ArrayList<>();
  private int iconDp;
  private int pageWidth, gridHeight, gridPadding;
  private float gridScale;
  private int pairedId, cols, rows;
  private final Map<String, Integer> preferred = new HashMap<>();

  private void restoreSmart() {
    if (pairedId == 0) return;
    Smart.cover(this, pairedId, false);
    pairedId = 0;
  }

  private boolean rewinding;
  private boolean showLabels;
  private boolean lightBackground;
  private Intent anchorIntent;
  KeySpacing spacing;
  private Calibration session;
  private CalibrationGuide guide;
  private boolean choosingArea;
  private int layoutRetries;
  private final Runnable retry =
      () -> {
        if (!isFinishing() && !isDestroyed()) position();
      };

  private TextView caption(String title, int size) {
    TextView label = text(title, size, lightBackground ? 0xff102f2c : Color.WHITE);
    label.setShadowLayer(dp(2), 0, dp(.5f), lightBackground ? 0xaaffffff : 0xe6000000);
    return label;
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    int key = getIntent().getIntExtra("key", -1);
    anchorIntent = getIntent();
    if (key < 0 || key >= Pad.KEYS.length) {
      finish();
      return;
    }
    if (state != null && state.getBoolean("testing")) {
      Toast.makeText(this, "屏幕已变化，请在桌面重新点退格、4 校准。", Toast.LENGTH_LONG).show();
      finish();
      return;
    }
    observeLauncher(anchorIntent);
    Window window = getWindow();
    window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
    window.setStatusBarColor(Color.TRANSPARENT);
    window.setNavigationBarColor(Color.TRANSPARENT);
    WindowManager.LayoutParams wlp = window.getAttributes();
    wlp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
    window.setAttributes(wlp);
    window.setStatusBarContrastEnforced(false);
    window.setNavigationBarContrastEnforced(false);
    if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
    else
      window
          .getDecorView()
          .setSystemUiVisibility(
              View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                  | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                  | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    // Lay out the targets and candidates before drawing the first frame. The root's
    // screen origin and insets are available once Android assigns it its actual size.
    root =
        new FrameLayout(this) {
          @Override
          protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            if (w <= 0 || h <= 0 || isFinishing()) return;
            position();
            int width = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
            int height = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
            for (int i = 0; i < getChildCount(); i++)
              measureChildWithMargins(getChildAt(i), width, 0, height, 0);
          }
        };
    root.setOnClickListener(
        v -> {
          if (guide != null) guide.backgroundTap();
          else finish();
        });
    setContentView(root);
    if (state != null) query = state.getString("query", "");
    else query = SearchInput.edit("", key);
    if (query.isEmpty()) {
      finish();
      return;
    }
    if (testing()) return;
    apps = AppIndex.watch(this, indexChanged);
  }

  @Override
  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("query", query);
    b.putBoolean("testing", testing());
  }

  @Override
  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    if (isFinishing() || testing() || choosingArea) return;
    int id = widgetId(i);
    boolean changed = id != widgetId(anchorIntent) || compact(i) != compact(anchorIntent);
    if (changed) {
      query = "";
      setIntent(i);
    }
    // Another launcher tap can arrive while the first window is still being laid out.
    if (changed
        || (panel == null
            && (i.getSourceBounds() != null
                || i.hasExtra(RemoteViews.EXTRA_SHARED_ELEMENT_BOUNDS)))) {
      anchorIntent = i;
      observeLauncher(i);
      layoutRetries = 0;
      if (root.getWidth() > 0) position();
    }
    if (!testing()) press(i.getIntExtra("key", 9));
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
      root.removeCallbacks(releaseKeyboard);
      if (guide != null) guide.record(e);
    }
    boolean handled = super.dispatchTouchEvent(e);
    if (query.isEmpty()
        && (e.getActionMasked() == MotionEvent.ACTION_UP
            || e.getActionMasked() == MotionEvent.ACTION_CANCEL)) scheduleRelease();
    return handled;
  }

  private boolean hadFocus;
  private final Handler launchHandler = new Handler(Looper.getMainLooper());
  private final Runnable abandonLaunch = this::finish;

  @Override
  public void onWindowFocusChanged(boolean focused) {
    super.onWindowFocusChanged(focused);
    if (focused) hadFocus = true;
  }

  @Override
  protected void onStart() {
    super.onStart();
    launchHandler.removeCallbacks(abandonLaunch);
    if (pairedId != 0 && !query.isEmpty()) Smart.cover(this, pairedId, true);
  }

  @Override
  protected void onStop() {
    super.onStop();
    if (isChangingConfigurations() || isFinishing()) return;
    // Before first focus, another widget tap can bring the launcher to the front
    // on DOWN and deliver a new intent on UP. Preserve the first key across that gap.
    if (!hadFocus && !testing() && widgetId(anchorIntent) > 0)
      launchHandler.postDelayed(abandonLaunch, 500);
    else finish();
  }

  @Override
  public void finish() {
    if (choosingArea && PairSmart.selected(this)) PairSmart.reset(this);
    restoreSmart();
    super.finish();
  }

  @Override
  protected void onDestroy() {
    launchHandler.removeCallbacks(abandonLaunch);
    restoreSmart();
    AppIndex.remove(indexChanged);
    if (root != null) {
      root.removeCallbacks(releaseKeyboard);
      root.removeCallbacks(retry);
    }
    super.onDestroy();
  }

  private void scheduleRelease() {
    root.removeCallbacks(releaseKeyboard);
    root.postDelayed(releaseKeyboard, RETRY_MS);
  }

  private void press(int k) {
    if (isFinishing()) return;
    root.removeCallbacks(releaseKeyboard);
    query = SearchInput.edit(query, k);
    if (query.isEmpty()) scheduleRelease();
    render();
  }

  private FrameLayout.LayoutParams at(int x, int y, int w, int h) {
    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.LEFT);
    params.leftMargin = x;
    params.topMargin = y;
    return params;
  }

  private static int widgetId(Intent intent) {
    return intent.getIntExtra(
        AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
  }

  private static boolean compact(Intent intent) {
    return intent.getBooleanExtra("compact", false);
  }

  private void awaitLayout(String reason) {
    if (layoutRetries++ < 3) {
      root.postOnAnimation(retry);
      return;
    }
    android.util.Log.w("PadAnchor", reason);
    finish();
  }

  private boolean testing() {
    return session != null && session.guided;
  }

  private void observeLauncher(Intent intent) {
    session = null;
    spacing = null;
    int id = widgetId(intent), key = intent.getIntExtra("key", -1);
    Rect r = intent.getSourceBounds();
    if (id <= 0 || key < 0 || key >= Pad.KEYS.length) return;
    if (r == null || r.isEmpty()) r = keyboardBounds(intent);
    if (r == null || r.isEmpty()) {
      Calibration.missing(this, id, key);
      return;
    }
    Grid grid = compact(intent) ? Grid.COMPACT : Grid.LARGE;
    Display display = getWindowManager().getDefaultDisplay();
    android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
    String scope =
        grid
            + ":"
            + display.getDisplayId()
            + ":"
            + display.getRotation()
            + ":"
            + metrics.widthPixels
            + ":"
            + metrics.heightPixels
            + ":"
            + metrics.densityDpi
            + ":"
            + intent.getIntExtra("widthDp", 0)
            + ":"
            + intent.getIntExtra("heightDp", 0);
    session =
        Calibration.observe(
            this, id, grid, scope, new KeySpacing.Cell(key, r.left, r.top, r.width(), r.height()));
    if (session != null) spacing = session.spacing;
  }

  private static Rect keyboardBounds(Intent intent) {
    // Main owns the preview and passes its complete rectangle directly.
    if (!intent.hasExtra(AppWidgetManager.EXTRA_APPWIDGET_ID)) return intent.getSourceBounds();
    return markerBounds(intent);
  }

  static Rect markerBounds(Intent intent) {
    Bundle markers = intent.getBundleExtra(RemoteViews.EXTRA_SHARED_ELEMENT_BOUNDS);
    if (markers == null) return null;
    Rect start = markers.getParcelable(Pad.ORIGIN);
    Rect end = markers.getParcelable(Pad.END);
    if (start == null
        || end == null
        || start.isEmpty()
        || end.isEmpty()
        || start.left >= end.left
        || start.top >= end.top) return null;
    return new Rect(start.left, start.top, end.right, end.bottom);
  }

  private void position() {
    root.removeCallbacks(retry);
    int w = root.getWidth(), h = root.getHeight();
    if (w <= 0 || h <= 0 || root.getDisplay() == null) {
      awaitLayout("window not ready");
      return;
    }
    WindowInsets insets = root.getRootWindowInsets();
    Rect safe = new Rect(0, 0, w, h);
    if (Build.VERSION.SDK_INT >= 30) {
      if (insets == null) {
        awaitLayout("waiting for insets");
        return;
      }
      Insets bars =
          insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
      safe.set(bars.left, bars.top, w - bars.right, h - bars.bottom);
    }
    if (safe.isEmpty()) {
      awaitLayout("invalid insets");
      return;
    }

    Grid grid = compact(anchorIntent) ? Grid.COMPACT : Grid.LARGE;
    int id = widgetId(anchorIntent);
    int rotation = root.getDisplay().getRotation(), display = root.getDisplay().getDisplayId();
    int[] origin = new int[2];
    root.getLocationOnScreen(origin);
    Rect measured = keyboardBounds(anchorIntent);
    Anchor a = null;
    if (measured != null) {
      a =
          Anchor.measured(
              grid,
              measured.left - origin[0],
              measured.top - origin[1],
              measured.right - origin[0],
              measured.bottom - origin[1],
              w,
              h,
              dp(12),
              dp(16));
    }
    Rect bounds = anchorIntent.getSourceBounds();
    if ((bounds == null || bounds.isEmpty()) && session != null) bounds = measured;
    boolean missing = a == null && (bounds == null || bounds.isEmpty());
    if (a == null) {
      Anchor previous =
          Pad.recent.lookup(id, grid, w, h, rotation, display, SystemClock.elapsedRealtime());
      if (missing) {
        a = previous;
      } else if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
        a =
            Anchor.resolve(
                grid,
                anchorIntent.getIntExtra("key", -1),
                bounds.left - origin[0],
                bounds.top - origin[1],
                bounds.width(),
                bounds.height(),
                w,
                h,
                dp(anchorIntent.getIntExtra("widthDp", 0)),
                dp(anchorIntent.getIntExtra("heightDp", 0)),
                dp(12),
                dp(16));
        if (a != null && a.width != bounds.width())
          a = a.refine(previous, grid, anchorIntent.getIntExtra("key", -1));
      }
    }
    boolean adjusted = false;
    KeySpacing.Cell cell = null;
    if ((testing() || spacing != null) && bounds != null && !bounds.isEmpty()) {
      cell =
          new KeySpacing.Cell(
              anchorIntent.getIntExtra("key", -1),
              bounds.left - origin[0],
              bounds.top - origin[1],
              bounds.width(),
              bounds.height());
      if (spacing != null && !spacing.agreesWith(a, grid, cell)) {
        Anchor aligned = spacing.align(grid, cell, w, h, dp(12), dp(16));
        if (aligned != null) {
          a = aligned;
          adjusted = true;
        } else if (testing()) spacing = null;
      }
    }
    if (testing() && (a == null || spacing == null)) {
      root.removeAllViews();
      guide = new CalibrationGuide(this, root, session, cell, safe, a, retry);
      return;
    }
    if (a == null) {
      if (!missing) Pad.recent.forget(id);
      awaitLayout(missing ? "no location" : "inconsistent bounds");
      return;
    }
    int x = a.x, y = a.y, width = a.width, height = a.height;
    Placement p =
        Placement.choose(
            safe.left,
            safe.top,
            safe.right,
            safe.bottom,
            x,
            y,
            width,
            height,
            dp(Math.max(88, IconStyle.size(this) + 26)),
            dp(4));
    Anchor area = testing() ? null : PairSmart.target(this, id, a, origin, w, h, grid, bounds);
    if (area == null && !testing() && id > 0 && PairSmart.selected(this)) {
      choosingArea = true;
      panel = null;
      root.removeAllViews();
      root.addView(
          new PairGuide(
              this,
              a,
              id,
              origin,
              () -> {
                choosingArea = false;
                position();
              }),
          -1,
          -1);
      return;
    }
    choosingArea = false;
    int target = area == null ? 0 : Pad.prefs(this).getInt(PairSmart.SMART, 0);
    if (target != pairedId) restoreSmart();
    pairedId = target;
    preferred.clear();
    if (pairedId != 0) {
      p = new Placement(Placement.Side.ABOVE, area.x, area.y, area.width, area.height);
      if (Usage.allowed(this))
        for (String pkg : Usage.order(this)) preferred.put(pkg, preferred.size());
    }
    if (pairedId == 0 && !testing() && !p.usableAlongside(x, y, width, height, dp(32))) {
      awaitLayout("no room for results");
      return;
    }
    if (!missing && !testing())
      Pad.recent.remember(a, id, grid, w, h, rotation, display, SystemClock.elapsedRealtime());
    layoutRetries = 0;
    root.removeAllViews();
    idle = null;
    pool.clear();
    hits.clear();

    // The launcher owns all visible keys. This layout supplies only hit targets.
    View keys =
        getLayoutInflater()
            .inflate(grid == Grid.COMPACT ? R.layout.pad_compact : R.layout.pad, root, false);
    root.addView(keys, at(x, y, width, height));
    for (int i = 0; i < 12; i++) {
      final int key = i;
      View button = keys.findViewById(Pad.KEYS[i]);
      if (adjusted) {
        // The host scaled the already-laid-out widget. Divide its measured screen span
        // directly so a second pass of LinearLayout weights cannot move interior edges.
        int col = grid.column(i), row = grid.row(i);
        LinearLayout.LayoutParams keyLayout = (LinearLayout.LayoutParams) button.getLayoutParams();
        keyLayout.weight = 0;
        keyLayout.width = spacing.columnEdge(grid, col + 1) - spacing.columnEdge(grid, col);
        if (col == 0) {
          View line = (View) button.getParent();
          LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) line.getLayoutParams();
          lp.weight = 0;
          lp.height = spacing.rowEdge(grid, row + 1) - spacing.rowEdge(grid, row);
        }
      }
      button.setContentDescription(PadGlyph.contentDescription(i, Pad.showLetters(this)));
      button.setOnClickListener(
          v -> {
            if (testing()) guide.test(v, key);
            else press(key);
          });
    }

    if (testing()) {
      guide = new CalibrationGuide(this, root, session, cell, safe, a, retry);
      return;
    }
    panel = new FrameLayout(this);
    panel.setClickable(true);
    boolean preview = !getIntent().hasExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID);
    panel.setBackground(round(preview ? Main.PREVIEW_SURFACE : Color.TRANSPARENT, 20));
    panel.setClipToOutline(true);
    root.addView(panel, at(p.x, p.y, p.width, p.height));
    if (pairedId == 0) {
      ImageView background = new ImageView(this);
      background.setScaleType(ImageView.ScaleType.CENTER_CROP);
      background.setImageBitmap(Pad.background(this));
      background.setImageAlpha(Pad.backgroundAlpha(this));
      panel.addView(background, -1, -1);
    }
    lightBackground = Smart.light(this);
    int cellPad = getResources().getDimensionPixelSize(R.dimen.smart_cell_padding);
    int labelHeight = getResources().getDimensionPixelSize(R.dimen.smart_label_height);
    gridPadding = getResources().getDimensionPixelSize(R.dimen.smart_padding);
    SmartGrid smart = null;
    if (pairedId != 0) {
      Point host = Smart.hostSize(this, pairedId);
      smart = Smart.grid(this, host.x, host.y, new Rect(0, 0, p.width, p.height));
    }
    // The host may report post-scale dimensions even when it scales the entire
    // RemoteViews tree. Preserve the widget bitmap and mirror the measured transform.
    gridScale =
        PairBounds.searchScale(
            smart == null ? 0 : Pad.prefs(this).getFloat(PairSmart.SCALE, 0),
            PairSmart.markerScale(this, anchorIntent),
            smart == null ? 1 : smart.scale,
            a,
            grid,
            bounds == null ? 0 : bounds.width(),
            bounds == null ? 0 : bounds.height());
    int viewportWidth = Math.max(1, Math.round(p.width / gridScale) - 2 * gridPadding);
    int layoutHeight = Math.round(p.height / gridScale);
    int dotHeight, top;
    if (smart != null) {
      cols = smart.cols;
      rows = smart.rows;
      showLabels = smart.names;
      iconDp = smart.iconDp;
      pageWidth = Math.max(cols, viewportWidth);
      gridHeight = Math.max(rows, layoutHeight - 2 * gridPadding);
      top = gridPadding;
      // Dots occupy only the space above the first icon, never a row of the grid.
      int free = gridHeight / rows - dp(iconDp) - (showLabels ? labelHeight : 0);
      dotHeight = Math.min(dp(19), Math.round(gridScale * (top + Math.max(cellPad, free / 2))));
    } else {
      cols = rows = 1;
      iconDp = IconStyle.size(this);
      int columns = Math.max(1, Math.round(viewportWidth / (float) dp(66)));
      pageWidth =
          Math.min(
              viewportWidth,
              Math.max(dp(iconDp) + 2 * cellPad, Math.round(viewportWidth / (columns + .32f))));
      showLabels = p.height >= dp(52) && Pad.prefs(this).getBoolean("smartLabels", true);
      int free =
          layoutHeight - gridPadding - dp(iconDp) - 2 * cellPad - (showLabels ? labelHeight : 0);
      top = Math.min(dp(19), Math.max(dp(5), free));
      dotHeight = Math.round(gridScale * top);
      gridHeight = Math.max(1, layoutHeight - top - gridPadding);
    }
    strip = new HorizontalScrollView(this);
    strip.setHorizontalScrollBarEnabled(false);
    strip.setOverScrollMode(View.OVER_SCROLL_NEVER);
    strip.setFillViewport(true);
    results = new FrameLayout(this);
    strip.addView(results, -2, -1);
    strip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    strip.setPivotX(0);
    strip.setPivotY(0);
    strip.setScaleX(gridScale);
    strip.setScaleY(gridScale);
    strip.setTranslationX(gridScale * gridPadding);
    strip.setTranslationY(gridScale * top);
    panel.addView(strip, at(0, 0, viewportWidth, gridHeight));
    message = caption("", 13);
    panel.addView(message, at(0, dotHeight, p.width, p.height - dotHeight));
    dots = inputDots();
    panel.addView(dots, at(0, 0, p.width, Math.max(1, dotHeight)));
    int slots = (((viewportWidth + pageWidth - 1) / pageWidth) * cols + 2) * rows;
    for (int i = 0; i < slots; i++) {
      View view = tile();
      view.setVisibility(View.INVISIBLE);
      results.addView(view, pageWidth / cols, gridHeight / rows);
      pool.add(view);
    }
    strip.setOnScrollChangeListener(
        (v, scrollX, scrollY, oldX, oldY) -> {
          if (v == strip && !rewinding) bindVisible();
        });
    render();
  }

  private View inputDots() {
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setColor(lightBackground ? 0xff102f2c : Color.WHITE);
    paint.setShadowLayer(dp(1), 0, 0, lightBackground ? Color.WHITE : Color.BLACK);
    return new View(this) {
      @Override
      protected void onDraw(Canvas canvas) {
        int n = query.length();
        if (n == 0) return;
        float step = Math.min(dp(12), getWidth() * .85f / n);
        float radius = Math.min(Math.min(step * .3f, dp(3)), getHeight() * .4f);
        float start = (getWidth() - step * (n - 1)) / 2;
        for (int i = 0; i < n; i++)
          canvas.drawCircle(start + i * step, getHeight() / 2f, radius, paint);
      }
    };
  }

  private void render() {
    if (panel == null) return;
    if (query.isEmpty()) {
      panel.setVisibility(View.INVISIBLE);
      if (pairedId != 0) {
        Smart.cover(this, pairedId, false);
        showIdleTargets();
      }
      return;
    }
    if (idle != null) idle.setVisibility(View.INVISIBLE);
    if (pairedId != 0) Smart.cover(this, pairedId, true);
    dots.invalidate();
    dots.setContentDescription("已输入 " + query.length() + " 位");
    List<Apps> next = new ArrayList<>();
    if (apps == null) apps = AppIndex.peek();
    if (apps != null) {
      TreeMap<Integer, List<Apps>> order = new TreeMap<>();
      for (Apps app : apps) {
        int score = app.match.cost(query);
        if (score < Match.MISS) order.computeIfAbsent(score, n -> new ArrayList<>()).add(app);
      }
      for (List<Apps> group : order.values()) {
        if (!preferred.isEmpty())
          group.sort(
              Comparator.comparingInt(a -> preferred.getOrDefault(a.pkg(), Integer.MAX_VALUE)));
        next.addAll(group);
      }
    }
    // The strip, its background, and the same-position icons survive each edit.
    boolean moved = strip.getScrollX() != 0;
    if (moved) {
      rewinding = true;
      strip.scrollTo(0, 0);
      strip.fling(0);
      rewinding = false;
    }
    if (moved || !hits.equals(next)) {
      hits.clear();
      hits.addAll(next);
      int span = SmartGrid.edge(SmartGrid.width(hits.size(), cols, rows), cols, pageWidth);
      if (results.getMinimumWidth() != span) results.setMinimumWidth(span);
      bindVisible();
    }
    if (next.isEmpty()) message.setText(apps == null ? "正在整理应用…" : "没有匹配的应用");
    message.setVisibility(next.isEmpty() ? View.VISIBLE : View.INVISIBLE);
    panel.setVisibility(View.VISIBLE);
  }

  // While the keyboard waits for a quick retry, let taps on restored recommendations
  // open the same applications that the launcher would open after this window exits.
  private void showIdleTargets() {
    if (idle != null) {
      idle.setVisibility(View.VISIBLE);
      return;
    }
    if (apps == null || preferred.isEmpty()) return;
    idle = new FrameLayout(this);
    FrameLayout.LayoutParams bounds = (FrameLayout.LayoutParams) panel.getLayoutParams();
    root.addView(
        idle,
        at(
            bounds.leftMargin,
            bounds.topMargin,
            pageWidth + 2 * gridPadding,
            gridHeight + 2 * gridPadding));
    idle.setPivotX(0);
    idle.setPivotY(0);
    idle.setScaleX(gridScale);
    idle.setScaleY(gridScale);
    Set<Integer> used = new HashSet<>();
    for (Apps app : apps) {
      Integer slot = preferred.get(app.pkg());
      if (slot == null || slot >= cols * rows || !used.add(slot)) continue;
      View target = new View(this);
      target.setContentDescription(app.label);
      target.setOnClickListener(
          v -> {
            if (query.isEmpty()) {
              app.open(this);
              finish();
            }
          });
      int col = slot % cols, row = slot / cols;
      int x = SmartGrid.edge(col, cols, pageWidth), y = SmartGrid.edge(row, rows, gridHeight);
      idle.addView(
          target,
          at(
              gridPadding + x,
              gridPadding + y,
              SmartGrid.edge(col + 1, cols, pageWidth) - x,
              SmartGrid.edge(row + 1, rows, gridHeight) - y));
    }
  }

  private View tile() {
    View tile = getLayoutInflater().inflate(R.layout.smart_item, results, false);
    TextView label = tile.findViewById(R.id.smart_label);
    label.setVisibility(showLabels ? View.VISIBLE : View.GONE);
    label.setTextColor(lightBackground ? 0xff102f2c : Color.WHITE);
    tile.setOnClickListener(
        v -> {
          if (v.getParent() != results || isFinishing() || query.isEmpty()) return;
          Apps target = (Apps) v.getTag();
          if (target == null) return;
          target.open(this);
          finish();
        });
    return tile;
  }

  private void bindVisible() {
    int first = Math.max(0, strip.getScrollX() * cols / pageWidth - 1);
    int count = pool.size();
    for (int slot = first * rows; slot < first * rows + count; slot++) {
      int column = slot / rows, row = slot % rows;
      int i = SmartGrid.index(column, row, cols, rows);
      View tile = pool.get(slot % count);
      if (i >= hits.size()) {
        if (tile.getVisibility() == View.VISIBLE) {
          tile.setVisibility(View.INVISIBLE);
          tile.setTag(null);
        }
        continue;
      }
      Apps app = hits.get(i);
      int x = SmartGrid.edge(column, cols, pageWidth), y = SmartGrid.edge(row, rows, gridHeight);
      int w = SmartGrid.edge(column + 1, cols, pageWidth) - x;
      int h = SmartGrid.edge(row + 1, rows, gridHeight) - y;
      ViewGroup.LayoutParams lp = tile.getLayoutParams();
      if (lp.width != w || lp.height != h) {
        lp.width = w;
        lp.height = h;
        tile.setLayoutParams(lp);
      }
      if (tile.getTranslationY() != y) tile.setTranslationY(y);
      if (tile.getTranslationX() != x) tile.setTranslationX(x);
      if (tile.getTag() == app) continue;
      tile.setTag(app);
      tile.setContentDescription(app.label);
      ((ImageView) tile.findViewById(R.id.smart_icon)).setImageBitmap(app.icon(this, iconDp));
      ((TextView) tile.findViewById(R.id.smart_label)).setText(app.label);
      tile.setVisibility(View.VISIBLE);
    }
  }
}
