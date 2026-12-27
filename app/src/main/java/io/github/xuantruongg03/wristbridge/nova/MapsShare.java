package io.github.xuantruongg03.wristbridge.nova;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLDecoder;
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

    Place(String name, String point) {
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
        uri = URI.create(value);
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
      String name = "", pin = null;
      if (uri.getRawQuery() != null)
        for (String item : uri.getRawQuery().split("&")) {
          int j = item.indexOf('=');
          if (j < 0) continue;
          String k = item.substring(0, j), v = decode(item.substring(j + 1));
          if (k.equals("destination") || k.equals("daddr") || k.equals("q") || k.equals("query")) {
            name = v;
            pin = Coordinates.parse(v);
            if (k.equals("destination") || k.equals("daddr")) break;
          }
        }
      if (name.isEmpty()) {
        String[] parts = raw.split("/");
        if (parts.length >= 4 && parts[1].equals("maps")) {
          if (parts[2].equals("place") || parts[2].equals("search")) name = decode(parts[3]);
          if (parts[2].equals("dir"))
            for (int i = 3; i < parts.length; i++) {
              String part = decode(parts[i]);
              if (part.startsWith("@") || part.startsWith("data=")) break;
              if (!part.isEmpty()) name = part;
            }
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
