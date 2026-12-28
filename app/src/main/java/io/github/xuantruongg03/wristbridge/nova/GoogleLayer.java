package io.github.xuantruongg03.wristbridge.nova;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.*;
import org.maplibre.android.geometry.*;
import org.maplibre.android.maps.*;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.RasterLayer;
import org.maplibre.android.style.sources.ImageSource;

/** Present only the current online viewport. MapLibre gets pixels, never the key or a tile URL. */
final class GoogleLayer {
  static final String BASE =
      "{\"version\":8,\"sources\":{},\"layers\":[{\"id\":\"empty\",\"type\":\"background\",\"paint\":{\"background-color\":\"#122334\"}}]}";

  static GoogleTiles session(Context c, String key) throws Exception {
    return new GoogleTiles(key, c.getPackageName(), fingerprint(c));
  }

  static String fingerprint(Context c) throws Exception {
    byte[] cert =
        c.getPackageManager()
            .getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES)
            .signatures[0]
            .toByteArray();
    StringBuilder fp = new StringBuilder();
    for (byte b : MessageDigest.getInstance("SHA-1").digest(cert))
      fp.append(String.format(Locale.ROOT, "%02X", b & 255));
    return fp.toString();
  }

  static Bitmap bitmap(GoogleTiles.Photo photo, WatchPlan.Frame frame) throws IOException {
    GoogleTiles.Grid g = photo.grid;
    int size = WatchPlan.SIZE;
    Bitmap dst =
        Bitmap.createBitmap(
            frame != null ? size : 256 * g.w,
            frame != null ? size : 256 * g.h,
            Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(dst);
    Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    if (frame != null) {
      canvas.translate(size * .5f, size * .5f);
      canvas.rotate((float) -frame.heading);
      float factor = (float) (frame.world / (g.scale * 256));
      canvas.scale(factor, factor);
      canvas.translate(
          (float) ((g.x - g.tx(frame.center.lon)) * 256),
          (float) ((g.y - g.ty(frame.center.lat)) * 256));
    }
    for (int i = 0; i < photo.images.length; i++) {
      byte[] raw = photo.images[i];
      Bitmap b = BitmapFactory.decodeByteArray(raw, 0, raw.length);
      if (b == null || b.getWidth() != 256 || b.getHeight() != 256) {
        dst.recycle();
        throw new IOException();
      }
      int x = i % g.w * 256, y = i / g.w * 256;
      canvas.drawBitmap(b, null, new Rect(x, y, x + 256, y + 256), paint);
      b.recycle();
    }
    return dst;
  }

  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Planner planner;
  private MapLibreMap map;
  private Style style;
  private GoogleTiles tiles;
  private boolean working, again, visible;
  private int epoch;
  private String attribution = "";
  private final Runnable update = this::render;
  private final Runnable expire =
      () -> {
        if (style == null) return;
        style.removeLayer("surface");
        style.removeSource("google-view");
        attribution = "";
        if (visible) refresh();
      };

  GoogleLayer(Planner planner) {
    this.planner = planner;
  }

  void show(boolean value) {
    visible = value;
    if (value) refresh();
    else main.removeCallbacks(update);
  }

  void attach(MapLibreMap m, Style s, GoogleTiles source) {
    detach();
    if (source == null) return;
    map = m;
    style = s;
    tiles = source;
    refresh();
  }

  void refresh() {
    if (style == null || !visible) return;
    if (working) {
      again = true;
      return;
    }
    main.removeCallbacks(update);
    main.postDelayed(update, 180);
  }

  private void render() {
    if (style == null || !visible || working) return;
    GoogleTiles.Grid grid;
    try {
      LatLngBounds b = map.getProjection().getVisibleRegion().latLngBounds;
      grid =
          GoogleTiles.Grid.view(
              b.longitudeWest,
              b.latitudeSouth,
              b.longitudeEast,
              b.latitudeNorth,
              (int) Math.ceil(map.getCameraPosition().zoom + 2),
              16);
    } catch (Exception bad) {
      planner.setGoogleHint("Thu phóng vào một khu vực nhỏ hơn");
      return;
    }
    int job = epoch;
    GoogleTiles source = tiles;
    working = true;
    again = false;
    if (attribution.isEmpty()) planner.setGoogleHint("Đang tải ảnh Google Maps…");
    worker.execute(
        () -> {
          try {
            GoogleTiles.Photo data = source.load(grid);
            Bitmap bitmap = bitmap(data, null);
            main.post(
                () -> {
                  if (job != epoch) {
                    bitmap.recycle();
                    return;
                  }
                  try {
                    if (visible) draw(data, bitmap);
                  } catch (RuntimeException ignored) {
                    planner.setGoogleHint("Không thể hiển thị ảnh. Thử lại hoặc đổi nền.");
                  } finally {
                    finish();
                  }
                });
          } catch (Exception failure) {
            main.post(
                () -> {
                  if (job != epoch) return;
                  planner.setGoogleHint("Chưa tải được ảnh. Kiểm tra mạng, khóa và hạn mức.");
                  finish();
                });
          }
        });
  }

  private void finish() {
    working = false;
    if (again) refresh();
  }

  private void draw(GoogleTiles.Photo data, Bitmap bitmap) {
    GoogleTiles.Grid g = data.grid;
    double w = g.lon(g.x), e = g.lon(g.x + g.w), n = g.lat(g.y), s = g.lat(g.y + g.h);
    LatLngQuad quad =
        new LatLngQuad(new LatLng(n, w), new LatLng(n, e), new LatLng(s, e), new LatLng(s, w));
    // Replace source and layer together so a moving viewport never stretches an old photo.
    if (style.getSource("google-view") != null) {
      style.removeLayer("surface");
      style.removeSource("google-view");
    }
    style.addSource(new ImageSource("google-view", quad, bitmap));
    style.addLayerAbove(
        new RasterLayer("surface", "google-view")
            .withProperties(PropertyFactory.rasterFadeDuration(0f)),
        "empty");
    attribution = data.credit.source;
    planner.setGoogleHint("");
    main.removeCallbacks(expire);
    long ttl = data.credit.expires - GoogleTiles.now();
    if (ttl > 0) main.postDelayed(expire, ttl);
  }

  String credit() {
    return attribution;
  }

  void detach() {
    epoch++;
    main.removeCallbacksAndMessages(null);
    working = again = false;
    map = null;
    tiles = null;
    style = null;
    attribution = "";
    planner.setGoogleHint("");
  }

  void destroy() {
    detach();
    worker.shutdownNow();
  }
}
