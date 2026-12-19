package cn.captainleo.pad;

import android.content.*;
import android.content.pm.ChangedPackages;
import android.os.*;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Log;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * One process-wide snapshot. The main thread owns subscriptions, never file I/O or package scans.
 */
final class AppIndex {
  private static final Handler main = new Handler(Looper.getMainLooper());
  private static final ExecutorService worker = Executors.newSingleThreadExecutor();
  private static final Set<Consumer<List<Apps>>> listeners = new HashSet<>();
  private static List<Apps> current;
  private static String language;
  private static boolean registered, changesPending;
  private static Load loading;
  private static long nextCheck;
  private static int generation;

  private static final class Load {
    final int ticket = generation;
    volatile List<Apps> restored;
  }

  // Android can defer Handler callbacks until after the first draw. During layout,
  // pick up a completed read directly, without ever waiting for the worker.
  static List<Apps> peek() {
    if (current != null) return current;
    return loading != null && loading.ticket == generation ? loading.restored : null;
  }

  static List<Apps> watch(Context context, Consumer<List<Apps>> listener) {
    warm(context);
    listeners.add(listener);
    return peek();
  }

  static void remove(Consumer<List<Apps>> listener) {
    listeners.remove(listener);
  }

  static void warm(Context context) {
    Context app = context.getApplicationContext();
    String locale = app.getResources().getConfiguration().getLocales().toLanguageTags();
    if (!registered) {
      register(app);
      registered = true;
    }
    if (!locale.equals(language)) {
      language = locale;
      current = null;
      generation++;
    }
    // A periodic check covers missed launcher broadcasts. It never gates a search.
    if (loading == null && (current == null || SystemClock.elapsedRealtime() >= nextCheck))
      refresh(app);
  }

  private static void register(Context app) {
    BroadcastReceiver changes =
        new BroadcastReceiver() {
          public void onReceive(Context context, Intent intent) {
            Apps.clearIcons();
            changesPending = true;
            generation++;
            nextCheck = 0;
            warm(app);
          }
        };
    IntentFilter packages = new IntentFilter();
    packages.addDataScheme("package");
    packages.addAction(Intent.ACTION_PACKAGE_ADDED);
    packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
    packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
    packages.addAction(Intent.ACTION_PACKAGE_REPLACED);
    IntentFilter system = new IntentFilter();
    system.addAction(Intent.ACTION_LOCALE_CHANGED);
    system.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE);
    system.addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE);
    for (IntentFilter filter : new IntentFilter[] {packages, system}) {
      app.registerReceiver(
          changes, filter, Build.VERSION.SDK_INT >= 33 ? Context.RECEIVER_NOT_EXPORTED : 0);
    }
  }

  private static void publish(int ticket, List<Apps> snapshot) {
    if (ticket != generation || snapshot.equals(current)) return;
    current = snapshot;
    for (Consumer<List<Apps>> listener : new ArrayList<>(listeners)) listener.accept(snapshot);
  }

  private static void refresh(Context app) {
    Load request = new Load();
    loading = request;
    int ticket = request.ticket;
    List<Apps> memory = current;
    // A broadcast may arrive before the first disk read has finished. Its replacement
    // load must verify the list even if the system cursor missed the broadcast.
    boolean verify = changesPending;
    changesPending = false;
    String locale = language;
    worker.execute(
        () -> {
          long deadline;
          try {
            deadline = load(app, request, memory, locale, verify);
          } catch (RuntimeException error) {
            Log.w("AppIndex", "Cannot refresh launcher list", error);
            // Keep any working snapshot and retry on the next search.
            main.post(
                () -> {
                  if (current == null) publish(ticket, Collections.emptyList());
                });
            deadline = 0;
          }
          long recheck = deadline;
          main.post(
              () -> {
                loading = null;
                if (ticket != generation) refresh(app);
                else nextCheck = recheck;
              });
        });
  }

  private static long load(
      Context app, Load request, List<Apps> memory, String locale, boolean verify) {
    int ticket = request.ticket;
    AtomicFile file = new AtomicFile(new File(app.getNoBackupFilesDir(), "launcher-index.bin"));
    IndexFile cached = null;
    if (memory == null) {
      try (InputStream in = file.openRead()) {
        cached = IndexFile.read(in, locale);
        List<Apps> restored = cached.apps;
        request.restored = restored;
        main.post(() -> publish(ticket, restored));
        memory = restored;
      } catch (IOException ignored) {
        // New installation, different language, or an interrupted/corrupt cache.
      }
    }
    int boot = -1, sequence = -1;
    long now = SystemClock.elapsedRealtime();
    try {
      boot = Settings.Global.getInt(app.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
      boolean recent = !verify && cached != null && cached.canCheckChanges(boot, now);
      // Capture the cursor before scanning so concurrent changes cannot be skipped.
      ChangedPackages changes =
          app.getPackageManager().getChangedPackages(recent ? cached.sequence : 0);
      if (recent && changes == null) return cached.checkedAt + IndexFile.CHECK_INTERVAL;
      sequence = changes == null ? 0 : changes.getSequenceNumber();
    } catch (RuntimeException ignored) {
      // A launcher without a usable package cursor still gets full background validation.
    }
    List<Apps> fresh = Apps.scan(app, memory == null ? Collections.emptyList() : memory);
    main.post(
        () -> {
          boolean changed = ticket == generation && current != null && !fresh.equals(current);
          publish(ticket, fresh);
          if (changed) Smart.refresh(app);
        });
    write(file, locale, new IndexFile(fresh, boot, sequence, now));
    return now + IndexFile.CHECK_INTERVAL;
  }

  private static void write(AtomicFile file, String locale, IndexFile snapshot) {
    FileOutputStream out = null;
    try {
      out = file.startWrite();
      snapshot.write(out, locale);
      file.finishWrite(out);
    } catch (IOException error) {
      file.failWrite(out);
      Log.w("AppIndex", "Cannot save launcher index", error);
    }
  }
}
