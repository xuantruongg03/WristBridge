package io.github.xuantruongg03.wristbridge.nova;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
  private int serial;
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

  void render(Route route, WatchPlan.Frame frame, BiConsumer<byte[], Boolean> result) {
    String uri = style();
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
            encode(job, frame, route, snapshot.getBitmap(), result);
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
                if (job == serial) result.accept(jpeg, background == null);
              });
        });
  }

  private static byte[] draw(WatchPlan.Frame frame, Route route, Bitmap background) {
    int size = WatchPlan.SIZE;
    Bitmap image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
    try {
      Canvas canvas = new Canvas(image);
      Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
      if (background != null)
        canvas.drawBitmap(background, null, new Rect(0, 0, size, size), paint);
      else canvas.drawColor(0xff060a0f);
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
      if (background == null) {
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(14);
        canvas.drawText("Chỉ tuyến · Không có nền", size / 2f, 74, paint);
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      for (int quality : new int[] {73, 60, 46, 34}) {
        bytes.reset();
        if (!image.compress(Bitmap.CompressFormat.JPEG, quality, bytes)) return null;
        if (bytes.size() <= 16 * 672) break;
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
