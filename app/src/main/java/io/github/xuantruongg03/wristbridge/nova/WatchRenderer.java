package io.github.xuantruongg03.wristbridge.nova;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.function.BiConsumer;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.Style;
import org.maplibre.android.net.ConnectivityReceiver;
import org.maplibre.android.snapshotter.MapSnapshotter;
import org.maplibre.android.storage.FileSource;

/** Headless MapLibre rendering. A paused Activity and its MapView are never accessed. */
final class WatchRenderer {
  static final String STYLE = "https://tiles.openfreemap.org/styles/liberty";
  private final Context app;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService encoder = Executors.newSingleThreadExecutor();
  private MapSnapshotter engine;
  private volatile int serial;
  private GoogleTiles.Credit credit;

  GoogleTiles.Credit credit() {
    return credit;
  }

  private Runnable deadline;
  private boolean active;
  private String currentStyle;

  private String style() {
    android.content.SharedPreferences prefs =
        app.getSharedPreferences("planner", Context.MODE_PRIVATE);
    int map = prefs.getInt("mapLayer", 0);
    if (prefs.getBoolean("satellite", true)) return SatelliteStyle.JSON;
    if (map == 2) return "";
    int time = prefs.getInt("mapTime", 2), hour = java.time.LocalTime.now().getHour();
    boolean dark = time == 2 || time == 0 && (hour < 6 || hour >= 18);
    return dark
        ? "https://tiles.openfreemap.org/styles/dark"
        : map == 0 ? "https://tiles.openfreemap.org/styles/positron" : STYLE;
  }

  WatchRenderer(Context context) {
    app = context.getApplicationContext();
  }

  void first(Route route, WatchPlan.Frame frame, BiConsumer<byte[], Boolean> result) {
    int job = ++serial;
    credit = null;
    encoder.execute(
        () -> {
          byte[] data = null;
          try {
            data = draw(frame, route, null, true);
          } catch (RuntimeException ignored) {
          }
          byte[] jpeg = data;
          main.post(
              () -> {
                if (job == serial) result.accept(jpeg, true);
              });
        });
  }

  void render(Route route, WatchPlan.Frame frame, BiConsumer<byte[], Boolean> result) {
    credit = null;
    String uri = route.google || route.local != null ? "" : style();
    if (!uri.equals(currentStyle)) {
      stop();
      currentStyle = uri;
    }
    int job = ++serial;
    if (uri.isEmpty()) {
      encode(job, frame, route, null, result);
      return;
    }
    // Own a balanced activation independently of MapView.onStop().
    if (!active) {
      ConnectivityReceiver.instance(app).activate();
      FileSource.getInstance(app).activate();
      active = true;
    }
    CameraPosition camera =
        new CameraPosition.Builder()
            .target(new LatLng(frame.center.lat, frame.center.lon))
            .bearing(frame.heading)
            .tilt(0)
            .zoom(frame.zoom)
            .build();
    deadline =
        () -> {
          if (job != serial) return;
          cancelEngine();
          encode(job, frame, route, null, result);
        };
    main.postDelayed(deadline, 6500);
    try {
      if (engine == null) {
        engine =
            new MapSnapshotter(
                app,
                new MapSnapshotter.Options(WatchPlan.SIZE, WatchPlan.SIZE)
                    .withPixelRatio(1f)
                    .withCameraPosition(camera)
                    .withLogo(false)
                    .withStyleBuilder(
                        uri.equals(SatelliteStyle.JSON)
                            ? new Style.Builder().fromJson(uri)
                            : new Style.Builder().fromUri(uri)));
      } else engine.setCameraPosition(camera);
      engine.start(
          snapshot -> {
            if (job != serial || deadline == null) return;
            main.removeCallbacks(deadline);
            deadline = null;
            // Validate the native camera, even if a previous snapshotter was reused.
            boolean aligned = false;
            try {
              PointF pixel =
                  snapshot.pixelForLatLng(new LatLng(frame.center.lat, frame.center.lon));
              aligned =
                  Math.hypot(pixel.x - WatchPlan.SIZE / 2.0, pixel.y - WatchPlan.SIZE / 2.0) < 2;
            } catch (RuntimeException ignored) {
            }
            if (!aligned) engine = null;
            encode(job, frame, route, aligned ? snapshot.getBitmap() : null, result);
          },
          error -> {
            if (job != serial || deadline == null) return;
            main.removeCallbacks(deadline);
            deadline = null;
            engine = null;
            encode(job, frame, route, null, result);
          });
    } catch (RuntimeException unavailable) {
      deadline.run();
    }
  }

  void google(
      Route route, WatchPlan.Frame frame, GoogleTiles session, BiConsumer<byte[], Boolean> result) {
    stop();
    credit = null;
    int job = ++serial;
    FutureTask<Void> task =
        new FutureTask<>(
            () -> {
              GoogleTiles.Photo image = null;
              byte[] jpeg = null;
              Bitmap bg = null;
              try {
                if (job != serial) return null;
                image = session.load(GoogleTiles.Grid.watch(frame));
                if (image.credit.seconds() >= 8 && image.credit.fits() && job == serial) {
                  bg = GoogleLayer.bitmap(image, frame);
                  jpeg = draw(frame, route, bg);
                }
              } catch (Exception unavailable) {
                // A schematic remains available if Google cannot supply a fresh, attributed image.
              } finally {
                if (bg != null) bg.recycle();
              }
              if (job != serial) return null;
              GoogleTiles.Credit info = jpeg != null ? image.credit : null;
              byte[] bytes = jpeg == null ? draw(frame, route, null) : jpeg;
              main.post(
                  () -> {
                    if (job != serial) return;
                    main.removeCallbacks(deadline);
                    deadline = null;
                    credit = info;
                    online = null;
                    result.accept(bytes, info == null);
                  });
              return null;
            });
    online = task;
    deadline =
        () -> {
          if (job != serial) return;
          online.cancel(true);
          online = null;
          deadline = null;
          encode(++serial, frame, route, null, result);
        };
    main.postDelayed(deadline, 9000);
    encoder.execute(task);
  }

  private FutureTask<Void> online;

  private void encode(
      int job,
      WatchPlan.Frame frame,
      Route route,
      Bitmap background,
      BiConsumer<byte[], Boolean> result) {
    encoder.execute(
        () -> {
          byte[] data;
          try {
            data = draw(frame, route, background);
          } catch (RuntimeException error) {
            data = null;
          }
          byte[] jpeg = data;
          main.post(
              () -> {
                if (job == serial) result.accept(jpeg, background == null && route.local == null);
              });
        });
  }

  private static byte[] draw(WatchPlan.Frame frame, Route route, Bitmap background) {
    return draw(frame, route, background, false);
  }

  private static byte[] draw(WatchPlan.Frame frame, Route route, Bitmap background, boolean small) {
    int size = WatchPlan.SIZE;
    int output = small ? 144 : size;
    Bitmap image = Bitmap.createBitmap(output, output, Bitmap.Config.ARGB_8888);
    try {
      Canvas canvas = new Canvas(image);
      if (small) canvas.scale((float) output / size, (float) output / size);
      Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
      if (background != null)
        canvas.drawBitmap(background, null, new Rect(0, 0, size, size), paint);
      else if (route.local != null && !small) LocalLayer.watch(canvas, route.local, frame);
      else canvas.drawColor(0xff132a3a);
      // Project into the same heading-up, pitch-zero Web Mercator plane as the snapshot.
      Path path = new Path();
      float lastX = 0, lastY = 0;
      boolean first = true;
      for (Route.Point p : route.points) {
        float x = (float) frame.x(p), y = (float) frame.y(p);
        if (first
            || Math.min(x, lastX) > size + 8
            || Math.max(x, lastX) < -8
            || Math.min(y, lastY) > size + 8
            || Math.max(y, lastY) < -8) path.moveTo(x, y);
        else path.lineTo(x, y);
        lastX = x;
        lastY = y;
        first = false;
      }
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeCap(Paint.Cap.ROUND);
      paint.setStrokeJoin(Paint.Join.ROUND);
      paint.setStrokeWidth(11);
      paint.setColor(0xff0b213d);
      canvas.drawPath(path, paint);
      paint.setStrokeWidth(8);
      paint.setColor(0xff3284ff);
      canvas.drawPath(path, paint);
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(0xffeb532d);
      canvas.drawCircle(lastX, lastY, 6, paint);
      if (background == null && !small && route.local == null) {
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(14);
        canvas.drawText("Chỉ tuyến · Không có nền", size / 2f, 74, paint);
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      for (int quality : small ? new int[] {55, 38, 25} : new int[] {80, 69, 55, 45, 36}) {
        bytes.reset();
        if (!image.compress(Bitmap.CompressFormat.JPEG, quality, bytes)) return null;
        if (bytes.size() <= (small ? 4 : 26) * 672) break;
      }
      return bytes.size() > 64 * 672 ? null : bytes.toByteArray();
    } finally {
      image.recycle();
    }
  }

  private void cancelEngine() {
    if (deadline != null) main.removeCallbacks(deadline);
    deadline = null;
    if (engine != null) engine.cancel();
    engine = null;
  }

  void stop() {
    serial++;
    if (online != null) {
      online.cancel(true);
      online = null;
    }
    cancelEngine();
    if (active) {
      active = false;
      FileSource.getInstance(app).deactivate();
      ConnectivityReceiver.instance(app).deactivate();
    }
  }

  void destroy() {
    stop();
    encoder.shutdownNow();
  }
}
