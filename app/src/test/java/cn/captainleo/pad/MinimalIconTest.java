package cn.captainleo.pad;

import static org.junit.Assert.*;

import java.io.File;
import org.junit.Test;

public class MinimalIconTest {
  private static final int SIZE = 64;

  private static int[] solid(int color) {
    int[] px = new int[SIZE * SIZE];
    java.util.Arrays.fill(px, color);
    return px;
  }

  private static int[] plateWithCross(int bg, int fg) {
    int[] px = solid(bg);
    for (int y = 0; y < SIZE; y++) {
      for (int x = 0; x < SIZE; x++) {
        boolean vertical = Math.abs(x - SIZE / 2) <= 4 && y >= 14 && y < SIZE - 14;
        boolean horizontal = Math.abs(y - SIZE / 2) <= 4 && x >= 14 && x < SIZE - 14;
        if (vertical || horizontal) px[y * SIZE + x] = fg;
      }
    }
    return px;
  }

  private static int[] transparentWithCross(int fg) {
    return plateWithCross(0x00000000, fg);
  }

  private static int[] coloredDiscWithWhiteCross(int discColor) {
    int[] px = new int[SIZE * SIZE];
    int cx = SIZE / 2, cy = SIZE / 2, r = SIZE / 2 - 4;
    for (int y = 0; y < SIZE; y++) {
      for (int x = 0; x < SIZE; x++) {
        int dx = x - cx, dy = y - cy;
        if (dx * dx + dy * dy <= r * r) {
          boolean cross =
              (Math.abs(dx) <= 4 && Math.abs(dy) <= 16) || (Math.abs(dy) <= 4 && Math.abs(dx) <= 16);
          px[y * SIZE + x] = cross ? 0xffffffff : discColor;
        }
      }
    }
    return px;
  }

  private static int[] denseGradientWithStripe() {
    int[] px = new int[SIZE * SIZE];
    for (int y = 0; y < SIZE; y++) {
      for (int x = 0; x < SIZE; x++) {
        int r = (x * 255) / SIZE;
        int g = (y * 255) / SIZE;
        int b = ((x + y) * 127) / SIZE;
        boolean ring = Math.abs(Math.hypot(x - SIZE / 2.0, y - SIZE / 2.0) - 18) < 2.2;
        px[y * SIZE + x] = ring ? 0xffffffff : (0xff000000 | (r << 16) | (g << 8) | b);
      }
    }
    return px;
  }

  private static void assertAllWhite(int[] argb) {
    for (int px : argb) {
      int a = px >>> 24;
      if (a > 0) assertEquals("Non-transparent pixel must be pure white", 0x00ffffff, px & 0x00ffffff);
    }
  }

  @Test
  public void curatedRegistryCoversRequiredAppsAndDrawablesExist() {
    assertTrue("Need at least 30 distinct minimal glyphs", MinimalGlyphs.allGlyphKeys().size() >= 30);
    String[] required = {
      "com.tencent.mm",
      "com.tencent.mobileqq",
      "com.xingin.xhs",
      "com.ss.android.ugc.aweme",
      "tv.danmaku.bili",
      "com.douban.frodo",
      "com.ss.android.lark",
      "com.zhihu.android",
      "com.sina.weibo",
      "com.discord",
      "com.eg.android.AlipayGphone",
      "com.sankuai.meituan",
      "com.dianping.v1",
      "com.autonavi.minimap",
      "com.taobao.taobao",
      "com.taobao.idlefish",
      "com.jingdong.app.mall",
      "com.xunmeng.pinduoduo",
      "com.sdu.didi.psnger",
      "com.tencent.weread",
      "com.coolapk.market",
      "com.hpbr.bosszhipin",
      "com.lietou.mishu",
      "com.lianjia.beike",
      "com.android.settings",
      "com.android.gallery3d",
      "com.android.documentsui",
      "nextapp.fx",
      "org.lineageos.aperture",
      "com.android.dialer",
      "com.android.messaging",
      "org.mozilla.firefox",
      "com.android.chrome",
      "org.lineageos.etar",
      "com.android.deskclock",
      "com.android.calculator2",
      "org.lineageos.recorder",
      "com.tailscale.ipn",
      "com.tianacloud.console",
      "com.merach.bridge"
    };
    for (String pkg : required) {
      String key = MinimalGlyphs.keyForPackage(pkg);
      assertNotNull("Missing curated glyph for " + pkg, key);
      assertEquals(key, MinimalGlyphs.keyForComponent(pkg + "/.MainActivity"));
      assertTrue("Missing drawable resource for " + key, MinimalGlyphs.drawableRes(key) != 0);
    }
    File appRes = new File("src/main/res/drawable");
    File packRes = new File("../iconpack/src/main/res/drawable");
    for (String key : MinimalGlyphs.allGlyphKeys()) {
      assertTrue("Missing app vector XML for " + key, new File(appRes, "ic_min_" + key + ".xml").isFile());
      assertTrue(
          "Missing iconpack vector XML for " + key,
          new File(packRes, "ic_min_" + key + ".xml").isFile());
    }
  }

  @Test
  public void cacheKeyIncludesStyleOpacityAndPack() {
    String color = IconStyle.cacheKey("a/b", 120, IconStyle.MODE_COLOR, -1, 90, "", true, 16);
    String minimal = IconStyle.cacheKey("a/b", 120, IconStyle.MODE_MINIMAL, -1, 90, "", true, 16);
    String alpha80 = IconStyle.cacheKey("a/b", 120, IconStyle.MODE_MINIMAL, -1, 80, "", true, 16);
    String packA =
        IconStyle.cacheKey("a/b", 120, IconStyle.MODE_PACK, -1, 90, "pkg.pack.a", true, 16);
    String packB =
        IconStyle.cacheKey("a/b", 120, IconStyle.MODE_PACK, -1, 90, "pkg.pack.b", true, 16);
    String packFb =
        IconStyle.cacheKey("a/b", 120, IconStyle.MODE_PACK, -1, 90, "pkg.pack.a", false, 16);
    assertNotEquals(color, minimal);
    assertNotEquals(minimal, alpha80);
    assertNotEquals(minimal, packA);
    assertNotEquals(packA, packB);
    assertNotEquals(packA, packFb);
  }

  @Test
  public void monochromePathAcceptsSparseAndRejectsSolidOrBlank() {
    int[] sparse = MinimalIcon.extractFromMonochrome(transparentWithCross(0xff222222), SIZE, SIZE);
    assertNotNull(sparse);
    assertAllWhite(sparse);
    float cov = MinimalIcon.alphaCoverage(sparse);
    assertTrue("Expected sparse coverage, got " + cov, cov > 0.05f && cov < 0.35f);

    assertNull("Solid white block must be rejected", MinimalIcon.extractFromMonochrome(solid(0xffffffff), SIZE, SIZE));
    assertNull("Blank image must be rejected", MinimalIcon.extractFromMonochrome(solid(0x00000000), SIZE, SIZE));
  }

  @Test
  public void foregroundPathPreservesSymbolAndStripsSolidBadgePlate() {
    int[] pureSymbol = MinimalIcon.extractFromForeground(transparentWithCross(0xff18a058), SIZE, SIZE);
    assertNotNull(pureSymbol);
    assertAllWhite(pureSymbol);
    assertTrue(MinimalIcon.alphaCoverage(pureSymbol) < 0.35f);

    int[] badge = MinimalIcon.extractFromForeground(coloredDiscWithWhiteCross(0xff2080f0), SIZE, SIZE);
    assertNotNull(badge);
    assertAllWhite(badge);
    float cov = MinimalIcon.alphaCoverage(badge);
    assertTrue("Must strip colored disc instead of turning into solid white disc, cov=" + cov, cov > 0.05f && cov < 0.35f);
    assertEquals("Center of cross must remain opaque white", 255, badge[(SIZE / 2) * SIZE + (SIZE / 2)] >>> 24);
    assertEquals("Outer disc plate must be keyed transparent", 0, badge[(SIZE / 2 - 20) * SIZE + (SIZE / 2 - 14)] >>> 24);
  }

  @Test
  public void colorBitmapFallbackHandlesLightDarkGradientAndUniformInputs() {
    // Light background + colored logo
    int[] light = MinimalIcon.extractFromColorBitmap(plateWithCross(0xfffafafa, 0xffe53935), SIZE, SIZE);
    assertAllWhite(light);
    float lightCov = MinimalIcon.alphaCoverage(light);
    assertTrue("Light bg keying coverage=" + lightCov, lightCov > 0.05f && lightCov < 0.35f);

    // Dark background + bright logo
    int[] dark = MinimalIcon.extractFromColorBitmap(plateWithCross(0xff162030, 0xffffc107), SIZE, SIZE);
    assertAllWhite(dark);
    float darkCov = MinimalIcon.alphaCoverage(dark);
    assertTrue("Dark bg keying coverage=" + darkCov, darkCov > 0.05f && darkCov < 0.35f);

    // Dense gradient + ring -> contour extraction, never solid block
    int[] gradient = MinimalIcon.extractFromColorBitmap(denseGradientWithStripe(), SIZE, SIZE);
    assertAllWhite(gradient);
    float gradCov = MinimalIcon.alphaCoverage(gradient);
    assertTrue("Gradient contour coverage=" + gradCov, gradCov >= 0.015f && gradCov <= 0.56f);

    // Uniform solid block -> hollow frame safety net, never solid white square or blank
    int[] flat = MinimalIcon.extractFromColorBitmap(solid(0xff009688), SIZE, SIZE);
    assertAllWhite(flat);
    float flatCov = MinimalIcon.alphaCoverage(flat);
    assertTrue("Uniform fallback must produce hollow frame, cov=" + flatCov, flatCov > 0.08f && flatCov < 0.40f);
    assertEquals("Hollow frame center must be transparent", 0, flat[(SIZE / 2) * SIZE + (SIZE / 2)] >>> 24);
  }

  @Test
  public void whiteMonochromeDetectorDistinguishesMinimalPackFromColoredPack() {
    assertTrue(MinimalIcon.isWhiteMonochrome(transparentWithCross(0xffffffff)));
    assertFalse(MinimalIcon.isWhiteMonochrome(transparentWithCross(0xff2080f0)));
    assertFalse(MinimalIcon.isWhiteMonochrome(solid(0xffffffff)));
  }
}
