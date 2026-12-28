package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.net.*;
import java.util.ArrayList;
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
        "User-Agent", "WristBridge/0.25 (+https://github.com/xuantruongg03/WristBridge)");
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
    String url = "https://photon.komoot.io/api/?limit=6&q=" + URLEncoder.encode(name, "UTF-8");
    JSONArray list = new JSONObject(get(url, SEARCH)).getJSONArray("features");
    List<Place> places = new ArrayList<>();
    for (int i = 0; i < list.length(); i++) {
      JSONObject f = list.getJSONObject(i), d = f.getJSONObject("properties");
      Place p = new Place();
      p.point = Route.Point.read(f.getJSONObject("geometry").getJSONArray("coordinates"));
      p.name = d.optString("name", d.optString("street", p.point.display()));
      for (String k : new String[] {"district", "city", "state", "country"}) {
        String part = d.optString(k);
        if (!part.isEmpty() && !p.name.contains(part)) p.name += ", " + part;
      }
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
      r = route(a, b, profile, stops);
      if (!context.getSharedPreferences("planner", 0).getBoolean("preferDistance", true))
        r = r.fastest;
    } else {
      if (!stops.isEmpty()) throw new IOException("VIETMAP stops");
      r = Route.viet(get(vietEndpoint(a, b, profile, key), ROUTING));
      r.vietKey = key;
    }
    return prepare(context, r, profile);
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
