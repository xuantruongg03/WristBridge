package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.json.*;

/** ODbL road data. Keep only grid cells along this itinerary. No default or inferred limits. */
final class RoadAtlas {
  private record Segment(double y, double x, double dy, double dx, int forward, int back) {}

  private static final String[] MARKS = {
    "", "Camera", "Camera đèn đỏ", "Đường sắt", "Dừng", "Gờ giảm tốc"
  };
  private final Map<Integer, List<Segment>> cells;
  private final RoadAtlas base;

  RoadAtlas() {
    base = null;
    cells = new HashMap<>();
  }

  private RoadAtlas(RoadAtlas original) {
    base = original;
    cells = original.cells;
    marks.putAll(original.marks);
  }

  int cameraCount() {
    int count = 0;
    for (int kind : marks.values()) if (kind <= 2) count++;
    return count;
  }

  int importedCount() {
    return base == null ? 0 : cameraCount() - base.cameraCount();
  }

  // Replacing or clearing the local file must not recalculate the selected route.
  // Index only cells occupied by cameras, on the planning worker, never on a GPS tick.
  RoadAtlas withCameras(Route route, List<CameraFile.Camera> cameras)
      throws InterruptedIOException {
    RoadAtlas original = base == null ? this : base;
    if (cameras.isEmpty()) return original;
    RoadAtlas next = new RoadAtlas(original);
    Map<Integer, List<Integer>> nearby = new HashMap<>();
    for (var c : cameras)
      nearby.computeIfAbsent(cell(c.point().lat, c.point().lon), k -> new ArrayList<>());
    for (int i = 1; i < route.points.size(); i++) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
      Route.Point a = route.points.get(i - 1), b = route.points.get(i);
      int n =
          Math.max(
              1, (int) Math.ceil(Math.max(Math.abs(b.lon - a.lon), Math.abs(b.lat - a.lat)) * 150));
      for (int t = 0; t <= n; t++) {
        int key = cell(a.lat + (b.lat - a.lat) * t / n, a.lon + (b.lon - a.lon) * t / n);
        for (int y = -1; y <= 1; y++)
          for (int x = -1; x <= 1; x++) {
            List<Integer> hits = nearby.get(key + 65536 * y + x);
            if (hits != null && (hits.isEmpty() || hits.get(hits.size() - 1) != i)) hits.add(i);
          }
      }
    }
    for (var c : cameras) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
      List<Integer> candidates = nearby.get(cell(c.point().lat, c.point().lon));
      if (!candidates.isEmpty()) next.mark(route, c.point(), c.kind(), c.bearing(), candidates);
    }
    return next;
  }

  private final TreeMap<Integer, Integer> marks = new TreeMap<>();

  java.util.Map<Integer, Integer> hazards() {
    return Collections.unmodifiableMap(marks);
  }

  private static int cell(double lat, double lon) {
    return (int) Math.floor(lat * 100) * 65536 + (int) Math.floor(lon * 100);
  }

  private static boolean inVietnam(Route.Point p) {
    return p.lat > 7 && p.lat < 25 && p.lon > 101 && p.lon < 111;
  }

  static RoadAtlas read(InputStream raw, Route route, boolean moto) throws IOException {
    RoadAtlas atlas = new RoadAtlas();
    if (!inVietnam(route.points.get(0)) && !inVietnam(route.points.get(route.points.size() - 1)))
      return atlas;
    // Include adjacent cells, also for long straight stretches without intermediate vertices.
    for (int i = 1; i < route.points.size(); i++) {
      Route.Point a = route.points.get(i - 1), b = route.points.get(i);
      int n = Math.max(1, (int) Math.ceil(a.distance(b) / 600));
      if (n > 5000 || atlas.cells.size() > 60000) return new RoadAtlas();
      for (int j = 0; j <= n; j++) {
        int key = cell(a.lat + (b.lat - a.lat) * j / n, a.lon + (b.lon - a.lon) * j / n);
        for (int offset = -1; offset <= 1; offset++)
          for (int k = -1; k <= 1; k++)
            atlas.cells.computeIfAbsent(key + offset * 65536 + k, unused -> new ArrayList<>());
      }
    }
    try (DataInputStream in =
        new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw, 65536), 65536))) {
      if (in.readInt() != 0x57423138) throw new IOException();
      for (int kind; (kind = in.read()) != -1; ) {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        double y = in.readInt() / 1e5, x = in.readInt() / 1e5;
        if (kind == 0) {
          double dy = in.readInt() / 1e5 - y, dx = in.readInt() / 1e5 - x;
          int c = in.readUnsignedShort(), m = in.readUnsignedShort(), value = moto ? m : c;
          if (value == 0) continue;
          int n = 1 + (int) (Math.max(Math.abs(dx), Math.abs(dy)) * 180), last = -1;
          Segment s = null;
          for (int i = 0; i <= n; i++) {
            int k = cell(y + dy * i / n, x + dx * i / n);
            if (k == last) continue;
            last = k;
            List<Segment> list = atlas.cells.get(k);
            if (list != null) {
              if (s == null) s = new Segment(y, x, dy, dx, value >> 8, value & 255);
              list.add(s);
            }
          }
        } else {
          int bearing = in.readShort();
          if (kind >= MARKS.length) throw new IOException();
          if (atlas.cells.containsKey(cell(y, x)))
            atlas.mark(route, new Route.Point(y, x), kind, bearing);
        }
      }
    }
    return atlas;
  }

  void local(Route route, Map<String, ?> saved) {
    for (var entry : saved.entrySet()) {
      if (!(entry.getValue() instanceof Integer kind) || kind < 1 || kind > 5) continue;
      String value = Coordinates.parse(entry.getKey());
      if (value == null) continue;
      String[] point = value.split(",");
      mark(
          route,
          new Route.Point(Double.parseDouble(point[0]), Double.parseDouble(point[1])),
          kind,
          -1);
    }
  }

  private void mark(Route route, Route.Point p, int kind, int bearing) {
    mark(route, p, kind, bearing, null);
  }

  private void mark(Route route, Route.Point p, int kind, int bearing, List<Integer> subset) {
    double cos = Math.cos(Math.toRadians(p.lat)), best = kind <= 2 ? 24 : 13;
    int at = -1;
    int count = subset == null ? route.points.size() - 1 : subset.size();
    for (int k = 0; k < count; k++) {
      int i = subset == null ? k + 1 : subset.get(k);
      Route.Point a = route.points.get(i - 1), b = route.points.get(i);
      if (Math.min(a.lat, b.lat) > p.lat + .0003 || Math.max(a.lat, b.lat) < p.lat - .0003)
        continue;
      double x = (b.lon - a.lon) * cos, y = b.lat - a.lat;
      double u = (p.lon - a.lon) * cos, v = p.lat - a.lat;
      double f = Math.max(0, Math.min(1, (x * u + y * v) / Math.max(1e-24, x * x + y * y)));
      double d = Math.hypot(x * f - u, y * f - v) * 111195;
      if (d >= best
          || bearing >= 0
              && Math.abs(Math.IEEEremainder(Math.toDegrees(Math.atan2(x, y)) - bearing, 360)) > 40)
        continue;
      best = d;
      at = (int) Math.round(route.along.get(i - 1) + a.distance(b) * f);
    }
    if (at < 0) return;
    if (subset != null && marks.subMap(at - 25, true, at + 25, true).containsValue(kind)) return;
    marks.merge(at, kind, Math::min);
  }

  // [screen x, screen y, type, meters ahead]. The positions are projections of the
  // matched route offsets, never the location of a camera on the side of the road.
  org.json.JSONArray markers(Route route, WatchPlan.Frame frame, double at) {
    return markers(route, frame, at, false);
  }

  org.json.JSONArray markers(Route route, WatchPlan.Frame frame, double at, boolean centered) {
    org.json.JSONArray out = new org.json.JSONArray();
    if (!(at >= 0 && at < route.length)) return out;
    for (var e : marks.tailMap((int) Math.ceil(at), true).entrySet()) {
      int meters = (int) Math.round(e.getKey() - at);
      if (meters > 900 || out.length() == 8) break;
      Route.Point p = route.pointAt(e.getKey());
      int x = (int) Math.round(frame.x(p) * 480 / WatchPlan.SIZE);
      int y = (int) Math.round(frame.y(p) * 480 / WatchPlan.SIZE);
      // When the watch can move the photo, only it can clip to the visible dial.
      if (centered
          ? x < 0 || y < 0 || x > 480 || y > 480
          : Math.hypot(x - 240, y - 240) > 230 || y < 50 || y > 241) continue;
      out.put(new org.json.JSONArray().put(x).put(y).put(e.getValue()).put(meters));
    }
    return out;
  }

  int limit(Route route, double at) {
    Route.Point p = route.pointAt(at), a = route.pointAt(at - 8), b = route.pointAt(at + 8);
    double cos = Math.cos(Math.toRadians(p.lat)), ux = (b.lon - a.lon) * cos, uy = b.lat - a.lat;
    double best = 12;
    int result = 0;
    for (int i = -1; i <= 1; i++)
      for (int j = -1; j <= 1; j++) {
        List<Segment> list = cells.get(cell(p.lat, p.lon) + 65536 * i + j);
        if (list == null) continue;
        for (Segment s : list) {
          double x = s.dx * cos, y = s.dy, dot = x * ux + y * uy;
          if (Math.abs(dot) <= .91 * Math.hypot(x, y) * Math.hypot(ux, uy)) continue;
          double u = (p.lon - s.x) * cos, v = p.lat - s.y;
          double f = (u * x + v * y) / (x * x + y * y);
          if (f < -.001 || f > 1.001) continue;
          double d = Math.hypot(u - f * x, v - f * y) * 111195;
          int speed = dot > 0 ? s.forward : s.back;
          if (d + 1 < best) {
            best = d;
            result = speed;
          } else if (d <= best + 1 && result != speed) result = 0;
        }
      }
    return result;
  }

  static final class State {
    int kmh = -1, max;
    boolean over, alarm;
    String warn = "";

    String display() {
      String text = kmh < 0 ? "" : kmh + " km/h";
      if (max > 0) text += (over ? " · Vượt mức " : " · Giới hạn ") + max;
      if (!warn.isEmpty()) text += " · " + warn;
      return text.startsWith(" · ") ? text.substring(3) : text;
    }

    void write(JSONObject m) throws JSONException {
      if (kmh >= 0) m.put("kmh", kmh);
      if (max > 0) m.put("max", max).put("over", over);
      if (!warn.isEmpty()) m.put("warn", warn);
      if (alarm) m.put("alarm", true);
    }
  }

  static final class Session {
    private final Set<Integer> warned = new HashSet<>();
    boolean fast;
    int previous;

    State update(Route.Guide g, double speed, double accuracy, long age) {
      State s = new State();
      if (age < 0 || age > 8000 || !(accuracy <= 25)) return s;
      if (speed >= 0 && speed <= 111) s.kmh = (int) Math.round(speed * 3.6);
      if (g.off || g.deviation > 18 || g.arrived || g.progress < 0) return s;
      RoadAtlas roads = g.route.roads;
      s.max = roads.limit(g.route, g.progress);
      if (s.max > 0 && s.kmh >= 0) {
        s.over = s.kmh > s.max;
        if (s.kmh <= s.max - 2 || s.max != previous) fast = false;
        if (s.over && !fast) {
          s.alarm = true;
          fast = true;
        }
        previous = s.max;
      }
      Map.Entry<Integer, Integer> mark = roads.marks.ceilingEntry((int) Math.ceil(g.progress));
      if (mark != null) {
        double ahead = mark.getKey() - g.progress;
        if (ahead <= (s.kmh >= 60 ? 400 : 250)) {
          s.warn = MARKS[mark.getValue()] + " · " + Route.distance(ahead);
          s.alarm |= warned.add(mark.getKey());
        }
      }
      return s;
    }
  }
}
