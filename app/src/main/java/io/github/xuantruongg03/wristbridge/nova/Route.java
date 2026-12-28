package io.github.xuantruongg03.wristbridge.nova;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Points are always lat,lon internally. GeoJSON and the OSRM request use lon,lat. */
final class Route {
  static final class Point {
    final double lat, lon;

    Point(double lat, double lon) {
      if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180)) throw new IllegalArgumentException("GPS");
      this.lat = lat;
      this.lon = lon;
    }

    static Point read(JSONArray a) throws JSONException {
      return new Point(a.getDouble(1), a.getDouble(0));
    }

    String display() {
      return String.format(Locale.ROOT, "%.6f, %.6f", lat, lon);
    }

    String query() {
      return String.format(Locale.ROOT, "%.6f,%.6f", lon, lat);
    }

    double distance(Point p) {
      return Math.hypot(lat - p.lat, (lon - p.lon) * Math.cos(Math.toRadians((lat + p.lat) / 2)))
          * 111195;
    }
  }

  static final class Cue {
    final double offset;
    final String instruction, direction;

    Cue(double offset, String instruction, String direction) {
      this.direction = direction;
      this.offset = offset;
      this.instruction = instruction;
    }
  }

  final List<Point> points = new ArrayList<>();
  final List<Cue> cues = new ArrayList<>();
  final List<Double> along = new ArrayList<>();
  double length;
  int minutes;
  double seconds, minorMeters;
  LocalMap local;
  boolean locked, toll, dirt, highway;
  String source = "";
  List<Route> candidates = java.util.Collections.emptyList();
  int choices = 1;
  boolean google;
  int reportedDistance;
  String description = "";
  final List<String> warnings = new ArrayList<>();
  final List<Point> stops = new ArrayList<>();
  final List<Double> stopOffsets = new ArrayList<>();

  List<Point> remainingStops(double progress) {
    int first = 0;
    while (first < stopOffsets.size() && stopOffsets.get(first) <= progress + 5) first++;
    return new ArrayList<>(stops.subList(first, stops.size()));
  }

  Route shortest = this, fastest = this;
  String vietKey = "";
  RoadAtlas roads = new RoadAtlas();

  static Route viet(String body) throws JSONException {
    JSONObject root = new JSONObject(body);
    if (!"OK".equals(root.optString("code"))) throw new JSONException("No route");
    JSONObject path = root.getJSONArray("paths").getJSONObject(0);
    JSONArray line = path.getJSONObject("points").getJSONArray("coordinates");
    if (line.length() < 2 || line.length() > 30000) throw new JSONException("Invalid geometry");
    Route r = new Route();
    r.minutes = Math.max(1, (int) Math.round(path.getDouble("time") / 60000));
    for (int i = 0; i < line.length(); i++) {
      Point p = Point.read(line.getJSONArray(i));
      if (i > 0) r.length += p.distance(r.points.get(i - 1));
      r.points.add(p);
      r.along.add(r.length);
    }
    if (r.length < 1) throw new JSONException("Empty");
    JSONArray steps = path.getJSONArray("instructions");
    int previous = 0;
    for (int i = 0; i < steps.length(); i++) {
      JSONObject step = steps.getJSONObject(i);
      int sign = step.getInt("sign"), at = step.getJSONArray("interval").getInt(0);
      if (at < previous || at >= line.length()) throw new JSONException("Invalid step");
      previous = at;
      if (sign == 4 || at == 0 || at == line.length() - 1) continue;
      String mod =
          switch (sign) {
            case -8, 8, -98 -> "uturn";
            case -3 -> "sharp left";
            case -2 -> "left";
            case -1, -7 -> "slight left";
            case 1, 7 -> "slight right";
            case 2 -> "right";
            case 3 -> "sharp right";
            default -> "straight";
          };
      JSONObject m =
          new JSONObject()
              .put("modifier", mod)
              .put("type", Math.abs(sign) == 6 ? "roundabout" : "turn");
      r.cues.add(
          new Cue(r.along.get(at), instruction(m, step.optString("street_name")), direction(m)));
    }
    r.cues.add(new Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  Point pointAt(double meters) {
    int i = java.util.Collections.binarySearch(along, meters);
    if (i >= 0) return points.get(i);
    i = -i - 1;
    if (i == 0) return points.get(0);
    if (i >= points.size()) return points.get(points.size() - 1);
    Point a = points.get(i - 1), b = points.get(i);
    double f = (meters - along.get(i - 1)) / (along.get(i) - along.get(i - 1));
    return new Point(a.lat + (b.lat - a.lat) * f, a.lon + (b.lon - a.lon) * f);
  }

  // Tangent of the actual blue segment under the pin. A look-ahead chord can
  // point diagonally across a bend or turn before reaching the intersection.
  double courseAt(double meters) {
    int i = java.util.Collections.binarySearch(along, Math.max(0, meters));
    int end = Math.max(1, Math.min(points.size() - 1, i < 0 ? -i - 1 : i + 1));
    Point a = points.get(end - 1), b = points.get(end);
    double east =
        Math.IEEEremainder(b.lon - a.lon, 360) * Math.cos(Math.toRadians((a.lat + b.lat) * .5));
    return (360 + Math.toDegrees(Math.atan2(east, b.lat - a.lat))) % 360;
  }

  static Route parse(String body) throws JSONException {
    return parse(body, false);
  }

  static Route parse(String body, boolean motorcycle) throws JSONException {
    return parse(body, motorcycle, java.util.Collections.emptyList());
  }

  static Route parse(String body, boolean motorcycle, List<Point> stops) throws JSONException {
    JSONObject root = new JSONObject(body);
    if (!"Ok".equals(root.optString("code"))) throw new JSONException("No route");
    JSONArray routes = root.getJSONArray("routes");
    Route shortest = null, fastest = null;
    int valid = 0;
    List<Route> accepted = new ArrayList<>();
    JSONException error = new JSONException("Empty routes");
    // One primary plus at most two alternatives. Validate every candidate independently.
    for (int i = 0; i < Math.min(3, routes.length()); i++) {
      try {
        Route r = readPath(routes.getJSONObject(i), motorcycle, stops);
        if (shortest == null
            || r.length < shortest.length
            || (r.length == shortest.length && r.seconds < shortest.seconds)) shortest = r;
        if (fastest == null
            || r.seconds < fastest.seconds
            || (r.seconds == fastest.seconds && r.length < fastest.length)) fastest = r;
        valid++;
        accepted.add(r);
      } catch (IllegalArgumentException invalidPoint) {
        if (!(error instanceof Motorway)) error = new JSONException("Invalid coordinates");
      } catch (JSONException invalid) {
        if (!(error instanceof Motorway)) error = invalid;
      }
    }
    if (shortest == null) throw error;
    shortest.fastest = fastest;
    shortest.candidates = accepted;
    fastest.shortest = shortest;
    shortest.choices = fastest.choices = valid;
    return shortest;
  }

  private static Route readPath(JSONObject path, boolean motorcycle, List<Point> stops)
      throws JSONException {
    if (motorcycle && !"motorcycle".equals(path.optString("weight_name")))
      throw new JSONException("Wrong routing profile");
    Route r = new Route();
    r.seconds = path.getDouble("duration");
    if (!Double.isFinite(r.seconds)
        || r.seconds < 0
        || path.getJSONArray("legs").length() != stops.size() + 1)
      throw new JSONException("Invalid route");
    r.minutes = Math.max(1, (int) Math.round(r.seconds / 60));
    for (int leg = 0; leg <= stops.size(); leg++) {
      JSONArray steps = path.getJSONArray("legs").getJSONObject(leg).getJSONArray("steps");
      double before = r.length;
      int firstCue = r.cues.size();
      for (int i = 0; i < steps.length(); i++) {
        JSONObject step = steps.getJSONObject(i);
        r.checkRoadClasses(step.optJSONArray("intersections"), motorcycle);
        JSONObject maneuver = step.getJSONObject("maneuver");
        if (!"depart".equals(maneuver.optString("type"))
            && !"arrive".equals(maneuver.optString("type"))) {
          r.cues.add(
              new Cue(
                  r.length, instruction(maneuver, step.optString("name")), direction(maneuver)));
        }
        JSONArray coords = step.getJSONObject("geometry").getJSONArray("coordinates");
        for (int j = 0; j < coords.length(); j++) {
          Point p = Point.read(coords.getJSONArray(j));
          if (!r.points.isEmpty()) {
            double d = p.distance(r.points.get(r.points.size() - 1));
            if (d < 0.05) continue;
            r.length += d;
          }
          if (r.points.size() >= 30000) throw new JSONException("Route too long");
          r.points.add(p);
          r.along.add(r.length);
        }
      }
      if (r.length <= before) throw new JSONException("Empty leg");
      if (leg > 0) {
        // Providers split a waypoint into arrive/depart. Recover the
        // maneuver from the incoming and outgoing geometry at that seam.
        double diff = Math.IEEEremainder(r.courseAt(before) - r.courseAt(before - .01), 360);
        double angle = Math.abs(diff);
        String side = diff < 0 ? "left" : "right";
        String modifier =
            angle > 155 ? "uturn" : angle > 48 ? side : angle > 22 ? "slight " + side : "straight";
        JSONObject maneuver = new JSONObject().put("type", "turn").put("modifier", modifier);
        r.cues.add(
            firstCue,
            new Cue(before, instruction(maneuver, "Điểm dừng " + leg), direction(maneuver)));
      }
      if (leg < stops.size()) {
        r.stops.add(stops.get(leg));
        r.stopOffsets.add(r.length);
      }
    }
    if (r.points.size() < 2) throw new JSONException("Empty route");
    r.cues.add(new Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  static final class Motorway extends JSONException {
    Motorway() {
      super("Motorway on motorcycle route");
    }
  }

  // The public server disallows hard exclusions. Reject any motorway it explicitly flags.
  private void checkRoadClasses(JSONArray nodes, boolean motorcycle) throws JSONException {
    if (nodes == null) return;
    for (int i = 0; i < nodes.length(); i++) {
      JSONArray classes = nodes.getJSONObject(i).optJSONArray("classes");
      if (classes == null) continue;
      for (int j = 0; j < classes.length(); j++) {
        String kind = classes.optString(j);
        highway |= kind.equals("motorway");
        toll |= kind.equals("toll");
        dirt |= kind.equals("unpaved");
        if (motorcycle && highway) throw new Motorway();
      }
    }
  }

  // The icon comes from the maneuver, independently of translated text and road names.
  private static String direction(JSONObject m) {
    String type = m.optString("type");
    if (type.equals("roundabout") || type.equals("rotary")) return "roundabout";
    return switch (m.optString("modifier")) {
      case "left", "sharp left" -> "left";
      case "right", "sharp right" -> "right";
      case "slight left" -> "slight-left";
      case "slight right" -> "slight-right";
      case "uturn" -> "uturn";
      default -> "straight";
    };
  }

  private static String instruction(JSONObject m, String road) {
    String dir =
        switch (m.optString("modifier")) {
          case "left" -> "Rẽ trái";
          case "right" -> "Rẽ phải";
          case "slight left" -> "Chếch trái";
          case "slight right" -> "Chếch phải";
          case "sharp left" -> "Rẽ gấp trái";
          case "sharp right" -> "Rẽ gấp phải";
          case "uturn" -> "Quay đầu";
          default -> "Đi thẳng";
        };
    String type = m.optString("type");
    if (type.equals("roundabout") || type.equals("rotary")) {
      dir = m.has("exit") ? "Vòng xuyến, lối ra " + m.optInt("exit") : "Vào vòng xuyến";
    } else if (type.startsWith("exit ")) dir = "Ra khỏi vòng xuyến";
    else if (type.equals("merge")) dir = "Nhập làn";
    // Valhalla can return "Lê Duẩn; Đường Lê Duẩn". Keep distinct aliases intact.
    road = road.trim();
    int sep = road.indexOf(';');
    if (sep > 0) {
      String a = road.substring(0, sep).trim(), b = road.substring(sep + 1).trim();
      if (a.equalsIgnoreCase(b) || ("Đường " + a).equalsIgnoreCase(b)) road = a;
      else if (("Đường " + b).equalsIgnoreCase(a)) road = b;
    }
    return road.isEmpty() ? dir : dir + " · " + road;
  }

  static String distance(double m) {
    return m < 1000 ? Math.round(m) + " m" : String.format(Locale.ROOT, "%.1f km", m / 1000);
  }

  String summary() {
    return distance(google ? reportedDistance : length) + "  ·  " + minutes + " phút";
  }

  String gpx() {
    StringBuilder s =
        new StringBuilder(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\""
                + " creator=\"WristNova\"><trk><name>WristNova</name><trkseg>\n");
    for (Point p : points)
      s.append(String.format(Locale.ROOT, "<trkpt lat=\"%.7f\" lon=\"%.7f\"/>%n", p.lat, p.lon));
    return s.append("</trkseg></trk></gpx>").toString();
  }

  static final class Guide {
    final Route route;
    double progress = -1, deviation;
    int next;
    boolean off, arrived;

    Guide(Route route) {
      this.route = route;
    }

    String update(Point fix) {
      double best = Double.POSITIVE_INFINITY, at = 0;
      deviation = Double.POSITIVE_INFINITY;
      arrived = false;
      double scale = Math.cos(Math.toRadians(fix.lat));
      // Match the closest segment, not the nearest turn. Prefer local continuity at crossings.
      for (int i = 1; i < route.points.size(); i++) {
        Point a = route.points.get(i - 1), b = route.points.get(i);
        double x = (b.lon - a.lon) * scale, y = b.lat - a.lat;
        double u = (fix.lon - a.lon) * scale, v = fix.lat - a.lat;
        double f = Math.max(0, Math.min(1, (u * x + v * y) / Math.max(1e-24, x * x + y * y)));
        double pos = route.along.get(i - 1) * (1 - f) + route.along.get(i) * f;
        double err = Math.hypot(u - f * x, v - f * y) * 111195;
        deviation = Math.min(deviation, err);
        double penalty = progress < 0 ? 0 : Math.min(25, Math.abs(pos - progress) * 0.025);
        if (err + penalty < best) {
          best = err + penalty;
          at = pos;
        }
      }
      off = deviation > 40;
      if (off) return "Lệch tuyến · Kiểm tra bản đồ";
      progress = at;
      next = 0;
      while (next < route.cues.size() - 1 && route.cues.get(next).offset <= at + 3) next++;
      Cue cue = route.cues.get(next);
      arrived =
          route.length - at <= 18 && fix.distance(route.points.get(route.points.size() - 1)) <= 25;
      if (arrived) return "Đã đến đích";
      return distance(Math.max(0, cue.offset - at)) + " · " + cue.instruction;
    }
  }
}
