package io.github.xuantruongg03.wristbridge.nova;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Download only requested regions. A bundled index pins each OSM pack by size and SHA-256. */
final class LocalStore {
  static final String URL_ROOT =
      "https://raw.githubusercontent.com/xuantruongg03/WristBridge/vietnam-roads-v1/offline/v1/";

  private record Part(String sha, int bytes) {
    String filename() {
      return sha.substring(0, 16) + ".wbr";
    }
  }

  private record Cell(Part part, int offset, int length) {}

  private final File root;
  private final Map<Integer, Cell> cells = new HashMap<>();
  private static LocalStore shared;

  static synchronized LocalStore open(android.content.Context c) throws IOException {
    if (shared == null)
      shared =
          new LocalStore(
              new File(c.getNoBackupFilesDir(), "vn-roads-v1"), c.getAssets().open("vn-index.txt"));
    return shared;
  }

  LocalStore(File dir, InputStream index) throws IOException {
    root = dir;
    if (!root.isDirectory() && !root.mkdirs()) throw new IOException("Không mở được kho bản đồ.");
    try (BufferedReader reader =
        new BufferedReader(new InputStreamReader(index, StandardCharsets.US_ASCII))) {
      String line;
      while ((line = reader.readLine()) != null) {
        String[] fields = line.split(" ");
        Part p = new Part(fields[0], Integer.parseInt(fields[1]));
        int at = 0;
        for (int i = 2; i < fields.length; i++) {
          String[] xy = fields[i].split(":");
          int id = Integer.parseInt(xy[0]), size = Integer.parseInt(xy[1]);
          cells.put(id, new Cell(p, at, size));
          at += size;
        }
        if (at != p.bytes) throw new IOException("Sai chỉ mục.");
      }
    }
  }

  private List<Cell> cells(List<Route.Point> pts, double radius) throws IOException {
    double s = 90, n = -90, w = 180, e = -180;
    for (Route.Point p : pts) {
      s = Math.min(s, p.lat);
      n = Math.max(n, p.lat);
      w = Math.min(w, p.lon);
      e = Math.max(e, p.lon);
    }
    if ((n - s + radius * 2) * (e - w + radius * 2) > 0.55 || n - s > 1.4 || e - w > 1.4)
      throw new IOException(LocalMap.SMALLER);
    List<Cell> list = new ArrayList<>();
    for (int i = (int) Math.floor((s - radius) * 20); i <= Math.floor((n + radius) * 20); i++)
      for (int j = (int) Math.floor((w - radius) * 20); j <= Math.floor((e + radius) * 20); j++) {
        Cell c = cells.get(i * 10000 + j);
        if (c != null) list.add(c);
      }
    if (list.isEmpty()) throw new IOException("Ngoài vùng đường bộ Việt Nam.");
    return list;
  }

  private File file(Part p) {
    return new File(root, p.filename());
  }

  private Set<Part> missing(Route.Point p, double radius) throws IOException {
    Set<Part> result = new LinkedHashSet<>();
    for (Cell cell : cells(Collections.singletonList(p), radius))
      if (file(cell.part).length() != cell.part.bytes) result.add(cell.part);
    return result;
  }

  long needed(Route.Point p, double radius) throws IOException {
    long n = 0;
    for (Part part : missing(p, radius)) n += part.bytes;
    return n;
  }

  long total() {
    long n = 0;
    File[] files = root.listFiles();
    if (files != null) for (File f : files) if (f.getName().endsWith(".wbr")) n += f.length();
    return n;
  }

  synchronized void clear() throws IOException {
    File[] files = root.listFiles();
    if (files != null)
      for (File f : files)
        if (f.getName().matches("[0-9a-f]{16}\\.wbr") && !f.delete())
          throw new IOException("Không xóa được gói vùng.");
  }

  synchronized void download(
      Route.Point p, double radius, java.util.function.Consumer<String> status) throws Exception {
    Set<Part> all = missing(p, radius);
    int i = 0;
    for (Part part : all) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
      status.accept("Đang tải vùng " + (++i) + "/" + all.size());
      File temp = File.createTempFile("map-", ".part", root);
      HttpURLConnection c =
          (HttpURLConnection) new URL(URL_ROOT + part.filename()).openConnection();
      try {
        c.setConnectTimeout(12000);
        c.setReadTimeout(25000);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        if (c.getResponseCode() != 200)
          throw new IOException("Chưa tải được bản đồ. Kiểm tra mạng và thử lại.");
        try (InputStream in = c.getInputStream();
            OutputStream out = new FileOutputStream(temp)) {
          MessageDigest md = MessageDigest.getInstance("SHA-256");
          byte[] buf = new byte[16384];
          int written = 0;
          for (int n; (n = in.read(buf)) != -1; ) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            written += n;
            if (written > part.bytes) throw new IOException("Sai kích thước gói.");
            out.write(buf, 0, n);
            md.update(buf, 0, n);
          }
          if (written != part.bytes
              || !String.format(Locale.ROOT, "%064x", new java.math.BigInteger(1, md.digest()))
                  .equals(part.sha)) throw new IOException("Gói bản đồ chưa đầy đủ.");
        }
        if (!temp.renameTo(file(part)))
          throw new IOException("Không lưu được bản đồ. Kiểm tra bộ nhớ.");
      } finally {
        c.disconnect();
        temp.delete();
      }
    }
  }

  LocalMap read(List<Route.Point> points, double margin) throws IOException {
    LocalMap map = new LocalMap();
    map.clip(points, margin);
    for (Cell cell : cells(points, margin)) {
      if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
      File f = file(cell.part);
      if (f.length() != cell.part.bytes) continue;
      byte[] data = new byte[cell.length];
      try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
        in.seek(cell.offset);
        in.readFully(data);
      }
      map.read(new ByteArrayInputStream(data));
    }
    if (map.roads.isEmpty())
      throw new IOException("Chưa có dữ liệu tại đây. Mở Bản đồ ngoại tuyến để tải vùng.");
    return map;
  }
}
