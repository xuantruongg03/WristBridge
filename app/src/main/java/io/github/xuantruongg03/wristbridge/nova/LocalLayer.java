package io.github.xuantruongg03.wristbridge.nova;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import org.maplibre.android.geometry.*;
import org.maplibre.android.maps.*;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.RasterLayer;
import org.maplibre.android.style.sources.ImageSource;

/** Draw the same OSM road geometry on both screens without requesting map tiles. */
final class LocalLayer {
  interface Projection {
    double x(Route.Point p);

    double y(Route.Point p);
  }

  static void watch(Canvas c, LocalMap data, WatchPlan.Frame f) {
    double extent = 360 * WatchPlan.SIZE / f.world;
    draw(
        c,
        data,
        new Projection() {
          public double x(Route.Point p) {
            return f.x(p);
          }

          public double y(Route.Point p) {
            return f.y(p);
          }
        },
        f.center,
        extent,
        true);
  }

  private static void draw(
      Canvas c,
      LocalMap data,
      Projection projection,
      Route.Point center,
      double extent,
      boolean mini) {
    c.drawColor(0xff122737);
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setStrokeCap(Paint.Cap.ROUND);
    int w = c.getWidth(), h = c.getHeight(), size = mini ? 12 : 23;
    List<LocalMap.Edge> visible = new ArrayList<>();
    HashSet<String> used = new HashSet<>();
    List<RectF> labels = new ArrayList<>();
    for (LocalMap.Edge e : data.roads) {
      if (Math.abs(e.a.p.lon - center.lon) > extent + .01
          || Math.abs(e.a.p.lat - center.lat) > extent + .01) continue;
      visible.add(e);
      float x = (float) projection.x(e.a.p),
          y = (float) projection.y(e.a.p),
          u = (float) projection.x(e.b.p),
          v = (float) projection.y(e.b.p);
      if (Math.min(x, u) > w || Math.max(x, u) < 0 || Math.min(y, v) > h || Math.max(y, v) < 0)
        continue;
      paint.setColor(e.kind < 3 ? 0xffd6ae65 : e.kind <= 4 ? 0xffa9bdd1 : 0xff537083);
      paint.setStrokeWidth((mini ? 1 : 2) * (e.kind <= 2 ? 3 : e.kind <= 4 ? 2 : 1));
      c.drawLine(x, y, u, v, paint);
    }
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setTextSize(size);
    for (int i = 0; i < 2; i++)
      for (LocalMap.Edge e : visible) {
        if (e.name.isEmpty() || used.contains(e.name) || (e.kind <= 4) != (i == 0)) continue;
        float x = (float) projection.x(e.a.p),
            y = (float) projection.y(e.a.p),
            half = paint.measureText(e.name) / 2 + 7;
        if (x < half || x > w - half || y < size || y > h - size) continue;
        RectF box = new RectF(x - half, y - size * 1.5f, x + half, y + size);
        boolean collide = false;
        for (RectF other : labels)
          if (RectF.intersects(other, box)) {
            collide = true;
            break;
          }
        if (collide) continue;
        labels.add(box);
        used.add(e.name);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(mini ? 3 : 5);
        paint.setColor(0xff102433);
        c.drawText(e.name, x, y, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        c.drawText(e.name, x, y, paint);
        if (labels.size() >= (mini ? 8 : 44)) return;
      }
  }

  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler ui = new Handler(Looper.getMainLooper());
  private Future<?> job;
  private MapLibreMap map;
  private Style style;
  private Context context;
  private LocalMap current;
  private int revision;

  void attach(Context c, MapLibreMap m, Style style) {
    context = c.getApplicationContext();
    map = m;
    this.style = style;
    refresh();
  }

  void data(LocalMap local) {
    if (local != current) {
      current = local;
      refresh();
    }
  }

  void refresh() {
    if (style == null) return;
    LatLngBounds b = map.getProjection().getVisibleRegion().latLngBounds;
    double n = b.latitudeNorth, s = b.latitudeSouth, e = b.longitudeEast, w = b.longitudeWest;
    if (n <= s || e <= w) return;
    int id = ++revision;
    if (job != null) job.cancel(true);
    Route.Point center = new Route.Point((n + s) / 2, (w + e) / 2);
    LocalMap local = current;
    job =
        worker.submit(
            () -> {
              try {
                LocalMap data =
                    local != null
                        ? local
                        : LocalStore.open(context)
                            .read(
                                Collections.singletonList(center),
                                Math.min(.045, Math.max(n - s, e - w) * .55));
                if (Thread.currentThread().isInterrupted()) return;
                double top = GoogleTiles.Grid.merc(n),
                    dy = top - GoogleTiles.Grid.merc(s),
                    ratio = (e - w) / (360 * dy);
                int width = (int) (1280 * Math.min(1, ratio)),
                    height = (int) (1280 * Math.min(1, 1 / ratio));
                Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                draw(
                    new Canvas(bitmap),
                    data,
                    new Projection() {
                      public double x(Route.Point p) {
                        return width * (p.lon - w) / (e - w);
                      }

                      public double y(Route.Point p) {
                        return height * (top - GoogleTiles.Grid.merc(p.lat)) / dy;
                      }
                    },
                    center,
                    Math.max(e - w, n - s),
                    false);
                ui.post(
                    () -> {
                      if (id != revision) {
                        bitmap.recycle();
                        return;
                      }
                      if (style.getSource("local-view") != null) {
                        style.removeLayer("roads-local");
                        style.removeSource("local-view");
                      }
                      LatLngQuad quad =
                          new LatLngQuad(
                              new LatLng(n, w),
                              new LatLng(n, e),
                              new LatLng(s, e),
                              new LatLng(s, w));
                      style.addSource(new ImageSource("local-view", quad, bitmap));
                      style.addLayerAbove(
                          new RasterLayer("roads-local", "local-view")
                              .withProperties(PropertyFactory.rasterFadeDuration(0f)),
                          "empty");
                    });
              } catch (java.io.IOException ignored) {
                /* No downloaded data near this viewport. */
              }
            });
  }

  void detach() {
    revision++;
    if (job != null) job.cancel(true);
    style = null;
    map = null;
    current = null;
  }

  void destroy() {
    detach();
    worker.shutdownNow();
  }
}
