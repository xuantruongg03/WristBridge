package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** User-downloaded OSM road graph. Keep directed edges separate for via-node restrictions. */
final class LocalMap {
  static final class Vertex {
    final int id;
    final Route.Point p;
    Edge edges;

    Vertex(int id, int lat, int lon) {
      this.id = id;
      p = new Route.Point(lat * 1e-5, lon * 1e-5);
    }
  }

  static final class Edge {
    final Vertex a, b;
    final int way, kind, flags;
    final double length;
    final String name;
    Edge next, previous;
    double cost = Double.POSITIVE_INFINITY;

    Edge(Vertex a, Vertex b, int way, int kind, int flags, String name) {
      this.a = a;
      this.b = b;
      this.way = way;
      this.kind = kind;
      this.flags = flags;
      this.name = name;
      length = a.p.distance(b.p);
      next = a.edges;
      a.edges = this;
    }

    boolean allowed(boolean moto, Options settings) {
      return (flags & (moto ? 4 : 1)) != 0
          && (!moto || kind != 0)
          && (!settings.noToll || (flags & 16) == 0)
          && (!settings.noDirt || (flags & 32) == 0)
          && (!settings.noHighways || kind != 0);
    }

    boolean rough() {
      return (flags & 32) != 0;
    }

    double seconds(boolean moto) {
      double kmh =
          rough() ? 10 : kind == 0 ? 80 : kind <= 2 ? 48 : kind <= 4 ? 35 : kind <= 7 ? 24 : 16;
      return length * 3.6 / (moto ? Math.min(42, kmh) : kmh);
    }

    double weight(Edge prev, boolean moto, Options options, int mode) {
      boolean bend = prev != null && way != prev.way && (name.isEmpty() || !name.equals(prev.name));
      double penalty = options.alleys && (kind == 5 || kind == 7 || kind == 8) ? 0.84 : 1;
      return penalty
          * switch (mode) {
            case 0 -> length;
            case 1 -> seconds(moto) + (bend ? 4 : 0);
            case 2 -> seconds(moto) * (kind >= 7 ? 2.3 : kind >= 5 ? 1.35 : 1) + (bend ? 8 : 0);
            default -> length + (bend ? 360 : 0);
          };
    }
  }

  private record Rule(int from, int to, int bits) {}

  private record Visit(Edge edge, double cost) implements Comparable<Visit> {
    @Override
    public int compareTo(Visit o) {
      return Double.compare(cost, o.cost);
    }
  }

  final Map<Integer, Vertex> nodes = new HashMap<>();
  final List<Edge> roads = new ArrayList<>();
  private final Map<Integer, List<Rule>> rules = new HashMap<>();
  private final Map<String, String> names = new HashMap<>();
  static final String SMALLER = "Khu vực quá lớn. Chọn hai điểm gần nhau hơn.";
  private double south = -9e6, north = 9e6, west = -18e6, east = 18e6;

  void clip(List<Route.Point> points, double radius) {
    south = 9e6;
    north = -9e6;
    west = 18e6;
    east = -18e6;
    for (Route.Point p : points) {
      north = Math.max(north, (p.lat + radius) * 1e5);
      south = Math.min(south, (p.lat - radius) * 1e5);
      east = Math.max(east, (p.lon + radius) * 1e5);
      west = Math.min(west, (p.lon - radius) * 1e5);
    }
  }

  private Vertex node(int id, int x, int y) {
    Vertex v = nodes.get(id);
    if (v == null) {
      v = new Vertex(id, x, y);
      nodes.put(id, v);
    }
    return v;
  }

  // Packs are SHA-256 pinned and written atomically. Adjacent cells share vertex IDs.
  void read(InputStream raw) throws IOException {
    try (DataInputStream in =
        new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 32768))) {
      int count = in.readInt();
      for (int i = 0; i < count; i++)
        rules
            .computeIfAbsent(in.readInt(), k -> new ArrayList<>())
            .add(new Rule(in.readInt(), in.readInt(), in.readUnsignedByte()));
      while (true) {
        int high = in.read();
        if (high < 0) break;
        if ((roads.size() & 2047) == 0 && Thread.currentThread().isInterrupted())
          throw new InterruptedIOException();
        if (roads.size() >= 195000) throw new IOException(SMALLER);
        int way =
            (high << 24)
                | (in.readUnsignedByte() << 16)
                | (in.readUnsignedByte() << 8)
                | in.readUnsignedByte();
        int flags = in.readUnsignedByte(), kind = in.readUnsignedByte(), n = in.readUnsignedByte();
        String name = "";
        if (n > 0) {
          byte[] buf = new byte[n];
          in.readFully(buf);
          String text = new String(buf, java.nio.charset.StandardCharsets.UTF_8);
          name = names.computeIfAbsent(text, k -> k);
        }
        int aId = in.readInt(),
            ax = in.readInt(),
            ay = in.readInt(),
            bId = in.readInt(),
            bx = in.readInt(),
            by = in.readInt();
        if (Math.min(ax, bx) > north
            || Math.max(ax, bx) < south
            || Math.min(ay, by) > east
            || Math.max(ay, by) < west) continue;
        Vertex a = node(aId, ax, ay), b = node(bId, bx, by);
        Edge forward = null;
        if ((flags & 5) != 0) forward = new Edge(a, b, way, kind, flags, name);
        if ((flags & 10) != 0) {
          Edge reverse = new Edge(b, a, way, kind, (flags & ~15) | ((flags & 10) >> 1), name);
          if (forward == null) forward = reverse;
        }
        if (forward != null) roads.add(forward);
      }
    }
  }

  private boolean legal(Edge from, Edge to, boolean moto) {
    if (from == null) return true;
    List<Rule> via = rules.get(from.b.id);
    if (via == null) return true;
    boolean only = false, ok = false;
    for (Rule r : via)
      if (r.from == from.way && (r.bits & (moto ? 2 : 1)) != 0) {
        if ((r.bits & 4) != 0) {
          only = true;
          ok |= r.to == to.way;
        } else if (r.to == to.way && ((r.bits & 8) == 0 || from.a == to.b)) return false;
      }
    return !only || ok;
  }

  private List<Vertex> candidates(Route.Point p, boolean moto, Options options, boolean source)
      throws IOException {
    Set<Vertex> nearby = new HashSet<>();
    for (Vertex v : nodes.values()) {
      if (source && (Math.abs(v.p.lat - p.lat) > .0013 || Math.abs(v.p.lon - p.lon) > .0015))
        continue;
      for (Edge e = v.edges; e != null; e = e.next) {
        Vertex at = source ? v : e.b;
        if (Math.abs(at.p.lat - p.lat) > .0013
            || Math.abs(at.p.lon - p.lon) > .0015
            || !e.allowed(moto, options)) continue;
        if (at.p.distance(p) <= 140) nearby.add(at);
      }
    }
    if (nearby.isEmpty())
      throw new IOException(
          "Không có đường phù hợp gần điểm đã chọn. Tải thêm vùng hoặc chọn điểm trên đường.");
    List<Vertex> sorted = new ArrayList<>(nearby);
    sorted.sort(
        Comparator.comparingDouble((Vertex v) -> v.p.distance(p)).thenComparingInt(v -> v.id));
    return sorted;
  }

  private List<Edge> solve(
      Route.Point a, Route.Point b, boolean moto, Options settings, int mode, Edge incoming)
      throws IOException {
    List<Vertex> starts =
        incoming == null
            ? candidates(a, moto, settings, true)
            : Collections.singletonList(incoming.b);
    List<Vertex> ends = candidates(b, moto, settings, false);
    if (starts.get(0) == ends.get(0))
      throw new IOException("Hai điểm quá gần trên mạng đường đã tải.");
    // Always use the closest pair when connected. Only try other nearby streets when an
    // isolated access road makes that impossible. Never join disconnected roads by a line.
    List<Edge> path =
        search(a, b, starts.subList(0, 1), ends.subList(0, 1), moto, settings, mode, incoming);
    if (path == null && a.distance(b) > 300)
      path = search(a, b, starts, ends, moto, settings, mode, incoming);
    if (path == null)
      throw new IOException(
          "Chưa nối được đường. Tải thêm khu vực giữa các điểm hoặc kiểm tra bộ lọc.");
    return path;
  }

  private List<Edge> search(
      Route.Point a,
      Route.Point b,
      List<Vertex> starts,
      List<Vertex> ends,
      boolean moto,
      Options settings,
      int mode,
      Edge incoming)
      throws IOException {
    Set<Vertex> destinations = new HashSet<>(ends);
    double factor = mode == 0 || mode == 3 ? 20 : 4;
    Edge best = null;
    double limit = Double.POSITIVE_INFINITY;
    for (Vertex n : nodes.values())
      for (Edge e = n.edges; e != null; e = e.next) {
        e.cost = Double.POSITIVE_INFINITY;
        e.previous = null;
      }
    PriorityQueue<Visit> queue = new PriorityQueue<>();
    int visits = 0;
    for (Vertex start : starts)
      for (Edge e = start.edges; e != null; e = e.next)
        if (e.allowed(moto, settings) && legal(incoming, e, moto)) {
          e.cost = start.p.distance(a) * factor + e.weight(incoming, moto, settings, mode);
          queue.add(new Visit(e, e.cost));
        }
    while (!queue.isEmpty()) {
      if ((visits++ & 1023) == 0 && Thread.currentThread().isInterrupted())
        throw new InterruptedIOException();
      Visit row = queue.poll();
      Edge edge = row.edge;
      if (row.cost != edge.cost) continue;
      if (edge.cost >= limit) break;
      if (destinations.contains(edge.b)) {
        double cost = edge.cost + factor * edge.b.p.distance(b);
        if (cost < limit) {
          limit = cost;
          best = edge;
        }
        if (destinations.size() == 1) break;
      }
      for (Edge e = edge.b.edges; e != null; e = e.next) {
        if (!e.allowed(moto, settings) || !legal(edge, e, moto)) continue;
        double cost = edge.cost + e.weight(edge, moto, settings, mode) + (edge.a == e.b ? 80 : 0);
        if (cost < e.cost) {
          e.cost = cost;
          e.previous = edge;
          queue.add(new Visit(e, cost));
        }
      }
    }
    if (best == null) return null;
    List<Edge> result = new ArrayList<>();
    for (Edge step = best; step != null; step = step.previous) result.add(step);
    Collections.reverse(result);
    return result;
  }

  Route plan(
      Route.Point a,
      Route.Point b,
      String vehicle,
      List<Route.Point> stops,
      Options settings,
      int mode)
      throws IOException {
    boolean moto = "motorcycle".equals(vehicle);
    if (!moto && !"car".equals(vehicle))
      throw new IOException("Ngoại tuyến hỗ trợ xe máy và ô tô.");
    Route r = new Route();
    r.local = this;
    r.source = "Ngoại tuyến";
    r.locked = true;
    Route.Point departure = a;
    double sec = 0;
    Edge incoming = null;
    for (int i = 0; i <= stops.size(); i++) {
      Route.Point target = i < stops.size() ? stops.get(i) : b;
      List<Edge> leg = solve(a, target, moto, settings, mode, incoming);
      Edge prev = null;
      for (Edge e : leg) {
        if (r.points.isEmpty()) {
          r.points.add(e.a.p);
          r.along.add(0.);
        }
        boolean round = (e.flags & 64) != 0,
            enter = round && (prev == null || (prev.flags & 64) == 0);
        boolean join = prev == null && i > 0;
        if (join
            || enter
            || (prev != null && !round && (prev.way != e.way || prev.name.isEmpty()))) {
          double diff =
              r.points.size() < 2
                  ? 0
                  : Math.IEEEremainder(
                      bearing(e.a.p, e.b.p) - bearing(r.points.get(r.points.size() - 2), e.a.p),
                      360);
          double angle = Math.abs(diff);
          if (join || enter || angle > 28) {
            String dir =
                enter
                    ? "roundabout"
                    : angle > 155
                        ? "uturn"
                        : angle < 22
                            ? "straight"
                            : (angle < 48 ? "slight-" : "") + (diff < 0 ? "left" : "right");
            String title =
                switch (dir) {
                  case "left" -> "Rẽ trái";
                  case "right" -> "Rẽ phải";
                  case "slight-left" -> "Chếch trái";
                  case "slight-right" -> "Chếch phải";
                  case "uturn" -> "Quay đầu";
                  case "roundabout" -> "Vòng xuyến";
                  default -> "Đi thẳng";
                };
            if (r.length > 0)
              r.cues.add(
                  new Route.Cue(
                      r.length,
                      title + " · " + (e.name.isEmpty() ? "Đường chưa có tên" : e.name),
                      dir));
          }
        }
        if (e.length > 0) {
          r.length += e.length;
          r.points.add(e.b.p);
          r.along.add(r.length);
        }
        if (r.points.size() > 30000) throw new IOException(SMALLER);
        sec += e.seconds(moto);
        r.minorMeters += e.kind >= 7 ? e.length : 0;
        prev = incoming = e;
      }
      if (i < stops.size()) {
        r.stops.add(target);
        r.stopOffsets.add(r.length);
      }
      a = target;
    }
    if (r.length <= 0) throw new IOException("Không có tuyến.");
    r.cues.add(new Route.Cue(r.length, "Đến đích", "finish"));
    int firstGap = (int) Math.round(departure.distance(r.points.get(0)));
    int lastGap = (int) Math.round(b.distance(r.points.get(r.points.size() - 1)));
    if (firstGap > 35) r.warnings.add("Đầu tuyến cách điểm đi " + firstGap + " m.");
    if (lastGap > 35)
      r.warnings.add("Cuối tuyến cách đích " + lastGap + " m. Kiểm tra đoạn còn lại trên bản đồ.");
    r.seconds = sec + r.cues.size() * 4;
    r.minutes = Math.max(1, (int) Math.round(r.seconds / 60));
    return r;
  }

  static double bearing(Route.Point a, Route.Point b) {
    return Math.toDegrees(
        Math.atan2((b.lon - a.lon) * Math.cos(Math.toRadians(a.lat)), b.lat - a.lat));
  }
}
