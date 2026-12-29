package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.List;
import org.json.*;

/** Search, route planning and confirmed deviations during active navigation. */
final class Services {
  // A slow Photon response must not stall a route change or a live reroute.
  private static final Pacer SEARCH = new Pacer(), ROUTING = new Pacer();

  private static final class Pacer {
    private long last;

    synchronized void await() throws InterruptedException {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
      long delay = 1100 - (System.nanoTime() / 1000000 - last);
      if (delay > 0) Thread.sleep(Math.min(1100, delay));
      last = System.nanoTime() / 1000000;
    }
  }

  static class Place {
    Route.Point point;
    String name;
  }

  private static String get(String endpoint, Pacer limiter) throws Exception {
    limiter.await();
    HttpURLConnection c = (HttpURLConnection) new URL(endpoint).openConnection();
    c.setRequestProperty(
        "User-Agent", "WristBridge/1.0 (+https://github.com/xuantruongg03/WristBridge)");
    c.setConnectTimeout(10000);
    c.setReadTimeout(15000);
    c.setInstanceFollowRedirects(false);
    c.setUseCaches(false);
    try {
      if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
      try (InputStream input = c.getInputStream();
          ByteArrayOutputStream out = new ByteArrayOutputStream()) {
        byte[] buf = new byte[8192];
        for (int n; (n = input.read(buf)) != -1; ) {
          if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
          if (out.size() + n > 6000000) throw new IOException("Size");
          out.write(buf, 0, n);
        }
        return out.toString("UTF-8");
      }
    } finally {
      c.disconnect();
    }
  }

  static List<Place> search(String name) throws Exception {
    return search(name, null);
  }

  static List<Place> search(String name, Route.Point near) throws Exception {
    String url = "https://photon.komoot.io/api/?limit=6&q=" + URLEncoder.encode(name, "UTF-8");
    if (near != null) url += "&lat=" + near.lat + "&lon=" + near.lon;
    JSONArray list = new JSONObject(get(url, SEARCH)).getJSONArray("features");
    List<Place> places = new ArrayList<>();
    for (int i = 0; i < list.length(); i++) {
      JSONObject f = list.getJSONObject(i), d = f.getJSONObject("properties");
      Place p = new Place();
      p.point = Route.Point.read(f.getJSONObject("geometry").getJSONArray("coordinates"));
      p.name = d.optString("name", d.optString("street", p.point.display()));
      String house = d.optString("housenumber");
      if (!house.isEmpty()) p.name = house + " " + p.name;
      for (String k : new String[] {"street", "district", "city", "state", "country"}) {
        String part = d.optString(k);
        if (!part.isEmpty() && !p.name.contains(part)) p.name += ", " + part;
      }
      places.add(p);
    }
    return places;
  }

  static String fold(String value) {
    return java.text.Normalizer.normalize(
            value.toLowerCase(Locale.ROOT).replace('đ', 'd'), java.text.Normalizer.Form.NFD)
        .replaceAll("\\p{M}+", "")
        .trim();
  }

  static List<Place> nearby(LocalMap data, Route.Point near, String term) {
    Map<String, Place> selected = new HashMap<>();
    String needle = fold(term);
    Set<String> rejected = new HashSet<>();
    for (LocalMap.Edge e : data.roads) {
      if (e.name.isEmpty() || rejected.contains(e.name)) continue;
      Place item = selected.get(e.name);
      if (item == null) {
        if (!fold(e.name).contains(needle)) {
          rejected.add(e.name);
          continue;
        }
        item = new Place();
        item.point = e.a.p;
        item.name = e.name;
        selected.put(e.name, item);
      }
      if (e.a.p.distance(near) < item.point.distance(near)) item.point = e.a.p;
    }
    List<Place> places = new ArrayList<>(selected.values());
    places.sort(Comparator.comparingDouble(v -> v.point.distance(near)));
    return places.subList(0, Math.min(12, places.size()));
  }

  // Explicit searches only. Do not send autocomplete keystrokes to Nominatim.
  static List<Place> nominatim(String name) throws Exception {
    JSONArray rows =
        new JSONArray(
            get(
                "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&countrycodes=vn&q="
                    + URLEncoder.encode(name, "UTF-8"),
                SEARCH));
    List<Place> places = new ArrayList<>();
    for (int i = 0; i < rows.length(); i++) {
      JSONObject row = rows.getJSONObject(i);
      Place p = new Place();
      p.point = new Route.Point(row.getDouble("lat"), row.getDouble("lon"));
      p.name = row.getString("display_name");
      places.add(p);
    }
    return places;
  }

  static Route route(Route.Point a, Route.Point b, String mode) throws Exception {
    return route(a, b, mode, java.util.Collections.emptyList());
  }

  private static Route route(Route.Point a, Route.Point b, String mode, List<Route.Point> stops)
      throws Exception {
    String body;
    try {
      body = get(endpoint(a, b, mode, stops.isEmpty(), stops), ROUTING);
    } catch (IOException e) {
      // Some deployments disallow alternatives on long trips.
      if (!stops.isEmpty()
          || (!"HTTP 400".equals(e.getMessage()) && !"HTTP 422".equals(e.getMessage()))) throw e;
      body = get(endpoint(a, b, mode, false, stops), ROUTING);
    }
    return Route.parse(body, "motorcycle".equals(mode), stops);
  }

  static String vietEndpoint(Route.Point a, Route.Point b, String profile, String key)
      throws Exception {
    if (!profile.equals("motorcycle") && !profile.equals("car"))
      throw new IllegalArgumentException();
    return "https://maps.vietmap.vn/api/route/v4?apikey="
        + URLEncoder.encode(key, "UTF-8")
        + "&point="
        + a.display().replace(" ", "")
        + "&point="
        + b.display().replace(" ", "")
        + "&points_encoded=false&vehicle="
        + profile
        + "&time="
        + java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
  }

  static Route plan(
      android.content.Context context, Route.Point a, Route.Point b, String profile, String key)
      throws Exception {
    return plan(context, a, b, profile, key, java.util.Collections.emptyList());
  }

  static Route plan(
      android.content.Context context,
      Route.Point a,
      Route.Point b,
      String profile,
      String key,
      List<Route.Point> stops)
      throws Exception {
    Route r;
    if (key.isEmpty()) {
      r = choices(context, a, b, profile, stops, false).get(0);
    } else {
      if (!stops.isEmpty()) throw new IOException("VIETMAP stops");
      r = Route.viet(get(vietEndpoint(a, b, profile, key), ROUTING));
      r.vietKey = key;
    }
    return prepare(context, r, profile);
  }

  static class NoChoice extends IOException {
    NoChoice(String message) {
      super(message);
    }
  }

  static List<Route> choices(
      android.content.Context context,
      Route.Point a,
      Route.Point b,
      String profile,
      List<Route.Point> stops,
      boolean offline)
      throws Exception {
    Options settings = Options.read(context);
    boolean moto = profile.equals("motorcycle"), car = profile.equals("car");
    List<Route> all = new ArrayList<>();
    if (offline) {
      List<Route.Point> bounds = new ArrayList<>(stops);
      bounds.add(a);
      bounds.add(b);
      LocalMap data = LocalStore.open(context).read(bounds, .021);
      for (int mode = 0; mode < 4; mode++)
        all.add(data.plan(a, b, profile, stops, settings, (settings.mode + mode) % 4));
    } else {
      Exception failure = null;
      if (!moto) {
        try {
          Route r = route(a, b, profile, stops);
          for (Route item : r.candidates) {
            item.source = "OSRM";
            all.add(item);
          }
        } catch (IOException | JSONException bad) {
          failure = bad;
        }
      }
      if (car || moto) {
        // Also ask for distance costing. Never fall back to a car for a motorcycle.
        for (int variant = 0; variant < (moto ? 2 : 1); variant++) {
          boolean shortest = car || ((settings.mode == 0) == (variant == 0));
          try {
            String url =
                valhalla(a, b, stops, moto, settings, shortest, stops.isEmpty() && !shortest);
            String response;
            try {
              response = get(url, ROUTING);
            } catch (IOException error) {
              if (!stops.isEmpty()
                  || shortest
                  || !("HTTP 400".equals(error.getMessage())
                      || "HTTP 422".equals(error.getMessage()))) throw error;
              response = get(valhalla(a, b, stops, moto, settings, false, false), ROUTING);
            }
            Route r = Route.parse(response, moto, stops);
            for (Route item : r.candidates) {
              item.source = "Valhalla";
              all.add(item);
            }
          } catch (IOException | JSONException bad) {
            if (!(failure instanceof Route.Motorway)) failure = bad;
          }
        }
        String server = context.getSharedPreferences("planner", 0).getString("hopper", "");
        if (moto && !server.isEmpty() && stops.isEmpty() && !settings.strict()) {
          try {
            JSONObject root = new JSONObject(get(hopper(server, a, b), ROUTING)).put("code", "OK");
            Route item = Route.viet(root.toString());
            item.source = "GraphHopper";
            all.add(item);
          } catch (IOException | JSONException bad) {
            if (failure == null) failure = bad;
          }
        }
      }
      if (all.isEmpty() && failure != null) throw failure;
    }
    List<Route> choices = rank(all, settings);
    if (choices.isEmpty())
      throw new NoChoice("Chưa tìm được tuyến phù hợp với bộ lọc. Thử đổi điểm hoặc tùy chọn.");
    return choices;
  }

  static String hopper(String server, Route.Point a, Route.Point b) throws IOException {
    URL url = new URL(server);
    if (!"https".equals(url.getProtocol())
        || url.getHost().isEmpty()
        || url.getQuery() != null
        || url.getUserInfo() != null
        || url.getRef() != null) throw new IOException("Máy chủ phải dùng HTTPS");
    return server.replaceAll("/+$", "")
        + "/route?profile=motorcycle&locale=vi&points_encoded=false&instructions=true&point="
        + a.display().replace(" ", "")
        + "&point="
        + b.display().replace(" ", "");
  }

  static String valhalla(
      Route.Point a,
      Route.Point b,
      List<Route.Point> stops,
      boolean moto,
      Options settings,
      boolean shortest,
      boolean alternate)
      throws Exception {
    JSONArray points = new JSONArray().put(waypoint(a));
    for (Route.Point stop : stops) points.put(waypoint(stop));
    points.put(waypoint(b));
    String profile = moto ? "motorcycle" : "auto";
    JSONObject costs = new JSONObject();
    if (shortest) costs.put("shortest", true);
    if (moto || settings.noHighways) costs.put("use_highways", 0);
    if (moto) costs.put("use_trails", 0);
    if (settings.noToll) costs.put("use_tolls", 0);
    if (settings.noDirt) costs.put("exclude_unpaved", true);
    if (settings.alleys) costs.put("alley_factor", 1.0);
    JSONObject data =
        new JSONObject()
            .put("locations", points)
            .put("costing", profile)
            .put("costing_options", new JSONObject().put(profile, costs))
            .put("format", "osrm")
            .put("shape_format", "geojson")
            .put("units", "kilometers");
    if (alternate) data.put("alternates", 2);
    return "https://valhalla1.openstreetmap.de/route?json="
        + URLEncoder.encode(data.toString(), "UTF-8");
  }

  static int turns(Route r) {
    int count = 0;
    for (Route.Cue c : r.cues)
      if (!c.direction.equals("finish") && !c.direction.equals("straight")) count++;
    return count;
  }

  static double cost(Route r, Options o) {
    double seconds = r.seconds > 0 ? r.seconds : r.minutes * 60.;
    return switch (o.mode) {
      case 1 -> seconds;
      case 2 -> seconds + 12 * turns(r) + r.minorMeters * .18;
      case 3 -> turns(r);
      default -> r.length;
    };
  }

  static boolean samePath(Route a, Route b) {
    if (Math.abs(a.length - b.length) > Math.max(12, a.length * .01)) return false;
    for (int i = 0; i <= 40; i++)
      if (a.pointAt(a.length * i / 40).distance(b.pointAt(b.length * i / 40)) > 18) return false;
    return true;
  }

  static List<Route> rank(List<Route> input, Options o) {
    List<Route> choices = new ArrayList<>(), ordered = new ArrayList<>(input);
    ordered.sort(
        Comparator.comparingDouble((Route r) -> cost(r, o))
            .thenComparingDouble(r -> r.length)
            .thenComparingDouble(r -> r.seconds));
    outer:
    for (Route r : ordered) {
      if ((o.noToll && r.toll) || (o.noDirt && r.dirt) || (o.noHighways && r.highway)) continue;
      for (Route selected : choices) if (samePath(r, selected)) continue outer;
      choices.add(r);
      if (choices.size() == 4) break;
    }
    for (Route r : choices) r.choices = choices.size();
    return choices;
  }

  static Route prepare(android.content.Context context, Route r, String profile)
      throws IOException {
    if (profile.equals("car") || profile.equals("motorcycle")) {
      try (InputStream data = context.getAssets().open("roads.pack")) {
        r.roads = RoadAtlas.read(data, r, profile.equals("motorcycle"));
      } catch (InterruptedIOException e) {
        throw e;
      } catch (IOException unavailable) {
        /* Navigation works without optional warnings. */
      }
      r.roads.local(r, context.getSharedPreferences("road_marks", 0).getAll());
      try {
        r.roads = r.roads.withCameras(r, CameraFile.read(CameraFile.file(context)));
      } catch (InterruptedIOException e) {
        throw e;
      } catch (IOException unavailable) {
        // Corrupt optional data must not stop a trip or displace existing marks.
      }
    }
    return r;
  }

  private static JSONObject waypoint(Route.Point p) throws JSONException {
    return new JSONObject().put("lat", p.lat).put("lon", p.lon);
  }

  static String endpoint(Route.Point a, Route.Point b, String mode) throws Exception {
    return endpoint(a, b, mode, true, java.util.Collections.emptyList());
  }

  static String endpoint(
      Route.Point a, Route.Point b, String mode, boolean alternatives, List<Route.Point> stops)
      throws Exception {
    if (stops.size() > 3) throw new IllegalArgumentException("stops");
    JSONArray locations = new JSONArray().put(waypoint(a));
    StringBuilder coords = new StringBuilder(a.query());
    for (Route.Point via : stops) {
      locations.put(waypoint(via));
      coords.append(';').append(via.query());
    }
    coords.append(';').append(b.query());
    locations.put(waypoint(b));
    if ("motorcycle".equals(mode)) {
      JSONObject options = new JSONObject().put("use_highways", 0).put("use_trails", 0);
      JSONObject request =
          new JSONObject()
              .put("locations", locations)
              .put("costing", mode)
              .put("costing_options", new JSONObject().put(mode, options))
              .put("format", "osrm")
              .put("shape_format", "geojson")
              .put("units", "kilometers");
      if (alternatives) request.put("alternates", 2);
      return "https://valhalla1.openstreetmap.de/route?json="
          + URLEncoder.encode(request.toString(), "UTF-8");
    }
    if (!("car".equals(mode) || "bike".equals(mode) || "foot".equals(mode)))
      throw new IllegalArgumentException("Unsupported mode");
    return "https://routing.openstreetmap.de/routed-"
        + mode
        + "/route/v1/driving/"
        + coords
        + "?steps=true&overview=false&geometries=geojson"
        + (alternatives ? "&alternatives=2" : "");
  }
}
