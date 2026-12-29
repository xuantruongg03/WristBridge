package io.github.xuantruongg03.wristbridge.nova;

/** Latest-only queue. All timestamps are elapsed realtime in milliseconds. */
final class WatchPlan {
  static final int SIZE = 360;
  // A centered watch shows 480 of 640 pixels. Extra camera coverage lets it pan
  // the last confirmed photo while the next one is in flight, without zooming in.
  static final double DIAL_MARGIN = Math.log(640.0 / 480) / Math.log(2);
  // WristKit 1.1.2 can grow a 360px image from 640 to 890 dial pixels.
  // Beyond that window, send a short, independent course-up route instead.
  static final int MAX_DRIFT = 82;
  static final long MAX_AGE = 12000;

  static final class Frame {
    final Route.Point center;
    final long time;
    final double zoom, world, heading;
    private final double sin, cos, centerY;
    private final int approach;
    final int level;
    final boolean north, centered;

    Frame(Route.Point center, long time, double speed) {
      this(center, time, speed, 0);
    }

    Frame(Route.Point center, long time, double speed, double heading) {
      this(center, time, heading, zoom(speed, Double.POSITIVE_INFINITY), 0);
    }

    private Frame(Route.Point center, long time, double heading, double scale, int approach) {
      this(center, time, heading, scale, approach, 0, false, false);
    }

    private Frame(
        Route.Point center,
        long time,
        double heading,
        double scale,
        int approach,
        int level,
        boolean north,
        boolean centered) {
      this.centered = centered;
      this.north = north;
      this.level = level;
      this.approach = approach;
      this.center = center;
      this.heading = heading;
      sin = Math.sin(Math.toRadians(heading));
      cos = Math.cos(Math.toRadians(heading));
      centerY = mercator(center.lat);
      this.time = time;
      // At road speeds show a wider area so the dot has room to move during XMS delivery.
      zoom = scale;
      world = 512 * Math.pow(2, zoom);
    }

    Frame atLevel(int value) {
      return value == level
          ? this
          : new Frame(
              center, time, heading, zoom + (value - level) * .5, approach, value, north, centered);
    }

    // Only older WristKit versions position the marker above the panel on the
    // phone. Centered clients move the image and markers together on the dial.
    Frame lookAhead() {
      if (north || centered) return this;
      // On the 480 px face the marker occupies y=184..232. The new panel starts at 248.
      double offset = -24 / world;
      double lat = Math.toDegrees(Math.atan(Math.sinh(2 * Math.PI * (centerY + cos * offset))));
      double lon = Math.IEEEremainder(center.lon + sin * offset * 360, 360);
      return new Frame(
          new Route.Point(lat, lon), time, heading, zoom, approach, level, north, centered);
    }

    private static double mercator(double lat) {
      double bounded = Math.max(-85.05112878, Math.min(85.05112878, lat));
      return Math.log(Math.tan(Math.PI / 4 + Math.toRadians(bounded) / 2)) / (2 * Math.PI);
    }

    private double east(Route.Point p) {
      return Math.IEEEremainder(p.lon - center.lon, 360) / 360 * world;
    }

    private double south(Route.Point p) {
      return (centerY - mercator(p.lat)) * world;
    }

    // Rotate in Mercator pixels about the snapshot center, matching MapLibre's bearing.
    double x(Route.Point p) {
      return SIZE / 2.0 + east(p) * cos + south(p) * sin;
    }

    double y(Route.Point p) {
      return SIZE / 2.0 - east(p) * sin + south(p) * cos;
    }

    // XMS v1 always sends coordinates in [60,420]. WristKit 0.12 expands both axes to [0,480].
    int watchX(Route.Point p) {
      return (int) Math.round(60 + 360 * x(p) / SIZE);
    }

    int watchY(Route.Point p) {
      return (int) Math.round(60 + 360 * y(p) / SIZE);
    }
  }

  /** Map matching is for presentation only. GPS and rerouting use the original fix. */
  static final class Position {
    final Route.Point point;
    final double course;

    Position(Route.Point point, double course) {
      this.point = point;
      this.course = course;
    }
  }

  static Position position(Route route, Route.Point gps, double at, double heading, boolean match) {
    if (match && at >= 0 && at <= route.length && Double.isFinite(heading)) {
      Route.Point projected = route.pointAt(at);
      double tangent = route.courseAt(at);
      // Never snap onto the planned road when turning away or travelling in reverse.
      if (projected.distance(gps) <= 12
          && Math.abs(Math.IEEEremainder(heading - tangent, 360)) <= 35)
        return new Position(projected, tangent);
    }
    return new Position(gps, heading);
  }

  static double zoom(double speed, double left) {
    double base = speed >= 13 ? 14.25 : speed >= 4 ? 15 : 16;
    if (speed >= 35) return Math.max(11.5, 14.25 - Math.log(speed / 28) / Math.log(2));
    return base + (left <= 55 ? 1.25 : left <= 140 ? .7 : 0);
  }

  // Each section fits the safe part of the round screen even at diagonal intersections.
  static Frame[] sheets(Route r) {
    return sheets(r, false);
  }

  static Frame[] sheets(Route r, boolean centered) {
    int count = Math.max(1, Math.min(6, (int) Math.ceil(r.length / 450)));
    Frame[] result = new Frame[count];
    for (int i = 0; i < count; i++) {
      double from = r.length * i / count, to = r.length * (i + 1) / count;
      Route.Point a = r.pointAt(from), b = r.pointAt(to);
      double lo = Math.min(a.lat, b.lat),
          hi = Math.max(a.lat, b.lat),
          west = Math.min(a.lon, b.lon),
          east = Math.max(a.lon, b.lon);
      for (int j = 0; j < r.points.size(); j++) {
        if (r.along.get(j) < from || r.along.get(j) > to) continue;
        Route.Point p = r.points.get(j);
        lo = Math.min(lo, p.lat);
        hi = Math.max(hi, p.lat);
        west = Math.min(west, p.lon);
        east = Math.max(east, p.lon);
      }
      Route.Point center = new Route.Point((lo + hi) / 2, (west + east) / 2);
      double span =
          Math.max(Math.max(.00001, east - west), (hi - lo) / Math.cos(Math.toRadians(center.lat)));
      double scale =
          Math.max(
              1,
              Math.min(
                  17, Math.log((centered ? .15 : .48) * SIZE * 360 / (512 * span)) / Math.log(2)));
      result[i] = new Frame(center, 0, 0, scale, 0, 0, true, centered);
    }
    return result;
  }

  // Shown in the watch sheet for the last full live image, not every packet.
  static String receipt(long renderMs, long ackMs, boolean ack, boolean usable) {
    String status = !ack ? "Chưa xác nhận" : usable ? "Ảnh gần nhất" : "Đã bỏ ảnh cũ";
    return status + " · Dựng " + seconds(renderMs) + (ack ? " · Gửi " : " · Chờ ") + seconds(ackMs);
  }

  private static String seconds(long ms) {
    long tenths = Math.round(ms / 100.0);
    return ms < 100 ? "< 0,1 s" : (tenths / 10) + "," + (tenths % 10) + " s";
  }

  static boolean covered(int x, int y) {
    return Math.abs(x - 240) <= MAX_DRIFT && Math.abs(y - 240) <= MAX_DRIFT;
  }

  static boolean covered(Frame image, Route.Point point) {
    Frame view = image.lookAhead();
    return covered(view.watchX(point), view.watchY(point));
  }

  // Send at most 34 points at 8 dial pixels apart, in the current fix's
  // plane, never in an expired photograph. No synthetic line if off route.
  static org.json.JSONArray trace(Route route, double progress, Frame fix) {
    org.json.JSONArray dots = new org.json.JSONArray();
    if (!(progress >= 0 && progress < route.length) || !Double.isFinite(fix.heading)) return dots;
    double scale = 640.0 / SIZE;
    double step = 8 * 40030174 * Math.cos(Math.toRadians(fix.center.lat)) / (scale * fix.world);
    for (int i = 0; i < 34; i++) {
      double at = Math.min(route.length, progress + i * step);
      Route.Point p = route.pointAt(at);
      int x = 240 + (int) Math.round((fix.x(p) - SIZE / 2.0) * scale);
      int y = 240 + (int) Math.round((fix.y(p) - SIZE / 2.0) * scale);
      if (x >= 0 && x <= 480 && y >= 0 && y <= 480)
        dots.put(new org.json.JSONArray().put(x).put(y));
      if (at >= route.length) break;
    }
    return dots;
  }

  // Never promote a delayed snapshot after the rider has already left its dial.
  boolean coversLatest(Frame pending, long now) {
    Frame position = current(now);
    if (position == null
        || pending == null
        || pending.level != level
        || pending.north != north
        || pending.time > position.time
        || (!adaptive
            && !north
            && Math.abs(Math.IEEEremainder(pending.heading - position.heading, 360)) > 8))
      return false;
    if (adaptive) return covered(pending, position.center);
    Frame viewport = pending.lookAhead();
    return Math.hypot(
            viewport.watchX(position.center) - 240, viewport.watchY(position.center) - 240)
        <= 171;
  }

  // A small first frame may still be used after a turn. WristKit rotates
  // the pointer locally, but the image must still contain the current fix.
  boolean coversFirst(Frame f, long now) {
    Frame pos = current(now);
    if (f == null || pos == null || pos.time < f.time || f.north != north || f.level != level)
      return false;
    if (adaptive) return covered(f, pos.center);
    Frame v = f.lookAhead();
    return Math.hypot(v.watchX(pos.center) - 240, v.watchY(pos.center) - 240) <= 155;
  }

  void firstDelivered(Frame f) {
    delivered(f, true);
    upgrade = true;
    earliest = 0;
  }

  boolean saving, centered, adaptive;
  private long deliveryMs = 3000;

  // Age includes snapshot preparation and the last XMS acknowledgement.
  // React immediately to a slow link, recover gradually after faster frames.
  void observeDelivery(long ms) {
    long sample = Math.max(1000, Math.min(25000, ms));
    deliveryMs = Math.max(sample, (3 * deliveryMs + sample) / 4);
  }

  // The dial exposes about 180 px of road above the pin. A geometric bend can be
  // important even when the routing engine has no instruction for that street.
  static double detailDistance(Route path, double at, double cue) {
    if (path == null || !(at >= 0 && at < path.length)) return cue;
    double end = Math.min(path.length - at, Math.min(cue, 145));
    double bearing = path.courseAt(at);
    for (int d = 5; d <= end; d += 5) {
      if (Math.abs(Math.IEEEremainder(path.courseAt(at + d) - bearing, 360)) >= 32) return d;
    }
    return cue;
  }

  private Route path;
  private double offset, velocity, detail;

  private boolean guided() {
    return centered && adaptive && path != null && offset >= 0 && offset <= path.length;
  }

  private double travel() {
    return velocity * (deliveryMs + 2000) / 1000.0;
  }

  // Work in displayed pixels/metre rather than a fixed tile zoom. Preserve room
  // beyond the junction for the outgoing branch and use discrete approach bands.
  private double guidedScale(Route.Point point) {
    double road = velocity < 4 ? 1.85 : velocity < 13 ? 1.32 : velocity < 23 ? .97 : .72;
    // Anticipate up to 15 m of motion, but keep the turn within the 178 px
    // safe area even if the rider brakes before the transfer completes.
    double expected = detail - Math.min(15, velocity * deliveryMs / 1000.0);
    double junction = Math.min(3.05, 145 / Math.max(1, expected));
    double auto =
        detail <= 145 ? Math.min(178 / Math.max(1, detail), Math.max(road, junction)) : road;
    double target = auto * Math.pow(2, level * .5);
    // Leave room for the next transmission too. Manual zoom still has an
    // effect on a slow link. The independent current pin never leads the GPS.
    double budget = 60 * Math.pow(2, level * .20);
    double source = Math.min(target * SIZE / 640.0, budget / Math.max(1, travel()));
    double circumference = 40030174 * Math.max(.08, Math.cos(Math.toRadians(point.lat)));
    return Math.min(19, Math.max(1, Math.log(source * circumference / 512) / Math.log(2)));
  }

  // Aim only the JPEG ahead, following the actual polyline around a turn.
  // Its center is also used to project the pin, camera signs and route.
  private Frame capture() {
    if (!guided() || velocity <= 0) return latest;
    double metresPerPx = 40030174 * Math.cos(Math.toRadians(latest.center.lat)) / latest.world;
    double ahead = Math.min(38 * metresPerPx, .75 * travel());
    Route.Point center = path.pointAt(offset + ahead);
    Frame image =
        new Frame(
            center,
            latest.time,
            latest.heading,
            latest.zoom,
            latest.approach,
            level,
            north,
            centered);
    return covered(image, latest.center) ? image : latest;
  }

  static boolean needsDetail(Frame sheet, Frame live) {
    // Preloads are overview frames with no zoom metadata. A manual scale
    // (including a wider one) always needs a matching live frame.
    return live.level != 0 || (live.centered && live.zoom > sheet.zoom + .45);
  }

  private double fitScale(Route.Point p, double speed, double left) {
    double scale = zoom(speed, left) - (centered ? DIAL_MARGIN : 0);
    if (!adaptive || !centered || !(speed > 0) || !Double.isFinite(speed)) return scale;
    // Reserve enough coverage for delivery and two GPS updates, including
    // the requested zoom. Quantize only the safety reduction to half-steps.
    double travel = speed * (deliveryMs + 2000) / 1000.0;
    double px =
        travel
            * 512
            * Math.pow(2, scale + level * .5)
            / (40030174 * Math.max(.08, Math.cos(Math.toRadians(p.lat))));
    if (px > 40) scale -= Math.ceil(2 * Math.log(px / 40) / Math.log(2)) * .5;
    return Math.max(1, scale);
  }

  private boolean upgrade;
  private Frame latest, shown, attempted;
  private long earliest, turnEarliest;
  private boolean retryBackground;
  private final int period;
  private int level, defaultLevel;

  // Phone changes set both the current scale and the starting scale. The
  // watch's +/- commands affect only this trip and never write preferences.
  boolean setDefaultLevel(int value) {
    if (value < -2 || value > 2) return false;
    defaultLevel = value;
    return setLevel(value);
  }
  private boolean north;
  private double course;

  // Orientation is part of a frame, just like zoom. A delayed transfer must
  // never replace the selected mode or move the pin on the visible photo.
  boolean setNorth(boolean value) {
    if (north == value) return false;
    north = value;
    if (latest != null)
      latest =
          new Frame(
              latest.center,
              latest.time,
              north ? 0 : course,
              latest.zoom,
              latest.approach,
              level,
              north,
              latest.centered);
    earliest = 0;
    return true;
  }

  // An explicit zoom is allowed to refresh a stationary fix immediately.
  boolean setLevel(int value) {
    if (value < -2 || value > 2 || value == level) return false;
    level = value;
    if (latest != null)
      latest =
          guided()
              ? new Frame(
                  latest.center,
                  latest.time,
                  latest.heading,
                  guidedScale(latest.center),
                  latest.approach,
                  level,
                  north,
                  centered)
              : latest.atLevel(level);
    earliest = 0;
    return true;
  }

  WatchPlan(int seconds) {
    if (seconds != 3 && seconds != 5 && seconds != 10) throw new IllegalArgumentException("period");
    period = seconds * 1000;
  }

  boolean fix(Route.Point p, long timestamp, double speed, long now) {
    return fix(p, timestamp, speed, now, 0);
  }

  boolean fix(Route.Point p, long timestamp, double speed, long now, double heading) {
    return fix(p, timestamp, speed, now, heading, Double.POSITIVE_INFINITY);
  }

  boolean fix(Route.Point p, long timestamp, double speed, long now, double heading, double left) {
    return fix(p, timestamp, speed, now, heading, left, null, -1);
  }

  boolean fix(
      Route.Point p,
      long timestamp,
      double speed,
      long now,
      double heading,
      double left,
      Route route,
      double progress) {
    if (timestamp < 0
        || timestamp > now
        || now - timestamp > MAX_AGE
        || (latest != null && timestamp <= latest.time)) return false;
    course = heading;
    path = route;
    offset = progress;
    velocity = Double.isFinite(speed) ? Math.max(0, speed) : 0;
    detail = guided() ? detailDistance(path, offset, left) : left;
    if (guided()) {
      int band = detail <= 45 ? 4 : detail <= 70 ? 3 : detail <= 100 ? 2 : detail <= 140 ? 1 : 0;
      latest =
          new Frame(p, timestamp, north ? 0 : heading, guidedScale(p), band, level, north, true);
      return true;
    }
    latest =
        new Frame(
                p,
                timestamp,
                north ? 0 : heading,
                fitScale(p, speed, left),
                left <= 55 ? 2 : left <= 140 ? 1 : 0,
                0,
                north,
                centered)
            .atLevel(level);
    return true;
  }

  Frame current(long now) {
    return latest != null && now - latest.time <= MAX_AGE ? latest : null;
  }

  Frame visibleFrame() {
    return shown;
  }

  // Legacy clients need a fresh bearing after a corner. Wait for the rate
  // limit but do not queue the rest of a JPEG that will never be shown.
  boolean superseded(long now) {
    // Rotating clients can finish a turn on the same JPEG. Only cancel
    // when the fix has left the usable part of that picture.
    if (adaptive)
      return current(now) != null
          && attempted != null
          && now >= turnEarliest
          && !covered(attempted, latest.center);
    return current(now) != null
        && attempted != null
        && now >= turnEarliest
        && !north
        && !attempted.north
        && Math.abs(Math.IEEEremainder(latest.heading - attempted.heading, 360)) >= 35;
  }

  Frame take(long now, boolean busy) {
    if (busy || current(now) == null) return null;
    // A substantial change of course gets a fresh, already rotated JPEG.
    // Skip the normal cadence only after two seconds and never bypass a failed send.
    double change =
        attempted == null
            ? 0
            : Math.abs(Math.IEEEremainder(latest.heading - attempted.heading, 360));
    // At 45 source pixels of drift the 80 px guard band is exhausted. Start
    // early enough to allow another three seconds of travel during transfer.
    boolean atEdge = false;
    if (shown != null && shown.centered) {
      double drift =
          Math.hypot(shown.watchX(latest.center) - 240, shown.watchY(latest.center) - 240);
      long elapsed = Math.max(1000, latest.time - shown.time);
      long lead = adaptive ? deliveryMs : 3000;
      atEdge = drift >= 36 || (drift >= 12 && drift * (1 + (double) lead / elapsed) >= 45);
    }
    boolean detailChange =
        guided()
            && shown != null
            && (latest.approach > shown.approach || Math.abs(latest.zoom - shown.zoom) >= .45);
    if (now < earliest && (now < turnEarliest || (change <= 8 && !atEdge && !detailChange)))
      return null;
    if (!upgrade
        && !detailChange
        && !atEdge
        && shown != null
        && shown.centered == latest.centered
        && shown.level == level
        && shown.north == north
        && shown.approach == latest.approach
        && Math.abs(Math.IEEEremainder(latest.heading - shown.heading, 360)) <= 8) {
      if (shown.center.distance(latest.center) < 12
          && !(retryBackground && now - shown.time >= 20000)) return null;
      // Only defer a full photo, never the pin. Avoid the lower panel, edges,
      // changes of course or scale and the last 140 m before a maneuver.
      if (saving
          && !retryBackground
          && latest.approach == 0
          && shown.zoom == latest.zoom
          && now - shown.time < 10000) {
        Frame view = shown.lookAhead();
        int x = view.watchX(latest.center), y = view.watchY(latest.center);
        if (view.centered || (y <= 220 && Math.hypot(x - 240, y - 240) < 75)) return null;
      }
    }
    upgrade = false;
    attempted = capture();
    earliest = now + period;
    turnEarliest = now + 2000;
    return attempted;
  }

  void delivered(Frame frame) {
    delivered(frame, false);
  }

  void delivered(Frame frame, boolean fallback) {
    shown = frame;
    retryBackground = fallback;
  }

  void requestRefresh() {
    earliest = turnEarliest = 0;
    upgrade = true;
  }

  void failed(long now) {
    earliest = turnEarliest = now + Math.max(period, 5000);
  }

  void reset() {
    deliveryMs = 3000;
    upgrade = retryBackground = false;
    level = defaultLevel;
    north = false;
    path = null;
    latest = shown = attempted = null;
    earliest = turnEarliest = 0;
  }
}
