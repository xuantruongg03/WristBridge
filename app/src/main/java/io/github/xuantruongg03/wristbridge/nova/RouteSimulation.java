package io.github.xuantruongg03.wristbridge.nova;

/**
 * Foreground-only preview. Progress comes from a clock, never from Android's location services.
 * Read the planned geometry by distance so a loop or crossing cannot jump to the wrong leg.
 */
final class RouteSimulation {
  final Route route;
  final Route.Guide cursor;
  final WatchTurns turns;
  final double speed;
  private long time;
  boolean paused;
  int rate = 1;

  RouteSimulation(Route route, String profile, long now) {
    if (!(route.length > 0) || route.cues.isEmpty())
      throw new IllegalArgumentException("empty route");
    this.route = route;
    speed = Math.min(45, Math.max(1, route.length / Math.max(1, route.minutes * 60.0)));
    cursor = new Route.Guide(route);
    turns = new WatchTurns(route, profile);
    seek(0, now);
  }

  void seek(double meters, long now) {
    if (!Double.isFinite(meters)) return;
    time = now;
    cursor.progress = Math.max(0, Math.min(route.length, meters));
    cursor.next = 0;
    while (cursor.next < route.cues.size() - 1
        && route.cues.get(cursor.next).offset <= cursor.progress) cursor.next++;
    cursor.arrived = cursor.progress >= route.length;
    if (cursor.arrived) paused = true;
  }

  void tick(long now) {
    if (now <= time) return;
    if (!paused) seek(cursor.progress + (now - time) * speed * rate / 1000, now);
    time = now;
  }

  void toggle(long now) {
    tick(now);
    if (cursor.arrived) {
      seek(0, now);
      paused = false;
    } else paused = !paused;
  }

  void speedUp(long now) {
    tick(now);
    rate =
        switch (rate) {
          case 1 -> 2;
          case 2 -> 5;
          case 5 -> 10;
          default -> 1;
        };
  }

  void approach(long now) {
    int next = cursor.next;
    while (next < route.cues.size() - 1 && route.cues.get(next).offset - cursor.progress <= 50)
      next++;
    double target = route.cues.get(next).offset - 45;
    seek(target > cursor.progress ? target : route.length, now);
  }

  Route.Point location() {
    return route.pointAt(cursor.progress);
  }

  double course() {
    Route.Point a = route.pointAt(cursor.progress - 2), b = route.pointAt(cursor.progress + 8);
    return (360
            + Math.toDegrees(
                Math.atan2(
                    Math.IEEEremainder(b.lon - a.lon, 360) * Math.cos(Math.toRadians(a.lat)),
                    b.lat - a.lat)))
        % 360;
  }

  double left() {
    return Math.max(0, route.cues.get(cursor.next).offset - cursor.progress);
  }

  String text() {
    return cursor.arrived
        ? "Đã đến đích"
        : Route.distance(left()) + " · " + route.cues.get(cursor.next).instruction;
  }

  WatchTurns.Prompt prompt() {
    // Estimate only the on-screen speed. No spoken alerts, haptics or over-speed notifications.
    WatchTurns.Prompt p = turns.update(cursor, text(), null, 26, 0);
    p.simulation = true;
    p.road = new RoadAtlas.Session().update(cursor, paused ? 0 : speed, 5, 0);
    p.road.alarm = false;
    return p;
  }
}
