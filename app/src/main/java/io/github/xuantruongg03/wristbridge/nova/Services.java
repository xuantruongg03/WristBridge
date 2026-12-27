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
        "User-Agent", "WristBridge/0.12 (+https://github.com/xuantruongg03/WristBridge)");
    c.setConnectTimeout(10000);
    c.setReadTimeout(15000);
    c.setInstanceFollowRedirects(false);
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
    return Route.parse(get(endpoint(a, b, mode), ROUTING), "motorcycle".equals(mode));
  }

  private static JSONObject waypoint(Route.Point p) throws JSONException {
    return new JSONObject().put("lat", p.lat).put("lon", p.lon);
  }

  static String endpoint(Route.Point a, Route.Point b, String mode) throws Exception {
    if ("motorcycle".equals(mode)) {
      JSONObject options = new JSONObject().put("use_highways", 0).put("use_trails", 0);
      JSONObject request =
          new JSONObject()
              .put("locations", new JSONArray().put(waypoint(a)).put(waypoint(b)))
              .put("costing", mode)
              .put("costing_options", new JSONObject().put(mode, options))
              .put("format", "osrm")
              .put("shape_format", "geojson")
              .put("units", "kilometers");
      return "https://valhalla1.openstreetmap.de/route?json="
          + URLEncoder.encode(request.toString(), "UTF-8");
    }
    if (!("car".equals(mode) || "bike".equals(mode) || "foot".equals(mode)))
      throw new IllegalArgumentException("Unsupported mode");
    return "https://routing.openstreetmap.de/routed-"
        + mode
        + "/route/v1/driving/"
        + a.query()
        + ";"
        + b.query()
        + "?steps=true&overview=false&geometries=geojson";
  }
}
