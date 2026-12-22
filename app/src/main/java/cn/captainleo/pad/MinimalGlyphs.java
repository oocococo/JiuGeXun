package cn.captainleo.pad;

import android.content.Context;
import android.graphics.drawable.Drawable;
import java.util.*;

/** Curated pure-white minimal vector symbol registry for common apps and system tools. */
final class MinimalGlyphs {
  private static final Map<String, String> PACKAGES;
  private static final Map<String, Integer> RESOURCES;

  static {
    Map<String, String> p = new LinkedHashMap<>();
    // Social & Content
    p.put("com.tencent.mm", "wechat");
    p.put("com.tencent.mobileqq", "qq");
    p.put("com.xingin.xhs", "xiaohongshu");
    p.put("com.ss.android.ugc.aweme", "douyin");
    p.put("tv.danmaku.bili", "bilibili");
    p.put("com.douban.frodo", "douban");
    p.put("com.ss.android.lark", "lark");
    p.put("com.zhihu.android", "zhihu");
    p.put("com.sina.weibo", "weibo");
    p.put("com.discord", "discord");
    p.put("com.tencent.weread", "weread");

    // Life, Commerce, Maps & Work
    p.put("com.eg.android.AlipayGphone", "alipay");
    p.put("com.sankuai.meituan", "meituan");
    p.put("com.dianping.v1", "dianping");
    p.put("com.autonavi.minimap", "amap");
    p.put("com.taobao.taobao", "taobao");
    p.put("com.taobao.idlefish", "xianyu");
    p.put("com.jingdong.app.mall", "jd");
    p.put("com.xunmeng.pinduoduo", "pinduoduo");
    p.put("com.sdu.didi.psnger", "didi");
    p.put("com.coolapk.market", "coolapk");
    p.put("com.hpbr.bosszhipin", "boss");
    p.put("com.lietou.mishu", "liepin");
    p.put("com.lianjia.beike", "beike");
    p.put("com.xiaomi.smarthome", "smarthome");
    p.put("com.haier.uhome.uplus", "smarthome");
    p.put("com.midea.ai.appliances", "smarthome");
    p.put("com.ganji.android.haoche_c", "car");
    p.put("com.ss.android.auto", "car");

    // System, Productivity & Tools
    p.put("com.android.settings", "settings");
    p.put("org.lineageos.lineagesettings", "settings");
    p.put("com.android.gallery3d", "gallery");
    p.put("com.google.android.apps.photos", "gallery");
    p.put("com.oneplus.gallery", "gallery");
    p.put("com.coloros.gallery3d", "gallery");
    p.put("com.miui.gallery", "gallery");
    p.put("com.android.documentsui", "files");
    p.put("nextapp.fx", "files");
    p.put("com.google.android.apps.nbu.files", "files");
    p.put("com.oneplus.filemanager", "files");
    p.put("org.lineageos.aperture", "camera");
    p.put("com.android.camera", "camera");
    p.put("com.android.camera2", "camera");
    p.put("com.google.android.GoogleCamera", "camera");
    p.put("com.google.android.apps.googlecamera.fishfood", "camera");
    p.put("com.oneplus.camera", "camera");
    p.put("com.oplus.camera", "camera");
    p.put("com.android.dialer", "phone");
    p.put("com.google.android.dialer", "phone");
    p.put("com.oneplus.dialer", "phone");
    p.put("com.android.messaging", "messages");
    p.put("com.google.android.apps.messaging", "messages");
    p.put("com.android.mms", "messages");
    p.put("com.android.contacts", "contacts");
    p.put("com.google.android.contacts", "contacts");
    p.put("org.mozilla.firefox", "browser");
    p.put("com.microsoft.emmx", "browser");
    p.put("com.quark.browser", "browser");
    p.put("com.brave.browser", "browser");
    p.put("com.android.chrome", "chrome");
    p.put("org.lineageos.etar", "calendar");
    p.put("com.android.calendar", "calendar");
    p.put("com.google.android.calendar", "calendar");
    p.put("com.oneplus.calendar", "calendar");
    p.put("com.android.deskclock", "clock");
    p.put("com.google.android.deskclock", "clock");
    p.put("com.oneplus.deskclock", "clock");
    p.put("com.android.calculator2", "calculator");
    p.put("com.android.calculator", "calculator");
    p.put("com.oneplus.calculator", "calculator");
    p.put("org.lineageos.recorder", "recorder");
    p.put("com.android.soundrecorder", "recorder");
    p.put("com.google.android.apps.recorder", "recorder");
    p.put("com.oneplus.soundrecorder", "recorder");
    p.put("com.tailscale.ipn", "tailscale");
    p.put("com.tianacloud.console", "tiana");
    p.put("com.merach.bridge", "merach");
    p.put("com.google.android.googlequicksearchbox", "google");
    p.put("com.google.android.inputmethod.latin", "keyboard");
    p.put("com.android.stk", "sim");
    p.put("com.android.vending", "playstore");
    p.put("com.tencent.android.qqdownloader", "playstore");
    p.put("com.gamma.scan", "scanner");
    p.put("com.uzero.baimiao", "scanner");
    p.put("com.x8bit.bitwarden", "shield");
    p.put("com.beemdevelopment.aegis", "shield");
    p.put("org.lineageos.audiofx", "music");
    p.put("com.netease.cloudmusic", "music");
    p.put("com.tencent.qqmusic", "music");
    p.put("com.spotify.music", "music");
    p.put("org.localsend.localsend_app", "sync");
    p.put("com.nutomic.syncthingandroid", "sync");
    p.put("com.xaviertobin.noted", "notes");
    p.put("com.rhmsoft.edit.pro", "notes");
    p.put("cn.wps.moffice.lite", "notes");
    PACKAGES = Collections.unmodifiableMap(p);

    Map<String, Integer> r = new HashMap<>();
    r.put("wechat", R.drawable.ic_min_wechat);
    r.put("qq", R.drawable.ic_min_qq);
    r.put("xiaohongshu", R.drawable.ic_min_xiaohongshu);
    r.put("douyin", R.drawable.ic_min_douyin);
    r.put("bilibili", R.drawable.ic_min_bilibili);
    r.put("douban", R.drawable.ic_min_douban);
    r.put("lark", R.drawable.ic_min_lark);
    r.put("zhihu", R.drawable.ic_min_zhihu);
    r.put("weibo", R.drawable.ic_min_weibo);
    r.put("discord", R.drawable.ic_min_discord);
    r.put("weread", R.drawable.ic_min_weread);
    r.put("alipay", R.drawable.ic_min_alipay);
    r.put("meituan", R.drawable.ic_min_meituan);
    r.put("dianping", R.drawable.ic_min_dianping);
    r.put("amap", R.drawable.ic_min_amap);
    r.put("taobao", R.drawable.ic_min_taobao);
    r.put("xianyu", R.drawable.ic_min_xianyu);
    r.put("jd", R.drawable.ic_min_jd);
    r.put("pinduoduo", R.drawable.ic_min_pinduoduo);
    r.put("didi", R.drawable.ic_min_didi);
    r.put("coolapk", R.drawable.ic_min_coolapk);
    r.put("boss", R.drawable.ic_min_boss);
    r.put("liepin", R.drawable.ic_min_liepin);
    r.put("beike", R.drawable.ic_min_beike);
    r.put("smarthome", R.drawable.ic_min_smarthome);
    r.put("car", R.drawable.ic_min_car);
    r.put("settings", R.drawable.ic_min_settings);
    r.put("gallery", R.drawable.ic_min_gallery);
    r.put("files", R.drawable.ic_min_files);
    r.put("camera", R.drawable.ic_min_camera);
    r.put("phone", R.drawable.ic_min_phone);
    r.put("messages", R.drawable.ic_min_messages);
    r.put("contacts", R.drawable.ic_min_contacts);
    r.put("browser", R.drawable.ic_min_browser);
    r.put("chrome", R.drawable.ic_min_chrome);
    r.put("calendar", R.drawable.ic_min_calendar);
    r.put("clock", R.drawable.ic_min_clock);
    r.put("calculator", R.drawable.ic_min_calculator);
    r.put("recorder", R.drawable.ic_min_recorder);
    r.put("tailscale", R.drawable.ic_min_tailscale);
    r.put("tiana", R.drawable.ic_min_tiana);
    r.put("merach", R.drawable.ic_min_merach);
    r.put("google", R.drawable.ic_min_google);
    r.put("keyboard", R.drawable.ic_min_keyboard);
    r.put("sim", R.drawable.ic_min_sim);
    r.put("playstore", R.drawable.ic_min_playstore);
    r.put("scanner", R.drawable.ic_min_scanner);
    r.put("shield", R.drawable.ic_min_shield);
    r.put("music", R.drawable.ic_min_music);
    r.put("sync", R.drawable.ic_min_sync);
    r.put("notes", R.drawable.ic_min_notes);
    RESOURCES = Collections.unmodifiableMap(r);
  }

  static String keyForPackage(String pkg) {
    return pkg == null ? null : PACKAGES.get(pkg);
  }

  static String keyForComponent(String componentId) {
    if (componentId == null || componentId.isEmpty()) return null;
    int slash = componentId.indexOf('/');
    String pkg = slash > 0 ? componentId.substring(0, slash) : componentId;
    return PACKAGES.get(pkg);
  }

  static Map<String, String> allMappings() {
    return PACKAGES;
  }

  static Set<String> allGlyphKeys() {
    return Collections.unmodifiableSet(new LinkedHashSet<>(PACKAGES.values()));
  }

  static int drawableRes(String key) {
    Integer res = key == null ? null : RESOURCES.get(key);
    return res == null ? 0 : res;
  }

  static Drawable load(Context c, String componentId) {
    int res = drawableRes(keyForComponent(componentId));
    return res == 0 ? null : c.getDrawable(res);
  }

  static String[] sampleKeys() {
    return new String[] {"wechat", "xiaohongshu", "settings", "amap", "gallery"};
  }
}
