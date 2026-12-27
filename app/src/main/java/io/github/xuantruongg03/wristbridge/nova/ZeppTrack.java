package io.github.xuantruongg03.wristbridge.nova;

import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.TreeSet;

/** Compact, local route for the 454 px Zepp viewer. GPX retains every original point. */
final class ZeppTrack {
  private static final int LIMIT = 112;

  static String encode(List<Route.Point> points) {
    int last = points.size() - 1;
    if (last < 1) throw new IllegalArgumentException("route");
    TreeSet<Integer> kept = new TreeSet<>();
    kept.add(0);
    kept.add(last);
    PriorityQueue<Span> queue =
        new PriorityQueue<>(Comparator.comparingDouble((Span s) -> s.error).reversed());
    queue.add(new Span(points, 0, last));
    while (kept.size() < LIMIT && !queue.isEmpty()) {
      Span s = queue.remove();
      if (s.error < 2) break;
      kept.add(s.split);
      queue.add(new Span(points, s.a, s.split));
      queue.add(new Span(points, s.split, s.b));
    }
    StringBuilder result = new StringBuilder("WB1");
    int lat = 0, lon = 0;
    for (int i : kept) {
      Route.Point p = points.get(i);
      int y = (int) Math.round(p.lat * 1e5), x = (int) Math.round(p.lon * 1e5);
      result
          .append('.')
          .append(Integer.toString(y - lat, 36))
          .append('.')
          .append(Integer.toString(x - lon, 36));
      lat = y;
      lon = x;
    }
    return result.toString();
  }

  private static final class Span {
    final int a, b;
    int split;
    double error;

    Span(List<Route.Point> points, int a, int b) {
      this.a = a;
      this.b = b;
      Route.Point start = points.get(a), end = points.get(b);
      double scale = Math.cos(Math.toRadians(start.lat));
      double x = (end.lon - start.lon) * scale, y = end.lat - start.lat;
      for (int i = a + 1; i < b; i++) {
        Route.Point p = points.get(i);
        double u = (p.lon - start.lon) * scale, v = p.lat - start.lat;
        double f = Math.max(0, Math.min(1, (u * x + v * y) / Math.max(1e-24, x * x + y * y)));
        double d = Math.hypot(u - f * x, v - f * y) * 111195;
        if (d > error) {
          error = d;
          split = i;
        }
      }
    }
  }
}
