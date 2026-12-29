package io.github.xuantruongg03.wristbridge.nova;

/** Latest-only queue. All timestamps are elapsed realtime in milliseconds. */
final class WatchPlan {
  static final int SIZE = 360;
  // A centered watch shows 480 of 640 pixels. Extra camera coverage lets it pan
  // the last confirmed photo while the next one is in flight, without zooming in.
  static final double DIAL_MARGIN = Math.log(640.0 / 480) / Math.log(2);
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
      result[i] = new Frame(center, 0, 0, scale, 0);
    }
    return result;
  }

  // Never promote a delayed snapshot after the rider has already left its dial.
  boolean coversLatest(Frame pending, long now) {
    Frame position = current(now);
    if (position == null
        || pending == null
        || pending.level != level
        || pending.north != north
        || pending.time > position.time
        || (!north && Math.abs(Math.IEEEremainder(pending.heading - position.heading, 360)) > 8))
      return false;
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
    Frame v = f.lookAhead();
    return Math.hypot(v.watchX(pos.center) - 240, v.watchY(pos.center) - 240) <= 155;
  }

  void firstDelivered(Frame f) {
    delivered(f, true);
    upgrade = true;
    earliest = 0;
  }

  boolean saving, centered;
  private boolean upgrade;
  private Frame latest, shown, attempted;
  private long earliest, turnEarliest;
  private boolean retryBackground;
  private final int period;
  private int level;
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
    if (latest != null) latest = latest.atLevel(level);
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
    if (timestamp < 0
        || timestamp > now
        || now - timestamp > MAX_AGE
        || (latest != null && timestamp <= latest.time)) return false;
    course = heading;
    latest =
        new Frame(
                p,
                timestamp,
                north ? 0 : heading,
                zoom(speed, left) - (centered ? DIAL_MARGIN : 0),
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

  // A sharp corner makes the old transfer unusable. Wait for the rate
  // limit but do not queue the rest of a JPEG that will never be shown.
  boolean superseded(long now) {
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
      atEdge = drift >= 36 || (drift >= 12 && drift * (1 + 3000.0 / elapsed) >= 45);
    }
    if (now < earliest && (now < turnEarliest || (change <= 8 && !atEdge))) return null;
    if (!upgrade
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
    attempted = latest;
    earliest = now + period;
    turnEarliest = now + 2000;
    return latest;
  }

  void delivered(Frame frame) {
    delivered(frame, false);
  }

  void delivered(Frame frame, boolean fallback) {
    shown = frame;
    retryBackground = fallback;
  }

  void failed(long now) {
    earliest = turnEarliest = now + Math.max(period, 5000);
  }

  void reset() {
    upgrade = retryBackground = false;
    level = 0;
    north = false;
    latest = shown = attempted = null;
    earliest = turnEarliest = 0;
  }
}
