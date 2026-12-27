package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** A user-enabled Map Tiles API session. No URLs or credentials in styles, preferences or logs. */
final class GoogleTiles {
  private static final String HOST = "https://tile.googleapis.com";
  static final String SESSION =
      "{\"mapType\":\"satellite\",\"language\":\"vi-VN\",\"region\":\"VN\",\"layerTypes\":[\"layerRoadmap\"]}";

  static boolean validKey(String key) {
    return key != null && key.matches("[a-zA-Z0-9_-]{25,100}");
  }

  static final class Grid {
    final int zoom, x, y, w, h;
    final double scale;
    final double west, east, north, south;

    private Grid(int zoom, double west, double south, double east, double north) {
      this.zoom = zoom;
      scale = 1 << zoom;
      this.west = west;
      this.south = south;
      this.east = east;
      this.north = north;
      x = (int) Math.floor(tx(west));
      y = (int) Math.floor(ty(north));
      w = Math.max(1, (int) Math.ceil(tx(east)) - x);
      h = Math.max(1, (int) Math.ceil(ty(south)) - y);
    }

    static double merc(double lat) {
      return Math.log(Math.tan(Math.PI / 4 + Math.toRadians(lat) * .5)) / (2 * Math.PI);
    }

    double tx(double lon) {
      return (lon / 360 + .5) * scale;
    }

    double ty(double lat) {
      return (.5 - merc(lat)) * scale;
    }

    double lat(double row) {
      return Math.toDegrees(Math.atan(Math.sinh((.5 - row / scale) * 2 * Math.PI)));
    }

    double lon(double col) {
      return (col / scale - .5) * 360;
    }

    static Grid view(double w, double s, double e, double n, int z, int limit) {
      if (!(w >= -180
          && e <= 180
          && e > w
          && n > s
          && n < 85.05112878
          && s > -85.05112878
          && e - w < 180)) throw new IllegalArgumentException("bounds");
      for (int i = Math.min(21, z); i >= 0; i--) {
        Grid g = new Grid(i, w, s, e, n);
        if ((long) g.w * g.h <= limit) return g;
      }
      throw new IllegalArgumentException("bounds");
    }

    static Grid watch(WatchPlan.Frame f) {
      double a = Math.toRadians(f.heading);
      double span = WatchPlan.SIZE * .5 * (Math.abs(Math.cos(a)) + Math.abs(Math.sin(a))) / f.world;
      double x = f.center.lon, m = merc(f.center.lat);
      return view(
          x - span * 360,
          Math.toDegrees(Math.atan(Math.sinh((m - span) * Math.PI * 2))),
          x + span * 360,
          Math.toDegrees(Math.atan(Math.sinh((m + span) * Math.PI * 2))),
          (int) Math.ceil(f.zoom + 1),
          9);
    }

    String viewport() {
      return "/tile/v1/viewport?zoom="
          + zoom
          + "&north="
          + north
          + "&south="
          + south
          + "&east="
          + east
          + "&west="
          + west;
    }

    String path(int k) {
      return "/v1/2dtiles/" + zoom + "/" + (x + k % w) + "/" + (y + k / w);
    }
  }

  static final class Credit {
    final String source;
    final long expires;

    Credit(String source, long expires) {
      this.source = source;
      this.expires = expires;
    }

    int seconds() {
      return (int) Math.max(0, Math.min(60, (expires - now()) / 1000 - 2));
    }

    boolean fits() {
      return source.length() <= 260
          && JSONObject.quote(source).getBytes(StandardCharsets.UTF_8).length <= 460;
    }

    String fields() {
      return ",\"src\":" + JSONObject.quote(source) + ",\"ttl\":" + seconds();
    }
  }

  static final class Photo {
    final Grid grid;
    final Credit credit;
    final byte[][] images;

    Photo(Grid g, Credit c, byte[][] b) {
      grid = g;
      credit = c;
      images = b;
    }
  }

  static final class Response {
    final byte[] body;
    final long until;

    Response(byte[] b, long until) {
      this.body = b;
      this.until = until;
    }

    JSONObject json() throws JSONException {
      return new JSONObject(new String(body, StandardCharsets.UTF_8));
    }
  }

  interface Fetch {
    Response load(String path, String post) throws Exception;
  }

  static long now() {
    return System.nanoTime() / 1000000;
  }

  static long lifetime(String cc, long age) {
    if (cc == null) return 0;
    long seconds = 0;
    for (String part : cc.toLowerCase(Locale.ROOT).split(",")) {
      String v = part.trim();
      if (v.startsWith("no-store") || v.startsWith("no-cache")) return 0;
      if (v.startsWith("max-age="))
        try {
          seconds = Long.parseLong(v.substring(8).replace("\"", ""));
        } catch (NumberFormatException bad) {
          return 0;
        }
    }
    return Math.max(0, Math.min(300, seconds - Math.max(0, age))) * 1000;
  }

  private final Fetch fetch;
  private final ExecutorService http = Executors.newFixedThreadPool(4);
  private final Map<String, Response> tiles =
      new LinkedHashMap<>(48, .75f, true) {
        protected boolean removeEldestEntry(Map.Entry<String, Response> e) {
          return size() > 48;
        }
      };
  private volatile boolean closed;
  private String token;
  private long expires;
  private final Set<HttpURLConnection> active = ConcurrentHashMap.newKeySet();

  GoogleTiles(String apiKey, String app, String cert) {
    if (!validKey(apiKey)) throw new IllegalArgumentException("key");
    fetch =
        (path, post) -> {
          URL url = new URL(HOST + path + (path.contains("?") ? "&" : "?") + "key=" + apiKey);
          HttpURLConnection c = (HttpURLConnection) url.openConnection();
          active.add(c);
          try {
            if (closed) throw new InterruptedIOException();
            c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            c.setReadTimeout(5000);
            c.setConnectTimeout(4500);
            c.setRequestProperty("X-Android-Package", app);
            c.setRequestProperty("X-Android-Cert", cert);
            if (post != null) {
              c.setRequestMethod("POST");
              c.setDoOutput(true);
              c.setRequestProperty("Content-Type", "application/json");
              try (OutputStream out = c.getOutputStream()) {
                out.write(post.getBytes(StandardCharsets.UTF_8));
              }
            }
            if (c.getResponseCode() != 200)
              throw new IOException("Google Maps HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
              byte[] b = new byte[8192];
              int n;
              while ((n = in.read(b)) != -1) {
                if (closed || out.size() + n > 768 * 1024) throw new IOException();
                out.write(b, 0, n);
              }
              long age = c.getHeaderFieldLong("Age", 0);
              long serverTime = c.getHeaderFieldDate("Date", 0);
              if (serverTime > 0)
                age = Math.max(age, (System.currentTimeMillis() - serverTime) / 1000);
              return new Response(
                  out.toByteArray(), now() + lifetime(c.getHeaderField("Cache-Control"), age));
            }
          } finally {
            active.remove(c);
            c.disconnect();
          }
        };
  }

  GoogleTiles(Fetch fetch) {
    this.fetch = fetch;
  }

  synchronized void open() throws Exception {
    if (closed) throw new InterruptedIOException();
    if (token != null && expires > System.currentTimeMillis() + 30000) return;
    JSONObject r = fetch.load("/v1/createSession", SESSION).json();
    if (r.getInt("tileWidth") != 256 || r.getInt("tileHeight") != 256) throw new IOException();
    String value = r.getString("session");
    if (value.isEmpty() || value.length() > 4096) throw new IOException();
    expires = r.getLong("expiry") * 1000L;
    if (expires <= System.currentTimeMillis() + 30000) throw new IOException();
    token = URLEncoder.encode(value, "UTF-8");
    synchronized (tiles) {
      tiles.clear();
    }
  }

  private Response tile(String path) throws Exception {
    if (closed) throw new InterruptedIOException();
    synchronized (tiles) {
      Response hit = tiles.get(path);
      if (hit != null && hit.until > now() + 25000) return hit;
      tiles.remove(path);
    }
    Response r = fetch.load(path, null);
    if (!closed && r.until > now())
      synchronized (tiles) {
        tiles.put(path, r);
      }
    return r;
  }

  Photo load(Grid g) throws Exception {
    open();
    String query = "session=" + token;
    JSONObject info = fetch.load(g.viewport() + "&" + query, null).json();
    String credit = info.getString("copyright").trim();
    if (credit.isEmpty()) throw new IOException();
    JSONArray rects = info.optJSONArray("maxZoomRects");
    int max = g.zoom;
    if (rects != null)
      for (int i = 0; i < rects.length(); i++) {
        JSONObject area = rects.getJSONObject(i);
        if (area.optDouble("west", -180) < g.east
            && area.optDouble("east", 180) > g.west
            && area.optDouble("north", 90) > g.south
            && area.optDouble("south", -90) < g.north)
          max = Math.min(max, area.optInt("maxZoom", max));
      }
    if (max < g.zoom) {
      if (max < 0) throw new IOException();
      return load(Grid.view(g.west, g.south, g.east, g.north, max, g.w * g.h));
    }
    List<Future<Response>> jobs = new ArrayList<>();
    long until = now() + 300000;
    try {
      for (int i = 0; i < g.w * g.h; i++) {
        String path = g.path(i) + "?" + query;
        jobs.add(http.submit(() -> tile(path)));
      }
      byte[][] data = new byte[jobs.size()][];
      long end = now() + 8000;
      for (int i = 0; i < jobs.size(); i++) {
        Response r = jobs.get(i).get(Math.max(1, end - now()), TimeUnit.MILLISECONDS);
        data[i] = r.body;
        until = Math.min(until, r.until);
      }
      if (closed) throw new InterruptedIOException();
      return new Photo(g, new Credit(credit, until), data);
    } finally {
      for (Future<Response> f : jobs) if (!f.isDone()) f.cancel(true);
    }
  }

  void close() {
    closed = true;
    http.shutdownNow();
    synchronized (tiles) {
      tiles.clear();
    }
    for (HttpURLConnection c : active) c.disconnect();
  }
}
