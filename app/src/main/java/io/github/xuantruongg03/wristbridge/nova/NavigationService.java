package io.github.xuantruongg03.wristbridge.nova;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import io.github.xuantruongg03.wristbridge.R;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

/**
 * Bound for XMS while the map is open. Only an explicit navigation session starts foreground GPS.
 */
public final class NavigationService extends Service implements LocationListener {
  private static final String CHANNEL = "guidance",
      STOP = "io.github.xuantruongg03.wristbridge.nova.STOP";
  private static final int NOTICE = 51;
  private LocationManager gps;
  private NotificationManager notifications;
  private int lastCue = -1, lastBand = -1;
  private long lastTick;
  private final Handler timer = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final TravelHeading course = new TravelHeading();
  private Future<?> job;
  private Route.Point latest;
  private long measured = -1;
  private float speed, accuracy;
  private double roadSpeed;
  private RoadAtlas.Session roads;
  String roadText = "";
  boolean mirroring;

  void mirror() {
    if (active() || mirroring || !link.connected()) return;
    maps.pause();
    mirroring = true;
    try {
      startForegroundService(new Intent(this, NavigationService.class));
      foreground(
          "Google Maps → Đồng hồ · Đang chuyển chỉ dẫn",
          android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
      MapsRelay.owner = this;
      link.turn("Đang chờ Google Maps");
      io.github.xuantruongg03.wristbridge.AlertListener.replayMaps();
    } catch (RuntimeException e) {
      end();
      throw e;
    }
  }

  private void foreground(String text, int type) {
    if (Build.VERSION.SDK_INT >= 29) startForeground(NOTICE, notice(text), type);
    else startForeground(NOTICE, notice(text));
  }

  private WatchTurns turns;
  private double heading;
  private String lastStatus;
  Rerouter trip;
  XiaomiLink link;
  WatchFeed maps;
  Route.Guide guide;
  Consumer<Route.Point> callback;
  String guidance = "";
  private final Runnable stale =
      () -> {
        if (active()) {
          clearFix();
          maps.pause();
          guidance = "Đang chờ tín hiệu GPS";
          notifications.notify(NOTICE, notice(guidance));
          link.turn(guidance);
          lastCue = -1;
          if (callback != null) callback.accept(null);
        }
      };

  final class Local extends Binder {
    NavigationService get() {
      return NavigationService.this;
    }
  }

  @Override
  public IBinder onBind(Intent intent) {
    return new Local();
  }

  @Override
  public void onCreate() {
    super.onCreate();
    link = new XiaomiLink(this);
    maps = new WatchFeed(this, link);
    link.onReady =
        () -> maps.configure(getSharedPreferences("planner", MODE_PRIVATE).getInt("seconds", 5));
    link.disconnected =
        () -> {
          maps.configure(0);
          if (mirroring) end();
        };
    gps = getSystemService(LocationManager.class);
    notifications = getSystemService(NotificationManager.class);
    notifications.createNotificationChannel(
        new NotificationChannel(CHANNEL, "Chỉ đường", NotificationManager.IMPORTANCE_DEFAULT));
  }

  // Match only the visual position. Rerouting and GPS checks still use latest.
  WatchPlan.Position displayPosition() {
    if (!active() || latest == null || SystemClock.elapsedRealtime() - measured > WatchPlan.MAX_AGE)
      return null;
    return WatchPlan.position(
        guide.route,
        latest,
        guide.progress,
        direction(),
        !guide.off
            && trip.status() == null
            && accuracy <= 25
            && guide.deviation <= 18
            && SystemClock.elapsedRealtime() - measured <= 8000);
  }

  double direction() {
    return course.hasCourse() && latest != null && accuracy <= 25 ? heading : Double.NaN;
  }

  boolean active() {
    return guide != null;
  }

  @SuppressLint("MissingPermission")
  void begin(Route route, String profile, Route.Point destination) {
    if (active()) return;
    if (mirroring) end();
    maps.begin(route);
    roads = new RoadAtlas.Session();
    if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        || !gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
      throw new IllegalStateException("GPS");
    }
    guide = new Route.Guide(route);
    trip = new Rerouter(destination, profile);
    turns = new WatchTurns(route, profile);
    lastCue = lastBand = -1;
    lastTick = 0;
    guidance = "Đang xác định vị trí…";
    try {
      startForegroundService(new Intent(this, NavigationService.class));
      foreground(guidance, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
      gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 0, this);
      link.turn(guidance);
      timer.postDelayed(stale, 25000);
      // Reuse a very recent GPS sample from the planner. Older or coarse fixes wait for GPS.
      Location initial = gps.getLastKnownLocation(LocationManager.GPS_PROVIDER);
      if (initial != null
          && initial.hasAccuracy()
          && initial.getAccuracy() <= 25
          && SystemClock.elapsedRealtime() - initial.getElapsedRealtimeNanos() / 1000000L <= 5000)
        onLocationChanged(initial);
    } catch (RuntimeException failure) {
      end();
      throw failure;
    }
  }

  @Override
  public int onStartCommand(Intent intent, int flags, int id) {
    if (intent != null && STOP.equals(intent.getAction())) end();
    if (!active() && !mirroring) stopSelf();
    return START_NOT_STICKY;
  }

  private void clearFix() {
    if (trip != null) trip.reset();
    if (job != null) job.cancel(true);
    job = null;
    roadText = "";
    latest = null;
    course.reset();
    measured = -1;
    lastStatus = null;
  }

  void end() {
    if (mirroring) {
      mirroring = false;
      MapsRelay.clear();
      link.turn("Đã dừng Google Maps");
    }
    clearFix();
    maps.pause();
    timer.removeCallbacks(stale);
    if (active()) {
      gps.removeUpdates(this);
      link.turn(guide.arrived ? "Đã đến đích" : "Đã dừng chỉ đường");
    }
    guide = null;
    trip = null;
    turns = null;
    stopForeground(STOP_FOREGROUND_REMOVE);
    stopSelf();
    if (callback != null) callback.accept(null);
  }

  @Override
  public void onDestroy() {
    if (MapsRelay.owner == this) MapsRelay.clear();
    mirroring = false;
    clearFix();
    guide = null;
    trip = null;
    turns = null;
    worker.shutdownNow();
    timer.removeCallbacks(stale);
    gps.removeUpdates(this);
    link.close();
    maps.destroy();
    super.onDestroy();
  }

  @Override
  public void onLocationChanged(Location loc) {
    long now = SystemClock.elapsedRealtime();
    long time = loc.getElapsedRealtimeNanos() / 1000000L;
    if (!active()
        || !loc.hasAccuracy()
        || !(loc.getAccuracy() <= 45)
        || time <= measured
        || time > now
        || now - time > WatchPlan.MAX_AGE) return;

    timer.removeCallbacks(stale);
    timer.postDelayed(stale, 25000);
    measured = time;
    accuracy = loc.getAccuracy();
    latest = new Route.Point(loc.getLatitude(), loc.getLongitude());
    speed = loc.hasSpeed() ? loc.getSpeed() : 0;
    roadSpeed =
        loc.hasSpeed() && (!loc.hasSpeedAccuracy() || loc.getSpeedAccuracyMetersPerSecond() <= 3)
            ? speed
            : -1;
    double bearing =
        loc.hasBearing() && (!loc.hasBearingAccuracy() || loc.getBearingAccuracyDegrees() <= 35)
            ? loc.getBearing()
            : Double.NaN;
    heading =
        course.update(
            latest, time, loc.getAccuracy(), loc.hasSpeed() ? speed : Double.NaN, bearing);
    String cue = guide.update(latest);
    Rerouter.Request request = trip.observe(guide, latest, time, loc.getAccuracy(), now);
    if (request != null) {
      String key = guide.route.vietKey;
      job = worker.submit(() -> fetchRoute(request, key));
    } else if (job != null && !trip.fetching()) {
      job.cancel(true);
      job = null;
    }
    publish(cue);
  }

  private void fetchRoute(Rerouter.Request request, String key) {
    try {
      Route route =
          Services.plan(
              this, request.start, request.destination, request.profile, key, request.stops);
      timer.post(() -> acceptRoute(request, route));
    } catch (Exception unavailable) {
      timer.post(() -> acceptRoute(request, null));
    }
  }

  private void acceptRoute(Rerouter.Request request, Route result) {
    if (!active() || !trip.owns(request)) return;
    job = null;
    long now = SystemClock.elapsedRealtime();
    Route.Guide candidate = trip.complete(request, result, now);
    if (now - measured > 8000) return;
    if (candidate != null) {
      // Invalidate the old image and its pin, retaining the chosen update interval.
      maps.pause();
      guide = candidate;
      roads = new RoadAtlas.Session();
      turns = new WatchTurns(candidate.route, trip.profile);
      lastCue = lastBand = -1;
    }
    publish(guide.update(latest));
  }

  private void publish(String cue) {
    String status = trip.status();
    guidance = status != null ? status : cue;
    double left = guide.route.cues.get(guide.next).offset - guide.progress;
    int band = guide.off ? -2 : left <= 50 ? 0 : left <= 200 ? 1 : 2;
    long now = SystemClock.elapsedRealtime();
    boolean changed =
        !java.util.Objects.equals(lastStatus, status)
            || lastCue != guide.next
            || lastBand != band
            || guide.arrived;
    lastStatus = status;
    RoadAtlas.State road = roads.update(guide, roadSpeed, accuracy, now - measured);
    roadText = road.display();
    boolean notify = changed || road.alarm || now - lastTick > 15000;
    // Stream actual along-route distances on each fix, even while a new map is in flight.
    if (link.connected()) {
      WatchTurns.Prompt prompt = turns.update(guide, guidance, status, accuracy, now - measured);
      prompt.road = road;
      if (prompt.id != null || notify) link.turn(prompt, notify);
    }
    if (notify) {
      lastTick = now;
      lastCue = guide.next;
      lastBand = band;
      notifications.notify(NOTICE, notice(guidance + (roadText.isEmpty() ? "" : " · " + roadText)));
      if (road.alarm && notifications.areNotificationsEnabled()) {
        notifications.notify(
            53,
            new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.turn)
                .setContentTitle(road.over ? "Vượt tốc độ" : road.warn)
                .setContentText(roadText)
                .setContentIntent(openMap())
                .setTimeoutAfter(10000)
                .setCategory(Notification.CATEGORY_NAVIGATION)
                .build());
      }
      // A separate, expiring alert can be mirrored by Zepp or Mi Fitness.
      if (changed && notifications.areNotificationsEnabled()) {
        notifications.notify(
            52,
            new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.turn)
                .setContentTitle(WatchTurns.alertTitle(guide, status))
                .setContentText(WatchTurns.alertBody(guide, status, guidance))
                .setContentIntent(openMap())
                .setTimeoutAfter(12000)
                .setCategory(Notification.CATEGORY_NAVIGATION)
                .build());
      }
    }
    if (!guide.arrived)
      maps.fix(
          guide.route,
          latest,
          measured,
          speed,
          heading,
          guide.off ? Double.POSITIVE_INFINITY : left,
          guide.off ? -1 : guide.progress,
          status == null && accuracy <= 25 && guide.deviation <= 18 && now - measured <= 8000,
          course.hasCourse() && accuracy <= 25 && now - measured <= 8000);
    if (callback != null) callback.accept(latest);
    if (guide != null && guide.arrived) end();
  }

  @Override
  public void onStatusChanged(String provider, int status, Bundle extras) {}

  @Override
  public void onProviderEnabled(String provider) {}

  @Override
  public void onProviderDisabled(String provider) {
    if (active()) stale.run();
  }

  private PendingIntent openMap() {
    return PendingIntent.getActivity(
        this,
        1,
        new Intent(this, MapActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE);
  }

  void setWatchInterval(int seconds) {
    maps.configure(seconds);
    getSharedPreferences("planner", MODE_PRIVATE).edit().putInt("seconds", seconds).apply();
    if (active() && notifications.areNotificationsEnabled())
      notifications.notify(NOTICE, notice(guidance));
  }

  private Notification notice(String text) {
    PendingIntent stop =
        PendingIntent.getService(
            this,
            2,
            new Intent(this, NavigationService.class).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder builder = new Notification.Builder(this, CHANNEL);
    if (Build.VERSION.SDK_INT >= 31)
      builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
    return builder
        .setStyle(new Notification.BigTextStyle().bigText(text))
        .setContentTitle(
            maps.seconds() > 0 && link.connected()
                ? "WristBridge · GPS → Xiaomi"
                : "WristBridge · Bản đồ")
        .setSmallIcon(R.drawable.turn)
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setContentIntent(openMap())
        .setCategory(Notification.CATEGORY_NAVIGATION)
        .addAction(new Notification.Action.Builder(null, "Dừng", stop).build())
        .build();
  }
}
