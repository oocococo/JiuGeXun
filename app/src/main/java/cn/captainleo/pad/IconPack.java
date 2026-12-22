package cn.captainleo.pad;

import android.content.*;
import android.content.pm.*;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.drawable.Drawable;
import java.io.*;
import java.util.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;
import org.xmlpull.v1.XmlPullParser;

/** Discovers standard launcher icon packs and loads icons via appfilter.xml. */
final class IconPack {
  static final String[] THEME_ACTIONS = {
    "org.adw.launcher.THEMES",
    "com.novalauncher.THEME",
    "com.gau.go.launcherex.theme",
    "com.anddoes.launcher.THEME"
  };

  static final class Info {
    final String pkg, label;

    Info(String pkg, String label) {
      this.pkg = pkg;
      this.label = label;
    }
  }

  static final class Mapping {
    final Map<String, String> byComponent;
    final Map<String, String> byPackage;

    Mapping(Map<String, String> byComponent, Map<String, String> byPackage) {
      this.byComponent = Collections.unmodifiableMap(byComponent);
      this.byPackage = Collections.unmodifiableMap(byPackage);
    }

    String lookup(String componentId) {
      if (componentId == null || componentId.isEmpty()) return null;
      String direct = byComponent.get(componentId);
      if (direct != null) return direct;
      int slash = componentId.indexOf('/');
      if (slash > 0) {
        String pkg = componentId.substring(0, slash);
        String cls = componentId.substring(slash + 1);
        if (cls.startsWith(".")) {
          String expanded = byComponent.get(pkg + "/" + pkg + cls);
          if (expanded != null) return expanded;
        } else if (cls.startsWith(pkg + ".")) {
          String shortened = byComponent.get(pkg + "/" + cls.substring(pkg.length()));
          if (shortened != null) return shortened;
        }
        return byPackage.get(pkg);
      }
      return byPackage.get(componentId);
    }

    boolean isEmpty() {
      return byComponent.isEmpty() && byPackage.isEmpty();
    }
  }

  private static final class Loaded {
    final Resources res;
    final Mapping mapping;

    Loaded(Resources res, Mapping mapping) {
      this.res = res;
      this.mapping = mapping;
    }
  }

  private static final Map<String, Loaded> cache = new HashMap<>();

  static synchronized void clearCache() {
    cache.clear();
  }

  static List<Info> discover(Context c) {
    PackageManager pm = c.getPackageManager();
    Map<String, String> found = new LinkedHashMap<>();
    for (String action : THEME_ACTIONS) {
      Intent query = new Intent(action);
      for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
        ActivityInfo ai = r.activityInfo;
        if (ai == null || c.getPackageName().equals(ai.packageName)) continue;
        if (found.containsKey(ai.packageName)) continue;
        CharSequence label = ai.applicationInfo != null ? pm.getApplicationLabel(ai.applicationInfo) : r.loadLabel(pm);
        found.put(ai.packageName, label == null ? ai.packageName : label.toString());
      }
    }
    List<Info> out = new ArrayList<>();
    for (Map.Entry<String, String> e : found.entrySet()) out.add(new Info(e.getKey(), e.getValue()));
    out.sort(Comparator.comparing(i -> i.label, String.CASE_INSENSITIVE_ORDER));
    return out;
  }

  static Drawable loadDrawable(Context c, String packPkg, String componentId) {
    if (packPkg == null || packPkg.isEmpty() || componentId == null || componentId.isEmpty())
      return null;
    Loaded loaded = loadPack(c, packPkg);
    if (loaded == null) return null;
    String drawableName = loaded.mapping.lookup(componentId);
    if (drawableName == null || drawableName.isEmpty()) return null;
    int resId = loaded.res.getIdentifier(drawableName, "drawable", packPkg);
    if (resId == 0) resId = loaded.res.getIdentifier(drawableName, "mipmap", packPkg);
    if (resId == 0) return null;
    try {
      return loaded.res.getDrawable(resId, null);
    } catch (Resources.NotFoundException e) {
      return null;
    }
  }

  private static synchronized Loaded loadPack(Context c, String packPkg) {
    if (cache.containsKey(packPkg)) return cache.get(packPkg);
    try {
      Resources res = c.getPackageManager().getResourcesForApplication(packPkg);
      Mapping mapping = null;
      int xmlId = res.getIdentifier("appfilter", "xml", packPkg);
      if (xmlId != 0) {
        try (XmlResourceParser parser = res.getXml(xmlId)) {
          mapping = parseXmlPull(parser);
        }
      }
      if (mapping == null || mapping.isEmpty()) {
        try (InputStream in = res.getAssets().open("appfilter.xml")) {
          mapping = parseXmlStream(in);
        } catch (IOException ignored) {
        }
      }
      if (mapping == null) mapping = new Mapping(Collections.emptyMap(), Collections.emptyMap());
      Loaded loaded = new Loaded(res, mapping);
      cache.put(packPkg, loaded);
      return loaded;
    } catch (PackageManager.NameNotFoundException | RuntimeException e) {
      cache.put(packPkg, null);
      return null;
    }
  }

  static Mapping parseXmlPull(XmlPullParser parser) {
    Map<String, String> byComp = new HashMap<>();
    Map<String, String> byPkg = new HashMap<>();
    try {
      int event = parser.getEventType();
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && "item".equals(parser.getName())) {
          recordItem(
              parser.getAttributeValue(null, "component"),
              parser.getAttributeValue(null, "drawable"),
              byComp,
              byPkg);
        }
        event = parser.next();
      }
    } catch (Exception ignored) {
    }
    return new Mapping(byComp, byPkg);
  }

  /** Pure-Java XML stream parser for assets/appfilter.xml and JVM unit tests. */
  static Mapping parseXmlStream(InputStream in) {
    Map<String, String> byComp = new HashMap<>();
    Map<String, String> byPkg = new HashMap<>();
    try {
      SAXParserFactory factory = SAXParserFactory.newInstance();
      factory.setNamespaceAware(false);
      factory
          .newSAXParser()
          .parse(
              in,
              new DefaultHandler() {
                @Override
                public void startElement(
                    String uri, String localName, String qName, Attributes attrs) {
                  if ("item".equals(qName)) {
                    recordItem(
                        attrs.getValue("component"), attrs.getValue("drawable"), byComp, byPkg);
                  }
                }
              });
    } catch (Exception ignored) {
    }
    return new Mapping(byComp, byPkg);
  }

  static void recordItem(
      String component, String drawable, Map<String, String> byComp, Map<String, String> byPkg) {
    if (component == null || drawable == null) return;
    String name = drawable.trim();
    if (name.isEmpty()) return;
    String normalized = extractComponentInfo(component);
    if (normalized == null) return;
    byComp.putIfAbsent(normalized, name);
    int slash = normalized.indexOf('/');
    if (slash > 0) {
      String pkg = normalized.substring(0, slash);
      String cls = normalized.substring(slash + 1);
      if (cls.startsWith(".")) byComp.putIfAbsent(pkg + "/" + pkg + cls, name);
      else if (cls.startsWith(pkg + ".")) byComp.putIfAbsent(pkg + "/" + cls.substring(pkg.length()), name);
      byPkg.putIfAbsent(pkg, name);
    }
  }

  static String extractComponentInfo(String raw) {
    if (raw == null) return null;
    String trimmed = raw.trim();
    if (trimmed.startsWith("ComponentInfo{") && trimmed.endsWith("}")) {
      trimmed = trimmed.substring("ComponentInfo{".length(), trimmed.length() - 1).trim();
    }
    return trimmed.contains("/") ? trimmed : null;
  }
}
