package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** A single explicit request. The key is not part of a Route, URL or saved state. */
final class GoogleRoutes {
  static final String ENDPOINT = "https://routes.googleapis.com/directions/v2:computeRoutes";
  static final String MASK =
      "routes.distanceMeters,routes.duration,routes.description,routes.warnings,"
          + "routes.legs.steps.polyline.encodedPolyline,routes.legs.steps.navigationInstruction";

  static final class Failure extends IOException {
    Failure(String message) {
      super(message);
    }
  }

  static String message(Exception error) {
    if (error instanceof Failure) return error.getMessage();
    if (error instanceof IOException)
      return "Không kết nối được Google Routes. Kiểm tra mạng rồi thử lại.";
    return "Dữ liệu tuyến Google không hợp lệ. Hãy thử lại hoặc thay đổi điểm đi.";
  }

  private static JSONObject waypoint(Route.Point p) throws JSONException {
    return new JSONObject()
        .put(
            "location",
            new JSONObject()
                .put("latLng", new JSONObject().put("latitude", p.lat).put("longitude", p.lon)));
  }

  static JSONObject request(Route.Point a, Route.Point b, String mode, List<Route.Point> stops)
      throws JSONException {
    if (stops.size() > 3) throw new IllegalArgumentException();
    String vehicle =
        switch (mode) {
          case "car" -> "DRIVE";
          case "motorcycle" -> "TWO_WHEELER";
          case "bike" -> "BICYCLE";
          case "foot" -> "WALK";
          default -> throw new IllegalArgumentException();
        };
    JSONObject req =
        new JSONObject()
            .put("origin", waypoint(a))
            .put("destination", waypoint(b))
            .put("travelMode", vehicle)
            .put("languageCode", "vi")
            .put("units", "METRIC")
            .put("polylineQuality", "HIGH_QUALITY")
            .put("polylineEncoding", "ENCODED_POLYLINE")
            .put("computeAlternativeRoutes", stops.isEmpty());
    if (!stops.isEmpty()) {
      JSONArray intermediate = new JSONArray();
      for (Route.Point via : stops) intermediate.put(waypoint(via));
      req.put("intermediates", intermediate);
    }
    return req;
  }

  static List<Route> fetch(
      android.content.Context ctx,
      String key,
      Route.Point a,
      Route.Point b,
      String mode,
      List<Route.Point> stops)
      throws Exception {
    if (!GoogleTiles.validKey(key)) throw new Failure("Kiểm tra khóa Routes API.");
    byte[] body = request(a, b, mode, stops).toString().getBytes(StandardCharsets.UTF_8);
    HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT).openConnection();
    try {
      c.setUseCaches(false);
      c.setInstanceFollowRedirects(false);
      c.setConnectTimeout(10000);
      c.setReadTimeout(18000);
      c.setRequestMethod("POST");
      c.setDoOutput(true);
      c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
      c.setRequestProperty("X-Goog-Api-Key", key);
      c.setRequestProperty("X-Goog-FieldMask", MASK);
      c.setRequestProperty("X-Android-Package", ctx.getPackageName());
      c.setRequestProperty("X-Android-Cert", GoogleLayer.fingerprint(ctx));
      c.setFixedLengthStreamingMode(body.length);
      try (OutputStream out = c.getOutputStream()) {
        out.write(body);
      }
      int status = c.getResponseCode();
      if (status != 200) throw httpFailure(status);
      try (InputStream in = c.getInputStream();
          ByteArrayOutputStream out = new ByteArrayOutputStream()) {
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) != -1; ) {
          if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
          if (out.size() + n > 6000000)
            throw new Failure("Tuyến quá dài. Hãy chia nhỏ hành trình.");
          out.write(buf, 0, n);
        }
        return parse(out.toString("UTF-8"), stops);
      }
    } finally {
      c.disconnect();
    }
  }

  static Failure httpFailure(int code) {
    return new Failure(
        switch (code) {
          case 400 -> "Google từ chối yêu cầu. Kiểm tra khóa, điểm dừng và phương tiện.";
          case 401, 403 ->
              "Chưa được phép dùng Routes API. Kiểm tra khóa, giới hạn Android và thanh toán Google"
                  + " Cloud.";
          case 429 -> "Hết hạn mức Google Routes. Kiểm tra Google Cloud hoặc thử lại sau.";
          default -> "Google Routes chưa sẵn sàng. Thử lại sau.";
        });
  }

  static List<Route> parse(String body, List<Route.Point> stops) throws JSONException, Failure {
    JSONArray paths = new JSONObject(body).optJSONArray("routes");
    if (paths == null || paths.length() == 0)
      throw new Failure("Google chưa có tuyến phù hợp. Kiểm tra hai điểm và phương tiện.");
    List<Route> results = new ArrayList<>();
    for (int i = 0; i < Math.min(paths.length(), 4); i++) {
      try {
        results.add(path(paths.getJSONObject(i), stops));
      } catch (IllegalArgumentException | JSONException bad) {
        /* Keep independent, valid alternatives. */
      }
    }
    if (results.isEmpty()) throw new JSONException("Invalid routes");
    for (Route r : results) r.choices = results.size();
    return Collections.unmodifiableList(results);
  }

  private static Route path(JSONObject obj, List<Route.Point> stops) throws JSONException {
    Route r = new Route();
    r.google = true;
    r.description = obj.optString("description", "").trim();
    r.reportedDistance = obj.getInt("distanceMeters");
    String duration = obj.getString("duration");
    if (!duration.matches("[0-9]{1,9}(\\.[0-9]{1,9})?s") || r.reportedDistance <= 0)
      throw new JSONException("duration");
    r.minutes =
        Math.max(
            1,
            (int)
                Math.round(Double.parseDouble(duration.substring(0, duration.length() - 1)) / 60));
    JSONArray warnings = obj.optJSONArray("warnings");
    if (warnings != null)
      for (int w = 0; w < warnings.length(); w++) r.warnings.add(warnings.getString(w));
    JSONArray legs = obj.getJSONArray("legs");
    if (legs.length() != stops.size() + 1) throw new JSONException("legs");
    for (int l = 0; l < legs.length(); l++) {
      double before = r.length;
      JSONArray steps = legs.getJSONObject(l).getJSONArray("steps");
      if (steps.length() > 10000) throw new JSONException("steps");
      for (int s = 0; s < steps.length(); s++) {
        JSONObject step = steps.getJSONObject(s);
        double at = r.length;
        append(r, step.getJSONObject("polyline").getString("encodedPolyline"));
        JSONObject nav = step.optJSONObject("navigationInstruction");
        if (at == 0 || r.length <= at) continue;
        String maneuver = nav == null ? "" : nav.optString("maneuver");
        String text = nav == null ? "" : nav.optString("instructions").replace('\n', ' ').trim();
        if (l > 0 && s == 0 && (maneuver.isEmpty() || "DEPART".equals(maneuver))) {
          double diff = Math.IEEEremainder(r.courseAt(at) - r.courseAt(at - .1), 360);
          maneuver =
              Math.abs(diff) > 155
                  ? "UTURN_LEFT"
                  : Math.abs(diff) < 30 ? "STRAIGHT" : diff < 0 ? "TURN_LEFT" : "TURN_RIGHT";
          text = "Điểm dừng " + l + (text.isEmpty() ? "" : " · " + text);
        }
        if (text.isEmpty() || "DEPART".equals(maneuver) || "NAME_CHANGE".equals(maneuver)) continue;
        String turn = direction(maneuver);
        if (!"roundabout".equals(turn))
          text =
              text.replaceFirst(
                  "(?iu)^(rẽ (?:nhẹ |ngoặt |gấp )?(?:trái|phải)|đi thẳng|quay đầu) (?:vào|lên|theo)"
                      + " ",
                  "$1 · ");
        r.cues.add(new Route.Cue(at, text, turn));
      }
      if (r.length <= before) throw new JSONException("empty leg");
      if (l < stops.size()) {
        r.stops.add(stops.get(l));
        r.stopOffsets.add(r.length);
      }
    }
    if (r.length < 1) throw new JSONException("empty path");
    r.cues.add(new Route.Cue(r.length, "Đến đích", "finish"));
    return r;
  }

  private static String direction(String maneuver) {
    return switch (maneuver) {
      case "TURN_LEFT", "TURN_SHARP_LEFT", "RAMP_LEFT" -> "left";
      case "TURN_RIGHT", "TURN_SHARP_RIGHT", "RAMP_RIGHT" -> "right";
      case "TURN_SLIGHT_LEFT", "FORK_LEFT" -> "slight-left";
      case "TURN_SLIGHT_RIGHT", "FORK_RIGHT" -> "slight-right";
      case "UTURN_LEFT", "UTURN_RIGHT" -> "uturn";
      case "ROUNDABOUT_LEFT", "ROUNDABOUT_RIGHT" -> "roundabout";
      default -> "straight";
    };
  }

  // Each step is separately delta-encoded in degrees * 1e5. Skip only repeated vertices.
  private static void append(Route r, String line) throws JSONException {
    if (line.isEmpty() || line.length() > 600000) throw new JSONException("polyline");
    long lat = 0, lon = 0;
    int[] cursor = {0};
    while (cursor[0] < line.length()) {
      lat += delta(line, cursor);
      lon += delta(line, cursor);
      Route.Point p = new Route.Point(lat / 1e5, lon / 1e5);
      if (!r.points.isEmpty()) {
        double dist = p.distance(r.points.get(r.points.size() - 1));
        if (dist == 0) continue;
        r.length += dist;
      }
      if (r.points.size() >= 30000) throw new JSONException("too many vertices");
      r.points.add(p);
      r.along.add(r.length);
    }
  }

  private static int delta(String line, int[] cursor) throws JSONException {
    int value = 0;
    for (int shift = 0; shift <= 25 && cursor[0] < line.length(); shift += 5) {
      int b = line.charAt(cursor[0]++) - 63;
      if (b < 0 || b > 63) throw new JSONException("polyline character");
      value |= (b & 31) << shift;
      if (b < 32) return (value >>> 1) ^ -(value & 1);
    }
    throw new JSONException("polyline data");
  }
}
