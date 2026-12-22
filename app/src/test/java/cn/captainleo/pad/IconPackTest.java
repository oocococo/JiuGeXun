package cn.captainleo.pad;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

public class IconPackTest {
  @Test
  public void parsesAppFilterAndResolvesComponentAndPackageFallbacks() {
    String xml =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<resources>\n"
            + "  <item component=\"ComponentInfo{com.tencent.mm/com.tencent.mm.ui.LauncherUI}\" drawable=\"ic_min_wechat\" />\n"
            + "  <item component=\"ComponentInfo{com.example.short/.HomeActivity}\" drawable=\"ic_min_home\" />\n"
            + "  <item component=\"invalid\" drawable=\"ignored\" />\n"
            + "</resources>\n";
    IconPack.Mapping mapping =
        IconPack.parseXmlStream(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

    assertEquals("ic_min_wechat", mapping.lookup("com.tencent.mm/com.tencent.mm.ui.LauncherUI"));
    assertEquals("ic_min_wechat", mapping.lookup("com.tencent.mm/.ui.LauncherUI"));
    assertEquals("ic_min_wechat", mapping.lookup("com.tencent.mm/com.tencent.mm.other.Alias"));
    assertEquals("ic_min_home", mapping.lookup("com.example.short/com.example.short.HomeActivity"));
    assertEquals("ic_min_home", mapping.lookup("com.example.short/.HomeActivity"));
    assertNull(mapping.lookup("com.unlisted.app/.Main"));
  }

  @Test
  public void bundledIconPackAppFilterMapsToExistingDrawables() throws IOException {
    File appFilter = new File("../iconpack/src/main/assets/appfilter.xml");
    assertTrue("iconpack assets/appfilter.xml must exist", appFilter.isFile());
    IconPack.Mapping mapping;
    try (InputStream in = new FileInputStream(appFilter)) {
      mapping = IconPack.parseXmlStream(in);
    }
    assertTrue("iconpack should map at least 40 apps", mapping.byPackage.size() >= 40);
    File drawableDir = new File("../iconpack/src/main/res/drawable");
    for (String drawable : mapping.byComponent.values()) {
      assertTrue(
          "Missing iconpack drawable " + drawable,
          new File(drawableDir, drawable + ".xml").isFile());
    }
    assertEquals("ic_min_wechat", mapping.lookup("com.tencent.mm/com.tencent.mm.ui.LauncherUI"));
    assertEquals("ic_min_amap", mapping.lookup("com.autonavi.minimap/com.autonavi.map.activity.SplashActivity"));
    assertEquals("ic_min_settings", mapping.lookup("com.android.settings/com.android.settings.Settings"));
  }
}
