package io.github.xuantruongg03.wristbridge.nova;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/** One service-owned map stream for the node the user selected. Runs on the main looper. */
final class WatchFeed {
  private final XiaomiLink link;
  private final WatchRenderer renderer;
  private final PowerManager.WakeLock awake;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Runnable expiry = this::pause;
  private WatchPlan plan;
  private int interval;
  private boolean rendering;
  private String shownId;
  private long lastPin;
  private Route route;

  WatchFeed(Context context, XiaomiLink link) {
    this.link = link;
    renderer = new WatchRenderer(context);
    awake =
        context
            .getSystemService(PowerManager.class)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WristNova:WatchMap");
    awake.setReferenceCounted(false);
    link.disconnected = () -> configure(0);
    link.missingMap =
        id -> {
          if (plan != null && id.equals(shownId)) {
            shownId = null;
            plan.delivered(null);
          }
        };
  }

  int seconds() {
    return interval;
  }

  void configure(int seconds) {
    pause();
    interval = seconds;
    plan = seconds == 0 ? null : new WatchPlan(seconds);
  }

  private long now() {
    return SystemClock.elapsedRealtime();
  }

  void fix(Route path, Route.Point fix, long measured, float speed, double heading) {
    if (plan == null || !link.connected()) return;
    long now = now();
    if (!plan.fix(fix, measured, speed, now, heading)) return;
    route = path;
    main.removeCallbacks(expiry);
    main.postDelayed(expiry, WatchPlan.MAX_AGE - (now - measured));
    pin(now);
    pump();
  }

  private void pin(long now) {
    WatchPlan.Frame shown = plan.visibleFrame(), fix = plan.current(now);
    if (shown == null || shownId == null || fix == null || fix.time <= lastPin) return;
    // Short wake period for a position-only message. Never shorten the image transfer lock.
    if (!rendering && !link.busy()) awake.acquire(1200);
    lastPin = fix.time;
    link.position(shownId, shown.watchX(fix.center), shown.watchY(fix.center), shown.heading);
  }

  private void pump() {
    if (plan == null || !link.connected() || route == null) return;
    WatchPlan.Frame frame = plan.take(now(), rendering || link.busy());
    if (frame == null) return;
    rendering = true;
    awake.acquire(26000);
    WatchPlan request = plan;
    renderer.render(
        route,
        frame,
        (jpeg, fallback) -> {
          if (request != plan) return;
          rendering = false;
          if (jpeg == null || link.busy() || !link.connected() || plan.current(now()) == null) {
            plan.failed(now());
            release();
            return;
          }
          link.liveImage(
              jpeg,
              fallback,
              id -> {
                if (request != plan) return;
                release();
                if (id == null) {
                  plan.failed(now());
                  return;
                }
                shownId = id;
                plan.delivered(frame, fallback);
                lastPin = -1;
                // Send the freshest fix, not the position from the start of the transfer.
                pin(now());
                pump();
              });
        });
  }

  private void release() {
    if (awake.isHeld()) awake.release();
  }

  void pause() {
    main.removeCallbacks(expiry);
    route = null;
    renderer.stop();
    link.cancelLive();
    if (shownId != null && link.connected()) link.position(shownId, -1, -1, 0);
    shownId = null;
    lastPin = -1;
    rendering = false;
    if (plan != null) plan.reset();
    release();
  }

  void destroy() {
    pause();
    renderer.destroy();
  }
}
