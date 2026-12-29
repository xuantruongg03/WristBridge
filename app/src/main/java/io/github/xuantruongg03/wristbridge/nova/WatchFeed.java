package io.github.xuantruongg03.wristbridge.nova;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import io.github.xuantruongg03.wristbridge.WatchModels;

/** One service-owned map stream for the node the user selected. Runs on the main looper. */
final class WatchFeed {
  private final XiaomiLink link;
  private final SharedPreferences prefs;
  private final WatchRenderer renderer;
  private final PowerManager.WakeLock awake;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Runnable expiry = this::pause;
  private WatchPlan plan;
  private int interval;
  private boolean rendering, sendingLive, firstAttempted, sendingPreview;
  private String shownId;
  private long lastPin, transferStarted;
  private WatchPlan.Frame previousPin;
  private double previousCourse;
  private Route route;
  private double roadAt = -1, travel = Double.NaN;
  private WatchPlan.Frame[] sheets;
  private String[] ids;
  private Route cached;
  private boolean preparing;
  private int batch;
  private String pinned;
  private GoogleTiles satellite;
  private GoogleTiles.Credit shownCredit;
  private int revision;

  GoogleTiles google() {
    return satellite;
  }

  void google(GoogleTiles source) {
    pause();
    if (satellite != null) satellite.close();
    satellite = source;
  }

  void invalidate() {
    batch++;
    if (preparing || cached != null || pinned != null) link.purge();
    cached = null;
    ids = null;
    sheets = null;
    if (pinned != null && link.connected()) link.position(pinned, -1, -1, 0);
    pinned = null;
    if (preparing) {
      preparing = false;
      renderer.stop();
      link.cancelLive();
      release();
    }
  }

  void begin(Route path) {
    if (plan != null) plan.setDefaultLevel(WatchModels.selectedZoom(prefs));
    if (cached != path || preparing) invalidate();
  }

  boolean preparing() {
    return preparing;
  }

  void preload(Route path) {
    if (path == null || path.google || path.local != null) return;
    if (preparing) {
      invalidate();
      link.state("Đã hủy tải trước");
      return;
    }
    if (satellite != null || path == null || link.busy() || rendering || !link.connected()) return;
    if (interval == 0) configure(5);
    pause();
    preparing = true;
    sheets = WatchPlan.sheets(path, link.centered);
    ids = new String[sheets.length];
    sendSheet(path, 0, batch);
  }

  private void sendSheet(Route path, int i, int token) {
    if (token != batch) return;
    if (i == sheets.length) {
      renderer.stop();
      preparing = false;
      cached = path;
      link.state("Đồng hồ đã nhận " + i + " ảnh · Sẵn sàng chỉ đường");
      return;
    }
    awake.acquire(26000);
    link.state("Tải trước đồng hồ · " + (i + 1) + "/" + sheets.length);
    renderer.render(
        path,
        sheets[i],
        (bytes, fallback) -> {
          if (token != batch) return;
          if (bytes == null) {
            invalidate();
            link.state("Không thể dựng ảnh");
            return;
          }
          link.sheet(
              i,
              bytes,
              fallback,
              id -> {
                if (token != batch) return;
                release();
                if (id == null) {
                  invalidate();
                  link.state("Tải trước chưa xong · Dùng bản đồ trực tiếp");
                  return;
                }
                ids[i] = id;
                sendSheet(path, i + 1, token);
              });
        });
  }

  WatchFeed(Context context, XiaomiLink link) {
    this.link = link;
    prefs = context.getSharedPreferences("planner", 0);
    link.power.enabled = prefs.getBoolean("watchSaver", true);
    link.onVisible = this::resumeView;
    renderer = new WatchRenderer(context);
    awake =
        context
            .getSystemService(PowerManager.class)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WristNova:WatchMap");
    awake.setReferenceCounted(false);

    link.setNorth =
        value -> {
          if (plan == null || route == null || plan.current(now()) == null || preparing) return;
          // The new watch handles the temporary north preview locally, even on sheets.
          if (link.centered && !plan.current(now()).north) return;
          boolean changed = plan.setNorth(value == 1);
          if (changed || pinned != null) refreshMap();
        };
    link.setLevel =
        value -> {
          if (plan == null || route == null || plan.current(now()) == null || preparing) return;
          if (plan.setLevel(value)) refreshMap();
          else {
            lastPin = -1;
            pin(now());
          }
        };
    link.missingMap =
        id -> {
          if (id.equals(pinned)) {
            invalidate();
            if (plan != null) plan.reset();
            link.state("Đang chuyển về bản đồ trực tiếp");
          }
          if (plan != null && id.equals(shownId)) {
            shownId = null;
            plan.delivered(null);
          }
        };
  }

  void savePower(boolean enabled) {
    link.power.enabled = enabled;
    if (plan != null) plan.saving = enabled;
    if (!enabled) resumeView();
  }

  private void resumeView() {
    if (plan == null || route == null || preparing || !link.connected()) return;
    lastPin = -1;
    if (cached == route) {
      // The next fix reselects the correct sheet. Never paint a live image on top.
      pinned = null;
      return;
    }
    pin(now());
    pump();
  }

  // Keep displaying the last acknowledged pair while rendering a live view.
  private void leaveOverview() {
    cached = null;
    pinned = null;
    sheets = null;
    ids = null;
  }

  private void refreshMap() {
    leaveOverview();
    pump();
  }

  int seconds() {
    return interval;
  }

  void applySavedZoom() {
    if (plan == null || !plan.setDefaultLevel(WatchModels.selectedZoom(prefs))) return;
    if (route == null || preparing) return;
    leaveOverview();
    replaceImage();
  }

  void restyle() {
    if (plan == null || route == null || preparing || cached != null) {
      configure(interval);
      return;
    }
    replaceImage();
  }

  // Invalidate in-flight callbacks without purging the last confirmed image.
  private void replaceImage() {
    revision++;
    renderer.stop();
    if (sendingLive) link.cancelLive();
    sendingLive = sendingPreview = rendering = false;
    release();
    plan.requestRefresh();
    pump();
  }

  void configure(int seconds) {
    pause();
    interval = seconds;
    plan = seconds == 0 ? null : new WatchPlan(seconds);
    if (plan != null) {
      plan.saving = link.power.enabled;
      plan.setDefaultLevel(WatchModels.selectedZoom(prefs));
    }
  }

  private long now() {
    return SystemClock.elapsedRealtime();
  }

  void fix(
      Route path,
      Route.Point fix,
      long measured,
      float speed,
      double heading,
      double left,
      double progress,
      boolean showMarkers,
      boolean hasHeading) {
    if (plan == null || !link.connected()) return;
    long now = now();
    WatchPlan.Position position =
        WatchPlan.position(path, fix, progress, heading, showMarkers && hasHeading);
    fix = position.point;
    heading = position.course;
    plan.centered = link.centered;
    plan.adaptive = link.adaptive;
    // Only plan a forward image from a trusted position on the chosen route.
    boolean aligned =
        showMarkers
            && progress >= 0
            && progress <= path.length
            && fix.distance(path.pointAt(progress)) <= 12
            && (!hasHeading
                || Math.abs(Math.IEEEremainder(heading - path.courseAt(progress), 360)) <= 35);
    if (!plan.fix(fix, measured, speed, now, heading, left, aligned ? path : null, progress))
      return;
    route = path;
    roadAt = showMarkers ? progress : -1;
    travel = hasHeading ? heading : Double.NaN;
    main.removeCallbacks(expiry);
    main.postDelayed(expiry, WatchPlan.MAX_AGE - (now - measured));
    if (link.power.hidden(now)) return;
    if (cached == path && progress >= 0) {
      int i = Math.min(ids.length - 1, (int) (progress * ids.length / path.length));
      WatchPlan.Frame frame = sheets[i];
      int x = frame.watchX(fix), y = frame.watchY(fix);
      if (link.adaptive ? WatchPlan.covered(x, y) : Math.hypot(x - 240, y - 240) < 145) {
        WatchPlan.Frame current = plan.current(now);
        boolean overview =
            (link.adaptive || current.level != 0) && WatchPlan.needsDetail(frame, current);
        if (!overview && link.power.enabled && ids[i].equals(pinned) && samePin(current)) return;
        previousPin = current;
        previousCourse = travel;
        lastPin = current.time;
        pinned = ids[i];
        awake.acquire(1200);
        link.position(
            pinned, x, y, 0, travel, route.roads.markers(route, frame, roadAt, link.centered));
        if (overview) {
          // A long trip can shrink a preloaded sheet to a city overview.
          // Keep that sheet as a temporary background while upgrading to live detail.
          shownId = pinned;
          plan.firstDelivered(frame);
          leaveOverview();
          firstAttempted = true;
          pump();
        }
        return;
      }
    }
    if (cached != null) invalidate();
    if (!sendingPreview && (rendering || sendingLive) && plan.superseded(now)) {
      if (plan.adaptive) plan.observeDelivery(now - transferStarted);
      revision++;
      if (rendering) renderer.stop();
      if (sendingLive) link.cancelLive();
      sendingLive = rendering = false;
      release();
    }
    pin(now);
    pump();
  }

  private boolean samePin(WatchPlan.Frame fix) {
    return lastPin >= 0
        && previousPin != null
        && fix.time - lastPin < (link.power.enabled ? WatchPower.HEARTBEAT : 4000)
        && previousPin.center.distance(fix.center) < 1.5
        && (Double.compare(previousCourse, travel) == 0
            || Math.abs(Math.IEEEremainder(previousCourse - travel, 360)) < 2);
  }

  private void pin(long now) {
    if (link.power.hidden(now)) return;
    WatchPlan.Frame shown = plan.visibleFrame(), fix = plan.current(now);
    if (shown == null || shownId == null || fix == null || fix.time <= lastPin) return;
    // Keep stationary updates below the 12 second expiry without waking the radio on every fix.
    if (samePin(fix)) return;
    previousPin = fix;
    previousCourse = travel;
    // Short wake period for a position-only message. Never shorten the image transfer lock.
    if (!rendering && !link.busy()) awake.acquire(1200);
    lastPin = fix.time;
    WatchPlan.Frame view = shown.lookAhead();
    int x = view.watchX(fix.center), y = view.watchY(fix.center);
    boolean waiting = link.adaptive && !WatchPlan.covered(x, y);
    link.position(
        shownId,
        x,
        y,
        view.heading,
        travel,
        waiting
            ? new org.json.JSONArray()
            : route.roads.markers(route, view, roadAt, link.centered),
        shownCredit,
        view.level,
        view.north,
        waiting ? WatchPlan.trace(route, Double.isFinite(travel) ? roadAt : -1, fix) : null);
  }

  private void pump() {
    if (plan == null || !link.connected() || route == null || link.power.hidden(now())) return;
    if (route.local == null && (satellite != null || route.google) && !link.canDisplayGoogle())
      return;
    if (shownCredit != null && shownCredit.seconds() < 6) {
      plan.delivered(null);
      shownCredit = null;
      shownId = null;
    }
    WatchPlan.Frame frame = plan.take(now(), rendering || link.busy());
    if (frame == null) return;
    final boolean quick =
        !firstAttempted && shownId == null && !(route.google && satellite == null);
    sendingPreview = quick;
    firstAttempted = true;
    rendering = true;
    final long started = transferStarted = now();
    awake.acquire(26000);
    WatchPlan request = plan;
    int version = revision;
    java.util.function.BiConsumer<byte[], Boolean> done =
        (jpeg, fallback) -> {
          if (request != plan || version != revision) return;
          GoogleTiles.Credit credit =
              route.google && renderer.credit() == null
                  ? new GoogleTiles.Credit("Tuyến từ Google Routes", GoogleTiles.now() + 60000)
                  : renderer.credit();
          rendering = false;
          if (link.power.hidden(now())) {
            sendingPreview = false;
            release();
            return;
          }
          if (jpeg == null || link.busy() || !link.connected() || plan.current(now()) == null) {
            sendingPreview = false;
            plan.failed(now());
            release();
            return;
          }
          if (!(quick ? plan.coversFirst(frame, now()) : plan.coversLatest(frame, now()))) {
            if (plan.adaptive && !quick) plan.observeDelivery(now() - started);
            sendingPreview = false;
            release();
            pump();
            return;
          }
          final long encoded = now();
          sendingLive = true;
          link.liveImage(
              jpeg,
              fallback,
              credit != null,
              id -> {
                if (request != plan || revision != version) return;
                sendingLive = sendingPreview = false;
                release();
                long doneAt = now();
                if (plan.adaptive && !quick) plan.observeDelivery(doneAt - started);
                if (!quick) {
                  boolean usable =
                      id != null
                          && plan.coversLatest(frame, doneAt)
                          && (credit == null || credit.seconds() >= 1);
                  link.photoTiming =
                      WatchPlan.receipt(encoded - started, doneAt - encoded, id != null, usable);
                  // finishImage published the transport status just before this callback.
                  if (link.listener != null) link.listener.accept(link.status);
                }
                if (id == null) {
                  plan.failed(now());
                  return;
                }
                if (!(quick ? plan.coversFirst(frame, now()) : plan.coversLatest(frame, now()))
                    || (credit != null && credit.seconds() < 1)) {
                  // The watch still shows the last confirmed pair. Its staged frame expires.
                  pump();
                  return;
                }
                if (!quick && satellite != null && fallback)
                  link.state("Đồng hồ · Nền Google chưa có ảnh hợp lệ, chỉ hiện tuyến");
                shownId = id;
                shownCredit = credit;
                if (quick) plan.firstDelivered(frame);
                else plan.delivered(frame, fallback);
                lastPin = -1;
                // Send the freshest fix, not the position from the start of the transfer.
                pin(now());
                pump();
              });
        };
    if (quick) renderer.first(route, frame.lookAhead(), done);
    else if (satellite != null && route.local == null)
      renderer.google(route, frame.lookAhead(), satellite, done);
    else renderer.render(route, frame.lookAhead(), done);
  }

  private void release() {
    if (awake.isHeld()) awake.release();
  }

  void pause() {
    revision++;
    firstAttempted = sendingPreview = false;
    link.photoTiming = "";
    shownCredit = null;
    if (route != null && cached == null && !preparing) link.purge();
    invalidate();
    main.removeCallbacks(expiry);
    route = null;
    renderer.stop();
    link.cancelLive();
    if (shownId != null && link.connected()) link.position(shownId, -1, -1, 0);
    shownId = null;
    sendingLive = false;
    lastPin = -1;
    rendering = false;
    if (plan != null) plan.reset();
    release();
  }

  void destroy() {
    pause();
    if (satellite != null) satellite.close();
    satellite = null;
    renderer.destroy();
  }
}
