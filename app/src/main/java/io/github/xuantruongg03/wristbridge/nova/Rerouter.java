package io.github.xuantruongg03.wristbridge.nova;

/** One trip, confined to the main thread. Only the immutable request goes to the network worker. */
final class Rerouter {
  static final class Request {
    final Route.Point start, destination;
    final String profile;
    final java.util.List<Route.Point> stops;

    Request(
        Route.Point start,
        Route.Point destination,
        String profile,
        java.util.List<Route.Point> stops) {
      this.stops = stops;
      this.start = start;
      this.destination = destination;
      this.profile = profile;
    }
  }

  final Route.Point destination;
  final String profile;
  private Request pending;
  private Route.Point latest;
  private long measured = -1, since, earliest;
  private int strikes, failures;
  private double high = -1, low = -1;
  private boolean reversing;

  Rerouter(Route.Point destination, String profile) {
    this.destination = destination;
    this.profile = profile;
  }

  boolean fetching() {
    return pending != null;
  }

  boolean owns(Request request) {
    return request != null && pending == request;
  }

  private void recovered() {
    pending = null;
    strikes = failures = 0;
  }

  void reset() {
    recovered();
    measured = -1;
    high = low = -1;
    reversing = false;
  }

  // Called after Guide.update. Return a request only once, on the transition to fetching.
  Request observe(Route.Guide guide, Route.Point fix, long time, double accuracy, long now) {
    if (time <= measured) return null;
    if (guide.arrived || accuracy > 25 || time > now || now - time > 8000) {
      reset();
      return null;
    }
    if (time - measured > 8000) reset();
    measured = time;
    latest = fix;
    if (guide.off) {
      high = low = -1;
      reversing = false;
    } else {
      // A U-turn can leave the phone directly on the route, moving away from the destination.
      double at = guide.progress;
      if (reversing && at > low + 15) {
        high = at;
        reversing = false;
      }
      high = Math.max(high, at);
      if (!reversing && high - at >= 45) {
        reversing = true;
        low = at;
      }
      if (reversing) low = Math.min(low, at);
    }
    if (!guide.off && !reversing) {
      recovered();
      return null;
    }
    // Google candidates are pinned to the selected geometry for this trip.
    // Continue detecting a U-turn, but never submit coordinates to another provider.
    if (guide.route.google || guide.route.locked) return null;
    if (strikes++ == 0) since = time;
    if (strikes < 3 || time - since < 3500 || pending != null || now < earliest) return null;
    earliest = now + 15000;
    pending = new Request(fix, destination, profile, guide.route.remainingStops(guide.progress));
    return pending;
  }

  // The rider may have rejoined the old road or passed the turn during the network request.
  Route.Guide complete(Request request, Route result, long now) {
    if (!owns(request)) return null;
    pending = null;
    if (now - measured > 8000) {
      reset();
      return null;
    }
    if (result != null) {
      Route.Guide candidate = new Route.Guide(result);
      candidate.update(latest);
      if (!candidate.off) {
        reset();
        return candidate;
      }
    }
    failures = Math.min(3, failures + 1);
    earliest = now + (15000L << (failures - 1));
    return null;
  }

  String status() {
    if (pending != null) return "Lệch tuyến · Đang tính lại…";
    if (failures > 0) return "Chưa có tuyến mới · Sẽ thử lại";
    if (reversing) return "Đang đi ngược tuyến";
    return null;
  }
}
