package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import org.json.*;

/**
 * One user-selected snapshot. No URL fetch, persistent URI permission or storage of extra fields.
 */
final class CameraFile {
  static File file(android.content.Context context) {
    return new File(context.getNoBackupFilesDir(), "fixed-cameras.csv");
  }

  static final int MAX_BYTES = 2 * 1024 * 1024, MAX_POINTS = 10000;

  record Camera(Route.Point point, int kind, int bearing) {}

  private static final String HEADER = "lat,lon,type,bearing";

  static List<Camera> parse(InputStream source) throws IOException {
    if (source == null) throw new IOException();
    ByteArrayOutputStream data = new ByteArrayOutputStream();
    byte[] chunk = new byte[8192];
    for (int n; (n = source.read(chunk)) != -1; ) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
      if (data.size() + n > MAX_BYTES) throw new IOException("size");
      data.write(chunk, 0, n);
    }
    String text =
        StandardCharsets.UTF_8
            .newDecoder()
            .decode(ByteBuffer.wrap(data.toByteArray()))
            .toString()
            .replaceFirst("^\uFEFF", "")
            .trim();
    List<Camera> result = new ArrayList<>();
    try {
      if (text.startsWith("{")) {
        // Bound nesting before handing an external document to a recursive JSON parser.
        int depth = 0;
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
          char c = text.charAt(i);
          if (quoted && c == '\\') i++;
          else if (c == '"') quoted = !quoted;
          else if (!quoted && (c == '[' || c == '{')) {
            if (++depth > 16) throw new IOException();
          } else if (!quoted && (c == ']' || c == '}')) depth--;
        }
        if (depth != 0 || quoted) throw new IOException();
        JSONTokener reader = new JSONTokener(text);
        JSONObject obj = new JSONObject(reader);
        if (reader.nextClean() != 0 || !"FeatureCollection".equals(obj.getString("type")))
          throw new IOException();
        JSONArray items = obj.getJSONArray("features");
        if (items.length() > MAX_POINTS) throw new IOException("size");
        for (int i = 0; i < items.length(); i++) {
          JSONObject item = items.getJSONObject(i);
          JSONObject geo = item.getJSONObject("geometry"), props = item.getJSONObject("properties");
          if (!"Feature".equals(item.getString("type")) || !"Point".equals(geo.getString("type")))
            throw new IOException();
          JSONArray xy = geo.getJSONArray("coordinates");
          result.add(
              camera(
                  xy.get(1).toString(),
                  xy.get(0).toString(),
                  props.getString("type"),
                  props.isNull("bearing") ? "" : props.get("bearing").toString()));
        }
      } else {
        BufferedReader rows = new BufferedReader(new StringReader(text));
        String header = rows.readLine();
        if (header == null) throw new IOException();
        char sep = header.indexOf(';') >= 0 ? ';' : ',';
        String fields = header.replace(sep, ',').trim().toLowerCase(Locale.ROOT);
        boolean bearing = HEADER.equals(fields);
        if (!bearing && !"lat,lon,type".equals(fields)) throw new IOException();
        for (String line; (line = rows.readLine()) != null; ) {
          if (line.trim().isEmpty()) continue;
          if (result.size() >= MAX_POINTS) throw new IOException("size");
          if (line.length() > 256) throw new IOException();
          String[] f = line.split(String.valueOf(sep), -1);
          if (f.length != (bearing ? 4 : 3)) throw new IOException();
          result.add(camera(f[0], f[1], f[2], bearing ? f[3] : ""));
        }
      }
    } catch (JSONException | IllegalArgumentException e) {
      throw new IOException("format", e);
    }
    if (result.isEmpty()) throw new IOException("empty");
    return result;
  }

  private static Camera camera(String lat, String lon, String type, String direction)
      throws IOException {
    int kind =
        switch (type.trim().toLowerCase(Locale.ROOT)) {
          case "speed", "speed_camera" -> 1;
          case "red_light", "red_light_camera" -> 2;
          default -> throw new IOException("type");
        };
    String angle = direction.trim();
    int bearing = angle.isEmpty() ? -1 : Integer.parseInt(angle);
    if (!angle.isEmpty() && (bearing < 0 || bearing >= 360)) throw new IOException("bearing");
    return new Camera(
        new Route.Point(Double.parseDouble(lat), Double.parseDouble(lon)), kind, bearing);
  }

  static List<Camera> read(File file) throws IOException {
    if (!file.isFile()) return Collections.emptyList();
    try (InputStream in = new FileInputStream(file)) {
      return parse(in);
    }
  }

  static void replace(File file, List<Camera> cameras) throws IOException {
    if (cameras.isEmpty() || cameras.size() > MAX_POINTS) throw new IOException();
    File stage = File.createTempFile("camera-", ".tmp", file.getParentFile());
    try {
      try (BufferedWriter writer =
          Files.newBufferedWriter(stage.toPath(), StandardCharsets.UTF_8)) {
        writer.write(HEADER);
        for (Camera c : cameras) {
          writer.write(
              "\n"
                  + c.point.lat
                  + ","
                  + c.point.lon
                  + ","
                  + (c.kind == 1 ? "speed" : "red_light")
                  + ","
                  + (c.bearing < 0 ? "" : c.bearing));
        }
      }
      if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
      Files.move(
          stage.toPath(),
          file.toPath(),
          StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING);
    } finally {
      stage.delete();
    }
  }
}
