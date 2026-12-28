package io.github.xuantruongg03.wristbridge.nova;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Resolve only public Google Maps share redirects. Never interpret the camera centre as a POI. */
final class MapsShare {
  private static final Pattern LINK =
      Pattern.compile("https://[^\\s<>\"]+", Pattern.CASE_INSENSITIVE);
  private static final Pattern PIN = Pattern.compile("!3d(-?[0-9.]+)!4d(-?[0-9.]+)");

  interface Redirect {
    String next(URI url) throws IOException;
  }

  static class Place {
    final String name, point;
    // When present, the first field is the start (empty means current GPS),
    // then zero to three ordered stops, then the destination.
    final List<String> stops;
    final String profile;

    Place(String name, String point) {
      this(name, point, Collections.emptyList(), "");
    }

    Place(String name, String point, List<String> stops, String profile) {
      this.stops = Collections.unmodifiableList(stops);
      this.profile = profile;
      this.name = name;
      this.point = point;
    }
  }

  private static String decode(String value) throws IOException {
    try {
      return URLDecoder.decode(value, "UTF-8").trim();
    } catch (IllegalArgumentException e) {
      throw new IOException();
    }
  }

  // Maps URLs describe stops, never a guaranteed polyline. Ignore camera
  // coordinates, opaque place IDs and private data fields.
  private static Place directions(URI uri) throws IOException {
    String start = "", end = "", via = "", mode = "";
    if (uri.getRawQuery() != null)
      for (String arg : uri.getRawQuery().split("&")) {
        int eq = arg.indexOf('=');
        if (eq < 0) continue;
        String value = decode(arg.substring(eq + 1));
        switch (arg.substring(0, eq)) {
          case "origin", "saddr" -> start = value;
          case "destination", "daddr" -> end = value;
          case "waypoints" -> via = value;
          case "travelmode" -> mode = value;
        }
      }
    List<String> stops = new ArrayList<>();
    if (!end.isEmpty()) {
      stops.add(start);
      if (!via.isEmpty()) Collections.addAll(stops, via.split("\\|", -1));
      stops.add(end);
    } else if (uri.getRawPath().startsWith("/maps/dir/")) {
      for (String item : uri.getRawPath().substring(10).split("/")) {
        String name = decode(item);
        if (name.startsWith("@") || name.startsWith("data=")) break;
        stops.add(name);
      }
      if (stops.size() == 1) stops.add(0, "");
    } else return null;
    if (stops.size() < 2 || stops.size() > 5) throw new IOException("stops");
    if (stops.get(0).equalsIgnoreCase("Your location")
        || stops.get(0).equalsIgnoreCase("Vị trí của bạn")) stops.set(0, "");
    for (int i = 0; i < stops.size(); i++) {
      String v = stops.get(i).trim();
      if (i == 0 && v.isEmpty()) continue;
      if (v.isEmpty()
          || v.length() > 180
          || v.startsWith("@")
          || v.startsWith("place_id:")
          || v.contains("://")
          || v.matches(".*[\\p{Cntrl}].*")
          || v.contains("\n")
          || v.contains("\r")) throw new IOException();
      String coord = Coordinates.parse(v);
      if (coord == null && v.matches("[-+., 0-9]+")) throw new IOException();
      stops.set(i, coord == null ? v : coord);
    }
    end = stops.get(stops.size() - 1);
    String profile =
        switch (mode) {
          case "two-wheeler" -> "motorcycle";
          case "driving" -> "car";
          case "bicycling" -> "bike";
          case "walking" -> "foot";
          default -> "";
        };
    return new Place(end, Coordinates.parse(end), stops, profile);
  }

  static Place resolve(String text) throws IOException {
    return resolve(
        text,
        uri -> {
          HttpURLConnection c = (HttpURLConnection) uri.toURL().openConnection();
          c.setConnectTimeout(5000);
          c.setReadTimeout(5000);
          c.setInstanceFollowRedirects(false);
          c.setUseCaches(false);
          try {
            int code = c.getResponseCode();
            if (code < 300 || code >= 400) throw new IOException();
            return c.getHeaderField("Location");
          } finally {
            c.disconnect();
          }
        });
  }

  static Place resolve(String text, Redirect redirect) throws IOException {
    if (text == null || text.length() > 4096) throw new IOException();
    Matcher match = LINK.matcher(text);
    if (!match.find()) {
      String pair = Coordinates.parse(text);
      if (pair == null) throw new IOException();
      return new Place(pair, pair);
    }
    String value = match.group();
    for (int hop = 0; hop <= 3; hop++) {
      if (value == null || value.length() > 8192 || Thread.currentThread().isInterrupted())
        throw new IOException();
      URI uri;
      try {
        uri = URI.create(value.replace("|", "%7C"));
      } catch (IllegalArgumentException e) {
        throw new IOException();
      }
      if (!"https".equalsIgnoreCase(uri.getScheme())
          || uri.getHost() == null
          || uri.getRawUserInfo() != null
          || uri.getPort() != -1) throw new IOException();
      String host = uri.getHost().toLowerCase(Locale.ROOT), raw = uri.getRawPath();
      if ((host.equals("maps.app.goo.gl") && raw.matches("/[a-zA-Z0-9_-]{3,128}/?"))
          || (host.equals("goo.gl") && raw.matches("/maps/[a-zA-Z0-9_-]{3,128}/?"))) {
        if (hop == 3) throw new IOException();
        value = redirect.next(uri);
        continue;
      }
      if (!host.matches("(?:(?:www|maps)\\.)?google\\.com(?:\\.vn)?")
          || !(raw.equals("/maps")
              || raw.startsWith("/maps/")
              || host.startsWith("maps.") && (raw.isEmpty() || raw.equals("/"))))
        throw new IOException();
      Place route = directions(uri);
      if (route != null) return route;
      String name = "", pin = null;
      if (uri.getRawQuery() != null)
        for (String item : uri.getRawQuery().split("&")) {
          int j = item.indexOf('=');
          if (j < 0) continue;
          String k = item.substring(0, j), v = decode(item.substring(j + 1));
          if (k.equals("q") || k.equals("query")) {
            name = v;
            pin = Coordinates.parse(v);
            break;
          }
        }
      if (name.isEmpty()) {
        String[] parts = raw.split("/");
        if (parts.length >= 4 && parts[1].equals("maps")) {
          if (parts[2].equals("place") || parts[2].equals("search")) name = decode(parts[3]);
        }
        pin = Coordinates.parse(name);
      }
      Matcher p = PIN.matcher(uri.getPath());
      if (pin == null && !raw.startsWith("/maps/dir/"))
        while (p.find()) pin = Coordinates.parse(p.group(1) + "," + p.group(2));
      if (name.startsWith("@")
          || name.contains("://")
          || name.startsWith("place_id:")
          || name.length() > 180
          || name.contains("\n")
          || name.contains("\r")) name = "";
      if (pin == null && (name.isEmpty() || name.matches("[-+., 0-9]+"))) throw new IOException();
      return new Place(name.isEmpty() ? pin : name, pin);
    }
    throw new IOException();
  }
}
